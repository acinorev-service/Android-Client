package ru.fet1sov.akinorev.feature.messages.chat

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.content.ContentValues
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.AttachmentKind
import ru.fet1sov.akinorev.model.UploadingBatch
import ru.fet1sov.akinorev.push.ActiveChatTracker
import ru.fet1sov.akinorev.feature.messages.GroupTypingStatusAvatars
import ru.fet1sov.akinorev.feature.messages.TypingUserUi
import ru.fet1sov.akinorev.feature.messages.groupTypingLabel
import ru.fet1sov.akinorev.ui.components.EmojiRichText
import ru.fet1sov.akinorev.ui.components.ExternalLinkDialog
import ru.fet1sov.akinorev.ui.components.GroupNoAvatar
import ru.fet1sov.akinorev.ui.components.LocalImage
import ru.fet1sov.akinorev.ui.components.LocalNameAnimationsEnabled
import ru.fet1sov.akinorev.ui.components.ModalSheet
import ru.fet1sov.akinorev.ui.components.ModalSheetTitle
import ru.fet1sov.akinorev.ui.components.PresenceDot
import ru.fet1sov.akinorev.ui.components.ProfileName
import ru.fet1sov.akinorev.ui.components.SkeletonBlock
import ru.fet1sov.akinorev.ui.components.UserAvatar
import ru.fet1sov.akinorev.ui.format.chatDateLabel
import ru.fet1sov.akinorev.ui.format.lastSeenText
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.icons.PhoneIconAspectRatio
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar

