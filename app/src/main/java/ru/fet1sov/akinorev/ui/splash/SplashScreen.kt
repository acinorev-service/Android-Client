package ru.fet1sov.akinorev.ui.splash

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.navigation.navigationPalette

/**
 * Заставка при запуске: сначала прорисовывается знак из logo.svg, затем
 * побуквенно появляется название и внизу слоган — как LogoHeader.vue в веб-клиенте.
 */
@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    isWaiting: Boolean = false,
    errorText: String? = null,
) {
    val palette = navigationPalette()
    val title = stringResource(R.string.app_name)
    val slogan = stringResource(R.string.app_splash_slogan)
    val loadingMessages = stringArrayResource(R.array.splash_loading_messages)

    var animated by remember { mutableStateOf(false) }
    var loadingIndex by remember { mutableIntStateOf(0) }

    val sides = remember { Animatable(0f) }
    val circle = remember { Animatable(0f) }
    val letters = remember { Animatable(0f) }
    val sloganAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        sides.animateTo(1f, tween(durationMillis = SidesMillis, easing = FastOutSlowInEasing))
        circle.animateTo(1f, tween(durationMillis = CircleMillis, easing = FastOutSlowInEasing))
        letters.animateTo(
            targetValue = title.length.toFloat(),
            animationSpec = tween(durationMillis = title.length * LetterStepMillis, easing = LinearEasing),
        )
        sloganAlpha.animateTo(1f, tween(durationMillis = SloganMillis, easing = FastOutSlowInEasing))
        animated = true
    }

    LaunchedEffect(animated, isWaiting, errorText) {
        if (!animated || isWaiting || errorText != null) return@LaunchedEffect
        delay(HoldMillis)
        onFinished()
    }

    LaunchedEffect(isWaiting, errorText, loadingMessages.size) {
        if (!isWaiting || errorText != null || loadingMessages.isEmpty()) return@LaunchedEffect
        while (true) {
            delay(LoadingStepMillis)
            loadingIndex = (loadingIndex + 1) % loadingMessages.size
        }
    }

    val caption = when {
        errorText != null -> errorText
        isWaiting && loadingMessages.isNotEmpty() -> loadingMessages[loadingIndex % loadingMessages.size]
        else -> slogan
    }
    val captionColor = if (errorText != null) SplashErrorColor else palette.textMuted

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screen),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            LogoMark(
                sidesProgress = sides.value,
                circleProgress = circle.value,
                color = palette.textPrimary,
                size = LogoSize,
            )
            Row(horizontalArrangement = Arrangement.Center) {
                title.forEachIndexed { index, char ->
                    val alpha = (letters.value - index).coerceIn(0f, 1f)
                    Text(
                        text = char.toString(),
                        color = palette.textPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.graphicsLayer {
                            this.alpha = alpha
                            translationY = (1f - alpha) * 14.dp.toPx()
                        },
                    )
                }
            }
            Crossfade(
                targetState = caption,
                animationSpec = tween(durationMillis = CaptionFadeMillis),
                modifier = Modifier.graphicsLayer {
                    alpha = sloganAlpha.value
                    translationY = (1f - sloganAlpha.value) * 10.dp.toPx()
                },
                label = "caption",
            ) { text ->
                Text(
                    text = text,
                    color = captionColor,
                    fontSize = 14.sp,
                    letterSpacing = 1.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp),
                )
            }
        }
    }
}

@Composable
internal fun LogoMark(
    sidesProgress: Float,
    circleProgress: Float,
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val sidePaths = remember { SidePaths.map { PathParser().parsePathString(it).toPath() } }
    val circlePaths = remember { CirclePaths.map { PathParser().parsePathString(it).toPath() } }

    Canvas(modifier = modifier.size(size)) {
        val scale = this.size.minDimension / ViewBox
        withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
            drawPartial(circlePaths, circleProgress, color)
            drawPartial(sidePaths, sidesProgress, color)
        }
    }
}

