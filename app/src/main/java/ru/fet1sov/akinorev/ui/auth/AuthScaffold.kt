package ru.fet1sov.akinorev.ui.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import ru.fet1sov.akinorev.ui.splash.LogoMark
import ru.fet1sov.akinorev.ui.system.LocalUiAnimationsEnabled

@Composable
fun AuthScaffold(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = navigationPalette()
    val animationsEnabled = LocalUiAnimationsEnabled.current
    val sidesProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val circleProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val logoScale = remember { Animatable(if (animationsEnabled) 0.92f else 1f) }
    val messageAlpha = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val messageOffset = remember { Animatable(if (animationsEnabled) 12f else 0f) }

    LaunchedEffect(animationsEnabled) {
        if (!animationsEnabled) return@LaunchedEffect
        launch {
            logoScale.animateTo(1f, tween(durationMillis = AuthLogoEnterMillis, easing = FastOutSlowInEasing))
        }
        launch {
            delay(AuthMessageDelayMillis)
            messageAlpha.animateTo(1f, tween(durationMillis = AuthMessageMillis, easing = FastOutSlowInEasing))
            messageOffset.animateTo(0f, tween(durationMillis = AuthMessageMillis, easing = FastOutSlowInEasing))
        }
        sidesProgress.animateTo(1f, tween(durationMillis = AuthStrokeMillis, easing = FastOutSlowInEasing))
        circleProgress.animateTo(1f, tween(durationMillis = AuthStrokeMillis, easing = FastOutSlowInEasing))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screen)
            .systemBarsPadding()
            .imePadding(),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val viewportHeight = maxHeight

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = viewportHeight)
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    LogoMark(
                        sidesProgress = sidesProgress.value,
                        circleProgress = circleProgress.value,
                        color = palette.textPrimary,
                        size = AuthLogoSize,
                        modifier = Modifier.graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                        },
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = messageAlpha.value
                                translationY = messageOffset.value.dp.toPx()
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = title,
                            color = palette.textPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 30.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = subtitle,
                            color = palette.textMuted,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(modifier = Modifier.height(28.dp))
                    content()
                }
            }
        }
    }
}

private val AuthLogoSize = 84.dp
private const val AuthStrokeMillis = 520
private const val AuthLogoEnterMillis = 380
private const val AuthMessageDelayMillis = 240L
private const val AuthMessageMillis = 420
