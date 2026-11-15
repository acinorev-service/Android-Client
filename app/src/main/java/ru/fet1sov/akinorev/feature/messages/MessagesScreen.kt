package ru.fet1sov.akinorev.feature.messages

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.fet1sov.akinorev.LoginActivity
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.feature.messages.chat.ChatScreen
import ru.fet1sov.akinorev.feature.messages.chat.ChatViewModel
import ru.fet1sov.akinorev.ui.components.ProfileName
import ru.fet1sov.akinorev.ui.components.SkeletonBlock
import ru.fet1sov.akinorev.ui.components.UnauthorizedAccess
import ru.fet1sov.akinorev.ui.components.UserAvatar
import ru.fet1sov.akinorev.ui.format.conversationTimeLabel
import ru.fet1sov.akinorev.ui.format.lastSeenText
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun MessagesScreen(
    onOpenProfile: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MessagesViewModel = viewModel(factory = MessagesViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = navigationPalette()
    val context = LocalContext.current
    val openLogin = {
        context.startActivity(Intent(context, LoginActivity::class.java))
    }

    when {
        uiState.isAuthPending -> MessagesSkeleton(modifier = modifier)

        !uiState.isAuthenticated -> UnauthorizedAccess(
            title = stringResource(R.string.messages_unauthorized_title),
            description = stringResource(R.string.messages_unauthorized_description),
            buttonLabel = stringResource(R.string.messages_unauthorized_login),
            onAction = openLogin,
            modifier = modifier,
        )

        else -> AnimatedContent(
            targetState = uiState.activeConversationId,
            modifier = modifier.fillMaxSize(),
            transitionSpec = {
                if (targetState != null) {
                    (slideInHorizontally(tween(260)) { it } + fadeIn(tween(180)))
                        .togetherWith(slideOutHorizontally(tween(220)) { -it / 6 } + fadeOut(tween(160)))
                } else {
                    (slideInHorizontally(tween(240)) { -it / 6 } + fadeIn(tween(180)))
                        .togetherWith(slideOutHorizontally(tween(220)) { it } + fadeOut(tween(160)))
                }
            },
            label = "messages-content",
        ) { conversationId ->
            if (conversationId == null) {
                MessagesList(
                    uiState = uiState,
                    palette = palette,
                    onOpenConversation = viewModel::openConversation,
                    onSelectPanel = viewModel::selectPanel,
                    onOpenRequestDialog = viewModel::openRequestDialog,
                    onAcceptRequest = viewModel::acceptRequest,
                    onRejectRequest = viewModel::rejectRequest,
                )
            } else {
                val chatViewModel: ChatViewModel = viewModel(
                    key = "chat-$conversationId",
                    factory = ChatViewModel.factory(conversationId),
                )
                ChatScreen(
                    conversationId = conversationId,
                    onBack = viewModel::closeConversation,
                    onOpenProfile = onOpenProfile,
                    chatViewModel = chatViewModel,
                )
            }
        }
    }

    if (uiState.isRequestDialogOpen) {
        NewRequestDialog(
            username = uiState.requestUsername,
            isSending = uiState.isRequestSending,
            error = uiState.requestError,
            palette = palette,
            onUsernameChange = viewModel::updateRequestUsername,
            onSubmit = viewModel::submitRequest,
            onDismiss = viewModel::closeRequestDialog,
        )
    }

    if (uiState.isDeleteDialogOpen) {
        DeleteConversationDialog(
            palette = palette,
            onConfirm = viewModel::confirmDeleteConversation,
            onDismiss = viewModel::dismissDeleteConversation,
        )
    }
}

@Composable
private fun MessagesList(
    uiState: MessagesUiState,
    palette: NavigationPalette,
    onOpenConversation: (String) -> Unit,
    onSelectPanel: (MessagesPanel) -> Unit,
    onOpenRequestDialog: () -> Unit,
    onAcceptRequest: (String) -> Unit,
    onRejectRequest: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        MessagesHeader(palette = palette, onNewRequest = onOpenRequestDialog)
        MessagesTabs(
            panel = uiState.panel,
            requestsBadge = uiState.incomingRequests,
            palette = palette,
            onSelect = onSelectPanel,
        )

        val pagerState = rememberPagerState(initialPage = uiState.panel.ordinal) { PanelPages }

        LaunchedEffect(pagerState.currentPage) {
            val panel = if (pagerState.currentPage == 0) MessagesPanel.Chats else MessagesPanel.Requests
            if (panel != uiState.panel) onSelectPanel(panel)
        }
        LaunchedEffect(uiState.panel) {
            if (pagerState.currentPage != uiState.panel.ordinal) {
                pagerState.animateScrollToPage(uiState.panel.ordinal)
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            key = { it },
        ) { page ->
            if (page == 0) {
                ChatsPage(
                    uiState = uiState,
                    palette = palette,
                    onOpenConversation = onOpenConversation,
                )
            } else {
                RequestsPage(
                    requests = uiState.requests,
                    palette = palette,
                    onOpenConversation = onOpenConversation,
                    onAccept = onAcceptRequest,
                    onReject = onRejectRequest,
                )
            }
        }
    }
}

@Composable
private fun MessagesHeader(
    palette: NavigationPalette,
    onNewRequest: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.messages_title).uppercase(),
            color = palette.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.weight(1f),
        )
        Surface(
            onClick = onNewRequest,
            shape = CircleShape,
            color = palette.bar,
        ) {
            Box(
                modifier = Modifier.size(38.dp),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    kind = AppIconKind.Plus,
                    tint = palette.textPrimary,
                    size = 20.dp,
                )
            }
        }
    }
}

