package ru.fet1sov.akinorev.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.ui.system.LocalUiAnimationsEnabled

@Composable
fun ShinyActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = ShinyButtonColor,
    contentColor: Color = Color.White,
) {
    val animationsEnabled = LocalUiAnimationsEnabled.current
    val shine = rememberInfiniteTransition(label = "shiny-button-shine")
    val progress by shine.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = ShineCycleMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shiny-button-shine-progress",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (animationsEnabled) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val bandWidth = size.width * ShineBandWidth
                val center = size.width * (ShineStart + (ShineEnd - ShineStart) * progress)
                val left = center - bandWidth / 2f
                val skew = size.height * ShineSkewFraction
                val path = Path().apply {
                    moveTo(left + skew, 0f)
                    lineTo(left + bandWidth + skew, 0f)
                    lineTo(left + bandWidth, size.height)
                    lineTo(left, size.height)
                    close()
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = ShineAlpha),
                            Color.Transparent,
                        ),
                        startX = left,
                        endX = left + bandWidth,
                    ),
                )
            }
        }

        Text(
            text = text,
            color = contentColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

private const val ShineCycleMillis = 3000
private const val ShineBandWidth = 0.4f
private const val ShineStart = -0.5f
private const val ShineEnd = 1.3f
private const val ShineSkewFraction = 0.35f
private const val ShineAlpha = 0.35f
private val ShinyButtonColor = Color(0xFF0EA800)
