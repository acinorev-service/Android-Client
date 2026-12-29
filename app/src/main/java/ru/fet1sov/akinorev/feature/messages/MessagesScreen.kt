package ru.fet1sov.akinorev.feature.messages

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.ConversationBlockState
import ru.fet1sov.akinorev.ui.components.EmojiRichText
import ru.fet1sov.akinorev.ui.components.LocalImage
import ru.fet1sov.akinorev.ui.components.ModalSheet
import ru.fet1sov.akinorev.ui.components.ModalSheetTitle
import ru.fet1sov.akinorev.ui.components.PresenceDot
import ru.fet1sov.akinorev.ui.components.ProfileName
import ru.fet1sov.akinorev.ui.components.SkeletonBlock
import ru.fet1sov.akinorev.ui.components.UserAvatar
import ru.fet1sov.akinorev.ui.format.chatDateLabel
import ru.fet1sov.akinorev.ui.format.conversationTimeLabel
import ru.fet1sov.akinorev.ui.format.formatClock
import ru.fet1sov.akinorev.ui.format.lastSeenText
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.icons.PhoneIconAspectRatio
import ru.fet1sov.akinorev.ui.navigation.NavigationBarContentPadding
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun MessagesScreen(
    onOpenConversation: (String) -> Unit,
    modifier: Modifier = Modifier,
    messagesViewModel: MessagesViewModel = viewModel(factory = MessagesViewModel.Factory),
) {
    val uiState by messagesViewModel.uiState.collectAsStateWithLifecycle()
    val palette = navigationPalette()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        messagesViewModel.effects.collect { effect ->
            when (effect) {
                is MessagesEffect.OpenConversation -> onOpenConversation(effect.conversationId)
                is MessagesEffect.Toast -> {
                    val message = when (effect.kind) {
                        MessagesToastKind.GroupCreated -> context.getString(R.string.messages_group_created_toast)
                        MessagesToastKind.GroupCreateFailed ->
                            context.getString(R.string.messages_group_create_failed)
                        MessagesToastKind.GroupKeyMissing ->
                            context.getString(R.string.messages_group_member_key_missing)
                        MessagesToastKind.NotesFailed -> context.getString(R.string.messages_error_generic)
                        MessagesToastKind.RequestFailed -> context.getString(R.string.messages_error_user_not_found)
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val pagerState = rememberPagerState(initialPage = uiState.panel.ordinal, pageCount = { 2 })
    val selectionMode = uiState.selectedConversationIds.isNotEmpty()
    LaunchedEffect(uiState.panel) {
        val target = uiState.panel.ordinal
        if (pagerState.currentPage != target) pagerState.animateScrollToPage(target)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val panel = if (page == 0) MessagesPanel.Chats else MessagesPanel.Requests
            if (messagesViewModel.uiState.value.panel != panel) {
                messagesViewModel.selectPanel(panel)
            }
        }
    }

    val today = remember { LocalDate.now() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screen),
    ) {
        AnimatedContentHeader(
            selectionMode = selectionMode,
            selectedCount = uiState.selectedConversationIds.size,
            allSelectedPinned = uiState.chats
                .filter { it.id in uiState.selectedConversationIds }
                .let { list -> list.isNotEmpty() && list.all { it.isPinned } },
            isSearchOpen = uiState.isSearchOpen,
            palette = palette,
            onCancelSelection = messagesViewModel::clearConversationSelection,
            onTogglePinSelected = messagesViewModel::togglePinSelected,
            onDeleteSelected = messagesViewModel::requestDeleteSelected,
            onToggleSearch = messagesViewModel::toggleSearch,
            onOpenNotes = messagesViewModel::openNotes,
            onOpenGroupCreate = messagesViewModel::openGroupCreate,
            onOpenRequest = messagesViewModel::openRequestDialog,
        )

        AnimatedVisibility(
            visible = uiState.isSearchOpen && !selectionMode,
            enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { -it / 4 },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { -it / 4 },
        ) {
            SearchField(
                value = uiState.searchQuery,
                palette = palette,
                onValueChange = messagesViewModel::updateSearchQuery,
                onClear = messagesViewModel::clearSearch,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }

        if (uiState.panel == MessagesPanel.Chats) {
            TabSwitcher(
                selected = MessagesPanel.Chats,
                incomingRequests = uiState.incomingRequests,
                palette = palette,
                onSelect = messagesViewModel::selectPanel,
            )
        } else {
            TabSwitcher(
                selected = MessagesPanel.Requests,
                incomingRequests = uiState.incomingRequests,
                palette = palette,
                onSelect = messagesViewModel::selectPanel,
            )
        }

        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !selectionMode,
            modifier = Modifier.weight(1f),
        ) { page ->
            if (page == 0) {
                ChatsPage(
                    uiState = uiState,
                    palette = palette,
                    today = today,
                    selectionMode = selectionMode,
                    onOpenConversation = onOpenConversation,
                    onLongPress = { id ->
                        messagesViewModel.toggleConversationSelection(id)
                    },
                    onClickChat = { id ->
                        if (selectionMode) messagesViewModel.toggleConversationSelection(id)
                        else onOpenConversation(id)
                    },
                    onOpenUser = messagesViewModel::openUserFromSearch,
                    onShowMoreUsers = messagesViewModel::showMoreUsers,
                    onTogglePin = messagesViewModel::togglePin,
                    onMovePinned = messagesViewModel::setPinnedOrder,
                )
            } else {
                RequestsPage(
                    requests = uiState.requests,
                    query = uiState.searchQuery,
                    loading = uiState.isAuthPending ||
                        uiState.isInitialLoading ||
                        (uiState.isLoading && uiState.requests.isEmpty()),
                    palette = palette,
                    onOpen = onOpenConversation,
                    onAccept = messagesViewModel::acceptRequest,
                    onReject = messagesViewModel::rejectRequest,
                )
            }
        }
    }

    if (uiState.isRequestDialogOpen) {
        ChatRequestDialog(
            uiState = uiState,
            palette = palette,
            onUsernameChange = messagesViewModel::updateRequestUsername,
            onGreetingChange = messagesViewModel::updateRequestGreeting,
            onPickSuggestion = messagesViewModel::pickRequestSuggestion,
            onSubmit = messagesViewModel::submitRequest,
            onDismiss = messagesViewModel::closeRequestDialog,
        )
    }

    if (uiState.isDeleteDialogOpen) {
        val isNotes = uiState.deleteTargetIds.singleOrNull()
            ?.let { id -> uiState.chats.firstOrNull { it.id == id }?.isNotes == true } == true
        val multiple = uiState.deleteTargetIds.size > 1
        ConfirmDialog(
            title = when {
                multiple -> stringResource(R.string.messages_delete_selected_title)
                isNotes -> stringResource(R.string.messages_notes_clear_title)
                else -> stringResource(R.string.messages_delete_conversation_title)
            },
            text = when {
                multiple -> stringResource(R.string.messages_delete_selected_hint, uiState.deleteTargetIds.size)
                isNotes -> stringResource(R.string.messages_notes_clear_hint)
                else -> stringResource(R.string.messages_delete_conversation_hint)
            },
            confirmLabel = when {
                multiple -> stringResource(R.string.messages_delete)
                isNotes -> stringResource(R.string.messages_notes_clear_confirm)
                else -> stringResource(R.string.messages_delete)
            },
            palette = palette,
            onConfirm = messagesViewModel::confirmDeleteConversation,
            onDismiss = messagesViewModel::dismissDeleteConversation,
        )
    }

    if (uiState.isGroupCreateOpen) {
        GroupCreateDialog(
            state = uiState.groupCreate,
            palette = palette,
            onTitleChange = messagesViewModel::updateGroupTitle,
            onDescriptionChange = messagesViewModel::updateGroupDescription,
            onAvatarPicked = messagesViewModel::setGroupAvatarUri,
            onNext = messagesViewModel::groupNextStep,
            onBack = messagesViewModel::groupPrevStep,
            onSearchChange = messagesViewModel::updateGroupSearch,
            onToggleCandidate = messagesViewModel::toggleGroupCandidate,
            onLoadMore = messagesViewModel::loadMoreGroupCandidates,
            onCreate = messagesViewModel::createGroup,
            onDismiss = messagesViewModel::closeGroupCreate,
        )
    }
}

@Composable
private fun AnimatedContentHeader(
    selectionMode: Boolean,
    selectedCount: Int,
    allSelectedPinned: Boolean,
    isSearchOpen: Boolean,
    palette: NavigationPalette,
    onCancelSelection: () -> Unit,
    onTogglePinSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onToggleSearch: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenGroupCreate: () -> Unit,
    onOpenRequest: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selectionMode) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onCancelSelection),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(kind = AppIconKind.Cross, tint = palette.textPrimary, size = 18.dp)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${stringResource(R.string.messages_selected)}: $selectedCount",
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f),
            )
            HeaderAction(
                kind = AppIconKind.Pin,
                palette = palette,
                onClick = onTogglePinSelected,
            )
            Spacer(modifier = Modifier.width(6.dp))
            HeaderAction(
                kind = AppIconKind.Trashbin,
                palette = palette,
                tint = DeleteColor,
                onClick = onDeleteSelected,
            )
        } else {
            Text(
                text = stringResource(R.string.messages_title),
                color = palette.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f),
            )
            HeaderAction(
                kind = AppIconKind.Search,
                palette = palette,
                active = isSearchOpen,
                onClick = onToggleSearch,
            )
            Spacer(modifier = Modifier.width(6.dp))
            HeaderAction(
                kind = AppIconKind.Notes,
                palette = palette,
                onClick = onOpenNotes,
            )
            Spacer(modifier = Modifier.width(6.dp))
            HeaderAction(
                kind = AppIconKind.GroupAdd,
                palette = palette,
                onClick = onOpenGroupCreate,
            )
            Spacer(modifier = Modifier.width(6.dp))
            HeaderAction(
                kind = AppIconKind.Plus,
                palette = palette,
                onClick = onOpenRequest,
            )
        }
    }
}

