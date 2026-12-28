package ru.fet1sov.akinorev.feature.update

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.data.update.UpdateError
import ru.fet1sov.akinorev.model.AppUpdate
import ru.fet1sov.akinorev.ui.components.ModalSheet
import ru.fet1sov.akinorev.ui.components.ModalSheetTitle
import ru.fet1sov.akinorev.ui.components.ShinyActionButton
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import ru.fet1sov.akinorev.ui.theme.ErrorRed

@Composable
fun UpdateOverlay(
    state: UpdateUiState,
    minimized: Boolean,
    onDismiss: () -> Unit,
    onMinimize: () -> Unit,
    onExpand: () -> Unit,
    onUpdate: () -> Unit,
    onOpenPermissionSettings: () -> Unit,
) {
    if (!minimized) {
        UpdateDialog(
            state = state,
            onDismiss = onDismiss,
            onMinimize = onMinimize,
            onUpdate = onUpdate,
            onOpenPermissionSettings = onOpenPermissionSettings,
        )
        return
    }
    if (state.activeUpdate() == null) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        UpdateTopBar(state = state, onExpand = onExpand)
    }
}

@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
    onMinimize: () -> Unit,
    onUpdate: () -> Unit,
    onOpenPermissionSettings: () -> Unit,
) {
    val update: AppUpdate
    val error: UpdateError?
    val downloading: Boolean
    val needsPermission: Boolean
    val downloaded: Boolean
    when (state) {
        is UpdateUiState.Available -> {
            update = state.update
            error = null
            downloading = false
            needsPermission = false
            downloaded = false
        }

        is UpdateUiState.Downloading -> {
            update = state.update
            error = null
            downloading = true
            needsPermission = false
            downloaded = false
        }

        is UpdateUiState.Installing -> {
            update = state.update
            error = null
            downloading = false
            needsPermission = false
            downloaded = false
        }

        is UpdateUiState.NeedsPermission -> {
            update = state.update
            error = null
            downloading = false
            needsPermission = true
            downloaded = false
        }

        is UpdateUiState.Downloaded -> {
            update = state.update
            error = null
            downloading = false
            needsPermission = false
            downloaded = true
        }

        is UpdateUiState.Failed -> {
            update = state.update ?: return
            error = state.error
            downloading = false
            needsPermission = false
            downloaded = false
        }

        else -> return
    }

    val palette = navigationPalette()
    val canDismiss = !update.required &&
        state !is UpdateUiState.Downloading &&
        state !is UpdateUiState.Installing

    ModalSheet(
        onDismissRequest = onDismiss,
        dismissEnabled = canDismiss,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ModalSheetTitle(
                text = stringResource(
                    if (downloaded) R.string.update_dialog_downloaded_title
                    else R.string.update_dialog_title,
                ),
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMinimize),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    kind = AppIconKind.ArrowDown,
                    tint = palette.textMuted,
                    modifier = Modifier.size(20.dp),
                    contentDescription = stringResource(R.string.update_dialog_minimize),
                )
            }
        }
        Text(
            text = stringResource(R.string.update_dialog_version, update.versionName),
            color = palette.textMuted,
            fontSize = 14.sp,
        )
        if (update.releaseNotes.isNotBlank()) {
            Text(
                text = stringResource(R.string.update_dialog_notes_title),
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = update.releaseNotes,
                color = palette.textMuted,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }
        if (update.required) {
            Text(
                text = stringResource(R.string.update_dialog_required_note),
                color = palette.accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (downloaded) {
            Text(
                text = stringResource(R.string.update_dialog_downloaded_text),
                color = palette.textMuted,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }

        when {
            downloading -> {
                val progress = (state as UpdateUiState.Downloading).progress
                Text(
                    text = if (progress != null) {
                        stringResource(R.string.update_dialog_downloading_percent, (progress * 100).toInt())
                    } else {
                        stringResource(R.string.update_dialog_downloading)
                    },
                    color = palette.textMuted,
                    fontSize = 13.sp,
                )
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = palette.accent,
                        trackColor = palette.barBorder,
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = palette.accent,
                        trackColor = palette.barBorder,
                    )
                }
            }

            state is UpdateUiState.Installing -> {
                Text(
                    text = stringResource(R.string.update_dialog_installing),
                    color = palette.textMuted,
                    fontSize = 13.sp,
                )
            }

            needsPermission -> {
                Text(
                    text = stringResource(R.string.update_dialog_permission_text),
                    color = palette.textMuted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
            }

            error != null -> {
                Text(
                    text = stringResource(error.messageRes()),
                    color = ErrorRed,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        if (downloading || state is UpdateUiState.Installing) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onMinimize) {
                    Text(
                        text = stringResource(R.string.update_dialog_minimize),
                        color = palette.textMuted,
                        fontSize = 14.sp,
                    )
                }
            }
        } else {
            ShinyActionButton(
                text = stringResource(
                    if (needsPermission) R.string.update_dialog_open_settings
                    else R.string.update_dialog_update,
                ),
                onClick = if (needsPermission) onOpenPermissionSettings else onUpdate,
            )
            if (!update.required) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = stringResource(R.string.update_dialog_later),
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateTopBar(
    state: UpdateUiState,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = navigationPalette()
    val progress: Float?
    val indeterminate: Boolean
    val label: String
    when (state) {
        is UpdateUiState.Available -> {
            progress = 0f
            indeterminate = false
            label = stringResource(R.string.update_dialog_title)
        }

        is UpdateUiState.Downloading -> {
            val current = state.progress
            progress = current
            indeterminate = current == null
            label = if (current != null) {
                stringResource(R.string.update_dialog_downloading_percent, (current * 100).toInt())
            } else {
                stringResource(R.string.update_dialog_downloading)
            }
        }

        is UpdateUiState.Downloaded -> {
            progress = 1f
            indeterminate = false
            label = stringResource(R.string.update_topbar_downloaded)
        }

        is UpdateUiState.Installing -> {
            progress = null
            indeterminate = true
            label = stringResource(R.string.update_dialog_installing)
        }

        is UpdateUiState.NeedsPermission -> {
            progress = 1f
            indeterminate = false
            label = stringResource(R.string.update_topbar_permission)
        }

        is UpdateUiState.Failed -> {
            progress = 0f
            indeterminate = false
            label = stringResource(state.error.messageRes())
        }

        else -> return
    }

    Surface(
        onClick = onExpand,
        color = palette.bar,
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(
                    kind = AppIconKind.Download,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp),
                    contentDescription = null,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = label,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            if (indeterminate) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = palette.accent,
                    trackColor = palette.barBorder,
                )
            } else {
                LinearProgressIndicator(
                    progress = { (progress ?: 0f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = palette.accent,
                    trackColor = palette.barBorder,
                )
            }
        }
    }
}

internal fun UpdateUiState.activeUpdate(): AppUpdate? = when (this) {
    is UpdateUiState.Available -> update
    is UpdateUiState.Downloading -> update
    is UpdateUiState.Installing -> update
    is UpdateUiState.NeedsPermission -> update
    is UpdateUiState.Downloaded -> update
    is UpdateUiState.Failed -> update
    else -> null
}

private fun UpdateError.messageRes(): Int = when (this) {
    UpdateError.Network -> R.string.update_dialog_error_network
    UpdateError.Download -> R.string.update_dialog_error_download
    UpdateError.Verification -> R.string.update_dialog_error_verify
    UpdateError.Install -> R.string.update_dialog_error_install
}
