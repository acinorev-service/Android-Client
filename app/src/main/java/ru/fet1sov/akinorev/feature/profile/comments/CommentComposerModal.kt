package ru.fet1sov.akinorev.feature.profile.comments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.feature.profile.ComposerImageUi
import ru.fet1sov.akinorev.feature.profile.PostActionError
import ru.fet1sov.akinorev.feature.profile.components.BioEmojiPickerDialog
import ru.fet1sov.akinorev.feature.profile.components.PostComposer
import ru.fet1sov.akinorev.feature.profile.components.ProfileBadges
import ru.fet1sov.akinorev.feature.profile.components.postActionErrorText
import ru.fet1sov.akinorev.model.PostAuthor
import ru.fet1sov.akinorev.ui.components.StyledName
import ru.fet1sov.akinorev.ui.components.UserAvatar
import ru.fet1sov.akinorev.ui.navigation.navigationPalette

@Composable
fun CommentComposerModal(
    parentId: String?,
    replyAuthor: PostAuthor?,
    currentUser: CommentComposerUser?,
    isSubmitting: Boolean,
    error: PostActionError?,
    onSubmit: (String, List<ComposerImageUi>) -> Unit,
    onDismiss: () -> Unit,
    onClearError: () -> Unit,
) {
    val palette = navigationPalette()
    var text by remember { mutableStateOf("") }
    var images by remember { mutableStateOf<List<ComposerImageUi>>(emptyList()) }
    var emojiOpen by remember { mutableStateOf(false) }
    val isReply = parentId != null
    val replyUsername = replyAuthor?.username.orEmpty()
    val title = stringResource(
        if (isReply) R.string.community_comments_reply_title else R.string.community_comments_comment_title,
    )
    val placeholder = when {
        isReply && replyUsername.isNotBlank() -> stringResource(
            R.string.community_comments_reply_to_placeholder,
            replyUsername,
        )

        isReply -> stringResource(R.string.community_comments_reply_placeholder)
        else -> stringResource(R.string.community_comments_placeholder)
    }

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.bar)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )

                if (isReply) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.barBorder.copy(alpha = 0.25f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val target = replyAuthor
                        if (target != null && replyUsername.isNotBlank()) {
                            UserAvatar(
                                avatar = target.avatarPath,
                                userId = target.id,
                                username = replyUsername,
                                size = 20.dp,
                                isSubscribed = target.isSubscribed,
                                showSubscriptionBadge = false,
                                shape = CircleShape,
                            )
                            Text(
                                text = stringResource(R.string.community_comments_reply_to_label),
                                color = palette.textMuted,
                                fontSize = 12.sp,
                            )
                            StyledName(
                                text = replyUsername,
                                nameColor = if (target.isSubscribed) target.nameColor else "",
                                nameAnimation = if (target.isSubscribed) target.nameAnimation else "",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fallbackColor = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.community_comments_deleted_author),
                                color = palette.textMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                currentUser?.let { user ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        UserAvatar(
                            avatar = user.avatar,
                            userId = user.id,
                            username = user.username,
                            size = 24.dp,
                            isSubscribed = user.isSubscribed,
                            showSubscriptionBadge = false,
                            shape = CircleShape,
                        )
                        StyledName(
                            text = user.username,
                            nameColor = if (user.isSubscribed) user.nameColor else "",
                            nameAnimation = if (user.isSubscribed) user.nameAnimation else "",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fallbackColor = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        user.topBadge?.let { badge ->
                            ProfileBadges(
                                badges = listOf(badge),
                                size = 16.dp,
                            )
                        }
                    }
                }

                PostComposer(
                    text = text,
                    placeholder = placeholder,
                    images = images,
                    onTextChange = { value ->
                        text = value.take(CommentMaxLength)
                        if (error != null) onClearError()
                    },
                    onImagesPicked = { uris ->
                        images = addCommentImages(images, uris)
                    },
                    onRemoveImage = { id ->
                        images = images.filterNot { it.id == id }
                    },
                    enabled = !isSubmitting,
                    compact = true,
                    onEmojiClick = { emojiOpen = true },
                )

                if (error != null) {
                    Text(
                        text = postActionErrorText(error),
                        color = ComposerErrorColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                Surface(
                    onClick = {
                        val content = text.trim()
                        if (content.isNotEmpty() && !isSubmitting) {
                            onSubmit(content, images)
                        }
                    },
                    enabled = !isSubmitting && text.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    color = palette.idleContent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(
                                if (isSubmitting) {
                                    R.string.community_comments_sending
                                } else {
                                    R.string.community_comments_send
                                },
                            ),
                            color = palette.bar,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Surface(
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(10.dp),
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
                            text = stringResource(R.string.community_comments_cancel),
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
        }
    }

    if (emojiOpen) {
        BioEmojiPickerDialog(
            onSelect = { name ->
                text = appendEmojiMarker(text, name, CommentMaxLength)
                emojiOpen = false
                if (error != null) onClearError()
            },
            onDismiss = { emojiOpen = false },
        )
    }
}

private val ComposerErrorColor = Color(0xFFE5484D)