@Composable
private fun HeaderAction(
    kind: AppIconKind,
    palette: NavigationPalette,
    active: Boolean = false,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (active) palette.textPrimary else palette.subtleSurface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            kind = kind,
            tint = when {
                active -> palette.bar
                else -> tint ?: palette.textPrimary
            },
            size = 18.dp,
        )
    }
}

@Composable
private fun SearchField(
    value: String,
    palette: NavigationPalette,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.subtleSurface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppIcon(kind = AppIconKind.Search, tint = palette.textMuted, size = 16.dp)
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = stringResource(R.string.messages_search_placeholder),
                    color = palette.textMuted,
                    fontSize = 14.sp,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(palette.textPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        }
        if (value.isNotEmpty()) {
            AppIcon(
                kind = AppIconKind.Cross,
                tint = palette.textMuted,
                size = 14.dp,
                modifier = Modifier.clickable(onClick = onClear),
            )
        }
    }
}

@Composable
private fun TabSwitcher(
    selected: MessagesPanel,
    incomingRequests: Int,
    palette: NavigationPalette,
    onSelect: (MessagesPanel) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TabButton(
            label = stringResource(R.string.messages_chats),
            selected = selected == MessagesPanel.Chats,
            badge = 0,
            palette = palette,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(MessagesPanel.Chats) },
        )
        TabButton(
            label = stringResource(R.string.messages_requests),
            selected = selected == MessagesPanel.Requests,
            badge = incomingRequests,
            palette = palette,
            modifier = Modifier.weight(1f),
            onClick = { onSelect(MessagesPanel.Requests) },
        )
    }
}