@Composable
private fun MessagesTabs(
    panel: MessagesPanel,
    requestsBadge: Int,
    palette: NavigationPalette,
    onSelect: (MessagesPanel) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.bar)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TabPill(
            label = stringResource(R.string.messages_chats),
            badge = 0,
            selected = panel == MessagesPanel.Chats,
            palette = palette,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(MessagesPanel.Chats) },
        )
        TabPill(
            label = stringResource(R.string.messages_requests),
            badge = requestsBadge,
            selected = panel == MessagesPanel.Requests,
            palette = palette,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(MessagesPanel.Requests) },
        )
    }
}

@Composable
private fun TabPill(
    label: String,
    badge: Int,
    selected: Boolean,
    palette: NavigationPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val background = if (selected) palette.textPrimary else Color.Transparent
    val content = if (selected) palette.bar else palette.textMuted
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label.uppercase(),
            color = content,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        if (badge > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) palette.bar else palette.textPrimary)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                Text(
                    text = badge.toString(),
                    color = if (selected) palette.textPrimary else palette.bar,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ChatsPage(
    uiState: MessagesUiState,
    palette: NavigationPalette,
    onOpenConversation: (String) -> Unit,
) {
    val today = remember { LocalDate.now() }

    when {
        uiState.isLoading && uiState.chats.isEmpty() -> ChatListSkeleton()
        uiState.chats.isEmpty() -> EmptyState(
            title = stringResource(R.string.messages_empty),
            hint = stringResource(R.string.messages_empty_hint),
            palette = palette,
        )

        else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(uiState.chats, key = { it.id }) { chat ->
                ChatRow(
                    chat = chat,
                    today = today,
                    palette = palette,
                    onClick = { onOpenConversation(chat.id) },
                )
            }
        }
    }
}

