package ru.fet1sov.akinorev.feature.messages.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette

@Composable
fun ChatAudioPlayerBar(
    state: AudioPlaybackUi,
    track: ChatAudioTrack,
    palette: NavigationPalette,
    onToggle: () -> Unit,
    onSeek: (Float) -> Unit,
    onCycleSpeed: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fallbackTitle = stringResource(
        if (track.attachment.isVoice) {
            R.string.messages_voice_file_name
        } else {
            R.string.messages_audio_attachment
        },
    )
    val title = track.attachment.name.trim().ifBlank { fallbackTitle }
    val speedLabel = formatPlaybackSpeed(state.speed)
    val speedDescription = stringResource(R.string.messages_playback_speed, speedLabel)
    val timeLabel = if (state.durationSeconds > 0f) {
        "${formatPlaybackTime(state.currentSeconds)} / ${formatPlaybackTime(state.durationSeconds)}"
    } else {
        formatPlaybackTime(state.currentSeconds)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.subtleSurface.copy(alpha = 0.94f))
            .border(1.dp, palette.barBorder.copy(alpha = 0.5f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .pointerInput(state.key) {
                    detectTapGestures { position ->
                        val fraction = (position.x / size.width.coerceAtLeast(1))
                            .coerceIn(0f, 1f)
                        onSeek(fraction)
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth(state.progress.coerceIn(0f, 1f))
                    .height(2.dp)
                    .background(AccentGreen),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(AccentGreen.copy(alpha = 0.16f))
                    .clickable(onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        color = AccentGreen,
                        strokeWidth = 2.dp,
                    )
                } else {
                    AppIcon(
                        kind = if (state.isPlaying) AppIconKind.Pause else AppIconKind.Play,
                        tint = AccentGreen,
                        contentDescription = stringResource(
                            if (state.isPlaying) R.string.messages_pause_audio else R.string.messages_play_audio,
                        ),
                        size = 12.dp,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = timeLabel,
                    color = palette.textPrimary.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(AccentGreen.copy(alpha = 0.15f))
                    .clickable(onClick = onCycleSpeed)
                    .semantics { contentDescription = speedDescription }
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                Text(
                    text = speedLabel,
                    color = AccentGreen,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    kind = AppIconKind.Cross,
                    tint = palette.textMuted,
                    contentDescription = stringResource(R.string.messages_close_audio_player),
                    size = 13.dp,
                )
            }
        }
    }
}

private fun formatPlaybackTime(seconds: Float): String {
    if (!seconds.isFinite() || seconds < 0f) return "0:00"
    return formatVideoDuration((seconds * 1000f).toLong())
}
