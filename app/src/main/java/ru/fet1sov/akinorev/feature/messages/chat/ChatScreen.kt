package ru.fet1sov.akinorev.feature.messages.chat

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.components.ProfileName
import ru.fet1sov.akinorev.ui.components.SkeletonBlock
import ru.fet1sov.akinorev.ui.components.UserAvatar
import ru.fet1sov.akinorev.ui.format.chatDateLabel
import ru.fet1sov.akinorev.ui.format.deviceLabel
import ru.fet1sov.akinorev.ui.format.lastSeenText
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import java.time.LocalDate

@Composable
fun ChatScreen(
    conversationId: String,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    modifier: Modifier = Modifier,
    chatViewModel: ChatViewModel = viewModel(
        key = "chat-$conversationId",
        factory = ChatViewModel.factory(conversationId),
    ),
) {
    val uiState by chatViewModel.uiState.collectAsStateWithLifecycle()
    val emojis by chatViewModel.emojis.collectAsStateWithLifecycle()
    val emojiUrls by chatViewModel.emojiUrls.collectAsStateWithLifecycle()
    val palette = navigationPalette()
    val context = LocalContext.current
    val listState = rememberLazyListState()

    var atBottom by remember { mutableStateOf(true) }
    var unreadWhileScrolled by remember { mutableIntStateOf(0) }
    var openedImage by remember { mutableStateOf<OpenedImage?>(null) }
    var pinnedIndex by remember { mutableIntStateOf(0) }
    val maxFileLabel = stringResource(R.string.messages_max_file_size)
    val toastForwarded = stringResource(R.string.messages_forwarded_toast)
    val toastForwardFailed = stringResource(R.string.messages_forward_failed)
    val toastSendFailed = stringResource(R.string.messages_error_send_failed)
    val toastGeneric = stringResource(R.string.messages_error_generic)
    val toastFileTooLarge = stringResource(R.string.messages_file_too_large, maxFileLabel)

    LaunchedEffect(Unit) {
        chatViewModel.effects.collect { effect ->
            when (effect) {
                is ChatEffect.Toast -> {
                    val text = when (effect.kind) {
                        ChatToastKind.Forwarded -> toastForwarded
                        ChatToastKind.ForwardFailed -> toastForwardFailed
                        ChatToastKind.FileTooLarge -> toastFileTooLarge
                        ChatToastKind.SendFailed -> toastSendFailed
                        ChatToastKind.EmojiNotFound -> toastGeneric
                    }
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                }

                is ChatEffect.ScrollToBottom -> {
                    if (uiState.feed.isNotEmpty()) {
                        listState.animateScrollToItem(uiState.feed.lastIndex)
                    }
                    unreadWhileScrolled = 0
                }

                is ChatEffect.ScrollToMessage -> {
                    val index = uiState.feed.indexOfFirst { it.key == effect.messageId }
                    if (index >= 0) {
                        listState.animateScrollToItem(index)
                    } else if (uiState.feed.isNotEmpty()) {
                        listState.animateScrollToItem(uiState.feed.lastIndex)
                    }
                    unreadWhileScrolled = 0
                }

                ChatEffect.Close -> onBack()
            }
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= info.totalItemsCount - 1
        }.collect { atBottom = it }
    }

    val feedSize = uiState.feed.size
    LaunchedEffect(feedSize) {
        if (feedSize == 0) return@LaunchedEffect
        if (atBottom) {
            listState.animateScrollToItem(feedSize - 1)
            unreadWhileScrolled = 0
        }
    }

    val tailMessage = (uiState.feed.lastOrNull() as? ChatFeedItem.Bubble)?.message
    var previousTailId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(tailMessage?.id) {
        val tail = tailMessage ?: return@LaunchedEffect
        val changed = previousTailId != null && previousTailId != tail.id
        previousTailId = tail.id
        if (changed && !atBottom && !tail.isOwn) {
            unreadWhileScrolled += 1
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .collect { index -> if (index <= 1) chatViewModel.expandRenderWindow() }
    }

    LaunchedEffect(listState, feedSize) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
                (uiState.feed.getOrNull(info.index) as? ChatFeedItem.Bubble)?.message
            }
        }.collect { visible ->
            val deepestPeer = visible.lastOrNull { !it.isOwn } ?: return@collect
            delay(ReadDwellMillis)
            chatViewModel.onVisibleMessage(deepestPeer.id)
        }
    }

    val today = remember { LocalDate.now() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screen)
            .imePadding(),
    ) {
        val header = uiState.header
        if (header != null && header.peerLowBattery) {
            LowBatteryBanner(level = header.peerBatteryLevel ?: 0)
        }

        if (uiState.selectionMode) {
            ChatSelectionBar(
                uiState = uiState,
                palette = palette,
                onCancel = chatViewModel::clearSelection,
                onPin = chatViewModel::togglePinSelected,
                onForward = chatViewModel::forwardSelected,
                onEdit = chatViewModel::editSelected,
                onDelete = chatViewModel::requestDeleteSelected,
            )
        } else {
            ChatHeaderBar(
                header = header,
                palette = palette,
                onBack = onBack,
                onOpenProfile = onOpenProfile,
                onDelete = chatViewModel::requestDeleteConversation,
            )
        }

        val pinnedMessage = uiState.pinned.getOrNull(pinnedIndex.coerceIn(0, (uiState.pinned.size - 1).coerceAtLeast(0)))
        if (pinnedMessage != null) {
            PinnedBar(
                pinned = uiState.pinned,
                index = pinnedIndex,
                palette = palette,
                onJump = {
                    chatViewModel.jumpToMessage(pinnedMessage.id)
                    if (uiState.pinned.size > 1) {
                        pinnedIndex = (pinnedIndex + 1) % uiState.pinned.size
                    }
                },
                onUnpin = { chatViewModel.unpinMessage(pinnedMessage.id) },
            )
        }

        Box(modifier = Modifier.weight(1f)) {
            if (uiState.isLoadingHistory && uiState.feed.isEmpty()) {
                MessagesHistorySkeleton()
            } else if (uiState.feed.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.messages_no_messages),
                        color = palette.textMuted,
                        fontSize = 14.sp,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 8.dp,
                        bottom = 10.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (uiState.isLoadingOlder) {
                        item(key = "older-loader") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.textPrimary,
                                )
                            }
                        }
                    }

                    items(uiState.feed, key = { it.key }) { item ->
                        when (item) {
                            is ChatFeedItem.DateHeader -> DateSeparator(
                                label = chatDateLabel(item.date, today),
                                palette = palette,
                            )

                            is ChatFeedItem.Bubble -> ChatBubble(
                                ui = item.message,
                                palette = palette,
                                selectionMode = uiState.selectionMode,
                                pickerEmojis = emojis,
                                emojiUrls = emojiUrls,
                                imageLoader = { index ->
                                    chatViewModel.loadImage(item.message.id, index)
                                },
                                onLongPress = { chatViewModel.toggleSelect(item.message.id) },
                                onTap = {
                                    if (uiState.selectionMode) {
                                        chatViewModel.toggleSelect(item.message.id)
                                    }
                                },
                                onClickImage = { index ->
                                    openedImage = OpenedImage(item.message.id, index)
                                },
                                onQuoteJump = chatViewModel::jumpToMessage,
                                onRetry = { chatViewModel.retryMessage(item.message.id) },
                                onQuote = { chatViewModel.startQuote(item.message.id, "") },
                                onReact = { name -> chatViewModel.react(item.message.id, name) },
                                onOpenForwardedProfile = {
                                    val username = item.message.forwardedFrom
                                    if (username.isNotBlank()) onOpenProfile(username)
                                },
                            )
                        }
                    }

                    if (uiState.header?.typing == true) {
                        item(key = "typing") {
                            TypingIndicator(palette = palette)
                        }
                    }
                }
            }

            if (!atBottom && uiState.feed.isNotEmpty()) {
                ScrollToBottomButton(
                    badge = unreadWhileScrolled,
                    palette = palette,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                    onClick = {
                        chatViewModel.jumpToMessage(uiState.feed.last().key)
                        unreadWhileScrolled = 0
                    },
                )
            }
        }

        if (header?.isIncomingRequest == true) {
            IncomingRequestPanel(
                palette = palette,
                onAccept = chatViewModel::acceptRequest,
                onReject = chatViewModel::rejectRequest,
            )
        } else {
            ChatComposer(
                state = uiState.composer,
                palette = palette,
                emojis = emojis,
                isEmojiPickerOpen = uiState.isEmojiPickerOpen,
                isWaitingAccept = header != null && header.isPending && !header.canWrite,
                onTextChange = chatViewModel::onDraftChange,
                onSend = chatViewModel::send,
                onCancelEdit = chatViewModel::cancelEdit,
                onCancelQuote = chatViewModel::cancelQuote,
                onToggleEmojiPicker = chatViewModel::toggleEmojiPicker,
                onInsertEmoji = chatViewModel::insertEmoji,
                onAttachImages = chatViewModel::attachImages,
                onRemoveImage = chatViewModel::removePendingImage,
            )
        }
    }

    openedImage?.let { image ->
        ImageLightbox(
            messageId = image.messageId,
            index = image.index,
            loader = { index -> chatViewModel.loadImage(image.messageId, index) },
            onDismiss = { openedImage = null },
        )
    }

    if (uiState.isDeleteSelectedOpen) {
        ConfirmDialog(
            title = stringResource(R.string.messages_delete_selected_title),
            text = stringResource(
                R.string.messages_delete_selected_hint,
                uiState.selectedDeletableCount,
            ),
            confirmLabel = stringResource(R.string.messages_delete),
            palette = palette,
            onConfirm = chatViewModel::confirmDeleteSelected,
            onDismiss = chatViewModel::dismissDeleteSelected,
        )
    }

    if (uiState.isDeleteConversationOpen) {
        ConfirmDialog(
            title = stringResource(R.string.messages_delete_conversation_title),
            text = stringResource(R.string.messages_delete_conversation_hint),
            confirmLabel = stringResource(R.string.messages_delete),
            palette = palette,
            onConfirm = chatViewModel::confirmDeleteConversation,
            onDismiss = chatViewModel::dismissDeleteConversation,
        )
    }

    if (uiState.isForwardOpen) {
        ForwardDialog(
            uiState = uiState,
            palette = palette,
            onForward = chatViewModel::forwardTo,
            onDismiss = chatViewModel::dismissForward,
        )
    }
}

