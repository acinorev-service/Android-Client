package ru.fet1sov.akinorev.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.navigationPalette

private val CrystalGreen = Color(0xFF0EA800)
private val CrystalGreenDark = Color(0xFF0C8F00)
private val CrystalGreenLight = Color(0xFF5ED93F)

@Composable
fun SubscriptionCard(
    isSubscribed: Boolean,
    expiry: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val palette = navigationPalette()
    val isDark = palette.screen.luminance() < 0.5f
    val labelColor = if (isDark) CrystalGreenLight else CrystalGreenDark
    val iconTint = if (isDark) CrystalGreenLight else CrystalGreen
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CrystalGreen.copy(alpha = if (isDark) 0.14f else 0.06f))
            .border(1.dp, CrystalGreen.copy(alpha = if (isDark) 0.4f else 0.25f), shape)
            .clickable(enabled = onClick != null) { onClick?.invoke() },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                kind = AppIconKind.Diamond,
                tint = iconTint,
                modifier = Modifier.size(28.dp),
            )

            Spacer(modifier = Modifier.width(8.dp))

            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = stringResource(R.string.subscription_name),
                    color = labelColor,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                )
                if (isSubscribed && expiry.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.subscription_active_until, expiry),
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                    )
                }
            }
        }
    }
}
