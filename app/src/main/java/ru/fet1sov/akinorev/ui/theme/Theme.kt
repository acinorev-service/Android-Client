package ru.fet1sov.akinorev.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.fet1sov.akinorev.data.settings.AppSettingsRepository
import ru.fet1sov.akinorev.model.AppTheme
import ru.fet1sov.akinorev.ui.components.HolidaySnowflakes
import ru.fet1sov.akinorev.ui.components.HolidaySnowflakesPointerState
import ru.fet1sov.akinorev.ui.components.LocalNameAnimation
import ru.fet1sov.akinorev.ui.components.rememberNameAnimation
import ru.fet1sov.akinorev.ui.navigation.DarkNavigationPalette
import ru.fet1sov.akinorev.ui.navigation.LightNavigationPalette
import ru.fet1sov.akinorev.ui.navigation.LocalNavigationPalette
import ru.fet1sov.akinorev.ui.system.HolidaySnowflakesSuppression
import ru.fet1sov.akinorev.ui.system.LocalHolidayDecorationsEnabled
import ru.fet1sov.akinorev.ui.system.LocalHolidaySnowflakesSuppression
import ru.fet1sov.akinorev.ui.system.LocalUiAnimationsEnabled

private val LightColorScheme = lightColorScheme(
    primary = LightPrimaryPrimary,
    onPrimary = LightSecondaryPrimary,
    primaryContainer = LightSecondaryDark,
    onPrimaryContainer = LightPrimaryPrimary,
    secondary = LightPrimaryDark,
    onSecondary = LightSecondaryPrimary,
    secondaryContainer = LightSecondaryDark,
    onSecondaryContainer = LightPrimaryPrimary,
    tertiary = LightPrimaryLight,
    onTertiary = LightSecondaryPrimary,
    background = LightSecondaryDark,
    onBackground = LightPrimaryPrimary,
    surface = LightSecondaryPrimary,
    onSurface = LightPrimaryPrimary,
    surfaceVariant = LightSecondaryDark,
    onSurfaceVariant = LightPrimaryDark,
    outline = LightSecondaryLight,
    outlineVariant = LightSecondaryDark,
    error = ErrorRed,
    onError = Color.White,
    scrim = Color.Black,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimaryPrimary,
    onPrimary = DarkSecondaryPrimary,
    primaryContainer = DarkSecondaryDark,
    onPrimaryContainer = DarkPrimaryPrimary,
    secondary = DarkPrimaryDark,
    onSecondary = DarkSecondaryPrimary,
    secondaryContainer = DarkSecondaryLight,
    onSecondaryContainer = DarkPrimaryPrimary,
    tertiary = DarkPrimaryLight,
    onTertiary = DarkSecondaryPrimary,
    background = DarkSecondaryPrimary,
    onBackground = DarkPrimaryPrimary,
    surface = DarkSecondaryDark,
    onSurface = DarkPrimaryPrimary,
    surfaceVariant = DarkSecondaryLight,
    onSurfaceVariant = DarkPrimaryDark,
    outline = DarkSecondaryLight,
    outlineVariant = DarkSecondaryDark,
    error = ErrorRed,
    onError = Color.White,
    scrim = Color.Black,
)

@Composable
fun AkinorevTheme(
    theme: AppTheme = AppTheme.System,
    animationsEnabled: Boolean = true,
    holidayDecorationsEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val darkTheme = theme.isDark(isSystemInDarkTheme())
    val palette = if (darkTheme) DarkNavigationPalette else LightNavigationPalette
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val nameAnimation = rememberNameAnimation(animationsEnabled)
    val snowPointer = remember { HolidaySnowflakesPointerState() }
    val snowflakesSuppression = remember { HolidaySnowflakesSuppression() }

    CompositionLocalProvider(
        LocalNavigationPalette provides palette,
        LocalUiAnimationsEnabled provides animationsEnabled,
        LocalHolidayDecorationsEnabled provides holidayDecorationsEnabled,
        LocalHolidaySnowflakesSuppression provides snowflakesSuppression,
        LocalNameAnimation provides nameAnimation,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(snowPointer) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                when (event.type) {
                                    PointerEventType.Press -> {
                                        val position = event.changes.lastOrNull()?.position
                                        if (position != null) {
                                            snowPointer.x = position.x
                                            snowPointer.y = position.y
                                            snowPointer.active = true
                                            snowPointer.press(position.x, position.y)
                                        }
                                    }

                                    PointerEventType.Move,
                                    PointerEventType.Enter,
                                    PointerEventType.Scroll -> {
                                        val position = event.changes.lastOrNull()?.position
                                        if (position != null) {
                                            snowPointer.x = position.x
                                            snowPointer.y = position.y
                                            snowPointer.active = true
                                        }
                                    }

                                    PointerEventType.Release -> {
                                        val hasMouse = event.changes.any { it.type == PointerType.Mouse }
                                        val hasPressed = event.changes.any { it.pressed }
                                        if (!hasMouse && !hasPressed) {
                                            snowPointer.active = false
                                        }
                                    }

                                    PointerEventType.Exit -> snowPointer.active = false
                                    else -> Unit
                                }
                            }
                        }
                    },
            ) {
                content()
                HolidaySnowflakes(
                    pointer = snowPointer,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
fun AcinorevAppTheme(
    settingsRepository: AppSettingsRepository,
    content: @Composable () -> Unit,
) {
    val settings by settingsRepository.settings.collectAsStateWithLifecycle()

    AkinorevTheme(
        theme = settings.theme,
        animationsEnabled = settings.animationsEnabled,
        holidayDecorationsEnabled = settings.holidayDecorationsEnabled,
        content = content,
    )
}
