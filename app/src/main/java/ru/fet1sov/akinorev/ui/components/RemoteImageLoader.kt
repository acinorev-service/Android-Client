package ru.fet1sov.akinorev.ui.components

import android.util.LruCache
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
    private val lightboxCache = object : LruCache<String, AvatarImage>(MaxLightboxCacheBytes) {
        override fun sizeOf(key: String, value: AvatarImage): Int = when (value) {
            is AvatarImage.Still -> value.bitmap.byteCount
            is AvatarImage.Animated -> AnimatedLightboxEstimateBytes
        }
    }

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

    suspend fun loadLightbox(url: String): AvatarImage? {
        lightboxCache.get(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(url).build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val bytes = response.body?.bytes() ?: return@use null
                    decodeLightboxImage(bytes)?.also { lightboxCache.put(url, it) }
                }
            }.getOrNull()
        }
    }

    suspend fun downloadBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body?.bytes()
            }
        }.getOrNull()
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

private const val MaxLightboxCacheBytes = 24 * 1024 * 1024
private const val AnimatedLightboxEstimateBytes = 4 * 1024 * 1024