@Composable
private fun TabButton(
    label: String,
    selected: Boolean,
    badge: Int,
    palette: NavigationPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) palette.textPrimary else palette.subtleSurface)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = if (selected) palette.bar else palette.textMuted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        if (badge > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) palette.bar else ChatBadgeColor)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                Text(
                    text = badge.toString(),
                    color = if (selected) palette.textPrimary else Color.White,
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
    today: LocalDate,
    selectionMode: Boolean,
    onOpenConversation: (String) -> Unit,
    onLongPress: (String) -> Unit,
    onClickChat: (String) -> Unit,
    onOpenUser: (UserSearchResultUi) -> Unit,
    onShowMoreUsers: () -> Unit,
    onTogglePin: (String) -> Unit,
    onMovePinned: (List<String>) -> Unit,
) {
    val query = uiState.searchQuery.trim().lowercase()
    val filteredChats = remember(uiState.chats, query) {
        if (query.isEmpty()) uiState.chats
        else uiState.chats.filter { chat ->
            chat.peerUsername.lowercase().contains(query) ||
                chat.title.lowercase().contains(query) ||
                (chat.isNotes && "notes".contains(query)) ||
                (chat.isNotes && "заметки".contains(query))
        }
    }
    val globalUsers = uiState.userSearchResults
    val showSearchSection = query.isNotEmpty() && uiState.panel == MessagesPanel.Chats

    if (uiState.isAuthPending ||
        uiState.isInitialLoading ||
        (uiState.isLoading && uiState.chats.isEmpty())
    ) {
        ChatListSkeleton(palette)
        return
    }

    if (uiState.chats.isEmpty() && !showSearchSection) {
        EmptyState(
            title = stringResource(R.string.messages_empty),
            hint = stringResource(R.string.messages_empty_hint),
            palette = palette,
        )
        return
    }

    val listState = rememberLazyListState()
    val ps = rememberLazyListState()
    val density = LocalDensity.current
    val rowHeightPx = with(density) { ChatRowHeight.toPx() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val pinnedIds = remember(uiState.chats) { uiState.chats.filter { it.isPinned }.map { it.id } }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = NavigationBarContentPadding),
    ) {
        if (showSearchSection) {
            item(key = "search-header") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.messages_search_people),
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
            }
            if (uiState.usersSearchLoading && globalUsers.isEmpty()) {
                item(key = "search-loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = palette.textMuted,
                        )
                        Text(
                            text = stringResource(R.string.messages_search_loading),
                            color = palette.textMuted,
                            fontSize = 13.sp,
                        )
                    }
                }
            } else {
                val visibleUsers = if (uiState.usersSearchExpanded) globalUsers else globalUsers.take(3)
                items(visibleUsers, key = { "user-${it.id}-${it.username}" }) { user ->
                    CustomerResultRow(
                        user = user,
                        palette = palette,
                        onClick = { onOpenUser(user) },
                    )
                }
                if (!uiState.usersSearchExpanded && globalUsers.size > 3) {
                    item(key = "search-more") {
                        Text(
                            text = stringResource(R.string.messages_search_show_more),
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onShowMoreUsers)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
                if (globalUsers.isEmpty() && !uiState.usersSearchLoading && filteredChats.isEmpty()) {
                    item(key = "search-empty") {
                        Text(
                            text = stringResource(R.string.messages_search_nothing_found),
                            color = palette.textMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }

        items(
            items = filteredChats,
            key = { it.id },
            contentType = { "chat-row" },
        ) { chat ->
            val isDragging = draggingId == chat.id
            ChatRow(
                chat = chat,
                palette = palette,
                today = today,
                selectionMode = selectionMode,
                selected = chat.id in uiState.selectedConversationIds,
                isDragging = isDragging,
                dragOffset = if (isDragging) dragOffset else 0f,
                onLongPress = { onLongPress(chat.id) },
                onClick = { onClickChat(chat.id) },
                onGripDragStart = {
                    draggingId = chat.id
                    dragOffset = 0f
                },
                onGripDrag = { delta ->
                    dragOffset += delta
                },
                onGripDragEnd = {
                    val id = draggingId
                    val offset = dragOffset
                    draggingId = null
                    dragOffset = 0f
                    if (id != null && pinnedIds.size > 1) {
                        val index = pinnedIds.indexOf(id)
                        if (index >= 0) {
                            val steps = (offset / rowHeightPx).roundToInt()
                            val target = (index + steps).coerceIn(0, pinnedIds.lastIndex)
                            if (target != index) {
                                val next = pinnedIds.toMutableList()
                                next.removeAt(index)
                                next.add(target, id)
                                onMovePinned(next)
                            }
                        }
                    }
                },
                onGripDragCancel = {
                    draggingId = null
                    dragOffset = 0f
                },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun CustomerResultRow(
    user: UserSearchResultUi,
    palette: NavigationPalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        UserAvatar(
            avatar = user.avatar,
            userId = user.id,
            username = user.username,
            size = 42.dp,
            shape = CircleShape,
            isService = user.isService,
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (user.isSubscribed) {
                    ProfileName(
                        username = user.username,
                        nameColor = user.nameColor,
                        nameAnimation = user.nameAnimation,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Text(
                        text = user.username,
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (user.isService) {
                    AppIcon(kind = AppIconKind.Wrench, tint = palette.textPrimary, size = 12.dp)
                }
            }
            if (user.bio.isNotBlank()) {
                Text(
                    text = user.bio,
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ChatRow(
    chat: ChatListUi,
    palette: NavigationPalette,
    today: LocalDate,
    selectionMode: Boolean,
    selected: Boolean,
    isDragging: Boolean,
    dragOffset: Float,
    onLongPress: () -> Unit,
    onClick: () -> Unit,
    onGripDragStart: () -> Unit,
    onGripDrag: (Float) -> Unit,
    onGripDragEnd: () -> Unit,
    onGripDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val displayTitle = when {
        chat.isNotes -> stringResource(R.string.messages_notes_title)
        chat.isGroup -> chat.title.ifBlank { stringResource(R.string.messages_group_no_title) }
        else -> chat.peerUsername
    }
    val preview = previewText(chat)
    val status = statusText(chat, palette)
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ChatRowHeight)
            .padding(horizontal = 6.dp)
            .graphicsLayer {
                translationY = dragOffset
                scaleX = if (isDragging) 1.02f else 1f
                scaleY = if (isDragging) 1.02f else 1f
                alpha = if (isDragging) 0.92f else 1f
            }
            .clip(shape)
            .background(
                when {
                    isDragging -> palette.subtleSurface
                    selected -> palette.subtleSurface
                    else -> Color.Transparent
                },
            )
            .combinedClickable(
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                },
                onClick = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(ChatRowAvatarSize),
            contentAlignment = Alignment.Center,
        ) {
            when {
                chat.isNotes -> Box(
                    modifier = Modifier
                        .size(ChatRowAvatarSize)
                        .clip(CircleShape)
                        .background(ChatAccentColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(kind = AppIconKind.Notes, tint = ChatAccentColor, size = 20.dp)
                }

                chat.isGroup && chat.groupAvatar.isBlank() -> Box(
                    modifier = Modifier
                        .size(ChatRowAvatarSize)
                        .clip(CircleShape)
                        .background(palette.subtleSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(kind = AppIconKind.Community, tint = palette.textMuted, size = 18.dp)
                }

                else -> UserAvatar(
                    avatar = if (chat.isGroup) chat.groupAvatar else chat.peerAvatar,
                    userId = if (chat.isGroup) chat.id else chat.peerUserId,
                    username = displayTitle,
                    size = ChatRowAvatarSize,
                    isSubscribed = chat.isSubscribed,
                    showSubscriptionBadge = false,
                    shape = CircleShape,
                    isService = !chat.isGroup && chat.isService,
                )
            }
            if (!chat.isNotes && !chat.isGroup && !chat.isService && chat.online) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(palette.screen),
                    contentAlignment = Alignment.Center,
                ) {
                    PresenceDot(
                        color = if (chat.away) AwayColor else OnlineColor,
                        pulsing = !chat.away,
                        size = 7.dp,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(lineHeight = TextUnit.Unspecified)) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when {
                            chat.isNotes -> Text(
                                text = displayTitle,
                                color = ChatAccentColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )

                            chat.isGroup || !chat.isSubscribed -> Text(
                                text = displayTitle,
                                color = palette.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )

                            else -> ProfileName(
                                username = displayTitle,
                                nameColor = chat.nameColor,
                                nameAnimation = chat.nameAnimation,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        if (chat.isGroup) {
                            Spacer(modifier = Modifier.width(4.dp))
                            AppIcon(kind = AppIconKind.Community, tint = palette.textMuted, size = 11.dp)
                        }
                        if (!chat.isGroup && !chat.isNotes && chat.isService) {
                            Spacer(modifier = Modifier.width(4.dp))
                            AppIcon(kind = AppIconKind.Wrench, tint = palette.textPrimary, size = 11.dp)
                        }
                        if (chat.isPinned) {
                            Spacer(modifier = Modifier.width(4.dp))
                            AppIcon(kind = AppIconKind.Pin, tint = palette.textMuted, size = 11.dp)
                        }
                    }
                    val timeLabel = if (chat.lastAtMillis != null) {
                        conversationTimeLabel(chat.lastAtMillis, today)
                    } else {
                        ""
                    }
                    if (timeLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = timeLabel,
                            color = if (chat.unread > 0) palette.textPrimary else palette.textMuted,
                            fontSize = 10.sp,
                            fontWeight = if (chat.unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
    
                Spacer(modifier = Modifier.height(1.dp))
    
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        when {
                            chat.recording || chat.groupRecording -> Text(
                                text = stringResource(
                                    if (chat.isGroup) R.string.messages_recording_many else R.string.messages_recording_status,
                                ),
                                color = ChatAccentColor,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
    
                            chat.typing || chat.groupTyping -> if (chat.isGroup) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    GroupTypingStatusAvatars(
                                        users = chat.typingUsers,
                                        count = chat.typingUserCount,
                                        size = GroupTypingStatusAvatarSize,
                                    )
                                    Text(
                                        text = groupTypingLabel(chat.typingUsers, chat.typingUserCount),
                                        color = ChatAccentColor,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.messages_typing),
                                    color = ChatAccentColor,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
    
                            chat.draft.isNotBlank() -> Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${stringResource(R.string.messages_draft)}: ",
                                    color = DraftColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                EmojiRichText(
                                    text = chat.draft,
                                    emojiUrls = chat.emojiUrls,
                                    style = TextStyle(color = DraftColor, fontSize = 12.sp),
                                    maxLines = 1,
                                    emojiSize = 14.sp,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                            }
    
                            preview.isNotBlank() -> Row(verticalAlignment = Alignment.CenterVertically) {
                                if (chat.previewFromMe) {
                                    Text(
                                        text = "${stringResource(R.string.messages_you)}: ",
                                        color = if (chat.unread > 0) palette.textPrimary else palette.textMuted,
                                        fontSize = 12.sp,
                                        fontWeight = if (chat.unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                }
                                EmojiRichText(
                                    text = preview,
                                    emojiUrls = chat.emojiUrls,
                                    style = TextStyle(
                                        color = if (chat.unread > 0) palette.textPrimary else palette.textMuted,
                                        fontSize = 12.sp,
                                        fontWeight = if (chat.unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    maxLines = 1,
                                    emojiSize = 14.sp,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                            }
    
                            chat.isNotes -> Text(
                                text = stringResource(R.string.messages_notes_hint),
                                color = palette.textMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
    
                            else -> Text(
                                text = stringResource(R.string.messages_no_messages),
                                color = palette.textMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
    
                    if (chat.isPinned && !selectionMode && !chat.isNotes) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .size(width = 20.dp, height = 28.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .pointerInput(chat.id, chat.isPinned) {
                                    detectDragGestures(
                                        onDragStart = { onGripDragStart() },
                                        onDragEnd = { onGripDragEnd() },
                                        onDragCancel = { onGripDragCancel() },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            onGripDrag(dragAmount.y)
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            GripDots(color = palette.textMuted)
                        }
                    }
    
                    if (selectionMode) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(if (selected) ChatAccentColor else Color.Transparent)
                                .border(2.dp, if (selected) ChatAccentColor else palette.textMuted, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                AppIcon(kind = AppIconKind.Check, tint = Color.White, size = 11.dp)
                            }
                        }
                    } else if (chat.unread > 0) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .defaultMinSizeBadge()
                                .clip(CircleShape)
                                .background(ChatAccentColor)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (chat.unread > 99) "99+" else chat.unread.toString(),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                if (status != null) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        if (status.showIcon) {
                            if (status.deviceMobile) {
                                AppIcon(
                                    kind = AppIconKind.Phone,
                                    tint = status.color,
                                    size = 9.dp,
                                    aspectRatio = PhoneIconAspectRatio,
                                )
                            } else {
                                PresenceDot(color = status.color, pulsing = status.online, size = 5.dp)
                            }
                        }
                        Text(
                            text = status.text,
                            color = status.color,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.defaultMinSizeBadge(): Modifier = this

private data class StatusText(
    val text: String,
    val color: Color,
    val showIcon: Boolean,
    val deviceMobile: Boolean,
    val online: Boolean,
)

@Composable
private fun statusText(chat: ChatListUi, palette: NavigationPalette): StatusText? {
    if (chat.isNotes || chat.isService) return null
    if (chat.isGroup) {
        return if (chat.onlineCount > 0) {
            StatusText(
                text = stringResource(R.string.messages_group_online_count, chat.onlineCount),
                color = ChatAccentColor,
                showIcon = true,
                deviceMobile = false,
                online = true,
            )
        } else {
            StatusText(
                text = stringResource(R.string.messages_group_inactive),
                color = palette.textMuted,
                showIcon = true,
                deviceMobile = false,
                online = false,
            )
        }
    }
    val device = if (chat.online) chat.device else chat.lastSeenDevice
    val mobile = device.trim().equals("mobile", ignoreCase = true)
    return when {
        chat.blockedByPeer -> StatusText(
            text = stringResource(R.string.messages_blocked),
            color = DeleteColor,
            showIcon = false,
            deviceMobile = false,
            online = false,
        )

        chat.isBlocked -> StatusText(
            text = stringResource(R.string.messages_blocked),
            color = DeleteColor,
            showIcon = false,
            deviceMobile = false,
            online = false,
        )

        chat.online && chat.away -> StatusText(
            text = stringResource(R.string.messages_away),
            color = AwayColor,
            showIcon = true,
            deviceMobile = mobile,
            online = false,
        )

        chat.online -> StatusText(
            text = stringResource(R.string.messages_online),
            color = ChatAccentColor,
            showIcon = true,
            deviceMobile = mobile,
            online = true,
        )

        else -> {
            val label = lastSeenText(chat.lastSeenMillis)
            StatusText(
                text = label,
                color = palette.textMuted,
                showIcon = true,
                deviceMobile = false,
                online = false,
            )
        }
    }
}

@Composable
private fun previewText(chat: ChatListUi): String {
    val raw = chat.preview
    return when (raw) {
        "image" -> stringResource(R.string.messages_image_placeholder)
        "voice" -> stringResource(R.string.messages_voice_file_name)
        "video" -> stringResource(R.string.messages_video_attachment)
        "file" -> stringResource(R.string.messages_file_fallback)
        else -> raw
    }
}

@Composable
private fun GripDots(color: Color) {
    Canvas(modifier = Modifier.size(width = 8.dp, height = 13.dp)) {
        val radius = 1.2.dp.toPx()
        val xs = listOf(2.5f, 7.5f).map { it * size.width / 10f }
        val ys = listOf(2.5f, 8f, 13.5f).map { it * size.height / 16f }
        ys.forEach { y ->
            xs.forEach { x ->
                drawCircle(color = color, radius = radius, center = Offset(x, y))
            }
        }
    }
}

@Composable
private fun RequestsPage(
    requests: List<RequestListUi>,
    query: String,
    loading: Boolean,
    palette: NavigationPalette,
    onOpen: (String) -> Unit,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit,
) {
    if (loading) {
        ChatListSkeleton(palette)
        return
    }
    val q = query.trim().lowercase()
    val filtered = if (q.isEmpty()) requests else requests.filter { it.peerUsername.lowercase().contains(q) }
    if (filtered.isEmpty()) {
        EmptyState(
            title = stringResource(
                if (query.isNotBlank()) R.string.messages_search_nothing_found else R.string.messages_no_requests,
            ),
            hint = "",
            palette = palette,
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = NavigationBarContentPadding),
    ) {
        items(filtered, key = { it.id }) { request ->
            RequestRow(
                request = request,
                palette = palette,
                onOpen = { onOpen(request.id) },
                onAccept = { onAccept(request.id) },
                onReject = { onReject(request.id) },
            )
        }
    }
}

@Composable
private fun RequestRow(
    request: RequestListUi,
    palette: NavigationPalette,
    onOpen: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.subtleSurface)
            .clickable(onClick = onOpen)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            UserAvatar(
                avatar = request.peerAvatar,
                userId = request.peerUserId,
                username = request.peerUsername,
                size = 48.dp,
                shape = CircleShape,
                isService = request.isService,
            )
            Column(modifier = Modifier.weight(1f)) {
                if (request.isSubscribed) {
                    ProfileName(
                        username = request.peerUsername,
                        nameColor = request.nameColor,
                        nameAnimation = request.nameAnimation,
                        fontSize = 15.sp,
                    )
                } else {
                    Text(
                        text = request.peerUsername,
                        color = palette.textPrimary,
                        fontSize = 15.sp,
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
                RequestButton(
                    label = stringResource(R.string.messages_accept),
                    color = AcceptColor,
                    palette = palette,
                    modifier = Modifier.weight(1f),
                    onClick = onAccept,
                )
                RequestButton(
                    label = stringResource(R.string.messages_reject),
                    color = RejectColor,
                    palette = palette,
                    modifier = Modifier.weight(1f),
                    onClick = onReject,
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.messages_sent_waiting),
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    onClick = onOpen,
                    shape = RoundedCornerShape(10.dp),
                    color = palette.subtleSurface,
                ) {
                    Text(
                        text = stringResource(R.string.messages_open).uppercase(),
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RequestButton(
    label: String,
    color: Color,
    palette: NavigationPalette,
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
            modifier = Modifier.padding(vertical = 10.dp),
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
private fun EmptyState(
    title: String,
    hint: String,
    palette: NavigationPalette,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(palette.subtleSurface),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(kind = AppIconKind.Messages, tint = palette.textMuted, size = 32.dp)
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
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
private fun ChatListSkeleton(palette: NavigationPalette) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        repeat(7) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkeletonBlock(height = ChatRowAvatarSize, width = ChatRowAvatarSize, shape = CircleShape)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    SkeletonBlock(height = 12.dp, width = 106.dp)
                    Spacer(modifier = Modifier.height(6.dp))
                    SkeletonBlock(height = 9.dp, width = 172.dp)
                }
            }
        }
    }
}

@Composable
private fun ChatRequestDialog(
    uiState: MessagesUiState,
    palette: NavigationPalette,
    onUsernameChange: (String) -> Unit,
    onGreetingChange: (String) -> Unit,
    onPickSuggestion: (UserSearchResultUi) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val profile = uiState.requestProfile
    ModalSheet(
        onDismissRequest = onDismiss,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModalSheetTitle(text = stringResource(R.string.messages_new_request_title))
        if (profile != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    UserAvatar(
                        avatar = profile.avatar,
                        userId = profile.id,
                        username = profile.username,
                        size = 52.dp,
                        isSubscribed = profile.isSubscribed,
                        showSubscriptionBadge = false,
                        shape = CircleShape,
                        isService = profile.isService,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        if (profile.isSubscribed) {
                            ProfileName(
                                username = profile.username,
                                nameColor = profile.nameColor,
                                nameAnimation = profile.nameAnimation,
                                fontSize = 16.sp,
                            )
                        } else {
                            Text(
                                text = profile.username,
                                color = palette.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (profile.bio.isNotBlank()) {
                            Text(
                                text = profile.bio,
                                color = palette.textMuted,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                SimpleInputField(
                    value = uiState.requestGreeting,
                    onValueChange = onGreetingChange,
                    placeholder = stringResource(R.string.messages_placeholder),
                    palette = palette,
                    singleLine = false,
                )
            } else {
                Text(
                    text = stringResource(R.string.messages_new_request_hint),
                    color = palette.textMuted,
                    fontSize = 14.sp,
                )
                SimpleInputField(
                    value = uiState.requestUsername,
                    onValueChange = onUsernameChange,
                    placeholder = stringResource(R.string.messages_username_placeholder),
                    palette = palette,
                )
                if (uiState.requestUsername.trim().isNotEmpty() &&
                    (uiState.requestSuggestionsLoading || uiState.requestSuggestions.isNotEmpty())
                ) {
                    Column(
                        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.subtleSurface)
            .border(1.dp, palette.barBorder, RoundedCornerShape(14.dp)),
                    ) {
                        if (uiState.requestSuggestionsLoading && uiState.requestSuggestions.isEmpty()) {
                            Text(
                                text = stringResource(R.string.messages_search_loading),
                                color = palette.textMuted,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(14.dp),
                            )
                        } else {
                            uiState.requestSuggestions.forEach { user ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onPickSuggestion(user) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    UserAvatar(
                                        avatar = user.avatar,
                                        userId = user.id,
                                        username = user.username,
                                        size = 34.dp,
                                        shape = RoundedCornerShape(10.dp),
                                        isService = user.isService,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user.username,
                                            color = palette.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                        if (user.bio.isNotBlank()) {
                                            Text(
                                                text = user.bio,
                                                color = palette.textMuted,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (uiState.requestError != null) {
                Text(
                    text = stringResource(R.string.messages_error_user_not_found),
                    color = RejectColor,
                    fontSize = 12.sp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
            TextButton(onClick = onDismiss, enabled = !uiState.isRequestSending) {
                Text(text = stringResource(R.string.messages_cancel), color = palette.textPrimary)
            }
            TextButton(
                onClick = onSubmit,
                    enabled = uiState.requestUsername.trim().isNotEmpty() && !uiState.isRequestSending,
                ) {
                    Text(
                        text = if (uiState.isRequestSending) {
                            stringResource(R.string.messages_request_sending)
                        } else {
                            stringResource(R.string.messages_send_request)
                        },
                        color = if (uiState.requestUsername.trim().isNotEmpty()) {
                            ChatAccentColor
                        } else {
                            palette.textMuted
                        },
                        fontWeight = FontWeight.Bold,
                    )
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
                Text(text = stringResource(R.string.messages_cancel), color = palette.textPrimary)
            }
            TextButton(onClick = onConfirm) {
                Text(text = confirmLabel, color = DeleteColor, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun GroupCreateDialog(
    state: GroupCreateUi,
    palette: NavigationPalette,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onAvatarPicked: (String?) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleCandidate: (String) -> Unit,
    onLoadMore: () -> Unit,
    onCreate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> onAvatarPicked(uri?.toString()) }
    ModalSheet(
        onDismissRequest = onDismiss,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModalSheetTitle(
            text = if (state.step == 1) {
                stringResource(R.string.messages_group_create_title)
            } else {
                stringResource(R.string.messages_group_step_members)
            },
        )
        if (state.step == 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                            .background(palette.subtleSurface)
                            .clickable(enabled = !state.avatarUploading) {
                                avatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            state.avatarUri != null -> LocalImage(
                                uri = state.avatarUri,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                shape = CircleShape,
                                contentScale = ContentScale.Crop,
                            )

                            state.avatarUrl.isNotBlank() -> UserAvatar(
                                avatar = state.avatarUrl,
                                userId = state.avatarUrl,
                                username = state.title,
                                size = 74.dp,
                                shape = CircleShape,
                            )

                            else -> AppIcon(
                                kind = AppIconKind.GroupAdd,
                                tint = palette.textPrimary,
                                size = 28.dp,
                            )
                        }
                        if (state.avatarUploading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.4f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.messages_group_avatar_uploading),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.messages_group_avatar_label),
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.messages_group_avatar_pick),
                            color = ChatAccentColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clickable(enabled = !state.avatarUploading) {
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.messages_group_title_label),
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                SimpleInputField(
                    value = state.title,
                    onValueChange = onTitleChange,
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
                    value = state.description,
                    onValueChange = onDescriptionChange,
                    placeholder = stringResource(R.string.messages_group_description_placeholder),
                    palette = palette,
                    singleLine = false,
                )
                if (state.error == "avatar") {
                    Text(
                        text = stringResource(R.string.messages_group_avatar_failed),
                        color = RejectColor,
                        fontSize = 12.sp,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(text = stringResource(R.string.messages_group_cancel), color = palette.textMuted)
                    }
                    TextButton(
                        onClick = onNext,
                        enabled = state.title.trim().isNotEmpty() && !state.avatarUploading,
                    ) {
                        Text(
                            text = stringResource(R.string.messages_group_next),
                            color = ChatAccentColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            } else {
                SimpleInputField(
                    value = state.search,
                    onValueChange = onSearchChange,
                    placeholder = stringResource(R.string.messages_group_search_placeholder),
                    palette = palette,
                )
                Text(
                    text = stringResource(R.string.messages_group_selected_count, state.selectedIds.size),
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                )
                val listState = rememberLazyListState()
                LaunchedEffect(listState, state.candidates.size, state.hasMore) {
                    snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
                        .collect { last ->
                            if (last >= state.candidates.lastIndex - 2 && state.hasMore && !state.loading) {
                                onLoadMore()
                            }
                        }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.subtleSurface),
                ) {
                    if (state.candidates.isEmpty() && state.loading) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.textMuted,
                                )
                                Text(
                                    text = stringResource(R.string.messages_group_loading),
                                    color = palette.textMuted,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    } else if (state.candidates.isEmpty() && !state.loading) {
                        item {
                            Text(
                                text = stringResource(R.string.messages_group_empty),
                                color = palette.textMuted,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                    items(state.candidates, key = { it.id }) { candidate ->
                        val selected = candidate.id in state.selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (selected) palette.bar.copy(alpha = 0.15f) else Color.Transparent)
                                .clickable(enabled = candidate.canAdd) { onToggleCandidate(candidate.id) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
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
                                    fontWeight = FontWeight.Bold,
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
                    if (state.loading && state.candidates.isNotEmpty()) {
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
                if (state.error != null) {
                    Text(
                        text = when (state.error) {
                            "key" -> stringResource(R.string.messages_group_member_key_missing)
                            "avatar" -> stringResource(R.string.messages_group_avatar_failed)
                            else -> stringResource(R.string.messages_group_create_failed)
                        },
                        color = RejectColor,
                        fontSize = 12.sp,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(onClick = onBack, enabled = !state.busy) {
                        Text(text = stringResource(R.string.messages_group_back), color = palette.textPrimary)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = onCreate,
                        enabled = state.title.trim().isNotEmpty() && !state.busy,
                    ) {
                        Text(
                            text = if (state.busy) "…" else stringResource(R.string.messages_group_create),
                            color = ChatAccentColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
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
            cursorBrush = SolidColor(palette.textPrimary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private val OnlineColor = Color(0xFF0EA800)
private val AwayColor = Color(0xFFEAB308)
private val PendingColor = Color(0xFFF59E0B)
private val DraftColor = Color(0xFFD97706)
private val AcceptColor = Color(0xFF0EA800)
private val RejectColor = Color(0xFFEF4444)
private val DeleteColor = Color(0xFFEF4444)
private val ChatAccentColor = Color(0xFF0EA800)
private val ChatBadgeColor = Color(0xFFEF4444)
private val ChatRowHeight = 64.dp
private val ChatRowAvatarSize = 40.dp
private val GroupTypingStatusAvatarSize = 16.dp
