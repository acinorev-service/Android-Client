package ru.fet1sov.akinorev.ui.components

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import java.nio.ByteBuffer
import kotlin.math.roundToInt

internal sealed interface AvatarImage {
    class Still(val bitmap: Bitmap) : AvatarImage

    class Animated(val drawable: AnimatedImageDrawable) : AvatarImage
}

internal fun decodeAvatarImage(
    bytes: ByteArray,
    maxDimension: Int = MaxAvatarDimension,
): AvatarImage? = runCatching {
    decodeImageSource(ImageDecoder.createSource(ByteBuffer.wrap(bytes)), maxDimension)
}.getOrNull()

internal fun decodeLightboxImage(bytes: ByteArray): AvatarImage? =
    decodeAvatarImage(bytes, MaxLightboxDimension)

internal fun decodeImageSource(
    source: ImageDecoder.Source,
    maxDimension: Int = MaxAvatarDimension,
): AvatarImage? = runCatching {
    val drawable = ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
        val width = info.size.width
        val height = info.size.height
        val sourceMaxDimension = maxOf(width, height)
        if (sourceMaxDimension > maxDimension) {
            val scale = maxDimension.toFloat() / sourceMaxDimension
            decoder.setTargetSize(
                (width * scale).roundToInt().coerceAtLeast(1),
                (height * scale).roundToInt().coerceAtLeast(1),
            )
        }
    }

    when (drawable) {
        is AnimatedImageDrawable -> AvatarImage.Animated(drawable)
        is BitmapDrawable -> drawable.bitmap?.let { AvatarImage.Still(it) }
        else -> null
    }
}.getOrNull()

private const val MaxAvatarDimension = 512
private const val MaxLightboxDimension = 2048
