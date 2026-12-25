package ru.fet1sov.akinorev.feature.profile.comments

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.runtime.withFrameNanos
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
import ru.fet1sov.akinorev.model.PostAuthor
import ru.fet1sov.akinorev.model.PostComment
import ru.fet1sov.akinorev.ui.components.ModalSheet
import ru.fet1sov.akinorev.ui.components.ModalSheetTitle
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
    postAuthor: PostAuthor?,
    onCountChanged: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenProfile: (String) -> Unit = {},
    onOpenLink: (String) -> Unit = {},
    focusCommentId: String? = null,
    viewModel: PostCommentsViewModel = viewModel(
        key = "comments-$postId",
        factory = PostCommentsViewModel.factory(username, postId),
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = navigationPalette()

    var composerOpen by remember { mutableStateOf(false) }
    var composerParentId by remember { mutableStateOf<String?>(null) }
    var composerReplyAuthor by remember { mutableStateOf<PostAuthor?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var editText by rememberSaveable { mutableStateOf("") }
    var editImages by remember { mutableStateOf<List<ComposerImageUi>>(emptyList()) }
    var deleteTarget by remember { mutableStateOf<PostComment?>(null) }
    var emojiTargetId by remember { mutableStateOf<String?>(null) }

    fun openComposer(parentId: String?, replyAuthor: PostAuthor?) {
        viewModel.clearSubmitError()
        viewModel.retryProfileBadge()
        composerParentId = parentId
        composerReplyAuthor = replyAuthor
        composerOpen = true
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is PostCommentsEvent.Submitted -> {
                    if (composerOpen && event.parentId == composerParentId) {
                        composerOpen = false
                        composerParentId = null
                        composerReplyAuthor = null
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

    LaunchedEffect(
        focusCommentId,
        state.isLoading,
        state.isLoadingMore,
        state.hasMore,
        state.loadMoreError,
        state.comments,
    ) {
        if (focusCommentId == null || state.isLoading || state.isLoadingMore) return@LaunchedEffect
        if (state.comments.any { it.containsComment(focusCommentId) }) return@LaunchedEffect
        if (state.hasMore && state.loadMoreError == null) {
            viewModel.loadMore()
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
                        editError = state.editError,
                        editingId = editingId,
                        editText = editText,
                        editImages = editImages,
                        onOpenProfile = onOpenProfile,
                        onOpenLink = onOpenLink,
                        onReply = { target ->
                            openComposer(target.id, target.author)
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
                        onOpenEmoji = { emojiTargetId = it },
                        focusCommentId = focusCommentId,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = { openComposer(null, null) },
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Transparent,
                ) {
                    Text(
                        text = stringResource(R.string.community_comments_write),
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
        }

        val currentDelete = deleteTarget
        if (currentDelete != null) {
            ModalSheet(
                onDismissRequest = {
                    if (state.deletingCommentId == null) deleteTarget = null
                },
                dismissEnabled = state.deletingCommentId == null,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ModalSheetTitle(text = stringResource(R.string.community_comments_delete_title))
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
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
                }
            }
        }
    }

    if (composerOpen) {
        CommentComposerModal(
            parentId = composerParentId,
            replyAuthor = composerReplyAuthor,
            postAuthor = postAuthor,
            currentUser = state.currentUser,
            isSubmitting = state.isSubmitting,
            error = state.submitError,
            onSubmit = { text, images ->
                viewModel.submit(text, composerParentId, images)
            },
            onDismiss = {
                if (!state.isSubmitting) {
                    composerOpen = false
                    composerParentId = null
                    composerReplyAuthor = null
                    viewModel.clearSubmitError()
                }
            },
            onClearError = viewModel::clearSubmitError,
        )
    }

    val editTargetId = emojiTargetId
    if (editTargetId != null) {
        BioEmojiPickerDialog(
            onSelect = { name ->
                if (editingId == editTargetId) {
                    editText = appendEmojiMarker(editText, name, CommentMaxLength)
                }
                emojiTargetId = null
            },
            onDismiss = { emojiTargetId = null },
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
    editError: PostActionError?,
    editingId: String?,
    editText: String,
    editImages: List<ComposerImageUi>,
    onOpenProfile: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    onReply: (PostComment) -> Unit,
    onEditTextChange: (String) -> Unit,
    onEditImagesPicked: (List<String>) -> Unit,
    onRemoveEditImage: (String) -> Unit,
    onStartEdit: (PostComment) -> Unit,
    onCancelEdit: () -> Unit,
    onSaveEdit: (String) -> Unit,
    onLike: (String) -> Unit,
    onDeleteRequest: (PostComment) -> Unit,
    onOpenEmoji: (String) -> Unit,
    focusCommentId: String? = null,
    modifier: Modifier = Modifier,
) {
    val palette = navigationPalette()
    var visibleReplies by rememberSaveable(comment.id) { mutableIntStateOf(RepliesPageSize) }
    val isEditing = editingId == comment.id
    val isUpdating = updatingCommentId == comment.id
    val isFocused = focusCommentId == comment.id
    val authorUsername = comment.author?.username.orEmpty()

    LaunchedEffect(focusCommentId, comment.children) {
        if (focusCommentId == null) return@LaunchedEffect
        val targetIndex = comment.children.indexOfFirst { it.containsComment(focusCommentId) }
        if (targetIndex >= 0 && targetIndex >= visibleReplies) {
            visibleReplies = targetIndex + 1
        }
    }

    val focusRequester = remember(comment.id) { BringIntoViewRequester() }
    val highlightAlpha = remember(comment.id) { Animatable(0f) }
    LaunchedEffect(isFocused) {
        if (isFocused) {
            withFrameNanos { }
            runCatching { focusRequester.bringIntoView() }
            highlightAlpha.snapTo(FocusHighlightAlpha)
            highlightAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = FocusHighlightDurationMillis,
                    easing = LinearEasing,
                ),
            )
        }
    }

    Column(
        modifier = modifier.then(
            if (isFocused) Modifier.bringIntoViewRequester(focusRequester) else Modifier,
        ),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = if (isFocused) {
                Modifier
                    .border(
                        width = 2.dp,
                        color = FocusHighlightColor.copy(alpha = highlightAlpha.value),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .padding(5.dp)
            } else {
                Modifier
            },
            verticalAlignment = Alignment.Top,
        ) {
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
                        onEmojiClick = { onOpenEmoji(comment.id) },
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
                        linkPreview = false,
                        onOpenProfile = onOpenProfile,
                        onOpenLink = onOpenLink,
                    )

                    FlowRow(
                        modifier = Modifier.padding(top = 2.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (isAuthenticated) {
                            CommentAction(
                                text = stringResource(R.string.community_comments_reply),
                                onClick = { onReply(comment) },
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
                        editError = editError,
                        editingId = editingId,
                        editText = editText,
                        editImages = editImages,
                        onOpenProfile = onOpenProfile,
                        onOpenLink = onOpenLink,
                        onReply = onReply,
                        onEditTextChange = onEditTextChange,
                        onEditImagesPicked = onEditImagesPicked,
                        onRemoveEditImage = onRemoveEditImage,
                        onStartEdit = onStartEdit,
                        onCancelEdit = onCancelEdit,
                        onSaveEdit = onSaveEdit,
                        onLike = onLike,
                        onDeleteRequest = onDeleteRequest,
                        onOpenEmoji = onOpenEmoji,
                        focusCommentId = focusCommentId,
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

private fun PostComment.containsComment(commentId: String): Boolean =
    id == commentId || children.any { it.containsComment(commentId) }

internal fun addCommentImages(
    current: List<ComposerImageUi>,
    uris: List<String>,
): List<ComposerImageUi> {
    val remaining = MaxPostImages - current.size
    if (remaining <= 0) return current
    return current + uris.take(remaining).map { uri ->
        ComposerImageUi(id = UUID.randomUUID().toString(), uri = uri)
    }
}

internal fun appendEmojiMarker(text: String, name: String, limit: Int): String {
    val marker = ":$name:"
    val separator = if (text.isEmpty() || text.last().isWhitespace()) "" else " "
    val next = text + separator + marker
    return if (next.length > limit) text else next
}

private const val RepliesPageSize = 2
internal const val CommentMaxLength = 2000
private const val FocusHighlightAlpha = 0.45f
private const val FocusHighlightDurationMillis = 1600
private val FocusHighlightColor = Color(0xFF0EA800)
private val LikeColor = Color(0xFFEF4444)
private val ErrorColor = Color(0xFFE5484D)