@Composable
private fun ChatHeaderBar(
    header: ChatHeaderUi?,
    palette: NavigationPalette,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(kind = AppIconKind.ArrowLeft, tint = palette.textPrimary, size = 20.dp)
        }

        if (header == null) {
            Column(modifier = Modifier.weight(1f)) {
                SkeletonBlock(height = 14.dp, width = 120.dp)
                Spacer(modifier = Modifier.height(4.dp))
                SkeletonBlock(height = 10.dp, width = 70.dp)
            }
            return@Row
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable { onOpenProfile(header.peerUsername) },
        ) {
            UserAvatar(
                avatar = header.peerAvatar,
                userId = header.peerUserId,
                username = header.peerUsername,
                size = 40.dp,
                shape = CircleShape,
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .clickable { onOpenProfile(header.peerUsername) },
        ) {
            if (header.isSubscribed) {
                ProfileName(
                    username = header.peerUsername,
                    nameColor = header.nameColor,
                    nameAnimation = header.nameAnimation,
                    fontSize = 16.sp,
                )
            } else {
                Text(
                    text = header.peerUsername,
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ChatStatusLine(header = header, palette = palette)
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(kind = AppIconKind.Trashbin, tint = palette.textMuted, size = 18.dp)
        }
    }
}

@Composable
private fun ChatStatusLine(
    header: ChatHeaderUi,
    palette: NavigationPalette,
) {
    val text: String
    val color: Color
    when {
        header.typing -> {
            text = stringResource(R.string.messages_typing)
            color = ChatAccentColor
        }

        header.isPending -> {
            text = stringResource(R.string.messages_pending_request)
            color = ChatPendingColor
        }

        header.isBlocked -> {
            text = stringResource(R.string.messages_blocked)
            color = ChatDangerColor
        }

        header.playingGame.isNotBlank() -> {
            text = stringResource(R.string.messages_playing, header.playingGame)
            color = ChatAccentColor
        }

        !header.isConnected -> {
            text = stringResource(R.string.messages_connecting)
            color = palette.textMuted
        }

        header.online -> {
            text = stringResource(R.string.messages_online)
            color = ChatAccentColor
        }

        else -> {
            text = lastSeenText(header.lastSeenMillis)
            color = ChatMutedColor
        }
    }

    val device = if (header.online) header.device else header.lastSeenDevice
    val isMobile = device.equals("mobile", ignoreCase = true)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (isMobile && !header.typing) {
            AppIcon(kind = AppIconKind.Phone, tint = color, size = 12.dp)
        }
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (isMobile && !header.typing) {
            Text(
                text = deviceLabel(device),
                color = color.copy(alpha = 0.7f),
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun ChatSelectionBar(
    uiState: ChatUiState,
    palette: NavigationPalette,
    onCancel: () -> Unit,
    onPin: () -> Unit,
    onForward: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = stringResource(R.string.messages_cancel_selection),
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(onClick = onCancel),
        )
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(palette.textPrimary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = uiState.selectedIds.size.toString(),
                    color = palette.bar,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = stringResource(R.string.messages_selected),
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        SelectionAction(
            kind = AppIconKind.Pin,
            enabled = uiState.canPinSelected,
            palette = palette,
            onClick = onPin,
        )
        SelectionAction(
            kind = AppIconKind.Share,
            enabled = true,
            palette = palette,
            onClick = onForward,
        )
        SelectionAction(
            kind = AppIconKind.Appearance,
            enabled = uiState.canEditSelected,
            palette = palette,
            onClick = onEdit,
        )
        SelectionAction(
            kind = AppIconKind.Trashbin,
            enabled = uiState.canDeleteSelected,
            palette = palette,
            tint = ChatDangerColor,
            onClick = onDelete,
        )
    }
}

@Composable
private fun SelectionAction(
    kind: AppIconKind,
    enabled: Boolean,
    palette: NavigationPalette,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            kind = kind,
            tint = if (enabled) (tint ?: palette.textPrimary) else palette.textMuted.copy(alpha = 0.4f),
            size = 18.dp,
        )
    }
}

@Composable
private fun LowBatteryBanner(level: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFDC2626))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppIcon(kind = AppIconKind.Battery, tint = Color.White, size = 16.dp)
        Text(
            text = stringResource(R.string.messages_low_battery, level),
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PinnedBar(
    pinned: List<ChatMessageUi>,
    index: Int,
    palette: NavigationPalette,
    onJump: () -> Unit,
    onUnpin: () -> Unit,
) {
    val current = pinned.getOrNull(index.coerceIn(0, pinned.lastIndex)) ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.bar)
            .clickable(onClick = onJump)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(ChatAccentColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(kind = AppIconKind.Pin, tint = ChatAccentColor, size = 12.dp)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = current.quoteAuthor.ifBlank {
                    if (current.isOwn) stringResource(R.string.messages_you) else ""
                }.ifBlank { stringResource(R.string.messages_pinned_title) },
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                text = current.text.ifBlank { stringResource(R.string.messages_image_placeholder) },
                color = palette.textPrimary.copy(alpha = 0.8f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (pinned.size > 1) {
            Text(
                text = "${index + 1}/${pinned.size}",
                color = ChatAccentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .clickable(onClick = onUnpin),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(kind = AppIconKind.Cross, tint = palette.textMuted, size = 12.dp)
        }
    }
}

@Composable
private fun DateSeparator(
    label: String,
    palette: NavigationPalette,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            color = palette.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.activePill)
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun TypingIndicator(palette: NavigationPalette) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(palette.activePill)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(palette.textPrimary.copy(alpha = 0.6f)),
                )
            }
        }
    }
}

