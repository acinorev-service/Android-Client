package ru.fet1sov.akinorev.feature.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.AppUpdate
import ru.fet1sov.akinorev.ui.components.ModalSheet
import ru.fet1sov.akinorev.ui.components.ModalSheetTitle
import ru.fet1sov.akinorev.ui.navigation.navigationPalette

@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
    onUpdate: () -> Unit,
    onOpenPermissionSettings: () -> Unit,
) {
    val update: AppUpdate
    val error: UpdateError?
    val downloading: Boolean
    val needsPermission: Boolean
    when (state) {
        is UpdateUiState.Available -> {
            update = state.update
            error = null
            downloading = false
            needsPermission = false
        }

        is UpdateUiState.Downloading -> {
            update = state.update
            error = null
            downloading = true
            needsPermission = false
        }

        is UpdateUiState.Installing -> {
            update = state.update
            error = null
            downloading = false
            needsPermission = false
        }

        is UpdateUiState.NeedsPermission -> {
            update = state.update
            error = null
            downloading = false
            needsPermission = true
        }

        is UpdateUiState.Failed -> {
            update = state.update ?: return
            error = state.error
            downloading = false
            needsPermission = false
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
        ModalSheetTitle(text = stringResource(R.string.update_dialog_title))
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
                LinearProgressIndicator(
                    progress = { progress ?: 0f },
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.accent,
                    trackColor = palette.barBorder,
                )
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
                    color = ru.fet1sov.akinorev.ui.theme.ErrorRed,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (needsPermission) {
                TextButton(onClick = onOpenPermissionSettings) {
                    Text(
                        text = stringResource(R.string.update_dialog_open_settings),
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else if (!downloading && state !is UpdateUiState.Installing) {
                if (!update.required) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = stringResource(R.string.update_dialog_later),
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                        )
                    }
                }
                TextButton(onClick = onUpdate) {
                    Text(
                        text = stringResource(
                            if (error != null) R.string.update_dialog_retry
                            else R.string.update_dialog_update,
                        ),
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

private fun UpdateError.messageRes(): Int = when (this) {
    UpdateError.Network -> R.string.update_dialog_error_network
    UpdateError.Download -> R.string.update_dialog_error_download
    UpdateError.Verification -> R.string.update_dialog_error_verify
    UpdateError.Install -> R.string.update_dialog_error_install
}
