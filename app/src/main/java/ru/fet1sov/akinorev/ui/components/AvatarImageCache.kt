package ru.fet1sov.akinorev.ui.components

import android.util.LruCache

internal object AvatarImageCache {
    private val maxBytes = (Runtime.getRuntime().maxMemory() / 8L)
        .coerceAtMost(MaxCacheBytes)
        .coerceAtLeast(MinCacheBytes)
        .toInt()

    private val images = object : LruCache<String, AvatarImage>(maxBytes) {
        override fun sizeOf(key: String, value: AvatarImage): Int = when (value) {
            is AvatarImage.Still -> value.bitmap.byteCount
            is AvatarImage.Animated -> AnimatedImageEstimateBytes
        }
    }

    fun get(url: String): AvatarImage? = images.get(url)

    fun put(url: String, image: AvatarImage) {
        images.put(url, image)
    }

    fun clear() {
        images.evictAll()
    }

    private const val MinCacheBytes = 8L * 1024 * 1024
    private const val MaxCacheBytes = 48L * 1024 * 1024
    private const val AnimatedImageEstimateBytes = 1024 * 1024
}

fun clearAvatarCache() {
    AvatarImageCache.clear()
}