@Composable
fun ChatScreen(
    conversationId: String,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenGame: (String, String, String) -> Unit,
    modifier: Modifier = Modifier,
    chatViewModel: ChatViewModel = viewModel(
        key = "chat-$conversationId",
        factory = ChatViewModel.factory(conversationId),
    ),
) {
    DisposableEffect(conversationId) {
        ActiveChatTracker.enter(conversationId)
        onDispose { ActiveChatTracker.leave(conversationId) }
    }
    val uiState by chatViewModel.uiState.collectAsStateWithLifecycle()
    val emojis by chatViewModel.emojis.collectAsStateWithLifecycle()
    val emojiUrls by chatViewModel.emojiUrls.collectAsStateWithLifecycle()
    val palette = navigationPalette()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val audioPlayer = rememberChatAudioPlayer()
    val audioState = audioPlayer.state
    val listAlpha by animateFloatAsState(
        targetValue = if (uiState.isLoadingHistory) 0f else 1f,
        animationSpec = tween(durationMillis = HistoryFadeMillis),
        label = "history-alpha",
    )
    val layoutInfo by remember { derivedStateOf { listState.layoutInfo } }
    val atBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            if (info.totalItemsCount == 0) return@derivedStateOf true
            val first = info.visibleItemsInfo.firstOrNull { it.index == 0 }
            val viewport = (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(1)
            first != null && first.offset <= viewport * ScrollBottomRatio
        }
    }
    var unreadWhileScrolled by remember { mutableIntStateOf(0) }
    var openedImage by remember { mutableStateOf<OpenedImage?>(null) }
    var pendingExternalLink by remember { mutableStateOf<String?>(null) }
    var openedVideo by remember { mutableStateOf<OpenedVideo?>(null) }
    var pinnedIndex by remember { mutableIntStateOf(0) }
    var scheduleDialogOpen by remember { mutableStateOf(false) }
    val maxFileLabel = stringResource(R.string.messages_max_file_size)
    val reversedFeed = remember(uiState.feed) { uiState.feed.asReversed() }
    val feedByKey = remember(uiState.feed) { uiState.feed.associateBy { it.key } }
    val extraItems = uiState.uploadingBatches.size + if (uiState.header?.typing == true) 1 else 0
    val latestUiState by rememberUpdatedState(uiState)
    val latestExtraItems by rememberUpdatedState(extraItems)

    LaunchedEffect(Unit) {
        chatViewModel.effects.collect { effect ->
            when (effect) {
                is ChatEffect.Toast -> {
                    val text = when (effect.kind) {
                        ChatToastKind.Forwarded -> context.getString(R.string.messages_forwarded_toast)
                        ChatToastKind.ForwardFailed -> context.getString(R.string.messages_forward_failed)
                        ChatToastKind.FileTooLarge ->
                            context.getString(R.string.messages_file_too_large, maxFileLabel)
                        ChatToastKind.FileUnsupported -> context.getString(R.string.messages_file_unsupported)
                        ChatToastKind.FileLimitReached ->
                            context.getString(R.string.messages_file_limit_reached, 8)
                        ChatToastKind.SendFailed -> context.getString(R.string.messages_error_send_failed)
                        ChatToastKind.EmojiNotFound -> context.getString(R.string.messages_error_generic)
                        ChatToastKind.Scheduled -> context.getString(R.string.messages_scheduled_scheduled_toast)
                        ChatToastKind.ScheduleFailed -> context.getString(R.string.messages_scheduled_failed)
                        ChatToastKind.ScheduledCancelled ->
                            context.getString(R.string.messages_scheduled_cancelled_toast)
                        ChatToastKind.CancelScheduledFailed ->
                            context.getString(R.string.messages_scheduled_cancel_failed)
                        ChatToastKind.TranscribeFailed -> context.getString(R.string.messages_transcribe_failed)
                        ChatToastKind.GroupFailed -> context.getString(R.string.messages_group_update_failed)
                        ChatToastKind.GroupUpdated -> context.getString(R.string.messages_group_updated_toast)
                        ChatToastKind.MembersInvited -> context.getString(R.string.messages_group_invited_toast)
                        ChatToastKind.MemberRemoved -> context.getString(R.string.messages_group_removed)
                        ChatToastKind.GroupLeft -> context.getString(R.string.messages_group_leave)
                    }
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                }

                is ChatEffect.ScrollToBottom -> {
                    if (uiState.feed.isNotEmpty()) listState.animateScrollToItem(0)
                    unreadWhileScrolled = 0
                }

                is ChatEffect.ScrollToMessage -> {
                    val target = effect.messageId
                    var itemIndex = -1
                    var attempts = MessageScrollAttempts
                    while (itemIndex < 0 && attempts > 0) {
                        val latestReversed = latestUiState.feed.asReversed()
                        val index = latestReversed.indexOfFirst {
                            it.key == target || (it is ChatFeedItem.Bubble && it.message.id == target)
                        }
                        if (index >= 0) {
                            itemIndex = index + latestExtraItems
                        } else {
                            delay(MessageScrollRetryMillis)
                            attempts--
                        }
                    }
                    if (itemIndex >= 0) {
                        var layoutAttempts = MessageScrollAttempts
                        while (
                            listState.layoutInfo.totalItemsCount <= itemIndex &&
                            layoutAttempts > 0
                        ) {
                            delay(MessageScrollRetryMillis)
                            layoutAttempts--
                        }
                        if (listState.layoutInfo.totalItemsCount > itemIndex) {
                            listState.animateScrollToItem(itemIndex)
                        }
                    }
                    unreadWhileScrolled = 0
                }

                ChatEffect.Close -> onBack()
            }
        }
    }

    val feedSize = uiState.feed.size
    LaunchedEffect(feedSize) {
        if (feedSize == 0) return@LaunchedEffect
        if (atBottom) {
            listState.animateScrollToItem(0)
            unreadWhileScrolled = 0
        }
    }

    val tailMessage = (uiState.feed.lastOrNull() as? ChatFeedItem.Bubble)?.message
    var previousTailId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(tailMessage?.id) {
        val tail = tailMessage ?: return@LaunchedEffect
        val changed = previousTailId != null && previousTailId != tail.id
        previousTailId = tail.id
        if (changed && !atBottom && !tail.isOwn) unreadWhileScrolled += 1
    }

    LaunchedEffect(listState, feedSize, extraItems) {
        snapshotFlow {
            val info = listState.layoutInfo
            val topVisibleIndex = info.visibleItemsInfo.maxOfOrNull { it.index } ?: -1
            topVisibleIndex to (extraItems + reversedFeed.size - 1)
        }
            .distinctUntilChanged()
            .collect { (topVisibleIndex, oldestIndex) ->
                if (reversedFeed.isEmpty()) return@collect
                if (topVisibleIndex >= oldestIndex - LoadOlderPrefetch) {
                    chatViewModel.expandRenderWindow()
                }
            }
    }

    LaunchedEffect(listState, feedSize, uiState.isLoadingHistory) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
                (feedByKey[info.key] as? ChatFeedItem.Bubble)?.message
            }
        }
            .distinctUntilChanged()
            .collect { visible ->
                val deepestPeer = visible.filterNot { it.isOwn }.maxByOrNull { it.createdAtMillis }
                    ?: return@collect
                delay(ReadDwellMillis)
                chatViewModel.onVisibleMessage(deepestPeer.id)
            }
    }

    val visiblePinIdsFlow = snapshotFlow {
        layoutInfo.visibleItemsInfo.mapNotNull { info ->
            (feedByKey[info.key] as? ChatFeedItem.Bubble)?.message?.id
        }.toSet()
    }
    LaunchedEffect(uiState.pinned.map { it.id }) {
        if (uiState.pinned.isEmpty()) {
            pinnedIndex = 0
        } else if (pinnedIndex > uiState.pinned.lastIndex) {
            pinnedIndex = uiState.pinned.lastIndex
        }
    }
    LaunchedEffect(uiState.pinned.size) {
        if (uiState.pinned.size < 2) return@LaunchedEffect
        visiblePinIdsFlow.collect { visibleIds ->
            val current = uiState.pinned.getOrNull(pinnedIndex) ?: return@collect
            if (current.id !in visibleIds) return@collect
            for (step in 1..uiState.pinned.size) {
                val next = (pinnedIndex + step) % uiState.pinned.size
                if (uiState.pinned[next].id !in visibleIds) {
                    pinnedIndex = next
                    return@collect
                }
            }
        }
    }

    val today = remember { LocalDate.now() }
    val header = uiState.header

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screen)
            .imePadding(),
    ) {
        if (header != null && header.peerLowBattery) {
            LowBatteryBanner(level = header.peerBatteryLevel ?: 0)
        }

        if (uiState.isScheduledViewOpen) {
            ScheduledViewHeader(
                header = header,
                count = uiState.scheduled.size,
                palette = palette,
                onBack = chatViewModel::closeScheduledView,
            )
            Text(
                text = stringResource(R.string.messages_scheduled_cancel_hint),
                color = palette.textMuted,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
            )
            Box(modifier = Modifier.weight(1f)) {
                if (uiState.scheduled.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.messages_scheduled_empty),
                            color = palette.textMuted,
                            fontSize = 14.sp,
                        )
                    }
                } else {
                    LazyColumn(
                        state = rememberLazyListState(),
                        reverseLayout = true,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(uiState.scheduled.asReversed(), key = { it.id }) { message ->
                            var scheduledMenuOpen by remember(message.id) { mutableStateOf(false) }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    ChatBubble(
                                        ui = message,
                                        palette = palette,
                                        selectionMode = false,
                                        pickerEmojis = emojis,
                                        emojiUrls = emojiUrls,
                                        mentionProfiles = uiState.mentionProfiles,
                                        imageLoader = { index -> chatViewModel.loadAttachment(message.id, index) },
                                        audioState = audioState,
                                        onPlayAudio = { attachment ->
                                            audioPlayer.toggle(message.id, attachment) {
                                                chatViewModel.loadAttachment(message.id, attachment.index)
                                            }
                                        },
                                        onSeekAudio = { attachment, fraction ->
                                            audioPlayer.seek(message.id, attachment, fraction)
                                        },
                                        onOpenVideo = { attachment ->
                                            openedVideo = OpenedVideo(message.id, attachment)
                                        },
                                        onOpenFile = { attachment ->
                                            scope.launch {
                                                val file = chatViewModel.loadFile(message.id, attachment.index)
                                                if (file != null) openFileAttachment(context, file)
                                            }
                                        },
                                        onTranscribe = { },
                                        isSubscribed = false,
                                        transcribing = false,
                                        onLongPress = { scheduledMenuOpen = true },
                                        onTap = { },
                                        onOpenImage = { attachment ->
                                            openedImage = OpenedImage(
                                                message.id,
                                                message.images,
                                                attachment.index,
                                            )
                                        },
                                        onQuoteJump = { },
                                        onRetry = { },
                                        onQuote = { },
                                        onReact = { },
                                        onOpenForwardedProfile = { },
                                        onOpenLink = { url ->
                                            if (isDirectContactLink(url)) openExternalLink(context, url)
                                            else pendingExternalLink = url
                                        },
                                        onOpenProfile = { },
                                        onJoinGame = onOpenGame,
                                    )
                                }
                                Box {
                                    Box(
                                        modifier = Modifier
                                            .size(ScheduledMenuButtonSize)
                                            .clip(CircleShape)
                                            .background(
                                                if (scheduledMenuOpen) {
                                                    palette.barBorder.copy(alpha = 0.35f)
                                                } else {
                                                    Color.Transparent
                                                },
                                            )
                                            .clickable { scheduledMenuOpen = true },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AppIcon(
                                            kind = AppIconKind.More,
                                            tint = palette.textMuted,
                                            size = 18.dp,
                                            contentDescription = stringResource(R.string.messages_scheduled_actions),
                                        )
                                    }
                                    ScheduledMessageContextMenu(
                                        expanded = scheduledMenuOpen,
                                        palette = palette,
                                        onDismiss = { scheduledMenuOpen = false },
                                        onCancel = { chatViewModel.cancelScheduled(message.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            ChatComposer(
                state = ComposerUiState(
                    text = uiState.composer.text,
                    isBlocked = uiState.composer.isBlocked,
                    isBlockedByMe = uiState.composer.isBlockedByMe,
                    attachments = uiState.composer.attachments,
                    quote = uiState.composer.quote,
                    quoteAuthor = uiState.composer.quoteAuthor,
                    quotePreview = uiState.composer.quotePreview,
                    canSend = uiState.composer.canSend,
                    isSending = uiState.composer.isSending,
                ),
                palette = palette,
                emojis = emojis,
                emojiUrls = emojiUrls,
                isEmojiPickerOpen = uiState.isEmojiPickerOpen,
                isWaitingAccept = false,
                scheduleMode = true,
                scheduledCount = uiState.scheduled.size,
                onTextChange = chatViewModel::onDraftChange,
                onSend = { scheduleDialogOpen = true },
                onRequestSchedule = { scheduleDialogOpen = true },
                onViewScheduled = { },
                onCancelEdit = chatViewModel::cancelEdit,
                onCancelQuote = chatViewModel::cancelQuote,
                onToggleEmojiPicker = chatViewModel::toggleEmojiPicker,
                onInsertEmoji = chatViewModel::insertEmoji,
                onLoadMoreEmojis = chatViewModel::loadMoreEmojis,
                onAttachFiles = chatViewModel::attachFiles,
                onRemoveAttachment = chatViewModel::removePendingAttachment,
                onDisableLinkPreview = chatViewModel::disableLinkPreview,
                onEnableLinkPreview = chatViewModel::enableLinkPreview,
                onRecordingStarted = chatViewModel::notifyRecordingStarted,
                onRecordingStopped = chatViewModel::notifyRecordingStopped,
                onVoiceRecorded = chatViewModel::sendVoice,
            )
            return@Column
        }

        AnimatedContent(
            targetState = uiState.selectionMode,
            transitionSpec = {
                (fadeIn(tween(HeaderAnimationMillis)) + slideInVertically(tween(HeaderAnimationMillis)) { -it / 4 })
                    .togetherWith(
                        fadeOut(tween(HeaderExitMillis)) + slideOutVertically(tween(HeaderExitMillis)) { -it / 4 },
                    )
            },
            label = "chat-header",
        ) { selectionMode ->
            if (selectionMode) {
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
                    onOpenGroup = chatViewModel::openGroupInfo,
                    onEditGroup = chatViewModel::openGroupEdit,
                    onInviteGroup = chatViewModel::openGroupInvite,
                    onLeaveGroup = chatViewModel::requestLeaveGroup,
                    onDeleteGroup = chatViewModel::requestDeleteConversation,
                    onDelete = chatViewModel::requestDeleteConversation,
                )
            }
        }

        val pinnedMessage = uiState.pinned.getOrNull(
            pinnedIndex.coerceIn(0, (uiState.pinned.size - 1).coerceAtLeast(0)),
        )
        AnimatedVisibility(
            visible = audioState != null && audioPlayer.activeTrack != null,
            enter = fadeIn(tween(AudioPlayerBarAnimationMillis)) +
                expandVertically(
                    animationSpec = tween(AudioPlayerBarAnimationMillis),
                    expandFrom = Alignment.Top,
                ) +
                slideInVertically(tween(AudioPlayerBarAnimationMillis)) { -it },
            exit = fadeOut(tween(AudioPlayerBarExitMillis)) +
                shrinkVertically(
                    animationSpec = tween(AudioPlayerBarExitMillis),
                    shrinkTowards = Alignment.Top,
                ) +
                slideOutVertically(tween(AudioPlayerBarExitMillis)) { -it },
        ) {
            val state = audioState ?: return@AnimatedVisibility
            val track = audioPlayer.activeTrack ?: return@AnimatedVisibility
            ChatAudioPlayerBar(
                state = state,
                track = track,
                palette = palette,
                onToggle = {
                    if (state.isPlaying) {
                        audioPlayer.pause()
                    } else {
                        audioPlayer.resume()
                    }
                },
                onSeek = { fraction ->
                    audioPlayer.seek(track.messageId, track.attachment, fraction)
                },
                onCycleSpeed = audioPlayer::cycleSpeed,
                onClose = audioPlayer::stop,
            )
        }
        if (pinnedMessage != null) {
            PinnedBar(
                pinned = uiState.pinned,
                current = pinnedMessage,
                index = pinnedIndex,
                emojiUrls = emojiUrls,
                palette = palette,
                onJump = {
                    chatViewModel.jumpToMessage(pinnedMessage.id)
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
                        text = if (header?.isNotes == true) {
                            stringResource(R.string.messages_notes_empty)
                        } else {
                            stringResource(R.string.messages_no_messages)
                        },
                        color = palette.textMuted,
                        fontSize = 14.sp,
                    )
                }
            } else {
                CompositionLocalProvider(
                    LocalNameAnimationsEnabled provides !listState.isScrollInProgress,
                ) {
                    LazyColumn(
                        state = listState,
                        reverseLayout = true,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = listAlpha },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 8.dp,
                            bottom = 10.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        uiState.uploadingBatches.forEach { batch ->
                            item(key = "upload-${batch.id}") {
                                UploadingSkeletonBubble(batch = batch, palette = palette)
                            }
                        }

                        if (uiState.header?.typing == true) {
                            item(key = "typing") {
                                val typingHeader = uiState.header
                                TypingIndicator(
                                    palette = palette,
                                    isGroup = typingHeader?.isGroup == true,
                                    typingUsers = typingHeader?.typingUsers.orEmpty(),
                                    typingUserCount = typingHeader?.typingUserCount ?: 0,
                                )
                            }
                        }

                        items(
                            items = reversedFeed,
                            key = { it.key },
                            contentType = { item ->
                                when (item) {
                                    is ChatFeedItem.DateHeader -> "chat-date"
                                    is ChatFeedItem.Bubble -> "chat-bubble"
                                }
                            },
                        ) { item ->
                            when (item) {
                                is ChatFeedItem.DateHeader -> DateSeparator(
                                    label = chatDateLabel(item.date, today),
                                    palette = palette,
                                )

                                is ChatFeedItem.Bubble -> Box(modifier = Modifier.animateItem()) {
                                    ChatBubble(
                                        ui = item.message,
                                        palette = palette,
                                        selectionMode = uiState.selectionMode,
                                        pickerEmojis = emojis,
                                        emojiUrls = emojiUrls,
                                        mentionProfiles = uiState.mentionProfiles,
                                        imageLoader = { index ->
                                            chatViewModel.loadAttachment(item.message.id, index)
                                        },
                                        audioState = audioState,
                                        onPlayAudio = { attachment ->
                                            audioPlayer.toggle(item.message.id, attachment) {
                                                chatViewModel.loadAttachment(item.message.id, attachment.index)
                                            }
                                        },
                                        onSeekAudio = { attachment, fraction ->
                                            audioPlayer.seek(item.message.id, attachment, fraction)
                                        },
                                        onOpenVideo = { attachment ->
                                            openedVideo = OpenedVideo(item.message.id, attachment)
                                        },
                                        onOpenFile = { attachment ->
                                            scope.launch {
                                                val file = chatViewModel.loadFile(item.message.id, attachment.index)
                                                if (file != null) {
                                                    openFileAttachment(context, file)
                                                } else {
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(R.string.messages_file_decrypt_failed),
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                }
                                            }
                                        },
                                        onTranscribe = { index ->
                                            chatViewModel.transcribeVoice(item.message.id, index)
                                        },
                                        isSubscribed = uiState.isSubscribed,
                                        transcribing = uiState.transcribing.any {
                                            it.startsWith("${item.message.id}:")
                                        },
                                        onLongPress = { chatViewModel.toggleSelect(item.message.id) },
                                        onTap = {
                                            if (uiState.selectionMode) {
                                                chatViewModel.toggleSelect(item.message.id)
                                            }
                                        },
                                        onOpenImage = { attachment ->
                                            openedImage = OpenedImage(
                                                item.message.id,
                                                item.message.images,
                                                attachment.index,
                                            )
                                        },
                                        onQuoteJump = chatViewModel::jumpToMessage,
                                        onRetry = { chatViewModel.retryMessage(item.message.id) },
                                        onQuote = { chatViewModel.startQuote(item.message.id, "") },
                                        onReact = { name -> chatViewModel.react(item.message.id, name) },
                                        onOpenForwardedProfile = {
                                            val username = item.message.forwardedFrom
                                            if (username.isNotBlank()) onOpenProfile(username)
                                        },
                                        onOpenLink = { url ->
                                            if (isDirectContactLink(url)) openExternalLink(context, url)
                                            else pendingExternalLink = url
                                        },
                                        onOpenProfile = onOpenProfile,
                                        onJoinGame = onOpenGame,
                                        senderPlaying = uiState.header?.playingGame.orEmpty(),
                                        presenceKnown = uiState.header?.let { it.online || it.away } == true,
                                    )
                                }
                            }
                        }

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
                        scope.launch { listState.animateScrollToItem(0) }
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
                emojiUrls = emojiUrls,
                isEmojiPickerOpen = uiState.isEmojiPickerOpen,
                isWaitingAccept = header != null && header.isPending && !header.canWrite,
                scheduledCount = uiState.scheduled.size,
                onTextChange = chatViewModel::onDraftChange,
                onSend = chatViewModel::send,
                onRequestSchedule = {
                    if (uiState.composer.editingMessageId == null) scheduleDialogOpen = true
                },
                onViewScheduled = chatViewModel::openScheduledView,
                onCancelEdit = chatViewModel::cancelEdit,
                onCancelQuote = chatViewModel::cancelQuote,
                onToggleEmojiPicker = chatViewModel::toggleEmojiPicker,
                onInsertEmoji = chatViewModel::insertEmoji,
                onLoadMoreEmojis = chatViewModel::loadMoreEmojis,
                onAttachFiles = chatViewModel::attachFiles,
                onRemoveAttachment = chatViewModel::removePendingAttachment,
                onDisableLinkPreview = chatViewModel::disableLinkPreview,
                onEnableLinkPreview = chatViewModel::enableLinkPreview,
                onRecordingStarted = chatViewModel::notifyRecordingStarted,
                onRecordingStopped = chatViewModel::notifyRecordingStopped,
                onVoiceRecorded = chatViewModel::sendVoice,
                onEditLast = chatViewModel::editLastOwnMessage,
            )
        }
    }

    openedImage?.let { image ->
        ChatImageLightbox(
            images = image.images,
            initialIndex = image.initialIndex,
            loader = { index -> chatViewModel.loadAttachment(image.messageId, index) },
            onDismiss = { openedImage = null },
        )
    }

    openedVideo?.let { video ->
        VideoLightbox(
            messageId = video.messageId,
            attachment = video.attachment,
            loader = { chatViewModel.loadAttachment(video.messageId, video.attachment.index) },
            onDismiss = { openedVideo = null },
        )
    }

    pendingExternalLink?.let { url ->
        ExternalLinkDialog(
            url = url,
            palette = palette,
            onDismiss = { pendingExternalLink = null },
            onConfirm = {
                openExternalLink(context, url)
                pendingExternalLink = null
            },
        )
    }

    if (scheduleDialogOpen) {
        ScheduleMessageDialog(
            palette = palette,
            onConfirm = { millis ->
                scheduleDialogOpen = false
                chatViewModel.schedule(millis)
            },
            onDismiss = { scheduleDialogOpen = false },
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
        val isNotes = header?.isNotes == true
        ConfirmDialog(
            title = stringResource(
                if (isNotes) R.string.messages_notes_clear_title else R.string.messages_delete_conversation_title,
            ),
            text = stringResource(
                if (isNotes) R.string.messages_notes_clear_hint else R.string.messages_delete_conversation_hint,
            ),
            confirmLabel = stringResource(
                if (isNotes) R.string.messages_notes_clear_confirm else R.string.messages_delete,
            ),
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

    if (uiState.isGroupInfoOpen && header != null) {
        GroupInfoDialog(
            header = header,
            members = uiState.groupMembers,
            palette = palette,
            busy = uiState.groupBusy,
            error = uiState.groupError,
            onDismiss = chatViewModel::closeGroupInfo,
            onLeave = chatViewModel::requestLeaveGroup,
            onRemoveMember = chatViewModel::removeGroupMember,
        )
    }

    if (uiState.isGroupEditOpen && header != null) {
        GroupEditDialog(
            header = header,
            palette = palette,
            busy = uiState.groupBusy,
            error = uiState.groupError,
            onDismiss = chatViewModel::closeGroupEdit,
            onSave = chatViewModel::updateGroup,
        )
    }

    if (uiState.isGroupInviteOpen) {
        GroupInviteDialog(
            uiState = uiState,
            palette = palette,
            onSearch = { query -> chatViewModel.loadMemberCandidates(query, reset = true) },
            onLoadMore = { query -> chatViewModel.loadMemberCandidates(query, reset = false) },
            onToggle = chatViewModel::toggleMemberCandidate,
            onInvite = chatViewModel::inviteSelectedMembers,
            onDismiss = chatViewModel::closeGroupInvite,
        )
    }

    if (uiState.isLeaveGroupOpen) {
        ConfirmDialog(
            title = stringResource(R.string.messages_group_leave_title),
            text = stringResource(R.string.messages_group_leave_hint),
            confirmLabel = stringResource(R.string.messages_group_leave),
            palette = palette,
            onConfirm = chatViewModel::leaveGroup,
            onDismiss = chatViewModel::dismissLeaveGroup,
        )
    }
}

@Composable
private fun ChatHeaderBar(
    header: ChatHeaderUi?,
    palette: NavigationPalette,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenGroup: () -> Unit,
    onEditGroup: () -> Unit,
    onInviteGroup: () -> Unit,
    onLeaveGroup: () -> Unit,
    onDeleteGroup: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ChatHeaderHeight)
            .padding(horizontal = ChatHeaderSidePadding),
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

        val onHeaderClick = {
            when {
                header.isNotes -> Unit
                header.isGroup -> onOpenGroup()
                else -> onOpenProfile(header.peerUsername)
            }
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable(onClick = onHeaderClick),
            contentAlignment = Alignment.Center,
        ) {
            when {
                header.isNotes -> {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ChatAccentColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(kind = AppIconKind.Notes, tint = ChatAccentColor, size = 20.dp)
                    }
                }

                header.isGroup && header.groupAvatar.isBlank() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(palette.subtleSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(kind = AppIconKind.Community, tint = palette.textMuted, size = 22.dp)
                    }
                }

                else -> UserAvatar(
                    avatar = if (header.isGroup) header.groupAvatar else header.peerAvatar,
                    userId = if (header.isGroup) header.conversationId else header.peerUserId,
                    username = if (header.isGroup) header.title else header.peerUsername,
                    size = 40.dp,
                    shape = CircleShape,
                    isService = !header.isGroup && header.isService,
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onHeaderClick),
        ) {
            when {
                header.isNotes -> Text(
                    text = stringResource(R.string.messages_notes_title),
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                header.isGroup || !header.isSubscribed -> Text(
                    text = if (header.isGroup) {
                        header.title.ifBlank { stringResource(R.string.messages_group_no_title) }
                    } else {
                        header.peerUsername
                    },
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                else -> ProfileName(
                    username = header.peerUsername,
                    nameColor = header.nameColor,
                    nameAnimation = header.nameAnimation,
                    fontSize = 16.sp,
                )
            }
            when {
                header.isNotes -> Text(
                    text = stringResource(R.string.messages_notes_hint),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                header.isGroup -> GroupStatusLine(header = header)
                header.isService -> Unit
                else -> ChatStatusLine(header = header, palette = palette)
            }
        }

        if (header.isGroup) {
            Box {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (menuOpen) {
                                palette.barBorder.copy(alpha = 0.35f)
                            } else {
                                Color.Transparent
                            },
                        )
                        .clickable { menuOpen = true },
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        kind = AppIconKind.More,
                        tint = palette.textPrimary,
                        size = 18.dp,
                        contentDescription = stringResource(R.string.messages_group_actions),
                    )
                }
                GroupContextMenu(
                    expanded = menuOpen,
                    isOwner = header.isGroupOwner,
                    palette = palette,
                    onDismiss = { menuOpen = false },
                    onEdit = onEditGroup,
                    onInvite = onInviteGroup,
                    onLeave = onLeaveGroup,
                    onDelete = onDeleteGroup,
                )
            }
        } else {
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
}

@Composable
private fun ScheduledViewHeader(
    header: ChatHeaderUi?,
    count: Int,
    palette: NavigationPalette,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(ChatHeaderHeight)
            .padding(horizontal = ChatHeaderSidePadding),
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
        Spacer(modifier = Modifier.width(8.dp))
        if (header?.isNotes == true) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ChatAccentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(kind = AppIconKind.Notes, tint = ChatAccentColor, size = 20.dp)
            }
        } else {
            UserAvatar(
                avatar = if (header?.isGroup == true) header.groupAvatar else header?.peerAvatar.orEmpty(),
                userId = if (header?.isGroup == true) header.conversationId else header?.peerUserId.orEmpty(),
                username = header?.peerUsername.orEmpty(),
                size = 40.dp,
                shape = CircleShape,
                isService = header != null && !header.isGroup && header.isService,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.messages_scheduled_title),
            color = palette.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.subtleSurface)
                .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = count.toString(),
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun GroupStatusLine(header: ChatHeaderUi) {
    val active = header.onlineCount > 0
    val color = if (active) ChatAccentColor else ChatMutedColor
    val typing = header.typing
    val text = when {
        header.recording -> stringResource(R.string.messages_recording_many)
        typing -> groupTypingLabel(header.typingUsers, header.typingUserCount)
        active -> stringResource(R.string.messages_group_online_count, header.onlineCount)
        else -> stringResource(R.string.messages_group_inactive)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (typing && !header.recording) {
            GroupTypingStatusAvatars(
                users = header.typingUsers,
                count = header.typingUserCount,
                size = GroupTypingAvatarSize,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (typing || header.recording) ChatAccentColor else color),
            )
        }
        Text(
            text = text,
            color = if (typing || header.recording) ChatAccentColor else color,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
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
        header.recording -> {
            text = stringResource(R.string.messages_recording_status)
            color = ChatAccentColor
        }

        header.typing -> {
            text = stringResource(R.string.messages_typing)
            color = ChatAccentColor
        }

        header.aiThinking -> {
            text = stringResource(R.string.messages_ai_thinking)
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

        header.online && header.away -> {
            text = stringResource(R.string.messages_away)
            color = ChatAwayColor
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
    val isMobile = device.trim().equals("mobile", ignoreCase = true)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (header.recording) {
            AppIcon(kind = AppIconKind.Microphone, tint = color, size = 11.dp)
        } else if (isMobile) {
            AppIcon(
                kind = AppIconKind.Phone,
                tint = color,
                size = 12.dp,
                aspectRatio = PhoneIconAspectRatio,
            )
        } else {
            PresenceDot(color = color, pulsing = header.online)
        }
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
            .height(ChatHeaderHeight)
            .padding(horizontal = ChatHeaderSidePadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
            kind = AppIconKind.Pencil,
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
            .size(40.dp)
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
    current: ChatMessageUi,
    index: Int,
    emojiUrls: Map<String, String>,
    palette: NavigationPalette,
    onJump: () -> Unit,
    onUnpin: () -> Unit,
) {
    val progress = ((index + 1).toFloat() / pinned.size.coerceAtLeast(1))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.subtleSurface.copy(alpha = 0.94f))
            .border(1.dp, palette.barBorder.copy(alpha = 0.5f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .height(2.dp)
                .background(ChatAccentColor),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                    text = when {
                        current.isOwn -> stringResource(R.string.messages_you)
                        current.senderUsername.isNotBlank() -> current.senderUsername
                        else -> stringResource(R.string.messages_pinned_title)
                    },
                    color = palette.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                val previewSource = when {
                    current.text.isNotBlank() -> current.text
                    current.attachments.isNotEmpty() -> {
                        val first = current.attachments.first()
                        if (first.kind == AttachmentKind.Image) {
                            stringResource(R.string.messages_image_placeholder)
                        } else {
                            first.name.ifBlank { stringResource(R.string.messages_document_attachment) }
                        }
                    }

                    else -> stringResource(R.string.messages_pinned_title)
                }
                EmojiRichText(
                    text = previewSource,
                    emojiUrls = emojiUrls,
                    style = TextStyle(
                        color = palette.textPrimary.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    emojiSize = 14.sp,
                )
            }
            if (pinned.size > 1) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ChatAccentColor.copy(alpha = 0.15f))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = "${index + 1}/${pinned.size}",
                        color = ChatAccentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onUnpin),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(kind = AppIconKind.Cross, tint = palette.textMuted, size = 13.dp)
            }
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
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            color = palette.textPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.subtleSurface)
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun TypingIndicator(
    palette: NavigationPalette,
    isGroup: Boolean,
    typingUsers: List<TypingUserUi>,
    typingUserCount: Int,
) {
    val transition = rememberInfiniteTransition(label = "typing")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (isGroup) {
            val singleUser = if (typingUserCount == 1) typingUsers.firstOrNull() else null
            if (singleUser != null) {
                UserAvatar(
                    avatar = singleUser.avatar,
                    userId = singleUser.userId,
                    username = singleUser.username,
                    size = TypingIndicatorAvatarSize,
                    isSubscribed = singleUser.isSubscribed,
                    showSubscriptionBadge = false,
                    shape = CircleShape,
                )
            } else {
                GroupNoAvatar(size = TypingIndicatorAvatarSize)
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp))
                .background(palette.subtleSurface)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { index ->
                val alpha by transition.animateFloat(
                    initialValue = 0.3f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 600, delayMillis = index * 150),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "typing-dot-$index",
                )
                val offset by transition.animateFloat(
                    initialValue = 0f,
                    targetValue = -3f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 600, delayMillis = index * 150),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "typing-offset-$index",
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .graphicsLayer { translationY = offset }
                        .clip(CircleShape)
                        .background(palette.textPrimary.copy(alpha = alpha)),
                )
            }
        }
    }
}

@Composable
private fun UploadingSkeletonBubble(batch: UploadingBatch, palette: NavigationPalette) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        batch.kinds.forEach { kind ->
            when (kind) {
                AttachmentKind.Image -> SkeletonBlock(
                    height = 120.dp,
                    width = 160.dp,
                    shape = RoundedCornerShape(10.dp),
                )

                AttachmentKind.Audio -> SkeletonBlock(
                    height = 64.dp,
                    width = 220.dp,
                    shape = RoundedCornerShape(12.dp),
                )

                AttachmentKind.Video -> SkeletonBlock(
                    height = 110.dp,
                    width = 200.dp,
                    shape = RoundedCornerShape(12.dp),
                )

                AttachmentKind.Document -> SkeletonBlock(
                    height = 52.dp,
                    width = 200.dp,
                    shape = RoundedCornerShape(12.dp),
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
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            SkeletonBlock(height = 22.dp, width = 96.dp, shape = CircleShape)
        }
        repeat(SkeletonBubbles) { index ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (index % 2 == 0) Arrangement.Start else Arrangement.End,
            ) {
                when (index % 3) {
                    0 -> SkeletonBlock(height = 54.dp, width = 190.dp, shape = RoundedCornerShape(16.dp))
                    1 -> SkeletonBlock(height = 140.dp, width = 190.dp, shape = RoundedCornerShape(10.dp))
                    else -> SkeletonBlock(height = 46.dp, width = 170.dp, shape = RoundedCornerShape(16.dp))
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
    ModalSheet(
        onDismissRequest = onDismiss,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModalSheetTitle(text = title)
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

@Composable
private fun ForwardDialog(
    uiState: ChatUiState,
    palette: NavigationPalette,
    onForward: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(uiState.forwardTargets, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) uiState.forwardTargets
        else uiState.forwardTargets.filter { target ->
            target.peerUsername.lowercase().contains(q)
        }
    }
    ModalSheet(
        onDismissRequest = onDismiss,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModalSheetTitle(text = stringResource(R.string.messages_forward_title))
        Text(
            text = stringResource(R.string.messages_forward_hint),
                color = palette.textMuted,
                fontSize = 12.sp,
            )
            if (uiState.forwardCount > 1) {
                Text(
                    text = stringResource(R.string.messages_forward_count, uiState.forwardCount),
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            SimpleInputField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.messages_forward_search),
                palette = palette,
            )

            if (filtered.isEmpty()) {
                Text(
                    text = stringResource(R.string.messages_forward_empty),
                    color = palette.textMuted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(filtered, key = { it.id }) { target ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !uiState.isForwarding) {
                                    onForward(target.id)
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (target.isNotes) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(ChatAccentColor.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AppIcon(kind = AppIconKind.Notes, tint = ChatAccentColor, size = 20.dp)
                                }
                            } else {
                                UserAvatar(
                                    avatar = target.peerAvatar,
                                    userId = target.peerUserId,
                                    username = target.peerUsername,
                                    size = 40.dp,
                                    shape = CircleShape,
                                    isService = target.isService,
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = when {
                                    target.isNotes -> stringResource(R.string.messages_forward_notes)
                                    target.isGroup -> target.peerUsername.ifBlank {
                                        stringResource(R.string.messages_group_no_title)
                                    }

                                    else -> target.peerUsername
                                },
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

@Composable
private fun ScheduleMessageDialog(
    palette: NavigationPalette,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val initial = remember {
        Calendar.getInstance().apply { add(Calendar.MINUTE, 5) }
    }
    var millis by remember { mutableLongStateOf(initial.timeInMillis) }
    val formatter = remember { DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm") }
    val tooSoon = millis <= System.currentTimeMillis() + 60_000L
    ModalSheet(
        onDismissRequest = onDismiss,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModalSheetTitle(text = stringResource(R.string.messages_scheduled_schedule_title))
        Text(
            text = stringResource(R.string.messages_scheduled_hint),
                color = palette.textMuted,
                fontSize = 12.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = {
                        val calendar = Calendar.getInstance().apply { timeInMillis = millis }
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                calendar.set(Calendar.YEAR, year)
                                calendar.set(Calendar.MONTH, month)
                                calendar.set(Calendar.DAY_OF_MONTH, day)
                                millis = calendar.timeInMillis
                            },
                            calendar.get(Calendar.YEAR),
                            calendar.get(Calendar.MONTH),
                            calendar.get(Calendar.DAY_OF_MONTH),
                        ).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = palette.subtleSurface,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = formatter.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())),
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    )
                }
                Surface(
                    onClick = {
                        val calendar = Calendar.getInstance().apply { timeInMillis = millis }
                        TimePickerDialog(
                            context,
                            { _, hour, minute ->
                                calendar.set(Calendar.HOUR_OF_DAY, hour)
                                calendar.set(Calendar.MINUTE, minute)
                                calendar.set(Calendar.SECOND, 0)
                                millis = calendar.timeInMillis
                            },
                            calendar.get(Calendar.HOUR_OF_DAY),
                            calendar.get(Calendar.MINUTE),
                            true,
                        ).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = palette.subtleSurface,
                ) {
                    Text(
                        text = "🕒",
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            if (tooSoon) {
                Text(
                    text = stringResource(R.string.messages_scheduled_time_invalid),
                    color = ChatDangerColor,
                    fontSize = 12.sp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.messages_scheduled_cancel),
                        color = palette.textPrimary,
                    )
                }
                TextButton(
                    onClick = { onConfirm(millis) },
                    enabled = !tooSoon,
                ) {
                    Text(
                        text = stringResource(R.string.messages_scheduled_confirm),
                        color = if (tooSoon) palette.textMuted else ChatAccentColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
    }
}

@Composable
private fun SimpleInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    palette: NavigationPalette,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.subtleSurface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, color = palette.textMuted, fontSize = 14.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.sp),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(palette.textPrimary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun GroupInfoDialog(
    header: ChatHeaderUi,
    members: List<GroupMemberUi>,
    palette: NavigationPalette,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onLeave: () -> Unit,
    onRemoveMember: (String) -> Unit,
) {
    var removeTarget by remember { mutableStateOf<GroupMemberUi?>(null) }
    ModalSheet(
        onDismissRequest = onDismiss,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModalSheetTitle(text = stringResource(R.string.messages_group_info_title))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            UserAvatar(
                avatar = header.groupAvatar,
                    userId = header.conversationId,
                    username = header.title,
                    size = 56.dp,
                    shape = CircleShape,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = header.title.ifBlank { stringResource(R.string.messages_group_no_title) },
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = header.groupDescription.ifBlank {
                            stringResource(R.string.messages_group_no_description)
                        },
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            R.string.messages_group_member_count,
                            if (members.isNotEmpty()) members.size else header.memberCount,
                        ),
                        color = palette.textMuted,
                        fontSize = 11.sp,
                    )
                }
            }
            Text(
                text = stringResource(R.string.messages_group_members),
                color = palette.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(members, key = { it.userId }) { member ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        UserAvatar(
                            avatar = member.avatar,
                            userId = member.userId,
                            username = member.username,
                            size = 36.dp,
                            shape = CircleShape,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (member.isSubscribed) {
                                    ProfileName(
                                        username = member.username,
                                        nameColor = member.nameColor,
                                        nameAnimation = member.nameAnimation,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                } else {
                                    Text(
                                        text = member.username,
                                        color = palette.textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (member.isYou) {
                                    Text(
                                        text = stringResource(R.string.messages_group_you),
                                        color = palette.textMuted,
                                        fontSize = 10.sp,
                                    )
                                }
                                if (member.isOwner) {
                                    AppIcon(kind = AppIconKind.Crown, tint = ChatPendingColor, size = 13.dp)
                                }
                            }
                        }
                        if (header.isGroupOwner && !member.isOwner && !busy) {
                            AppIcon(
                                kind = AppIconKind.Trashbin,
                                tint = ChatDangerColor,
                                size = 16.dp,
                                modifier = Modifier.clickable { removeTarget = member },
                            )
                        }
                    }
                }
            }
            if (error != null) {
                Text(
                    text = stringResource(R.string.messages_group_update_failed),
                    color = ChatDangerColor,
                    fontSize = 12.sp,
                )
            }
            if (!header.isGroupOwner) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GroupLeaveAction(
                        label = stringResource(R.string.messages_group_leave),
                        palette = palette,
                        enabled = !busy,
                        onClick = onLeave,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text(text = stringResource(R.string.messages_cancel), color = palette.textMuted)
            }
    }
    removeTarget?.let { member ->
        RemoveMemberDialog(
            member = member,
            palette = palette,
            busy = busy,
            onConfirm = {
                removeTarget = null
                onRemoveMember(member.userId)
            },
            onDismiss = { removeTarget = null },
        )
    }
}

@Composable
private fun GroupLeaveAction(
    label: String,
    palette: NavigationPalette,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = palette.subtleSurface,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = ChatDangerColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RemoveMemberDialog(
    member: GroupMemberUi,
    palette: NavigationPalette,
    busy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalSheet(
        onDismissRequest = onDismiss,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModalSheetTitle(text = stringResource(R.string.messages_group_remove_title))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            UserAvatar(
                avatar = member.avatar,
                userId = member.userId,
                username = member.username,
                size = RemoveMemberAvatarSize,
                isSubscribed = member.isSubscribed,
                showSubscriptionBadge = false,
                shape = CircleShape,
            )
            val hasNameStyle = member.isSubscribed ||
                member.nameColor.isNotBlank() ||
                member.nameAnimation.isNotBlank()
            if (hasNameStyle) {
                ProfileName(
                    username = member.username,
                    nameColor = member.nameColor,
                    nameAnimation = member.nameAnimation,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f, fill = false),
                )
            } else {
                Text(
                    text = member.username,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
        Text(
            text = stringResource(R.string.messages_group_remove_hint_plain),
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
            TextButton(onClick = onConfirm, enabled = !busy) {
                Text(
                    text = stringResource(R.string.messages_group_remove_confirm),
                    color = ChatDangerColor,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun GroupEditDialog(
    header: ChatHeaderUi,
    palette: NavigationPalette,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (String, String, String?) -> Unit,
) {
    var title by remember { mutableStateOf(header.title) }
    var description by remember { mutableStateOf(header.groupDescription) }
    var avatarUri by remember { mutableStateOf<String?>(null) }
    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) avatarUri = uri.toString() }
    ModalSheet(
        onDismissRequest = onDismiss,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModalSheetTitle(text = stringResource(R.string.messages_group_edit_title))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(palette.subtleSurface)
                        .clickable(enabled = !busy) {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val uri = avatarUri
                    if (uri != null) {
                        LocalImage(
                            uri = uri,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            shape = CircleShape,
                            contentScale = ContentScale.Crop,
                        )
                    } else if (header.groupAvatar.isNotBlank()) {
                        UserAvatar(
                            avatar = header.groupAvatar,
                            userId = header.conversationId,
                            username = header.title,
                            size = 64.dp,
                            shape = CircleShape,
                        )
                    } else {
                        AppIcon(kind = AppIconKind.GroupAdd, tint = palette.textPrimary, size = 26.dp)
                    }
                }
                Text(
                    text = stringResource(R.string.messages_group_avatar_pick),
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(enabled = !busy) {
                        avatarPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                )
            }
            Text(
                text = stringResource(R.string.messages_group_title_label),
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            SimpleInputField(
                value = title,
                onValueChange = { title = it.take(100) },
                placeholder = stringResource(R.string.messages_group_title_placeholder),
                palette = palette,
            )
            Text(
                text = stringResource(R.string.messages_group_description_label),
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            SimpleInputField(
                value = description,
                onValueChange = { description = it.take(1000) },
                placeholder = stringResource(R.string.messages_group_description_placeholder),
                palette = palette,
                singleLine = false,
            )
            if (error != null) {
                Text(
                    text = stringResource(R.string.messages_group_update_failed),
                    color = ChatDangerColor,
                    fontSize = 12.sp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss, enabled = !busy) {
                    Text(text = stringResource(R.string.messages_group_cancel), color = palette.textMuted)
                }
                TextButton(
                    onClick = { onSave(title, description, avatarUri) },
                    enabled = !busy && title.trim().isNotEmpty(),
                ) {
                    Text(
                        text = if (busy) "…" else stringResource(R.string.messages_group_save),
                        color = ChatAccentColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
    }
}

@Composable
private fun GroupInviteDialog(
    uiState: ChatUiState,
    palette: NavigationPalette,
    onSearch: (String) -> Unit,
    onLoadMore: (String) -> Unit,
    onToggle: (String) -> Unit,
    onInvite: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    LaunchedEffect(query) {
        delay(250)
        onSearch(query)
    }
    val listState = rememberLazyListState()
    LaunchedEffect(listState, uiState.memberCandidates.size, uiState.memberCandidatesHasMore) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { last ->
                if (last >= uiState.memberCandidates.lastIndex - 2 &&
                    uiState.memberCandidatesHasMore && !uiState.memberCandidatesLoading
                ) {
                    onLoadMore(query)
                }
            }
    }
    ModalSheet(
        onDismissRequest = onDismiss,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModalSheetTitle(text = stringResource(R.string.messages_group_invite_title))
        SimpleInputField(
            value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.messages_group_search_placeholder),
                palette = palette,
            )
            Text(
                text = stringResource(R.string.messages_group_selected_count, uiState.selectedMemberIds.size),
                color = palette.textPrimary,
                fontSize = 12.sp,
            )
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (uiState.memberCandidates.isEmpty() && uiState.memberCandidatesLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = palette.textPrimary,
                            )
                        }
                    }
                } else if (uiState.memberCandidates.isEmpty() && !uiState.memberCandidatesLoading) {
                    item {
                        Text(
                            text = stringResource(R.string.messages_group_empty),
                            color = palette.textMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
                items(uiState.memberCandidates, key = { it.id }) { candidate ->
                    val selected = candidate.id in uiState.selectedMemberIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) palette.subtleSurface else Color.Transparent)
                            .clickable(enabled = candidate.canAdd) { onToggle(candidate.id) }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                            .graphicsLayer { alpha = if (candidate.canAdd) 1f else 0.5f },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        UserAvatar(
                            avatar = candidate.avatar,
                            userId = candidate.id,
                            username = candidate.username,
                            size = 38.dp,
                            shape = CircleShape,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = candidate.username,
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (!candidate.canAdd) {
                                    stringResource(R.string.messages_group_no_key)
                                } else {
                                    candidate.bio
                                },
                                color = palette.textMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            AppIcon(kind = AppIconKind.Check, tint = ChatAccentColor, size = 16.dp)
                        }
                    }
                }
                if (uiState.memberCandidatesLoading && uiState.memberCandidates.isNotEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = palette.textMuted,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss, enabled = !uiState.groupBusy) {
                    Text(text = stringResource(R.string.messages_group_cancel), color = palette.textMuted)
                }
                TextButton(
                    onClick = onInvite,
                    enabled = uiState.selectedMemberIds.isNotEmpty() && !uiState.groupBusy,
                ) {
                    Text(
                        text = stringResource(R.string.messages_group_invite),
                        color = ChatAccentColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
    }
}

private data class OpenedImage(
    val messageId: String,
    val images: List<ChatAttachmentUi>,
    val initialIndex: Int,
)

private data class OpenedVideo(
    val messageId: String,
    val attachment: ChatAttachmentUi,
)

private val ChatAccentColor = Color(0xFF0EA800)
private val ChatAwayColor = Color(0xFFEAB308)

private fun openFileAttachment(context: Context, file: LoadedFile) {
    runCatching {
        val resolver = context.contentResolver
        val mime = file.mime.ifBlank { "application/octet-stream" }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, file.name.ifBlank { "attachment" })
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
        resolver.openOutputStream(uri)?.use { stream -> stream.write(file.bytes) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

private fun openExternalLink(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun isDirectContactLink(url: String): Boolean =
    url.startsWith("tel:", ignoreCase = true) || url.startsWith("mailto:", ignoreCase = true)

private val ChatPendingColor = Color(0xFFF59E0B)
private val GroupTypingAvatarSize = 16.dp
private val TypingIndicatorAvatarSize = 28.dp
private val RemoveMemberAvatarSize = 36.dp
private val ScheduledMenuButtonSize = 36.dp
private val ChatHeaderHeight = 56.dp
private val ChatHeaderSidePadding = 8.dp
private const val HeaderAnimationMillis = 200
private const val HeaderExitMillis = 150
private const val AudioPlayerBarAnimationMillis = 220
private const val AudioPlayerBarExitMillis = 160
private const val HistoryFadeMillis = 320
private val ChatDangerColor = Color(0xFFEF4444)
private val ChatAcceptColor = Color(0xFF059669)
private val ChatMutedColor = Color(0xFF9CA3AF)
private const val SkeletonBubbles = 7
private const val ReadDwellMillis = 400L
private const val MessageScrollAttempts = 30
private const val MessageScrollRetryMillis = 16L
private const val ScrollBottomRatio = 0.1f
private const val LoadOlderPrefetch = 3
