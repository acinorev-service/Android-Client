package ru.fet1sov.akinorev.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import ru.fet1sov.akinorev.ui.system.LocalUiAnimationsEnabled
import ru.fet1sov.akinorev.ui.theme.DarkSecondaryPrimary
import ru.fet1sov.akinorev.ui.theme.LightSecondaryPrimary

@Composable
fun UCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String? = null,
) {
    val palette = navigationPalette()
    val animationsEnabled = LocalUiAnimationsEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val isDark = palette.screen.luminance() < 0.5f
    val checkColor = if (isDark) DarkSecondaryPrimary else LightSecondaryPrimary

    val colorSpec: AnimationSpec<Color> =
        if (animationsEnabled) tween(durationMillis = CheckboxColorDurationMillis) else snap()
    val background = animateColorAsState(
        targetValue = if (checked) palette.accent else Color.Transparent,
        animationSpec = colorSpec,
        label = "checkbox-background",
    )
    val borderColor = animateColorAsState(
        targetValue = if (checked) palette.accent else palette.barBorder,
        animationSpec = colorSpec,
        label = "checkbox-border",
    )

    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else DisabledAlpha)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                interactionSource = interactionSource,
                indication = null,
                onValueChange = onCheckedChange,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CheckboxGap),
    ) {
        Box(
            modifier = Modifier
                .size(CheckboxSize)
                .clip(CheckboxShape)
                .background(background.value)
                .border(
                    width = CheckboxBorderWidth,
                    color = borderColor.value,
                    shape = CheckboxShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                CheckMark(
                    color = checkColor,
                    modifier = Modifier.size(CheckMarkSize),
                )
            }
        }

        if (label != null) {
            Text(
                text = label,
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun CheckMark(
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val path = Path().apply {
            moveTo(width * (1.5f / 12f), height * (6.5f / 12f))
            lineTo(width * (4.5f / 12f), height * (9.5f / 12f))
            lineTo(width * (10.5f / 12f), height * (2.5f / 12f))
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = width * (2f / 12f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

private val CheckboxSize = 20.dp
private val CheckboxBorderWidth = 2.dp
private val CheckboxGap = 10.dp
private val CheckMarkSize = 10.dp
private val CheckboxShape = RoundedCornerShape(6.dp)
private const val CheckboxColorDurationMillis = 200
private const val DisabledAlpha = 0.6f
