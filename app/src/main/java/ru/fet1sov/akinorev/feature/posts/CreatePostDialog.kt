package ru.fet1sov.akinorev.feature.posts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.feature.profile.components.BioEmojiPickerDialog
import ru.fet1sov.akinorev.feature.profile.components.PostComposer
import ru.fet1sov.akinorev.feature.profile.components.PostLocaleSelector
import ru.fet1sov.akinorev.feature.profile.components.postActionErrorText
import ru.fet1sov.akinorev.ui.format.rememberScheduledAtLabel
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.navigationPalette

@Composable
fun CreatePostDialog(
    state: CreatePostUiState,
    onDismiss: () -> Unit,
    onTextChange: (String, String) -> Unit,
    onLocaleChange: (String) -> Unit,
    onImagesPicked: (List<String>) -> Unit,
    onRemoveImage: (String) -> Unit,
    onEmojiSelected: (String) -> Unit,
    onOpenSchedule: () -> Unit,
    onApplySchedule: (Long) -> Unit,
    onResetSchedule: () -> Unit,
    onCloseSchedulePicker: () -> Unit,
    onPublish: () -> Unit,
) {
    val palette = navigationPalette()
    var emojiPickerOpen by remember { mutableStateOf(false) }
    val scheduled = state.scheduledAtMillis != null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.bar,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 640.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.community_posts_create_title),
                            color = palette.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            onClick = onDismiss,
                            enabled = !state.isPublishing,
                            shape = CircleShape,
                            color = Color.Transparent,
                        ) {
                            Box(
                                modifier = Modifier.size(32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppIcon(
                                    kind = AppIconKind.Close,
                                    tint = palette.textPrimary,
                                    contentDescription = null,
                                    size = 18.dp,
                                )
                            }
                        }
                    }

                    PostComposer(
                        text = state.content[state.activeLocale].orEmpty(),
                        placeholder = stringResource(R.string.community_posts_placeholder),
                        images = state.images,
                        onTextChange = { value -> onTextChange(state.activeLocale, value) },
                        onImagesPicked = onImagesPicked,
                        onRemoveImage = onRemoveImage,
                        enabled = !state.isPublishing,
                        onEmojiClick = { emojiPickerOpen = true },
                        actions = {
                            Surface(
                                onClick = onOpenSchedule,
                                enabled = state.canPublish,
                                shape = CircleShape,
                                color = palette.barBorder.copy(alpha = 0.25f),
                            ) {
                                Box(
                                    modifier = Modifier.size(32.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AppIcon(
                                        kind = AppIconKind.Calendar,
                                        tint = if (scheduled) ScheduledColor else palette.textPrimary,
                                        contentDescription = stringResource(R.string.community_posts_schedule),
                                        size = 16.dp,
                                    )
                                }
                            }
                        },
                    )

                    state.error?.let { error ->
                        Text(
                            text = postActionErrorText(error),
                            color = DangerColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    if (state.scheduledAtMillis != null) {
                        Text(
                            text = stringResource(
                                R.string.community_posts_scheduled_for,
                                rememberScheduledAtLabel(state.scheduledAtMillis),
                            ),
                            color = ScheduledColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    PostLocaleSelector(
                        activeLocale = state.activeLocale,
                        onLocaleChange = onLocaleChange,
                    )

                    Surface(
                        onClick = onPublish,
                        enabled = state.canPublish,
                        shape = RoundedCornerShape(12.dp),
                        color = palette.idleContent,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(
                                    when {
                                        state.isPublishing && scheduled -> R.string.community_posts_scheduling
                                        state.isPublishing -> R.string.community_posts_publishing
                                        scheduled -> R.string.community_posts_schedule
                                        else -> R.string.community_posts_publish
                                    },
                                ),
                                color = palette.bar,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    Surface(
                        onClick = onDismiss,
                        enabled = !state.isPublishing,
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.community_posts_delete_cancel),
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }

    if (emojiPickerOpen) {
        BioEmojiPickerDialog(
            onSelect = { name ->
                emojiPickerOpen = false
                onEmojiSelected(name)
            },
            onDismiss = { emojiPickerOpen = false },
        )
    }

    if (state.isSchedulePickerOpen) {
        SchedulePostDialog(
            initialMillis = state.scheduledAtMillis,
            onApply = onApplySchedule,
            onReset = onResetSchedule,
            onDismiss = onCloseSchedulePicker,
        )
    }
}

private val ScheduledColor = Color(0xFFF97316)
private val DangerColor = Color(0xFFE5484D)