@Composable
private fun ChatRow(
    chat: ChatListUi,
    today: LocalDate,
    palette: NavigationPalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (chat.isActive) palette.bar else Color.Transparent)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            UserAvatar(
                avatar = chat.peerAvatar,
                userId = chat.peerUserId,
                username = chat.peerUsername,
                size = 52.dp,
                shape = CircleShape,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(palette.bar)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            chat.isBlocked -> BlockedColor
                            chat.online -> OnlineColor
                            else -> OfflineColor
                        },
                    ),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (chat.isSubscribed) {
                    ProfileName(
                        username = chat.peerUsername,
                        nameColor = chat.nameColor,
                        nameAnimation = chat.nameAnimation,
                        fontSize = 16.sp,
                    )
                } else {
                    Text(
                        text = chat.peerUsername,
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (chat.lastAtMillis != null) {
                    Text(
                        text = conversationTimeLabel(chat.lastAtMillis, today),
                        color = palette.textMuted,
                        fontSize = 11.sp,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp),
            ) {
                val previewColor = when {
                    chat.typing -> OnlineColor
                    chat.draft.isNotBlank() -> DraftColor
                    else -> palette.textPrimary
                }
                val preview = when {
                    chat.typing -> stringResource(R.string.messages_typing)
                    chat.draft.isNotBlank() -> stringResource(R.string.messages_draft) + ": " + chat.draft
                    chat.hasImagePreview -> stringResource(R.string.messages_image_placeholder)
                    chat.preview.isBlank() -> ""
                    else -> chat.preview
                }
                Text(
                    text = preview,
                    color = previewColor,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (chat.unread > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.textPrimary)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = chat.unread.toString(),
                            color = palette.bar,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            ChatStatusRow(chat = chat, palette = palette)
        }
    }
}

@Composable
private fun ChatStatusRow(
    chat: ChatListUi,
    palette: NavigationPalette,
) {
    val statusColor = when {
        chat.isBlocked -> BlockedColor
        chat.online -> OnlineColor
        else -> OfflineColor
    }
    val statusText = when {
        chat.isBlocked -> stringResource(R.string.messages_blocked)
        chat.online -> stringResource(R.string.messages_online)
        else -> lastSeenText(chat.lastSeenMillis)
    }
    val device = if (chat.online) chat.device else chat.lastSeenDevice
    val isMobile = device.equals("mobile", ignoreCase = true)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(top = 3.dp),
    ) {
        if (isMobile) {
            AppIcon(
                kind = AppIconKind.Phone,
                tint = statusColor,
                size = 12.dp,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            )
        }
        Text(
            text = statusText,
            color = statusColor,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RequestsPage(
    requests: List<RequestListUi>,
    palette: NavigationPalette,
    onOpenConversation: (String) -> Unit,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit,
) {
    if (requests.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.messages_no_requests),
            hint = "",
            palette = palette,
        )
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(requests, key = { it.id }) { request ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .border(1.dp, palette.barBorder, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UserAvatar(
                        avatar = request.peerAvatar,
                        userId = request.peerUserId,
                        username = request.peerUsername,
                        size = 44.dp,
                        shape = CircleShape,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        if (request.isSubscribed) {
                            ProfileName(
                                username = request.peerUsername,
                                nameColor = request.nameColor,
                                nameAnimation = request.nameAnimation,
                                fontSize = 16.sp,
                            )
                        } else {
                            Text(
                                text = request.peerUsername,
                                color = palette.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = stringResource(R.string.messages_pending_request),
                            color = PendingColor,
                            fontSize = 12.sp,
                        )
                    }
                }

                if (request.isIncoming) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActionButton(
                            label = stringResource(R.string.messages_accept),
                            color = AcceptColor,
                            textColor = Color.White,
                            modifier = Modifier.weight(1f),
                            onClick = { onAccept(request.id) },
                        )
                        ActionButton(
                            label = stringResource(R.string.messages_reject),
                            color = RejectColor,
                            textColor = Color.White,
                            modifier = Modifier.weight(1f),
                            onClick = { onReject(request.id) },
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.messages_sent_waiting),
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                        ActionButton(
                            label = stringResource(R.string.messages_open),
                            color = palette.bar,
                            textColor = palette.textPrimary,
                            onClick = { onOpenConversation(request.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionButton(
    label: String,
    color: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = color,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label.uppercase(),
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun EmptyState(
    title: String,
    hint: String,
    palette: NavigationPalette,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppIcon(
            kind = AppIconKind.Messages,
            tint = palette.textPrimary,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title.uppercase(),
            color = palette.textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
        )
        if (hint.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = hint,
                color = palette.textMuted,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun MessagesSkeleton(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SkeletonBlock(height = 26.dp, width = 170.dp)
        SkeletonBlock(height = 42.dp)
        ChatListSkeleton()
    }
}

@Composable
private fun ChatListSkeleton() {
    Column(modifier = Modifier.fillMaxSize()) {
        repeat(SkeletonRows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBlock(height = 52.dp, width = 52.dp, shape = CircleShape)
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SkeletonBlock(height = 14.dp, width = 150.dp)
                    SkeletonBlock(height = 12.dp, width = 230.dp)
                    SkeletonBlock(height = 10.dp, width = 110.dp)
                }
            }
        }
    }
}

@Composable
private fun NewRequestDialog(
    username: String,
    isSending: Boolean,
    error: String?,
    palette: NavigationPalette,
    onUsernameChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.screen)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.messages_new_request_title),
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = stringResource(R.string.messages_new_request_hint),
                color = palette.textMuted,
                fontSize = 14.sp,
            )
            OutlinedTextField(
                value = username,
                onValueChange = onUsernameChange,
                singleLine = true,
                label = { Text(stringResource(R.string.messages_username_placeholder)) },
                modifier = Modifier.fillMaxWidth(),
            )
            if (error != null) {
                Text(
                    text = if (error == "user_not_found") {
                        stringResource(R.string.messages_error_user_not_found)
                    } else {
                        stringResource(R.string.messages_error_generic)
                    },
                    color = RejectColor,
                    fontSize = 12.sp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.messages_cancel), color = palette.textPrimary)
                }
                TextButton(
                    onClick = onSubmit,
                    enabled = username.isNotBlank() && !isSending,
                ) {
                    Text(
                        text = if (isSending) {
                            stringResource(R.string.messages_request_sending)
                        } else {
                            stringResource(R.string.messages_send_request)
                        },
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun DeleteConversationDialog(
    palette: NavigationPalette,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.screen)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.messages_delete_conversation_title),
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = stringResource(R.string.messages_delete_conversation_hint),
                color = palette.textMuted,
                fontSize = 14.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.messages_cancel), color = palette.textPrimary)
                }
                TextButton(onClick = onConfirm) {
                    Text(
                        text = stringResource(R.string.messages_delete),
                        color = RejectColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

internal val OnlineColor = Color(0xFF0EA800)
internal val OfflineColor = Color(0xFF9CA3AF)
internal val BlockedColor = Color(0xFFEF4444)
internal val PendingColor = Color(0xFFF59E0B)
internal val DraftColor = Color(0xFFD97706)
internal val AcceptColor = Color(0xFF0EA800)
internal val RejectColor = Color(0xFFEF4444)

private const val PanelPages = 2
private const val SkeletonRows = 6