@Composable
private fun ScrollToBottomButton(
    badge: Int,
    palette: NavigationPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = palette.textPrimary,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppIcon(kind = AppIconKind.ArrowDown, tint = palette.bar, size = 16.dp)
            if (badge > 0) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ChatDangerColor)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = badge.toString(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun IncomingRequestPanel(
    palette: NavigationPalette,
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.messages_incoming_hint),
            color = palette.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RequestAction(
                label = stringResource(R.string.messages_accept),
                color = ChatAcceptColor,
                modifier = Modifier.weight(1f),
                onClick = onAccept,
            )
            RequestAction(
                label = stringResource(R.string.messages_reject),
                color = ChatDangerColor,
                modifier = Modifier.weight(1f),
                onClick = onReject,
            )
        }
    }
}

@Composable
private fun RequestAction(
    label: String,
    color: Color,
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
            modifier = Modifier.padding(vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label.uppercase(),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun MessagesHistorySkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SkeletonBlock(height = 22.dp, width = 96.dp, shape = CircleShape)
        repeat(SkeletonBubbles) { index ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (index % 2 == 0) Arrangement.Start else Arrangement.End,
            ) {
                SkeletonBlock(
                    height = if (index % 3 == 0) 56.dp else 40.dp,
                    width = if (index % 2 == 0) 170.dp else 130.dp,
                    shape = RoundedCornerShape(16.dp),
                )
            }
        }
    }
}

