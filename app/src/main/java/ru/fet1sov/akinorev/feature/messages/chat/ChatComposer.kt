package ru.fet1sov.akinorev.feature.messages.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.Emoji
import ru.fet1sov.akinorev.ui.components.LocalImage
import ru.fet1sov.akinorev.ui.components.RemoteImage
import ru.fet1sov.akinorev.ui.components.resolveMediaUrl
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette

@Composable
fun ChatComposer(
    state: ComposerUiState,
    palette: NavigationPalette,
    emojis: List<Emoji>,
    isEmojiPickerOpen: Boolean,
    isWaitingAccept: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onCancelEdit: () -> Unit,
    onCancelQuote: () -> Unit,
    onToggleEmojiPicker: () -> Unit,
    onInsertEmoji: (String) -> Unit,
    onAttachImages: (List<String>) -> Unit,
    onRemoveImage: (String) -> Unit,
) {
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(MaxPickedImages),
        onResult = { uris -> onAttachImages(uris.map { it.toString() }) },
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.screen)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (state.isBlocked) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.activePill)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppIcon(kind = AppIconKind.Block, tint = RejectTint, size = 18.dp)
                Text(
                    text = stringResource(R.string.messages_blocked),
                    color = RejectTint,
                    fontSize = 14.sp,
                )
            }
            return@Column
        }

        if (isWaitingAccept) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.activePill)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = stringResource(R.string.messages_waiting_accept),
                    color = palette.textMuted,
                    fontSize = 13.sp,
                )
            }
            return@Column
        }

        if (state.quote != null) {
            QuotePanel(state = state, palette = palette, onCancel = onCancelQuote)
        }

        if (state.editingMessageId != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.activePill)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(kind = AppIconKind.Appearance, tint = palette.textPrimary, size = 14.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.messages_edit_placeholder),
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                AppIcon(
                    kind = AppIconKind.Cross,
                    tint = palette.textMuted,
                    size = 14.dp,
                    modifier = Modifier.clickable(onClick = onCancelEdit),
                )
            }
        }

        if (state.images.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.images.forEachIndexed { index, image ->
                    Box(modifier = Modifier.size(72.dp)) {
                        LocalImage(
                            uri = image.uri,
                            contentDescription = stringResource(R.string.messages_image_placeholder),
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop,
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(palette.textPrimary)
                                .clickable { onRemoveImage(image.id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(kind = AppIconKind.Cross, tint = palette.bar, size = 11.dp)
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .clip(RoundedCornerShape(topEnd = 8.dp))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = (index + 1).toString(),
                                color = Color.White,
                                fontSize = 10.sp,
                            )
                        }
                    }
                }
            }
        }

        if (state.error != null) {
            Text(
                text = when (state.error) {
                    "file_too_large" -> stringResource(R.string.messages_file_too_large, stringResource(R.string.messages_max_file_size))
                    "send_failed" -> stringResource(R.string.messages_error_send_failed)
                    else -> stringResource(R.string.messages_error_generic)
                },
                color = RejectTint,
                fontSize = 12.sp,
            )
        }

        Row(verticalAlignment = Alignment.Bottom) {
            RoundIconButton(
                kind = AppIconKind.Emojis,
                palette = palette,
                enabled = !state.isSending,
                onClick = onToggleEmojiPicker,
            )
            Spacer(modifier = Modifier.width(6.dp))
            if (state.editingMessageId == null) {
                RoundIconButton(
                    kind = AppIconKind.Plus,
                    palette = palette,
                    enabled = !state.isSending,
                    onClick = {
                        imagePicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                )
                Spacer(modifier = Modifier.width(6.dp))
            }

            TextField(
                value = state.text,
                onValueChange = onTextChange,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp, max = 120.dp)
                    .clip(RoundedCornerShape(14.dp)),
                placeholder = {
                    Text(
                        text = if (state.editingMessageId != null) {
                            stringResource(R.string.messages_edit_placeholder)
                        } else {
                            stringResource(R.string.messages_placeholder)
                        },
                        fontSize = 14.sp,
                        color = palette.textMuted,
                    )
                },
                textStyle = TextStyle(fontSize = 14.sp, color = palette.textPrimary),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = palette.activePill,
                    unfocusedContainerColor = palette.activePill,
                    disabledContainerColor = palette.activePill,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
                maxLines = 5,
            )

            Spacer(modifier = Modifier.width(6.dp))

            if (state.editingMessageId != null) {
                RoundIconButton(
                    kind = AppIconKind.Check,
                    palette = palette,
                    enabled = state.canSend && !state.isSending,
                    filled = true,
                    onClick = onSend,
                )
            } else {
                RoundIconButton(
                    kind = AppIconKind.Send,
                    palette = palette,
                    enabled = state.canSend && !state.isSending,
                    filled = true,
                    onClick = onSend,
                )
            }
        }

        if (isEmojiPickerOpen) {
            EmojiPanel(emojis = emojis, palette = palette, onPick = onInsertEmoji)
        }
    }
}

@Composable
private fun QuotePanel(
    state: ComposerUiState,
    palette: NavigationPalette,
    onCancel: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.activePill)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val author = state.quoteAuthor.ifBlank { stringResource(R.string.messages_you) }
            Text(
                text = author,
                color = palette.textPrimary,
                fontSize = 11.sp,
                maxLines = 1,
            )
            Text(
                text = state.quotePreview.ifBlank {
                    stringResource(R.string.messages_image_placeholder)
                },
                color = palette.textPrimary.copy(alpha = 0.8f),
                fontSize = 13.sp,
                maxLines = 1,
            )
        }
        AppIcon(
            kind = AppIconKind.Cross,
            tint = palette.textPrimary,
            size = 14.dp,
            modifier = Modifier.clickable(onClick = onCancel),
        )
    }
}

@Composable
private fun EmojiPanel(
    emojis: List<Emoji>,
    palette: NavigationPalette,
    onPick: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.activePill)
            .padding(6.dp),
    ) {
        if (emojis.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = palette.textPrimary,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 40.dp),
                modifier = Modifier.heightIn(max = 180.dp),
            ) {
                items(emojis, key = { it.id }) { emoji ->
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onPick(emoji.name) },
                        contentAlignment = Alignment.Center,
                    ) {
                        RemoteImage(
                            url = resolveMediaUrl(emoji.url),
                            contentDescription = emoji.name,
                            modifier = Modifier.size(28.dp),
                            shape = RoundedCornerShape(4.dp),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundIconButton(
    kind: AppIconKind,
    palette: NavigationPalette,
    enabled: Boolean,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (filled) palette.textPrimary else palette.activePill)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            kind = kind,
            tint = when {
                !enabled -> palette.textMuted.copy(alpha = 0.5f)
                filled -> palette.bar
                else -> palette.textPrimary
            },
            size = 18.dp,
        )
    }
}

private val RejectTint = Color(0xFFEF4444)
private const val MaxPickedImages = 8
