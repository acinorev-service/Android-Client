package ru.fet1sov.akinorev.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.fet1sov.akinorev.ui.system.LocalUiAnimationsEnabled

@Composable
fun PresenceDot(
    color: Color,
    pulsing: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 7.dp,
) {
    val animationsEnabled = LocalUiAnimationsEnabled.current

    if (pulsing && animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "presence")
        val alpha = transition.animateFloat(
            initialValue = PulseMinAlpha,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = PulseDurationMillis),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "presence-alpha",
        )

        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .graphicsLayer { this.alpha = alpha.value }
                .background(color),
        )
        return
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color),
    )
}

private const val PulseMinAlpha = 0.3f
private const val PulseDurationMillis = 800
