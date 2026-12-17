package ru.fet1sov.akinorev.model

data class LinkPreview(
    val url: String,
    val type: String,
    val title: String,
    val description: String,
    val siteName: String,
    val image: String,
) {
    val isImage: Boolean get() = type == "image"
    val coverUrl: String get() = if (isImage) image.ifBlank { url } else image
    val hasText: Boolean get() = title.isNotBlank() || description.isNotBlank()
    val siteLabel: String
        get() = siteName.ifBlank {
            runCatching { java.net.URI(url).host.orEmpty().removePrefix("www.") }.getOrDefault("")
        }
}
