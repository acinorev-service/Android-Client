package ru.fet1sov.akinorev.feature.community

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.BuildConfig
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.feature.profile.PostActionError
import ru.fet1sov.akinorev.feature.profile.components.PostCard
import ru.fet1sov.akinorev.feature.profile.components.ProfileInlineError
import ru.fet1sov.akinorev.feature.profile.components.ReportDialog
import ru.fet1sov.akinorev.feature.profile.components.RepostDialog
import ru.fet1sov.akinorev.feature.profile.components.postActionErrorText
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationBarContentPadding
import ru.fet1sov.akinorev.ui.navigation.navigationPalette

@Composable
fun PostDetailScreen(
    postId: String,
    commentId: String?,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PostDetailViewModel = viewModel(
        key = "post-$postId",
        factory = PostDetailViewModel.factory(postId),
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = navigationPalette()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val shareCopied = stringResource(R.string.community_posts_share_copied)
    val shareError = stringResource(R.string.community_posts_share_error)
    val shareTitle = stringResource(
        R.string.community_posts_share_title,
        uiState.post?.target?.author?.username.orEmpty(),
    )
    val sharePost: (String) -> Unit = { id ->
        val url = BuildConfig.SITE_URL.trimEnd('/') + "/post/" + id
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, shareTitle)
            putExtra(Intent.EXTRA_TEXT, url)
        }
        val shared = runCatching {
            context.startActivity(Intent.createChooser(intent, null))
        }.isSuccess

        if (!shared) {
            val copied = runCatching {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("post", url))
            }.isSuccess
            scope.launch {
                snackbarHostState.showSnackbar(if (copied) shareCopied else shareError)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screen),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = Color.Transparent,
                ) {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(
                            kind = AppIconKind.ArrowLeft,
                            tint = palette.textPrimary,
                            contentDescription = null,
                            size = 20.dp,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.post_detail_title),
                    color = palette.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val post = uiState.post
            when {
                uiState.isLoading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 3.dp,
                        color = palette.textPrimary,
                    )
                }

                post == null -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ProfileInlineError(
                        text = postActionErrorText(uiState.loadError ?: PostActionError.Generic),
                        action = stringResource(R.string.community_profile_retry),
                        onAction = viewModel::retry,
                    )
                }

                else -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = NavigationBarContentPadding),
                ) {
                    uiState.actionError?.let { error ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = postActionErrorText(error),
                                color = DangerColor,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                onClick = viewModel::dismissActionError,
                                shape = RoundedCornerShape(8.dp),
                                color = palette.bar,
                            ) {
                                Text(
                                    text = stringResource(R.string.community_error_dismiss),
                                    color = palette.textPrimary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    PostCard(
                        post = post,
                        emojiUrls = uiState.emojiUrls,
                        canManage = false,
                        isPending = uiState.isPending,
                        isReported = uiState.isReported,
                        onOpenProfile = onOpenProfile,
                        onLike = viewModel::toggleLike,
                        onCommentsCountChanged = viewModel::onCommentsCountChanged,
                        onRepost = viewModel::toggleRepost,
                        onShare = { sharePost(post.target.id) },
                        onReport = viewModel::openReport,
                        onPin = {},
                        onEdit = {},
                        onDelete = {},
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 6.dp),
                        initialCommentsOpen = true,
                        focusCommentId = commentId,
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }

    if (uiState.repost.isOpen) {
        RepostDialog(
            state = uiState.repost,
            onDismiss = viewModel::dismissRepost,
            onConfirm = viewModel::confirmRepost,
        )
    }

    if (uiState.report.isOpen) {
        ReportDialog(
            state = uiState.report,
            onDismiss = viewModel::dismissReport,
            onReasonChange = viewModel::onReportReasonChange,
            onCommentChange = viewModel::onReportCommentChange,
            onSubmit = viewModel::submitReport,
        )
    }
}

private val DangerColor = Color(0xFFE5484D)
