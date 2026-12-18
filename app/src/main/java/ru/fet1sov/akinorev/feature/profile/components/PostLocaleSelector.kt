package ru.fet1sov.akinorev.feature.profile.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.PostLocales
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.navigationPalette

@Composable
fun PostLocaleSelector(
    activeLocale: String,
    onLocaleChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = navigationPalette()
    var expanded by remember { mutableStateOf(false) }
    var anchorWidthPx by remember { mutableIntStateOf(0) }
    val menuWidth = with(LocalDensity.current) { anchorWidthPx.toDp() }

    Box(modifier = modifier.fillMaxWidth()) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(10.dp),
            color = palette.barBorder.copy(alpha = 0.25f),
            border = BorderStroke(1.dp, palette.barBorder.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { anchorWidthPx = it.width },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = localeLabel(activeLocale),
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                AppIcon(
                    kind = AppIconKind.ArrowDown,
                    tint = palette.textMuted,
                    contentDescription = null,
                    size = 14.dp,
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.width(menuWidth),
            shape = RoundedCornerShape(12.dp),
            containerColor = palette.bar,
            border = BorderStroke(1.dp, palette.barBorder.copy(alpha = 0.6f)),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            PostLocales.forEach { locale ->
                val selected = locale == activeLocale
                DropdownMenuItem(
                    text = {
                        Text(
                            text = localeLabel(locale),
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    },
                    trailingIcon = if (selected) {
                        {
                            AppIcon(
                                kind = AppIconKind.Check,
                                tint = palette.accent,
                                contentDescription = null,
                                size = 16.dp,
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onLocaleChange(locale)
                    },
                )
            }
        }
    }
}

@Composable
private fun localeLabel(locale: String): String = stringResource(
    when (locale) {
        "ru" -> R.string.locales_ru
        "en" -> R.string.locales_en
        else -> R.string.locales_en
    },
)
