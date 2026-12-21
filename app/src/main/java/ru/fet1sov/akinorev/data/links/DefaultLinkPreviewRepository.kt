package ru.fet1sov.akinorev.data.links

import ru.fet1sov.akinorev.data.remote.AcinorevApi
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.LinkPreview

class DefaultLinkPreviewRepository(
    private val api: AcinorevApi,
    private val client: ApiClient,
) : LinkPreviewRepository {
    private val cache = mutableMapOf<String, LinkPreview?>()

    override suspend fun load(url: String): LinkPreview? {
        val target = url.trim()
        if (target.isEmpty()) return null
        synchronized(cache) { if (cache.containsKey(target)) return cache[target] }

        val preview = when (val result = client.execute { api.getLinkPreview(target) }) {
            is AuthResult.Success -> result.value?.toDomain()?.takeIf { it.type != PreviewTypeNone }
            is AuthResult.Failure -> null
        }
        synchronized(cache) { cache[target] = preview }
        return preview
    }

    private companion object {
        const val PreviewTypeNone = "none"
    }
}

private fun ru.fet1sov.akinorev.data.remote.dto.LinkPreviewDto.toDomain(): LinkPreview? {
    val safeUrl = url.takeIf { it.isNotBlank() } ?: return null
    return LinkPreview(
        url = safeUrl,
        type = type.orEmpty(),
        title = title.orEmpty().trim(),
        description = description.orEmpty().trim(),
        siteName = siteName.orEmpty().trim(),
        image = image.orEmpty().trim(),
        video = video.orEmpty().trim(),
    )
}
