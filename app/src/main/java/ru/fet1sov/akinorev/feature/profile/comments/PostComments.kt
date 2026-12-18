package ru.fet1sov.akinorev.feature.profile.comments

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.data.community.MaxPostImages
import ru.fet1sov.akinorev.feature.profile.ComposerImageUi
import ru.fet1sov.akinorev.feature.profile.PostActionError
import ru.fet1sov.akinorev.feature.profile.components.BioEmojiPickerDialog
import ru.fet1sov.akinorev.feature.profile.components.PostComposer
import ru.fet1sov.akinorev.feature.profile.components.PostContent
import ru.fet1sov.akinorev.feature.profile.components.ProfileInlineError
import ru.fet1sov.akinorev.feature.profile.components.postActionErrorText
import ru.fet1sov.akinorev.model.PostComment
import ru.fet1sov.akinorev.ui.components.StyledName
import ru.fet1sov.akinorev.ui.components.UserAvatar
import ru.fet1sov.akinorev.ui.format.formatCommentDate
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import java.util.Locale
import java.util.UUID

@Composable
fun PostComments(
    username: String,
    postId: String,
    onCountChanged: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenProfile: (String) -> Unit = {},
    viewModel: PostCommentsViewModel = viewModel(
        key = "comments-$postId",
        factory = PostCommentsViewModel.factory(username, postId),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = navigationPalette()

    var rootText by rememberSaveable { mutableStateOf("") }
    var rootImages by remember { mutableStateOf<List<ComposerImageUi>>(emptyList()) }
    var replyTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var replyText by rememberSaveable { mutableStateOf("") }
    var replyImages by remember { mutableStateOf<List<ComposerImageUi>>(emptyList()) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var editText by rememberSaveable { mutableStateOf("") }
    var editImages by remember { mutableStateOf<List<ComposerImageUi>>(emptyList()) }
    var deleteTarget by remember { mutableStateOf<PostComment?>(null) }
    var emojiTarget by remember { mutableStateOf<CommentEmojiTarget?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is PostCommentsEvent.Submitted -> {
                    if (event.parentId == null) {
                        rootText = ""
                        rootImages = emptyList()
                    } else {
                        replyText = ""
                        replyImages = emptyList()
                        replyTargetId = null
                    }
                }

                is PostCommentsEvent.Edited -> {
                    editingId = null
                    editText = ""
                    editImages = emptyList()
                }

                is PostCommentsEvent.Deleted -> deleteTarget = null
            }
        }
    }

    LaunchedEffect(state.total, state.isLoading, state.loadError) {
        if (!state.isLoading && state.loadError == null) {
            onCountChanged(state.total)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.barBorder.copy(alpha = 0.6f)),
        )

        Text(
            text = stringResource(R.string.community_comments_title).uppercase() +
                if (state.total > 0) " · ${state.total}" else "",
            color = palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )

        when {
            state.isLoading -> Text(
                text = stringResource(R.string.community_comments_loading),
                color = palette.textMuted,
                fontSize = 12.sp,
            )

            state.loadError != null -> ProfileInlineError(
                text = postActionErrorText(state.loadError ?: PostActionError.Generic),
                action = stringResource(R.string.community_profile_retry),
                onAction = viewModel::retry,
            )

            state.comments.isEmpty() -> Text(
                text = stringResource(R.string.community_comments_empty),
                color = palette.textMuted,
                fontSize = 12.sp,
            )

            else -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                state.comments.forEach { comment ->
                    CommentNode(
                        comment = comment,
                        emojiUrls = state.emojiUrls,
                        isAuthenticated = state.isAuthenticated,
                        pendingLikeIds = state.pendingLikeIds,
                        updatingCommentId = state.updatingCommentId,
                        isSubmitting = state.isSubmitting,
                        submitError = state.submitError,
                        editError = state.editError,
                        replyTargetId = replyTargetId,
                        replyText = replyText,
                        replyImages = replyImages,
                        editingId = editingId,
                        editText = editText,
                        editImages = editImages,
                        onOpenProfile = onOpenProfile,
                        onReplyTextChange = { replyText = it.take(CommentMaxLength) },
                        onReplyImagesPicked = { uris ->
                            replyImages = addCommentImages(replyImages, uris)
                        },
                        onRemoveReplyImage = { id ->
                            replyImages = replyImages.filterNot { it.id == id }
                        },
                        onStartReply = { id ->
                            replyTargetId = id
                            replyText = ""
                            replyImages = emptyList()
                            editingId = null
                            editText = ""
                            editImages = emptyList()
                            viewModel.clearSubmitError()
                        },
                        onCancelReply = {
                            replyTargetId = null
                            replyText = ""
                            replyImages = emptyList()
                            viewModel.clearSubmitError()
                        },
                        onSendReply = { commentId ->
                            viewModel.submit(replyText, commentId, replyImages)
                        },
                        onEditTextChange = { editText = it.take(CommentMaxLength) },
                        onEditImagesPicked = { uris ->
                            editImages = addCommentImages(editImages, uris)
                        },
                        onRemoveEditImage = { id ->
                            editImages = editImages.filterNot { it.id == id }
                        },
                        onStartEdit = { target ->
                            editingId = target.id
                            editText = target.content
                            editImages = target.images.mapIndexed { index, image ->
                                ComposerImageUi(
                                    id = "existing-${target.id}-$index",
                                    url = image.url,
                                    mime = image.mime,
                                )
                            }
                            replyTargetId = null
                            replyText = ""
                            replyImages = emptyList()
                        },
                        onCancelEdit = {
                            editingId = null
                            editText = ""
                            editImages = emptyList()
                            viewModel.clearEditError()
                        },
                        onSaveEdit = { commentId ->
                            viewModel.updateComment(commentId, editText, editImages)
                        },
                        onLike = viewModel::toggleLike,
                        onDeleteRequest = { deleteTarget = it },
                        onOpenEmoji = { emojiTarget = it },
                    )
                }
            }
        }

        if (state.hasMore) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = viewModel::loadMore,
                    enabled = !state.isLoadingMore,
                ) {
                    Text(
                        text = stringResource(
                            if (state.isLoadingMore) {
                                R.string.community_comments_loading_more
                            } else {
                                R.string.community_comments_show_more
                            },
                        ),
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (state.isLoadingMore) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = palette.textPrimary,
                    )
                }
            }
        }

        state.loadMoreError?.let { error ->
            ProfileInlineError(
                text = postActionErrorText(error),
                action = stringResource(R.string.community_profile_retry),
                onAction = viewModel::retryLoadMore,
            )
        }

        state.actionError?.let { error ->
            ProfileInlineError(
                text = postActionErrorText(error),
                action = stringResource(R.string.community_profile_retry),
                onAction = viewModel::clearActionError,
            )
        }

        if (state.isAuthenticated) {
            PostComposer(
                text = rootText,
                placeholder = stringResource(R.string.community_comments_placeholder),
                images = rootImages,
                onTextChange = { rootText = it.take(CommentMaxLength) },
                onImagesPicked = { uris -> rootImages = addCommentImages(rootImages, uris) },
                onRemoveImage = { id -> rootImages = rootImages.filterNot { it.id == id } },
                enabled = !state.isSubmitting,
                compact = true,
                onEmojiClick = { emojiTarget = CommentEmojiTarget.Root },
            )

            if (replyTargetId == null) {
                state.submitError?.let { error ->
                    Text(
                        text = postActionErrorText(error),
                        color = ErrorColor,
                        fontSize = 12.sp,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = {
                        rootText = ""
                        rootImages = emptyList()
                        viewModel.clearSubmitError()
                        onClose()
                    },
                    enabled = !state.isSubmitting,
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Transparent,
                ) {
                    Text(
                        text = stringResource(R.string.community_comments_cancel),
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    onClick = { viewModel.submit(rootText, images = rootImages) },
                    enabled = !state.isSubmitting && rootText.isNotBlank(),
                    shape = RoundedCornerShape(8.dp),
                    color = palette.idleContent,
                ) {
                    Text(
                        text = stringResource(
                            if (state.isSubmitting) {
                                R.string.community_comments_sending
                            } else {
                                R.string.community_comments_send
                            },
                        ),
                        color = palette.bar,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
        }

        val currentDelete = deleteTarget
        if (currentDelete != null) {
            AlertDialog(
                onDismissRequest = {
                    if (state.deletingCommentId == null) deleteTarget = null
                },
                title = {
                    Text(
                        text = stringResource(R.string.community_comments_delete_title),
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.community_comments_delete_message),
                            color = palette.textMuted,
                            fontSize = 14.sp,
                        )
                        state.deleteError?.let { error ->
                            Text(
                                text = postActionErrorText(error),
                                color = ErrorColor,
                                fontSize = 13.sp,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.clearDeleteError()
                            viewModel.deleteComment(currentDelete.id)
                        },
                        enabled = state.deletingCommentId == null,
                    ) {
                        Text(
                            text = stringResource(
                                if (state.deletingCommentId != null) {
                                    R.string.community_comments_deleting
                                } else {
                                    R.string.community_comments_delete_confirm
                                },
                            ),
                            color = ErrorColor,
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            deleteTarget = null
                            viewModel.clearDeleteError()
                        },
                        enabled = state.deletingCommentId == null,
                    ) {
                        Text(
                            text = stringResource(R.string.community_comments_delete_cancel),
                            color = palette.textPrimary,
                        )
                    }
                },
                containerColor = palette.bar,
            )
        }
    }

    val target = emojiTarget
    if (target != null) {
        BioEmojiPickerDialog(
            onSelect = { name ->
                when (target) {
                    CommentEmojiTarget.Root -> {
                        rootText = appendEmojiMarker(rootText, name, CommentMaxLength)
                    }

                    is CommentEmojiTarget.Reply -> {
                        if (replyTargetId == target.commentId) {
                            replyText = appendEmojiMarker(replyText, name, CommentMaxLength)
                        }
                    }

                    is CommentEmojiTarget.Edit -> {
                        if (editingId == target.commentId) {
                            editText = appendEmojiMarker(editText, name, CommentMaxLength)
                        }
                    }
                }
                emojiTarget = null
            },
            onDismiss = { emojiTarget = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommentNode(
    comment: PostComment,
    emojiUrls: Map<String, String>,
    isAuthenticated: Boolean,
    pendingLikeIds: Set<String>,
    updatingCommentId: String?,
    isSubmitting: Boolean,
    submitError: PostActionError?,
    editError: PostActionError?,
    replyTargetId: String?,
    replyText: String,
    replyImages: List<ComposerImageUi>,
    editingId: String?,
    editText: String,
    editImages: List<ComposerImageUi>,
    onOpenProfile: (String) -> Unit,
    onReplyTextChange: (String) -> Unit,
    onReplyImagesPicked: (List<String>) -> Unit,
    onRemoveReplyImage: (String) -> Unit,
    onStartReply: (String) -> Unit,
    onCancelReply: () -> Unit,
    onSendReply: (String) -> Unit,
    onEditTextChange: (String) -> Unit,
    onEditImagesPicked: (List<String>) -> Unit,
    onRemoveEditImage: (String) -> Unit,
    onStartEdit: (PostComment) -> Unit,
    onCancelEdit: () -> Unit,
    onSaveEdit: (String) -> Unit,
    onLike: (String) -> Unit,
    onDeleteRequest: (PostComment) -> Unit,
    onOpenEmoji: (CommentEmojiTarget) -> Unit,
) {
    val palette = navigationPalette()
    var visibleReplies by rememberSaveable(comment.id) { mutableIntStateOf(RepliesPageSize) }
    val isEditing = editingId == comment.id
    val isReplying = replyTargetId == comment.id
    val isUpdating = updatingCommentId == comment.id
    val authorUsername = comment.author?.username.orEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            UserAvatar(
                avatar = comment.author?.avatarPath.orEmpty(),
                userId = comment.author?.id.orEmpty(),
                username = authorUsername,
                size = 30.dp,
                modifier = Modifier.clickable(enabled = authorUsername.isNotBlank()) {
                    onOpenProfile(authorUsername)
                },
                isSubscribed = comment.author?.isSubscribed == true,
                showSubscriptionBadge = false,
                shape = CircleShape,
            )

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val author = comment.author
                    if (author != null && authorUsername.isNotBlank()) {
                        StyledName(
                            text = authorUsername,
                            nameColor = if (author.isSubscribed) author.nameColor else "",
                            nameAnimation = if (author.isSubscribed) author.nameAnimation else "",
                            modifier = Modifier.clickable { onOpenProfile(authorUsername) },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fallbackColor = palette.textPrimary,
                            maxLines = 1,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.community_comments_deleted_author),
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Text(
                        text = formatCommentDate(comment.createdAtMillis, Locale.getDefault()),
                        color = palette.textMuted,
                        fontSize = 10.sp,
                    )

                    if (comment.isEdited) {
                        Text(
                            text = stringResource(R.string.community_comments_edited),
                            color = palette.textMuted,
                            fontSize = 10.sp,
                            fontStyle = FontStyle.Italic,
                        )
                    }

                    if (comment.likesCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            AppIcon(
                                kind = AppIconKind.Heart,
                                tint = LikeColor,
                                contentDescription = null,
                                size = 10.dp,
                            )
                            Text(
                                text = comment.likesCount.toString(),
                                color = LikeColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                if (isEditing) {
                    PostComposer(
                        text = editText,
                        placeholder = stringResource(R.string.community_comments_edit_placeholder),
                        images = editImages,
                        onTextChange = onEditTextChange,
                        onImagesPicked = onEditImagesPicked,
                        onRemoveImage = onRemoveEditImage,
                        enabled = !isUpdating,
                        compact = true,
                        modifier = Modifier.padding(top = 4.dp),
                        onEmojiClick = { onOpenEmoji(CommentEmojiTarget.Edit(comment.id)) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onCancelEdit, enabled = !isUpdating) {
                            Text(
                                text = stringResource(R.string.community_comments_cancel),
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                            )
                        }
                        TextButton(
                            onClick = { onSaveEdit(comment.id) },
                            enabled = !isUpdating && editText.isNotBlank(),
                        ) {
                            Text(
                                text = stringResource(
                                    if (isUpdating) {
                                        R.string.community_comments_saving
                                    } else {
                                        R.string.community_comments_save
                                    },
                                ),
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    editError?.let { error ->
                        Text(
                            text = postActionErrorText(error),
                            color = ErrorColor,
                            fontSize = 11.sp,
                        )
                    }
                } else {
                    PostContent(
                        source = comment.content,
                        images = comment.images,
                        emojiUrls = emojiUrls,
                        modifier = Modifier.padding(top = 2.dp),
                        textSize = 13.sp,
                        lineHeight = 19.sp,
                        emojiSize = 15.sp,
                        imageHeight = 220.dp,
                        imageTileSize = 180.dp,
                    )

                    FlowRow(
                        modifier = Modifier.padding(top = 2.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (isAuthenticated) {
                            CommentAction(
                                text = stringResource(
                                    if (isReplying) {
                                        R.string.community_comments_cancel
                                    } else {
                                        R.string.community_comments_reply
                                    },
                                ),
                                onClick = {
                                    if (isReplying) onCancelReply() else onStartReply(comment.id)
                                },
                            )
                        }

                        Row(
                            modifier = Modifier.clickable(
                                enabled = comment.id !in pendingLikeIds,
                            ) { onLike(comment.id) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            AppIcon(
                                kind = AppIconKind.Heart,
                                tint = if (comment.likedByMe) LikeColor else palette.textPrimary.copy(alpha = 0.7f),
                                contentDescription = stringResource(
                                    if (comment.likedByMe) {
                                        R.string.community_comments_unlike
                                    } else {
                                        R.string.community_comments_like
                                    },
                                ),
                                size = 12.dp,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                            Text(
                                text = comment.likesCount.toString(),
                                color = if (comment.likedByMe) LikeColor else palette.textMuted,
                                fontSize = 11.sp,
                            )
                        }

                        if (comment.canEdit && !isEditing) {
                            CommentAction(
                                text = stringResource(R.string.community_comments_edit),
                                onClick = { onStartEdit(comment) },
                            )
                        }

                        if (comment.canDelete) {
                            CommentAction(
                                text = stringResource(R.string.community_comments_delete),
                                color = ErrorColor,
                                onClick = { onDeleteRequest(comment) },
                            )
                        }
                    }
                }

                if (isReplying) {
                    val replyPlaceholder = if (authorUsername.isNotBlank()) {
                        stringResource(R.string.community_comments_reply_to_placeholder, authorUsername)
                    } else {
                        stringResource(R.string.community_comments_reply_placeholder)
                    }
                    PostComposer(
                        text = replyText,
                        placeholder = replyPlaceholder,
                        images = replyImages,
                        onTextChange = onReplyTextChange,
                        onImagesPicked = onReplyImagesPicked,
                        onRemoveImage = onRemoveReplyImage,
                        enabled = !isSubmitting,
                        compact = true,
                        modifier = Modifier.padding(top = 6.dp),
                        onEmojiClick = { onOpenEmoji(CommentEmojiTarget.Reply(comment.id)) },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onCancelReply, enabled = !isSubmitting) {
                            Text(
                                text = stringResource(R.string.community_comments_cancel),
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                            )
                        }
                        TextButton(
                            onClick = { onSendReply(comment.id) },
                            enabled = !isSubmitting && replyText.isNotBlank(),
                        ) {
                            Text(
                                text = stringResource(
                                    if (isSubmitting) {
                                        R.string.community_comments_sending
                                    } else {
                                        R.string.community_comments_send
                                    },
                                ),
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    submitError?.let { error ->
                        Text(
                            text = postActionErrorText(error),
                            color = ErrorColor,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }

        if (comment.children.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                comment.children.take(visibleReplies).forEach { child ->
                    CommentNode(
                        comment = child,
                        emojiUrls = emojiUrls,
                        isAuthenticated = isAuthenticated,
                        pendingLikeIds = pendingLikeIds,
                        updatingCommentId = updatingCommentId,
                        isSubmitting = isSubmitting,
                        submitError = submitError,
                        editError = editError,
                        replyTargetId = replyTargetId,
                        replyText = replyText,
                        replyImages = replyImages,
                        editingId = editingId,
                        editText = editText,
                        editImages = editImages,
                        onOpenProfile = onOpenProfile,
                        onReplyTextChange = onReplyTextChange,
                        onReplyImagesPicked = onReplyImagesPicked,
                        onRemoveReplyImage = onRemoveReplyImage,
                        onStartReply = onStartReply,
                        onCancelReply = onCancelReply,
                        onSendReply = onSendReply,
                        onEditTextChange = onEditTextChange,
                        onEditImagesPicked = onEditImagesPicked,
                        onRemoveEditImage = onRemoveEditImage,
                        onStartEdit = onStartEdit,
                        onCancelEdit = onCancelEdit,
                        onSaveEdit = onSaveEdit,
                        onLike = onLike,
                        onDeleteRequest = onDeleteRequest,
                        onOpenEmoji = onOpenEmoji,
                    )
                }

                val hidden = comment.children.size - visibleReplies
                if (hidden > 0) {
                    CommentAction(
                        text = stringResource(R.string.community_comments_show_more_replies, hidden),
                        onClick = { visibleReplies += RepliesPageSize },
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentAction(
    text: String,
    color: Color = Color.Unspecified,
    onClick: () -> Unit,
) {
    val palette = navigationPalette()
    Text(
        text = text,
        color = if (color == Color.Unspecified) palette.textPrimary else color,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 6.dp),
    )
}

private fun addCommentImages(
    current: List<ComposerImageUi>,
    uris: List<String>,
): List<ComposerImageUi> {
    val remaining = MaxPostImages - current.size
    if (remaining <= 0) return current
    return current + uris.take(remaining).map { uri ->
        ComposerImageUi(id = UUID.randomUUID().toString(), uri = uri)
    }
}

private fun appendEmojiMarker(text: String, name: String, limit: Int): String {
    val marker = ":$name:"
    val separator = if (text.isEmpty() || text.last().isWhitespace()) "" else " "
    val next = text + separator + marker
    return if (next.length > limit) text else next
}

private sealed interface CommentEmojiTarget {
    data object Root : CommentEmojiTarget

    data class Reply(val commentId: String) : CommentEmojiTarget

    data class Edit(val commentId: String) : CommentEmojiTarget
}

private const val CommentMaxLength = 2000
private const val RepliesPageSize = 2
private val LikeColor = Color(0xFFEF4444)
private val ErrorColor = Color(0xFFE5484D)