@Composable
private fun ImageLightbox(
    messageId: String,
    index: Int,
    loader: suspend (Int) -> ByteArray?,
    onDismiss: () -> Unit,
) {
    val bytes by produceState<ByteArray?>(initialValue = null, messageId, index) {
        value = loader(index)
    }
    val bitmap = remember(bytes) {
        bytes?.let { data ->
            runCatching {
                android.graphics.BitmapFactory.decodeByteArray(data, 0, data.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black)
                .clickable(onClick = onDismiss)
                .padding(6.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = stringResource(R.string.messages_image_placeholder),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
                }
            }
        }
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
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
                text = title,
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
            )
            Text(text = text, color = palette.textMuted, fontSize = 14.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.messages_cancel),
                        color = palette.textPrimary,
                    )
                }
                TextButton(onClick = onConfirm) {
                    Text(
                        text = confirmLabel,
                        color = ChatDangerColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ForwardDialog(
    uiState: ChatUiState,
    palette: NavigationPalette,
    onForward: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.screen)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.messages_forward_title),
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = stringResource(R.string.messages_forward_count, uiState.forwardCount),
                color = palette.textMuted,
                fontSize = 12.sp,
            )

            if (uiState.forwardTargets.isEmpty()) {
                Text(
                    text = stringResource(R.string.messages_forward_empty),
                    color = palette.textMuted,
                    fontSize = 14.sp,
                )
            } else {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(uiState.forwardTargets, key = { it.id }) { target ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !uiState.isForwarding) {
                                    onForward(target.id)
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            UserAvatar(
                                avatar = target.peerAvatar,
                                userId = target.peerUserId,
                                username = target.peerUsername,
                                size = 40.dp,
                                shape = CircleShape,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = target.peerUsername,
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (uiState.isForwarding) {
                Text(
                    text = stringResource(R.string.messages_forwarding),
                    color = palette.textMuted,
                    fontSize = 12.sp,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.messages_cancel),
                        color = palette.textPrimary,
                    )
                }
            }
        }
    }
}

private data class OpenedImage(
    val messageId: String,
    val index: Int,
)

private val ChatAccentColor = Color(0xFF0EA800)
private val ChatPendingColor = Color(0xFFF59E0B)
private val ChatDangerColor = Color(0xFFEF4444)
private val ChatAcceptColor = Color(0xFF059669)
private val ChatMutedColor = Color(0xFF9CA3AF)
private const val SkeletonBubbles = 7
private const val ReadDwellMillis = 400L
