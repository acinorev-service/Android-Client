package ru.fet1sov.akinorev.feature.messages.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.emojis.EmojisRepository
import ru.fet1sov.akinorev.data.files.ImageFileResult
import ru.fet1sov.akinorev.data.files.ImageFileSource
import ru.fet1sov.akinorev.data.messages.MessengerSession
import ru.fet1sov.akinorev.data.realtime.RealtimeSocket
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.ConversationBlockState
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.Emoji
import ru.fet1sov.akinorev.model.MessageDelivery
import ru.fet1sov.akinorev.model.MessageQuoteDraft
import ru.fet1sov.akinorev.model.OutgoingImage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class ChatViewModel(
    private val conversationId: String,
    private val session: MessengerSession,
    private val realtimeSocket: RealtimeSocket,
    private val imageFileSource: ImageFileSource,
    private val emojisRepository: EmojisRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = mutableUiState.asStateFlow()

    private val mutableEffects = MutableSharedFlow<ChatEffect>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val effects: SharedFlow<ChatEffect> = mutableEffects.asSharedFlow()

    private val peerPresence = MutableStateFlow<PeerPresence?>(null)
    private val pendingImages = MutableStateFlow<List<PendingImage>>(emptyList())
    private val selectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val emojisState = MutableStateFlow<List<Emoji>>(emptyList())
    private val emojiUrlsState = MutableStateFlow<Map<String, String>>(emptyMap())
    private val forwardingMessages = mutableListOf<String>()
    private var emojisLoading = false

    val emojis: StateFlow<List<Emoji>> = emojisState.asStateFlow()
    val emojiUrls: StateFlow<Map<String, String>> = emojiUrlsState.asStateFlow()

    private var draftJob: Job? = null
    private var draftOwnerText: String = ""
    private var draftRestored = false
    private var watchingUsername: String = ""
    private var renderedWindow = RenderChunk

    init {
        viewModelScope.launch { session.conversations.collect { rebuild() } }
        viewModelScope.launch { session.messages.collect { rebuild() } }
        viewModelScope.launch { session.pinned.collect { rebuild() } }
        viewModelScope.launch { session.typing.collect { rebuild() } }
        viewModelScope.launch {
            session.drafts.collect { drafts ->
                val saved = drafts[conversationId].orEmpty()
                val composer = mutableUiState.value.composer
                if (saved.isNotBlank() && !draftRestored && composer.text.isBlank() &&
                    composer.editingMessageId == null
                ) {
                    draftRestored = true
                    draftOwnerText = saved
                    mutableUiState.update { state ->
                        state.copy(composer = state.composer.copy(text = saved, canSend = true))
                    }
                }
            }
        }
        viewModelScope.launch { session.hasOlder.collect { rebuild() } }
        viewModelScope.launch { session.isLoadingHistory.collect { loading ->
            if (loading) {
                renderedWindow = RenderChunk
            } else {
                renderedWindow = maxOf(renderedWindow, currentMessages().size)
            }
            mutableUiState.update { it.copy(isLoadingHistory = loading) }
            rebuild()
        } }
        viewModelScope.launch { session.isLoadingOlder.collect { loading ->
            mutableUiState.update { it.copy(isLoadingOlder = loading) }
        } }
        viewModelScope.launch { session.uploadingImages.collect { uploads ->
            mutableUiState.update { it.copy(uploadingImages = (uploads[conversationId] ?: 0) > 0) }
        } }
        viewModelScope.launch { peerPresence.collect { rebuild() } }
        viewModelScope.launch { pendingImages.collect { rebuild() } }
        viewModelScope.launch { selectedIds.collect { rebuild() } }
        viewModelScope.launch {
            realtimeSocket.events.collect { event ->
                if (event.type == PresenceEventType) {
                    onPresence(event.payload as? JsonObject ?: return@collect)
                }
            }
        }
        viewModelScope.launch {
            session.messages.collect { state ->
                resolveEmojiUrls(state[conversationId].orEmpty())
            }
        }
        viewModelScope.launch {
            session.setActiveConversation(conversationId)
            session.openConversation(conversationId)
            rebuild()
        }
    }

    override fun onCleared() {
        flushDraft()
        session.stopTyping(conversationId)
        super.onCleared()
    }

    fun refresh() {
        viewModelScope.launch {
            session.openConversation(conversationId)
            rebuild()
        }
    }

    fun loadOlderMessages() {
        if (mutableUiState.value.isLoadingOlder || !mutableUiState.value.hasOlder) return
        viewModelScope.launch { session.loadOlderMessages(conversationId) }
    }

    fun expandRenderWindow() {
        val messages = currentMessages()
        if (renderedWindow < messages.size) {
            renderedWindow = minOf(messages.size, renderedWindow + RenderChunk)
            rebuild()
            return
        }
        if (mutableUiState.value.isLoadingOlder) return
        if (session.hasOlder.value[conversationId] != true) return
        viewModelScope.launch {
            val before = currentMessages().size
            session.loadOlderMessages(conversationId)
            val added = currentMessages().size - before
            renderedWindow += maxOf(RenderChunk, added)
            rebuild()
        }
    }

    fun onVisibleMessage(messageId: String) {
        session.markRead(conversationId, messageId)
    }

    fun onDraftChange(value: String) {
        mutableUiState.update { state ->
            state.copy(
                composer = state.composer.copy(
                    text = value,
                    canSend = computeCanSend(state.composer.copy(text = value)),
                ),
            )
        }
        session.notifyTyping(conversationId)
        scheduleDraftSave()
    }

    fun send() {
        val composer = mutableUiState.value.composer
        if (composer.isSending) return
        val editingId = composer.editingMessageId
        if (editingId != null) {
            submitEdit(editingId, composer.text)
            return
        }
        val text = composer.text
        if (text.isBlank() && pendingImages.value.isEmpty() && composer.quote == null) return

        val images = pendingImages.value.map { OutgoingImage(bytes = it.bytes, mime = it.mime) }
        mutableUiState.update { it.copy(composer = it.composer.copy(isSending = true)) }
        viewModelScope.launch {
            val sent = session.sendMessage(
                conversationId = conversationId,
                text = text,
                images = images,
                quote = composer.quote,
            )
            if (sent) {
                cancelDraftSave()
                session.saveDraft(conversationId, "")
                mutableUiState.update { state ->
                    state.copy(
                        composer = ComposerUiState(
                            isBlocked = state.composer.isBlocked,
                        ),
                        isEmojiPickerOpen = false,
                    )
                }
                pendingImages.value = emptyList()
                session.stopTyping(conversationId)
                mutableEffects.tryEmit(ChatEffect.ScrollToBottom(animate = true))
            } else {
                mutableUiState.update {
                    it.copy(
                        composer = it.composer.copy(isSending = false),
                        error = "send_failed",
                    )
                }
            }
        }
    }

    private fun submitEdit(messageId: String, text: String) {
        if (text.isBlank()) return
        mutableUiState.update { it.copy(composer = it.composer.copy(isSending = true)) }
        viewModelScope.launch {
            val updated = session.editMessage(conversationId, messageId, text)
            mutableUiState.update { state ->
                if (updated) {
                    state.copy(
                        composer = ComposerUiState(isBlocked = state.composer.isBlocked),
                    )
                } else {
                    state.copy(composer = state.composer.copy(isSending = false))
                }
            }
            if (updated) restoreDraft()
        }
    }

    fun attachImages(uris: List<String>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = mutableListOf<PendingImage>()
            var tooLarge = false
            for (uri in uris) {
                when (val result = imageFileSource.read(uri)) {
                    is ImageFileResult.Ready -> added += PendingImage(
                        id = "img-${UUID.randomUUID()}",
                        uri = uri,
                        bytes = result.file.bytes,
                        mime = result.file.mimeType,
                    )

                    ImageFileResult.TooLarge -> tooLarge = true
                    ImageFileResult.Unsupported, ImageFileResult.Unreadable -> Unit
                }
            }
            if (added.isNotEmpty()) {
                pendingImages.update { it + added }
            }
            if (tooLarge) mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.FileTooLarge))
        }
    }

    fun removePendingImage(id: String) {
        pendingImages.update { current -> current.filterNot { it.id == id } }
    }

    fun startEdit(messageId: String) {
        val message = currentMessages().firstOrNull { it.id == messageId } ?: return
        if (message.senderId != session.currentUserId) return
        flushDraft()
        mutableUiState.update { state ->
            state.copy(
                composer = state.composer.copy(
                    text = message.text,
                    editingMessageId = messageId,
                    quote = null,
                    canSend = message.text.isNotBlank(),
                ),
            )
        }
    }

    fun cancelEdit() {
        mutableUiState.update { state ->
            state.copy(
                composer = state.composer.copy(
                    text = "",
                    editingMessageId = null,
                    canSend = false,
                ),
            )
        }
        restoreDraft()
    }

    fun startQuote(messageId: String, selection: String) {
        val message = currentMessages().firstOrNull { it.id == messageId } ?: return
        val conversation = currentConversation()
        val isOwn = message.senderId == session.currentUserId
        val text = selection.trim().ifBlank { stripMarkers(message.text) }
        if (text.isBlank() && message.images.isEmpty()) return
        val author = if (isOwn) "" else (conversation?.peerUsername ?: "").takeIf { it.isNotBlank() }
        mutableUiState.update { state ->
            state.copy(
                composer = state.composer.copy(
                    editingMessageId = null,
                    quote = MessageQuoteDraft(
                        messageId = message.id,
                        senderId = message.senderId,
                        username = author.orEmpty(),
                        text = text,
                        hasImage = message.images.isNotEmpty(),
                    ),
                    quotePreview = if (text.isBlank()) "" else text,
                    canSend = true,
                ),
            )
        }
    }

    fun cancelQuote() {
        mutableUiState.update { state ->
            state.copy(
                composer = state.composer.copy(
                    quote = null,
                    quotePreview = "",
                    canSend = computeCanSend(state.composer.copy(quote = null)),
                ),
            )
        }
    }

    fun toggleEmojiPicker() {
        val opening = !mutableUiState.value.isEmojiPickerOpen
        mutableUiState.update { it.copy(isEmojiPickerOpen = opening) }
        if (opening && emojisState.value.isEmpty() && !emojisLoading) {
            loadEmojis()
        }
    }

    fun loadEmojis() {
        if (emojisLoading) return
        emojisLoading = true
        viewModelScope.launch {
            when (val result = emojisRepository.fetchPage(page = 1, limit = EmojiPageSize)) {
                is AuthResult.Success -> emojisState.value = result.value.items
                is AuthResult.Failure -> Unit
            }
            emojisLoading = false
        }
    }

    fun closeEmojiPicker() {
        mutableUiState.update { it.copy(isEmojiPickerOpen = false) }
    }

    fun insertEmoji(name: String) {
        val marker = ":$name:"
        mutableUiState.update { state ->
            val text = state.composer.text
            val separator = if (text.isEmpty() || text.last().isWhitespace()) "" else " "
            val next = text + separator + marker + " "
            state.copy(
                composer = state.composer.copy(text = next, canSend = next.isNotBlank()),
                isEmojiPickerOpen = false,
            )
        }
        session.notifyTyping(conversationId)
        scheduleDraftSave()
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch { session.deleteMessage(conversationId, messageId) }
    }

    fun retryMessage(messageId: String) {
        session.retryMessage(conversationId, messageId)
    }

    fun pinMessage(messageId: String) {
        viewModelScope.launch { session.pinMessage(conversationId, messageId) }
    }

    fun unpinMessage(messageId: String) {
        viewModelScope.launch { session.unpinMessage(conversationId, messageId) }
    }

    fun react(messageId: String, name: String) {
        viewModelScope.launch { session.toggleReaction(conversationId, messageId, name) }
    }

    fun toggleSelect(messageId: String) {
        selectedIds.update { current ->
            if (messageId in current) current - messageId else current + messageId
        }
    }

    fun clearSelection() {
        selectedIds.value = emptySet()
    }

    fun requestDeleteSelected() {
        val count = deletableSelectedCount()
        if (count == 0) return
        mutableUiState.update { it.copy(isDeleteSelectedOpen = true) }
    }

    fun dismissDeleteSelected() {
        mutableUiState.update { it.copy(isDeleteSelectedOpen = false) }
    }

    fun confirmDeleteSelected() {
        val targets = currentMessages().filter { it.id in selectedIds.value }
            .filter { it.senderId == session.currentUserId }
            .map { it.id }
        selectedIds.value = emptySet()
        mutableUiState.update { it.copy(isDeleteSelectedOpen = false) }
        viewModelScope.launch { targets.forEach { session.deleteMessage(conversationId, it) } }
    }

    fun editSelected() {
        val target = currentMessages().filter { it.id in selectedIds.value }
        val message = target.singleOrNull() ?: return
        clearSelection()
        startEdit(message.id)
    }

    fun togglePinSelected() {
        val message = currentMessages().filter { it.id in selectedIds.value }.singleOrNull() ?: return
        if (message.delivery != MessageDelivery.Sent) return
        clearSelection()
        if (message.pinnedAtMillis != null) unpinMessage(message.id) else pinMessage(message.id)
    }

    fun forwardSelected() {
        val messages = currentMessages().filter { it.id in selectedIds.value && it.delivery == MessageDelivery.Sent }
        openForward(messages.map { it.id })
    }

    fun forwardMessage(messageId: String) {
        openForward(listOf(messageId))
    }

    private fun openForward(ids: List<String>) {
        val messages = currentMessages().filter { it.id in ids }.filter { it.delivery == MessageDelivery.Sent }
        val textable = messages.filter { it.text.isNotBlank() || it.images.isNotEmpty() }
        if (textable.isEmpty()) return
        forwardingMessages.clear()
        forwardingMessages += textable.map { it.id }
        val targets = session.conversations.value
            .filterNot { it.id == conversationId }
            .map {
                ForwardTargetUi(
                    id = it.id,
                    peerUsername = it.peerUsername,
                    peerAvatar = it.peerAvatar,
                    peerUserId = it.peerUserId,
                )
            }
        mutableUiState.update {
            it.copy(
                isForwardOpen = true,
                forwardTargets = targets,
                forwardCount = textable.size,
            )
        }
    }

    fun dismissForward() {
        mutableUiState.update { it.copy(isForwardOpen = false, isForwarding = false) }
        forwardingMessages.clear()
    }

    fun forwardTo(targetId: String) {
        if (mutableUiState.value.isForwarding) return
        val messages = currentMessages().filter { it.id in forwardingMessages }
        if (messages.isEmpty()) return
        mutableUiState.update { it.copy(isForwarding = true) }
        viewModelScope.launch {
            var allSent = true
            for (message in messages) {
                val images = message.images.mapNotNull { attachment ->
                    session.decryptAttachment(conversationId, message, attachment)?.let { bytes ->
                        OutgoingImage(bytes = bytes, mime = attachment.mime)
                    }
                }
                val sent = session.sendMessage(
                    conversationId = targetId,
                    text = stripImageMarkers(message.text),
                    images = images,
                    quote = null,
                )
                if (!sent) allSent = false
            }
            mutableUiState.update { it.copy(isForwardOpen = false, isForwarding = false) }
            clearSelection()
            forwardingMessages.clear()
            mutableEffects.tryEmit(
                ChatEffect.Toast(
                    if (allSent) ChatToastKind.Forwarded else ChatToastKind.ForwardFailed,
                ),
            )
        }
    }

    fun requestDeleteConversation() {
        mutableUiState.update { it.copy(isDeleteConversationOpen = true) }
    }

    fun dismissDeleteConversation() {
        mutableUiState.update { it.copy(isDeleteConversationOpen = false) }
    }

    fun confirmDeleteConversation() {
        mutableUiState.update { it.copy(isDeleteConversationOpen = false) }
        viewModelScope.launch {
            session.deleteConversation(conversationId)
            mutableEffects.tryEmit(ChatEffect.Close)
        }
    }

    fun acceptRequest() {
        viewModelScope.launch { session.acceptConversation(conversationId) }
    }

    fun rejectRequest() {
        viewModelScope.launch {
            session.deleteConversation(conversationId)
            mutableEffects.tryEmit(ChatEffect.Close)
        }
    }

    fun jumpToMessage(messageId: String) {
        mutableEffects.tryEmit(ChatEffect.ScrollToMessage(messageId))
    }

    suspend fun loadImage(messageId: String, attachmentIndex: Int): ByteArray? {
        val message = currentMessages().firstOrNull { it.id == messageId } ?: return null
        val attachment = message.images.getOrNull(attachmentIndex) ?: return null
        return session.decryptAttachment(conversationId, message, attachment)
    }

    fun retryLoad() {
        refresh()
    }

    fun consumeError() {
        mutableUiState.update { it.copy(error = null) }
    }

    private fun deletableSelectedCount(): Int {
        val myId = session.currentUserId
        return currentMessages().count { it.id in selectedIds.value && it.senderId == myId }
    }

    private fun currentConversation(): Conversation? =
        session.conversations.value.firstOrNull { it.id == conversationId }

    private fun currentMessages(): List<DmMessage> =
        session.messages.value[conversationId].orEmpty()

    private fun computeCanSend(composer: ComposerUiState): Boolean {
        if (composer.isBlocked) return false
        val hasContent = composer.text.isNotBlank() ||
            pendingImages.value.isNotEmpty() ||
            composer.quote != null
        if (!hasContent) return false
        return session.canSendMessage(conversationId) || composer.editingMessageId != null
    }

    private fun rebuild() {
        val conversation = currentConversation()
        val messages = currentMessages()
        val pinnedMessages = session.pinned.value[conversationId].orEmpty()
        val typing = session.typing.value[conversationId] == true
        val presence = peerPresence.value
        val myId = session.currentUserId
        val selected = selectedIds.value
        val composer = mutableUiState.value.composer

        if (conversation != null && conversation.peerUsername != watchingUsername) {
            watchingUsername = conversation.peerUsername
            watchPresence(conversation.peerUsername)
        }

        val header = conversation?.let {
            toHeader(it, presence, typing)
        }
        val feed = buildFeed(
            messages = messages.takeLast(renderedWindow.coerceAtLeast(1)),
            conversation = conversation,
            myId = myId,
            selected = selected,
        )
        val pinnedUi = pinnedMessages.map { toMessageUi(it, conversation, myId, selected) }

        val selectedMessages = messages.filter { it.id in selected }
        val canEdit = selectedMessages.size == 1 && selectedMessages.first().senderId == myId
        val canDelete = selectedMessages.isNotEmpty() && selectedMessages.all { it.senderId == myId }
        val canPin = selectedMessages.size == 1 && selectedMessages.first().delivery == MessageDelivery.Sent
        val selectedPinned = selectedMessages.singleOrNull()?.pinnedAtMillis != null

        val updatedComposer = composer.copy(
            isBlocked = conversation?.isBlocked == true,
            canSend = computeCanSend(composer),
            quote = composer.quote,
        )

        mutableUiState.update { state ->
            state.copy(
                header = header,
                feed = feed,
                pinned = pinnedUi,
                hasOlder = session.hasOlder.value[conversationId] == true,
                selectionMode = selected.isNotEmpty(),
                selectedIds = selected,
                canEditSelected = canEdit,
                canDeleteSelected = canDelete,
                canPinSelected = canPin,
                selectedPinned = selectedPinned,
                selectedDeletableCount = selectedMessages.count { it.senderId == myId },
                composer = updatedComposer,
            )
        }
    }

    private fun toHeader(
        conversation: Conversation,
        presence: PeerPresence?,
        typing: Boolean,
    ): ChatHeaderUi {
        val online = presence?.online ?: false
        val battery = presence?.battery?.takeIf { online }
        return ChatHeaderUi(
            conversationId = conversation.id,
            peerUsername = conversation.peerUsername,
            peerAvatar = conversation.peerAvatar,
            peerUserId = conversation.peerUserId,
            online = online,
            device = presence?.device.orEmpty(),
            lastSeenMillis = presence?.lastSeenMillis ?: conversation.peerLastSeenMillis,
            lastSeenDevice = presence?.lastSeenDevice?.ifBlank { conversation.peerLastSeenDevice }
                ?: conversation.peerLastSeenDevice,
            typing = typing,
            isPending = conversation.isPending,
            isIncomingRequest = conversation.isPending && conversation.isIncoming,
            isBlocked = conversation.isBlocked,
            blockedByPeer = conversation.blockState == ConversationBlockState.BlockedMe,
            isConnected = session.isConnected.value,
            playingGame = presence?.playingGame.orEmpty().takeIf { online }.orEmpty(),
            isSubscribed = conversation.peerIsSubscribed,
            nameColor = conversation.peerNameColor,
            nameAnimation = conversation.peerNameAnimation,
            peerBatteryLevel = battery,
            peerLowBattery = battery != null && battery < LowBatteryThreshold,
            canWrite = session.canSendMessage(conversation.id),
        )
    }

    private fun buildFeed(
        messages: List<DmMessage>,
        conversation: Conversation?,
        myId: String?,
        selected: Set<String>,
    ): List<ChatFeedItem> {
        if (messages.isEmpty()) return emptyList()
        val items = mutableListOf<ChatFeedItem>()
        var currentDate: LocalDate? = null
        val zone = ZoneId.systemDefault()
        for (message in messages) {
            val date = Instant.ofEpochMilli(message.createdAtMillis).atZone(zone).toLocalDate()
            if (date != currentDate) {
                currentDate = date
                items += ChatFeedItem.DateHeader(date = date, key = "date-$date")
            }
            items += ChatFeedItem.Bubble(toMessageUi(message, conversation, myId, selected))
        }
        return items
    }

    private fun toMessageUi(
        message: DmMessage,
        conversation: Conversation?,
        myId: String?,
        selected: Set<String>,
    ): ChatMessageUi {
        val isOwn = message.senderId == myId
        val quote = message.quote
        val quoteAuthor = when {
            quote == null -> ""
            quote.username.isNotBlank() -> quote.username
            quote.senderId == myId -> ""
            else -> conversation?.peerUsername.orEmpty()
        }
        val text = stripImageMarkers(message.text)
        val myReaction = message.reactions.firstOrNull { myId != null && myId in it.userIds }?.name.orEmpty()
        return ChatMessageUi(
            id = message.id,
            isOwn = isOwn,
            text = text,
            createdAtMillis = message.createdAtMillis,
            edited = message.editedAtMillis != null,
            pinned = message.pinnedAtMillis != null,
            delivery = message.delivery,
            readAtMillis = message.readAtMillis,
            lowBattery = message.lowBattery,
            forwarded = message.forwarded,
            forwardedFrom = message.forwardedFrom,
            forwardedAvatar = message.forwardedAvatar,
            forwardedFromId = message.forwardedFromId,
            forwardedNameColor = message.forwardedNameColor,
            forwardedNameAnimation = message.forwardedNameAnimation,
            quoteAuthor = quoteAuthor,
            quoteText = stripImageMarkers(quote?.text.orEmpty()),
            quoteMessageId = quote?.messageId.orEmpty(),
            quoteHasImage = quote?.hasImage == true,
            imageUrls = message.images.map { it.url },
            imageCount = message.images.size,
            reactions = message.reactions,
            myReactionName = myReaction,
            isSelected = message.id in selected,
            undecryptable = text.isBlank() && message.images.isEmpty() && !message.forwarded,
        )
    }

    private fun scheduleDraftSave() {
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            delay(DraftSaveDelayMillis)
            flushDraft()
        }
    }

    private fun cancelDraftSave() {
        draftJob?.cancel()
        draftJob = null
    }

    private fun flushDraft() {
        cancelDraftSave()
        val composer = mutableUiState.value.composer
        if (composer.editingMessageId != null) return
        if (composer.text == draftOwnerText) return
        draftOwnerText = composer.text
        viewModelScope.launch { session.saveDraft(conversationId, composer.text) }
    }

    private fun restoreDraft() {
        val saved = session.drafts.value[conversationId].orEmpty()
        draftOwnerText = saved
        mutableUiState.update { state ->
            state.copy(
                composer = state.composer.copy(
                    text = saved,
                    editingMessageId = null,
                    canSend = saved.isNotBlank(),
                ),
            )
        }
    }

    private fun resolveEmojiUrls(messages: List<DmMessage>) {
        if (messages.isEmpty()) return
        val names = buildSet {
            messages.forEach { message ->
                EmojiNameMarker.findAll(message.text).forEach { match -> add(match.groupValues[1]) }
                message.quote?.text?.let { quote ->
                    EmojiNameMarker.findAll(quote).forEach { match -> add(match.groupValues[1]) }
                }
            }
        }
        val missing = names - emojiUrlsState.value.keys
        if (missing.isEmpty()) return
        viewModelScope.launch {
            val resolved = emojisRepository.resolveUrls(missing)
            if (resolved.isNotEmpty()) {
                emojiUrlsState.value = emojiUrlsState.value + resolved
            }
        }
    }

    private fun watchPresence(username: String) {
        if (username.isBlank()) return
        val frame = buildJsonObject {
            put("type", "watch_presence")
            put("usernames", JsonArray(listOf(JsonPrimitive(username))))
        }
        realtimeSocket.send(frame.toString())
    }

    private fun onPresence(payload: JsonObject) {
        val username = payload["username"]?.jsonPrimitive?.contentOrNull ?: return
        val conversation = currentConversation() ?: return
        if (username != conversation.peerUsername) return
        val battery = payload["battery_level"]?.jsonPrimitive?.intOrNull
        val presence = PeerPresence(
            online = payload["online"]?.jsonPrimitive?.booleanOrNull ?: false,
            device = payload["device"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            lastSeenMillis = payload["last_seen"]?.jsonPrimitive?.contentOrNull
                ?.let { parseIsoMillis(it) },
            lastSeenDevice = payload["last_seen_device"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            battery = battery,
            playingGame = payload["playing_game"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
        peerPresence.value = presence
    }

    private data class PeerPresence(
        val online: Boolean,
        val device: String,
        val lastSeenMillis: Long?,
        val lastSeenDevice: String,
        val battery: Int?,
        val playingGame: String,
    )

    private data class PendingImage(
        val id: String,
        val uri: String,
        val bytes: ByteArray,
        val mime: String,
    )

    companion object {
        private const val PresenceEventType = "presence"
        private const val DraftSaveDelayMillis = 700L
        private const val LowBatteryThreshold = 25
        private const val EmojiPageSize = 48
        private const val RenderChunk = 40

        fun factory(conversationId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as AcinorevApplication
                ChatViewModel(
                    conversationId = conversationId,
                    session = application.container.messengerSession,
                    realtimeSocket = application.container.realtimeSocket,
                    imageFileSource = application.container.imageFileSource,
                    emojisRepository = application.container.emojisRepository,
                )
            }
        }
    }
}

private fun parseIsoMillis(value: String): Long? =
    runCatching { java.time.OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()

private val ImageMarkerPattern = Regex("\\[\\[img:\\d+]]")
private val EmojiNameMarker = Regex(":([a-zA-Z0-9_]{1,32}):")

private fun stripImageMarkers(text: String): String =
    text.replace(ImageMarkerPattern, "").trim()

private fun stripMarkers(text: String): String = stripImageMarkers(text)
