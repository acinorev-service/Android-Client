package ru.fet1sov.akinorev.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.format.genreDisplayName
import ru.fet1sov.akinorev.ui.format.genreIconKind
import ru.fet1sov.akinorev.ui.format.rememberReleaseCountdown
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import ru.fet1sov.akinorev.ui.system.LocalUiAnimationsEnabled

@Composable
fun CatalogGameCard(
    title: String,
    bannerPath: String,
    genreSlug: String,
    genreTitle: String,
    releaseAtMillis: Long?,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
    palette: NavigationPalette = navigationPalette(),
) {
    val density = LocalDensity.current
    val parallaxRange = with(density) { ParallaxRangeDp.toPx() }
    var targetX by remember { mutableFloatStateOf(0f) }
    var targetY by remember { mutableFloatStateOf(0f) }
    val shiftX by animateFloatAsState(
        targetValue = targetX,
        animationSpec = tween(durationMillis = ParallaxSmoothMillis),
        label = "bannerShiftX",
    )
    val shiftY by animateFloatAsState(
        targetValue = targetY,
        animationSpec = tween(durationMillis = ParallaxSmoothMillis),
        label = "bannerShiftY",
    )
    val release = rememberReleaseCountdown(releaseAtMillis)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(GameCardHeight)
            .clip(GameCardShape)
            .background(palette.activePill)
            .pointerInput(parallaxRange) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (!change.pressed) {
                            targetX = 0f
                            targetY = 0f
                            continue
                        }
                        val width = size.width.toFloat()
                        val height = size.height.toFloat()
                        if (width <= 0f || height <= 0f) continue
                        targetX = (0.5f - change.position.x / width) * parallaxRange
                        targetY = (0.5f - change.position.y / height) * parallaxRange
                    }
                }
            },
    ) {
        if (bannerPath.isBlank()) {
            CatalogGameBannerPlaceholder(palette = palette)
        } else {
            RemoteImage(
                url = resolveMediaUrl(bannerPath),
                contentDescription = title,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = shiftX
                        translationY = shiftY
                        scaleX = ParallaxScale
                        scaleY = ParallaxScale
                    },
                shape = RoundedCornerShape(0.dp),
                contentScale = ContentScale.Crop,
                placeholder = { CatalogGameBannerPlaceholder(palette = palette) },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to Color.Black.copy(alpha = 0.35f),
                        1f to Color.Black.copy(alpha = 0.85f),
                    ),
                ),
        )

        if (release.pending) {
            CatalogReleaseBadge(
                label = stringResource(R.string.release_label),
                value = release.text,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title.uppercase(),
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 19.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            val genreName = genreDisplayName(genreSlug, genreTitle)
            if (genreName.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(
                        kind = genreIconKind(genreSlug),
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = genreName.uppercase(),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (release.pending) {
                CatalogWaitButton()
            } else {
                CatalogPlayButton(onPlay = onPlay)
            }
        }
    }
}

@Composable
fun CatalogGameCardSkeleton(
    modifier: Modifier = Modifier,
    palette: NavigationPalette = navigationPalette(),
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(GameCardHeight)
            .clip(GameCardShape)
            .background(palette.activePill),
    ) {
        SkeletonBlock(
            height = GameCardHeight,
            modifier = Modifier.fillMaxSize(),
            shape = GameCardShape,
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SkeletonBlock(height = 17.dp, width = 120.dp)
            SkeletonBlock(height = 12.dp, width = 70.dp)
            SkeletonBlock(height = 28.dp, shape = RoundedCornerShape(8.dp))
        }
    }
}

@Composable
private fun CatalogPlayButton(onPlay: () -> Unit) {
    val animationsEnabled = LocalUiAnimationsEnabled.current
    val shine = rememberInfiniteTransition(label = "game-button-shine")
    val progress by shine.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = ShineCycleMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "game-button-shine-progress",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(GamePlayColor)
            .clickable(onClick = onPlay),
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
            text = stringResource(R.string.game_play),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 5.dp),
        )
    }
}

@Composable
private fun CatalogWaitButton() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ReleaseWaitColor),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.release_wait),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 5.dp),
        )
    }
}

@Composable
private fun CatalogReleaseBadge(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label.uppercase(),
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.3.sp,
        )
        Text(
            text = value.uppercase(),
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
            lineHeight = 17.sp,
        )
    }
}

@Composable
private fun CatalogGameBannerPlaceholder(palette: NavigationPalette) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.barBorder.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            kind = AppIconKind.Games,
            tint = palette.textMuted,
            modifier = Modifier.size(48.dp),
        )
    }
}

private const val ShineCycleMillis = 3000
private const val ShineBandWidth = 0.4f
private const val ShineStart = -0.5f
private const val ShineEnd = 1.3f
private const val ShineSkewFraction = 0.35f
private const val ShineAlpha = 0.35f

private val GameCardHeight = 260.dp
private val GameCardShape = RoundedCornerShape(15.dp)
private val GamePlayColor = Color(0xFF0EA800)
private val ReleaseWaitColor = Color(0xFFF0A800)
private val ParallaxRangeDp = 18.dp
private const val ParallaxScale = 1.22f
private const val ParallaxSmoothMillis = 200
