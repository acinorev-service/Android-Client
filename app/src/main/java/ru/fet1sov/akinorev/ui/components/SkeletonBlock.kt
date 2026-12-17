package ru.fet1sov.akinorev.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import ru.fet1sov.akinorev.ui.system.LocalUiAnimationsEnabled

@Composable
fun SkeletonBlock(
    height: Dp,
    modifier: Modifier = Modifier,
    width: Dp? = null,
    shape: Shape = RoundedCornerShape(6.dp),
) {
    val palette = navigationPalette()
    val animationsEnabled = LocalUiAnimationsEnabled.current
    val alpha = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "skeleton")
        transition.animateFloat(
            initialValue = SkeletonMinAlpha,
            targetValue = SkeletonMaxAlpha,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = SkeletonDurationMillis, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "skeletonAlpha",
        )
    } else {
        null
    }

    val sized = if (width == null) {
        modifier.fillMaxWidth().height(height)
    } else {
        modifier.width(width).height(height)
    }

    Box(
        modifier = sized
            .clip(shape)
            .drawBehind {
                drawRect(color = palette.barBorder, alpha = alpha?.value ?: SkeletonMaxAlpha)
            },
    )
}

private const val SkeletonMinAlpha = 0.22f
private const val SkeletonMaxAlpha = 0.55f
private const val SkeletonDurationMillis = 900
