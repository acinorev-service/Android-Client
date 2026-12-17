package ru.fet1sov.akinorev.ui.components

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap

internal object RemoteImageLoader {
    private val client = OkHttpClient()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = ConcurrentHashMap<String, Deferred<AvatarImage?>>()

    fun cached(url: String): AvatarImage? = AvatarImageCache.get(url)

    suspend fun load(url: String): AvatarImage? {
        AvatarImageCache.get(url)?.let { return it }

        val request = inFlight[url] ?: startRequest(url)
        return runCatching { request.await() }.getOrNull() ?: AvatarImageCache.get(url)
    }

    private fun startRequest(url: String): Deferred<AvatarImage?> {
        val created = scope.async(start = CoroutineStart.LAZY) { fetch(url) }
        val existing = inFlight.putIfAbsent(url, created)
        if (existing != null) {
            created.cancel()
            return existing
        }
        created.invokeOnCompletion { inFlight.remove(url, created) }
        created.start()
        return created
    }

    private suspend fun fetch(url: String): AvatarImage? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val bytes = response.body?.bytes() ?: return@use null
                decodeAvatarImage(bytes)?.also { AvatarImageCache.put(url, it) }
            }
        }.getOrNull()
    }
}