private fun DrawScope.drawPartial(paths: List<Path>, progress: Float, color: Color) {
    if (progress <= 0f) return
    val value = progress.coerceIn(0f, 1f)
    val measure = PathMeasure()
    paths.forEach { path ->
        measure.setPath(path, false)
        val length = measure.length
        if (length <= 0f) return@forEach
        val segment = Path()
        measure.getSegment(0f, length * value, segment, true)
        drawPath(
            path = segment,
            color = color,
            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

private val LogoSize = 104.dp
private val SplashErrorColor = Color(0xFFEF4444)
private const val ViewBox = 76f
private const val SidesMillis = 620
private const val CircleMillis = 620
private const val LetterStepMillis = 70
private const val SloganMillis = 420
private const val HoldMillis = 320L
private const val LoadingStepMillis = 2400L
private const val CaptionFadeMillis = 220

private const val CircleA = "M38.4546 19.2993 A17.99 17.99 0 0 1 56.9536 37.2915 A17.99 17.99 0 0 1 38.4546 55.2847"
private const val CircleB = "M38.4546 19.2993 A17.99 17.99 0 0 0 19.9565 37.2915 A17.99 17.99 0 0 0 38.4546 55.2847"

private const val SideA =
    "M33.2389 33.2391C41.8461 24.6319 50.3129 17.6154 57.0085 13.2206C60.3738 11.0117 63.1798 9.53964 " +
        "65.2653 8.8267C66.3133 8.46843 67.0443 8.34918 67.4991 8.3523C67.5546 8.35269 67.6019 8.35556 " +
        "67.6421 8.35852C67.645 8.39852 67.6472 8.44566 67.6476 8.50077C67.6507 8.95561 67.5315 9.68662 " +
        "67.1732 10.7346C66.4603 12.8201 64.989 15.6267 62.78 18.992C58.3851 25.6876 51.3679 34.1537 " +
        "42.7607 42.7608C34.1535 51.368 25.6874 58.3852 18.9918 62.7801C15.6264 64.989 12.8198 66.4603 " +
        "10.7344 67.1732C9.68638 67.5315 8.95533 67.6508 8.50049 67.6476C8.44539 67.6473 8.39824 67.6451 " +
        "8.35824 67.6421C8.35528 67.602 8.35241 67.5546 8.35203 67.4992C8.34891 67.0443 8.46815 66.3133 " +
        "8.82642 65.2653C9.53935 63.1799 11.0114 60.3739 13.2203 57.0086C17.6152 50.313 24.6317 41.8463 " +
        "33.2389 33.2391Z"

private const val SideB =
    "M42.761 33.2388C51.3682 41.846 58.3847 50.3127 62.7796 57.0083C64.9885 60.3735 66.4605 63.1796 " +
        "67.1735 65.265C67.5318 66.313 67.651 67.044 67.6479 67.4989C67.6475 67.5543 67.6446 67.6016 " +
        "67.6417 67.6418C67.6017 67.6447 67.5545 67.6469 67.4994 67.6473C67.0446 67.6504 66.3136 67.5312 " +
        "65.2655 67.1729C63.1801 66.46 60.3735 64.9887 57.0081 62.7798C50.3125 58.3849 41.8464 51.3677 " +
        "33.2392 42.7605C24.632 34.1534 17.6148 25.6873 13.2199 18.9917C11.0109 15.6264 9.53962 12.8198 " +
        "8.82671 10.7343C8.46845 9.68634 8.34919 8.95529 8.35231 8.50046C8.3527 8.44535 8.3549 8.39821 " +
        "8.35783 8.35821C8.398 8.35525 8.44535 8.35238 8.50077 8.35199C8.95562 8.34887 9.68663 8.46812 " +
        "10.7347 8.82639C12.8201 9.53931 15.6261 11.0113 18.9914 13.2202C25.687 17.6151 34.1538 24.6316 " +
        "42.761 33.2388Z"

private val CirclePaths = listOf(CircleA, CircleB)
private val SidePaths = listOf(SideA, SideB)
