package ru.fet1sov.akinorev.feature.messages.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.DmServiceEvent
import ru.fet1sov.akinorev.ui.components.RemoteImage
import ru.fet1sov.akinorev.ui.components.resolveMediaUrl
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette

@Composable
internal fun ServiceModerationCard(
    event: DmServiceEvent,
    palette: NavigationPalette,
    onOpenGame: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = palette.screen.luminance() < 0.5f
    val isRejected = event.isRejected
    val baseAccent = if (isRejected) Color(0xFFEF4444) else Color(0xFF22C55E)
    val accent = if (isRejected) {
        if (isDark) Color(0xFFF87171) else Color(0xFFB91C1C)
    } else {
        if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
    }
    val contentColor = palette.textPrimary
    val borderColor = if (isDark) {
        accent.copy(alpha = 0.30f)
    } else {
        baseAccent.copy(alpha = 0.35f)
    }
    val commentBackground = if (isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.Black.copy(alpha = 0.10f)
    }
    val shape = RoundedCornerShape(12.dp)
    val label = when {
        event.isVersion && isRejected -> stringResource(R.string.messages_service_event_version_rejected)
        event.isVersion -> stringResource(R.string.messages_service_event_version_approved)
        isRejected -> stringResource(R.string.messages_service_event_game_rejected)
        else -> stringResource(R.string.messages_service_event_game_approved)
    }
    val gameTitle = event.gameTitle.ifBlank {
        stringResource(R.string.messages_service_event_game_fallback)
    }
    val canOpenGame = !isRejected && event.gameId.isNotBlank()

    Column(
        modifier = modifier
            .widthIn(max = 250.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    0f to baseAccent.copy(alpha = 0.18f),
                    0.6f to baseAccent.copy(alpha = 0.05f),
                    1f to Color.Transparent,
                    start = Offset.Zero,
                    end = Offset.Infinite,
                ),
            )
            .border(1.dp, borderColor, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModerationGameIcon(iconUrl = event.gameIcon)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp),
            ) {
                Text(
                    text = label.uppercase(),
                    color = accent,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 1.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = gameTitle,
                    color = contentColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 1.dp),
                )
                if (event.isVersion && event.versionName.isNotBlank()) {
                    Text(
                        text = event.versionName,
                        color = contentColor.copy(alpha = 0.70f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (event.comment.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, bottom = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(commentBackground)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(
                    text = event.comment,
                    color = contentColor,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }
        }

        if (canOpenGame) {
            Text(
                text = stringResource(R.string.messages_service_event_open_game),
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenGame)
                    .padding(start = 10.dp, end = 10.dp, bottom = 9.dp),
            )
        }
    }
}

@Composable
private fun ModerationGameIcon(
    iconUrl: String,
) {
    val shape = RoundedCornerShape(8.dp)
    if (iconUrl.isBlank()) {
        FallbackModerationIcon(shape)
        return
    }
    RemoteImage(
        url = resolveMediaUrl(iconUrl),
        contentDescription = null,
        modifier = Modifier.size(48.dp),
        shape = shape,
        contentScale = ContentScale.Crop,
        placeholder = { FallbackModerationIcon(shape) },
    )
}

@Composable
private fun FallbackModerationIcon(shape: RoundedCornerShape) {
    Image(
        painter = painterResource(R.drawable.pwa_icon_96),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(48.dp)
            .clip(shape),
    )
}
