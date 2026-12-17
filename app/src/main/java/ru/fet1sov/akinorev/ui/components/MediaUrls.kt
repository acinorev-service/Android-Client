package ru.fet1sov.akinorev.ui.components

import ru.fet1sov.akinorev.BuildConfig

/**
 * Медиа (вложения, смайлики, картинки превью) живут на CDN — отдельном хосте
 * из BuildConfig.CDN_BASE_URL, поэтому относительные пути разрешаются от него,
 * а не от адреса API.
 */
fun resolveMediaUrl(
    path: String?,
    cdnBaseUrl: String = BuildConfig.CDN_BASE_URL,
): String {
    val trimmed = path?.trim().orEmpty()
    if (trimmed.isEmpty()) return ""

    if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        return rewriteLoopbackToCdn(trimmed, cdnBaseUrl)
    }
    if (trimmed.startsWith("//")) {
        return rewriteLoopbackToCdn("https:$trimmed", cdnBaseUrl)
    }

    val origin = origin(cdnBaseUrl)
    val relative = trimmed.removePrefix("./")
    return if (relative.startsWith("/")) {
        "$origin$relative"
    } else {
        "$origin/$relative"
    }
}

internal fun apiOrigin(apiBaseUrl: String): String = origin(apiBaseUrl)

internal fun cdnOrigin(cdnBaseUrl: String = BuildConfig.CDN_BASE_URL): String = origin(cdnBaseUrl)

private fun origin(baseUrl: String): String {
    val trimmed = baseUrl.trim().trimEnd('/')
    return trimmed.removeSuffix("/api").trimEnd('/')
}

private fun rewriteLoopbackToCdn(url: String, cdnBaseUrl: String): String {
    val parsed = runCatching { java.net.URI(url) }.getOrNull() ?: return url
    val host = parsed.host ?: return url
    if (!isLoopbackHost(host)) return url

    val cdnHost = runCatching { java.net.URI(cdnBaseUrl).host }.getOrNull()
    if (cdnHost.isNullOrBlank() || isLoopbackHost(cdnHost)) return url

    val port = if (parsed.port > 0) ":${parsed.port}" else ""
    val path = parsed.rawPath.orEmpty().ifEmpty { "/" }
    val query = parsed.rawQuery?.let { "?$it" }.orEmpty()
    return "${parsed.scheme}://$cdnHost$port$path$query"
}

private fun isLoopbackHost(host: String): Boolean {
    val normalized = host.lowercase().removePrefix("[").removeSuffix("]")
    return normalized == "localhost" || normalized == "127.0.0.1" ||
        normalized == "10.0.2.2" || normalized == "0.0.0.0"
}
