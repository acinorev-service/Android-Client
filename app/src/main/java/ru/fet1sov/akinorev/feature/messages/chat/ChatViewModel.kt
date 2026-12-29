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
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.catalog.CatalogRepository
import ru.fet1sov.akinorev.data.community.CommunityRepository
import ru.fet1sov.akinorev.data.community.ImageUploadResult
import ru.fet1sov.akinorev.data.emojis.EmojisRepository
import ru.fet1sov.akinorev.data.files.ChatFileResult
import ru.fet1sov.akinorev.data.files.ChatFileSource
import ru.fet1sov.akinorev.data.files.ChatMaxAttachments
import ru.fet1sov.akinorev.data.links.LinkPreviewRepository
import ru.fet1sov.akinorev.data.messages.MessagesRepository
import ru.fet1sov.akinorev.data.messages.MessengerSession
import ru.fet1sov.akinorev.data.realtime.RealtimeSocket
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.feature.messages.MaxGroupTypingUsers
import ru.fet1sov.akinorev.feature.messages.TypingUserUi
import ru.fet1sov.akinorev.feature.messages.resolveGroupTypingUsers
import ru.fet1sov.akinorev.model.AttachmentKind
import ru.fet1sov.akinorev.model.CatalogGame
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.ConversationBlockState
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.Emoji
import ru.fet1sov.akinorev.model.ForwardedSnapshot
import ru.fet1sov.akinorev.model.GroupMember
import ru.fet1sov.akinorev.model.LinkPreview
import ru.fet1sov.akinorev.model.MessageDelivery
import ru.fet1sov.akinorev.model.MessageQuoteDraft
import ru.fet1sov.akinorev.model.OutgoingImage
import ru.fet1sov.akinorev.model.UploadingBatch
import ru.fet1sov.akinorev.model.attachmentKind
import ru.fet1sov.akinorev.ui.format.extractMentionNames
import ru.fet1sov.akinorev.ui.format.extractMentionedUsernames
import ru.fet1sov.akinorev.ui.format.findEmojiNames
import ru.fet1sov.akinorev.ui.format.stripGameInviteMarkers
import ru.fet1sov.akinorev.ui.format.stripImageMarkers
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class ChatViewModel(
    private val conversationId: String,
    private val session: MessengerSession,
    private val realtimeSocket: RealtimeSocket,
    private val chatFileSource: ChatFileSource,
    private val emojisRepository: EmojisRepository,
    private val linkPreviewRepository: LinkPreviewRepository,
    private val catalogRepository: CatalogRepository,
    private val authRepository: AuthRepository,
    private val messagesRepository: MessagesRepository,
    private val communityRepository: CommunityRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = mutableUiState.asStateFlow()

    private val mutableEffects = MutableSharedFlow<ChatEffect>(
        replay = 0,
        extraBufferCapacity = 12,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val effects: SharedFlow<ChatEffect> = mutableEffects.asSharedFlow()

    private val peerPresence = MutableStateFlow<PeerPresence?>(null)
    private val pendingAttachments = MutableStateFlow<List<PendingAttachmentUi>>(emptyList())
    private val pendingAttachmentData = mutableMapOf<String, OutgoingImage>()
    private val selectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val emojisState = MutableStateFlow<List<Emoji>>(emptyList())
    private val emojiUrlsState = MutableStateFlow<Map<String, String>>(emptyMap())
    private val linkPreviewsState = MutableStateFlow<Map<String, LinkPreview?>>(emptyMap())
    private val gameInfoState = MutableStateFlow<Map<String, CatalogGame>>(emptyMap())
    private val mentionProfilesState = MutableStateFlow<Map<String, MentionProfileUi>>(emptyMap())
    private val transcribingState = MutableStateFlow<Set<String>>(emptySet())
    private val poofingIds = MutableStateFlow<Set<String>>(emptySet())
    private val selectedMemberIds = MutableStateFlow<Set<String>>(emptySet())
    private val memberCandidates = MutableStateFlow<List<MemberCandidateUi>>(emptyList())
    private val memberCandidatesLoading = MutableStateFlow(false)
    private val memberCandidatesHasMore = MutableStateFlow(false)
    private val groupBusy = MutableStateFlow(false)
    private val groupError = MutableStateFlow<String?>(null)
    private val dialogState = MutableStateFlow(GroupDialogs())
    private val requestedGameIds = mutableSetOf<String>()
    private val requestedMentionNames = mutableSetOf<String>()
    private val forwardingMessages = mutableListOf<String>()
    private var emojisLoading = false
    private var emojiCatalogLoading = false
    private var memberCandidatesOffset = 0
    private var memberCandidatesQuery = ""
    private var memberCandidatesRequest = 0

    val emojis: StateFlow<List<Emoji>> = emojisState.asStateFlow()
    val emojiUrls: StateFlow<Map<String, String>> = emojiUrlsState.asStateFlow()

    private var draftJob: Job? = null
    private var linkPreviewJob: Job? = null
    private var draftOwnerText: String = ""
    private var draftRestored = false
    private var watchingUsername: String = ""
    private var renderedWindow = RenderChunk
    private var expandWindowJob: Job? = null
    private var lastTrackedTailId: String? = null
    private var lastTrackedCount: Int = 0
    private var ownUsername: String = ""
    private var isSubscribed: Boolean = false

    init {
        viewModelScope.launch { authRepository.session.collect { state ->
            val user = (state as? SessionState.Authorized)?.user
            ownUsername = user?.username.orEmpty()
            isSubscribed = user?.isSubscribed == true
            rebuild()
        } }
        viewModelScope.launch { session.conversations.collect { rebuild() } }
        viewModelScope.launch { session.messages.collect { rebuild() } }
        viewModelScope.launch { session.pinned.collect { rebuild() } }
        viewModelScope.launch { session.scheduled.collect { rebuild() } }
        viewModelScope.launch { session.typing.collect { rebuild() } }
        viewModelScope.launch { session.recording.collect { rebuild() } }
        viewModelScope.launch { session.aiThinking.collect { rebuild() } }
        viewModelScope.launch { session.groupTypingUsers.collect { rebuild() } }
        viewModelScope.launch { session.groupRecordingUsers.collect { rebuild() } }
        viewModelScope.launch { session.groupMembers.collect { rebuild() } }
        viewModelScope.launch { session.uploadingBatches.collect { rebuild() } }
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
                        state.copy(
                            composer = state.composer.copy(
                                text = saved,
                                canSend = computeCanSend(state.composer.copy(text = saved)),
                            ),
                        )
                    }
                }
            }
        }
        viewModelScope.launch { session.hasOlder.collect { rebuild() } }
        viewModelScope.launch {
            session.isLoadingHistory.collect { loading ->
                if (loading) {
                    renderedWindow = RenderChunk
                } else {
                    renderedWindow = maxOf(renderedWindow, currentMessages().size)
                }
                mutableUiState.update { it.copy(isLoadingHistory = loading) }
                rebuild()
            }
        }
        viewModelScope.launch {
            session.isLoadingOlder.collect { loading ->
                mutableUiState.update { it.copy(isLoadingOlder = loading) }
            }
        }
        viewModelScope.launch {
            session.uploadingImages.collect { uploads ->
                mutableUiState.update { it.copy(uploadingImages = (uploads[conversationId] ?: 0) > 0) }
            }
        }
        viewModelScope.launch { peerPresence.collect { rebuild() } }
        viewModelScope.launch { pendingAttachments.collect { rebuild() } }
        viewModelScope.launch { gameInfoState.collect { rebuild() } }
        viewModelScope.launch { selectedIds.collect { rebuild() } }
        viewModelScope.launch { mentionProfilesState.collect { rebuild() } }
        viewModelScope.launch { transcribingState.collect { rebuild() } }
        viewModelScope.launch { poofingIds.collect { rebuild() } }
        viewModelScope.launch { selectedMemberIds.collect { rebuild() } }
        viewModelScope.launch { memberCandidates.collect { rebuild() } }
        viewModelScope.launch { memberCandidatesLoading.collect { rebuild() } }
        viewModelScope.launch { memberCandidatesHasMore.collect { rebuild() } }
        viewModelScope.launch { groupBusy.collect { rebuild() } }
        viewModelScope.launch { groupError.collect { rebuild() } }
        viewModelScope.launch { dialogState.collect { rebuild() } }
        viewModelScope.launch {
            realtimeSocket.events.collect { event ->
                if (event.type == PresenceEventType) {
                    onPresence(event.payload as? JsonObject ?: return@collect)
                }
            }
        }
        viewModelScope.launch {
            realtimeSocket.isConnected.collect { connected ->
                if (connected) watchCurrentPresence(force = true)
            }
        }
        viewModelScope.launch {
            session.messages.collect { state ->
                resolveMessageEmojiUrls(state[conversationId].orEmpty())
            }
        }
        viewModelScope.launch { linkPreviewsState.collect { rebuild() } }
        loadEmojiCatalog()
        viewModelScope.launch {
            session.setActiveConversation(conversationId)
            session.openConversation(conversationId)
            rebuild()
        }
    }

    override fun onCleared() {
        flushDraft()
        session.stopTyping(conversationId)
        session.stopRecording(conversationId)
        super.onCleared()
    }

    fun refresh() {
        viewModelScope.launch {
            session.openConversation(conversationId)
            rebuild()
        }
    }

    fun expandRenderWindow() {
        val messages = currentMessages()
        if (renderedWindow < messages.size) {
            renderedWindow = minOf(messages.size, renderedWindow + RenderChunk)
            rebuild()
            return
        }
        if (session.isLoadingOlder.value || mutableUiState.value.isLoadingOlder) return
        if (session.hasOlder.value[conversationId] != true) return
        if (expandWindowJob?.isActive == true) return
        expandWindowJob = viewModelScope.launch {
            val before = currentMessages().size
            session.loadOlderMessages(conversationId)
            val after = currentMessages().size
            val added = after - before
            if (added > 0) {
                renderedWindow = minOf(after, renderedWindow + maxOf(RenderChunk, added))
                rebuild()
            }
        }
    }

    fun onVisibleMessage(messageId: String) {
        session.markRead(conversationId, messageId)
    }

    fun onDraftChange(value: String) {
        val composer = mutableUiState.value.composer
        val next = composer.copy(text = value)
        mutableUiState.update { state ->
            state.copy(composer = next.copy(canSend = computeCanSend(next)))
        }
        resolveEmojiUrls(listOf(value))
        session.notifyTyping(conversationId)
        scheduleDraftSave()
        updateLinkPreview(value)
    }

    fun disableLinkPreview() {
        linkPreviewJob?.cancel()
        mutableUiState.update { state ->
            state.copy(
                composer = state.composer.copy(
                    linkPreview = null,
                    linkPreviewOff = true,
                    linkPreviewUrl = "",
                ),
            )
        }
    }

    fun enableLinkPreview() {
        mutableUiState.update { state ->
            state.copy(composer = state.composer.copy(linkPreviewOff = false, linkPreviewUrl = ""))
        }
        updateLinkPreview(mutableUiState.value.composer.text)
    }

    private fun updateLinkPreview(text: String) {
        linkPreviewJob?.cancel()
        val composer = mutableUiState.value.composer
        if (composer.editingMessageId != null || composer.linkPreviewOff) {
            if (composer.linkPreview != null || composer.linkPreviewUrl.isNotEmpty()) {
                mutableUiState.update { state ->
                    state.copy(composer = state.composer.copy(linkPreview = null, linkPreviewUrl = ""))
                }
            }
            return
        }
        val url = extractFirstLink(text)
        if (url.isBlank()) {
            if (composer.linkPreview != null || composer.linkPreviewUrl.isNotEmpty()) {
                mutableUiState.update { state ->
                    state.copy(composer = state.composer.copy(linkPreview = null, linkPreviewUrl = ""))
                }
            }
            return
        }
        if (composer.linkPreviewUrl == url && composer.linkPreview != null) return
        linkPreviewJob = viewModelScope.launch {
            delay(LinkPreviewDebounceMillis)
            val loaded = linkPreviewRepository.load(url)
            val current = mutableUiState.value.composer
            if (current.editingMessageId != null || current.linkPreviewOff) return@launch
            if (extractFirstLink(current.text) != url) return@launch
            mutableUiState.update { state ->
                state.copy(composer = state.composer.copy(linkPreview = loaded, linkPreviewUrl = url))
            }
        }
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
        val files = pendingAttachments.value
        if (text.isBlank() && files.isEmpty() && composer.quote == null) return

        val images = files.mapNotNull { pendingAttachmentData[it.id] }
        mutableUiState.update { it.copy(composer = it.composer.copy(isSending = true)) }
        viewModelScope.launch {
            val sent = session.sendMessage(
                conversationId = conversationId,
                text = text,
                images = images,
                quote = composer.quote,
                noPreview = composer.linkPreviewOff && composer.linkPreviewUrl.isNotBlank(),
            )
            if (sent) {
                cancelDraftSave()
                session.saveDraft(conversationId, "")
                clearComposerAfterSend()
                session.stopTyping(conversationId)
                mutableEffects.tryEmit(ChatEffect.ScrollToBottom(animate = true))
            } else {
                mutableUiState.update {
                    it.copy(
                        composer = it.composer.copy(isSending = false),
                        error = "send_failed",
                    )
                }
                mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.SendFailed))
            }
        }
    }

    fun schedule(scheduledAtMillis: Long) {
        val composer = mutableUiState.value.composer
        if (composer.isSending || composer.editingMessageId != null) return
        val text = composer.text
        val files = pendingAttachments.value
        if (text.isBlank() && files.isEmpty() && composer.quote == null) return
        val images = files.mapNotNull { pendingAttachmentData[it.id] }
        mutableUiState.update { it.copy(composer = it.composer.copy(isSending = true)) }
        viewModelScope.launch {
            val ok = session.scheduleMessage(
                conversationId = conversationId,
                text = text,
                scheduledAtMillis = scheduledAtMillis,
                images = images,
                quote = composer.quote,
                noPreview = composer.linkPreviewOff && composer.linkPreviewUrl.isNotBlank(),
            )
            if (ok) {
                cancelDraftSave()
                session.saveDraft(conversationId, "")
                clearComposerAfterSend()
                session.stopTyping(conversationId)
                mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.Scheduled))
                session.loadScheduledMessages(conversationId)
            } else {
                mutableUiState.update { it.copy(composer = it.composer.copy(isSending = false)) }
                mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.ScheduleFailed))
            }
        }
    }

    private fun clearComposerAfterSend() {
        mutableUiState.update { state ->
            state.copy(
                composer = ComposerUiState(isBlocked = state.composer.isBlocked),
                isEmojiPickerOpen = false,
            )
        }
        pendingAttachments.value = emptyList()
        pendingAttachmentData.clear()
        linkPreviewJob?.cancel()
    }

    private fun submitEdit(messageId: String, text: String) {
        if (text.isBlank()) return
        mutableUiState.update { it.copy(composer = it.composer.copy(isSending = true)) }
        viewModelScope.launch {
            val updated = session.editMessage(conversationId, messageId, text)
            mutableUiState.update { state ->
                if (updated) {
                    state.copy(composer = ComposerUiState(isBlocked = state.composer.isBlocked))
                } else {
                    state.copy(composer = state.composer.copy(isSending = false))
                }
            }
            if (updated) {
                draftRestored = true
                restoreDraft()
            }
        }
    }

    fun attachFiles(uris: List<String>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var room = ChatMaxAttachments - pendingAttachments.value.size
            if (room <= 0) {
                mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.FileLimitReached))
                return@launch
            }
            val added = mutableListOf<PendingAttachmentUi>()
            var error: ChatToastKind? = null
            for (uri in uris) {
                if (room <= 0) {
                    error = error ?: ChatToastKind.FileLimitReached
                    break
                }
                when (val result = chatFileSource.read(uri)) {
                    is ChatFileResult.Ready -> {
                        val file = result.file
                        val id = "att-${UUID.randomUUID()}"
                        pendingAttachmentData[id] = OutgoingImage(
                            bytes = file.bytes,
                            mime = file.mime,
                            name = file.name,
                            originalSize = file.bytes.size.toLong(),
                            durationMs = file.durationMs,
                            skipCompress = true,
                        )
                        added += PendingAttachmentUi(
                            id = id,
                            uri = uri,
                            kind = attachmentKind(file.mime),
                            name = file.name,
                            mime = file.mime,
                            size = file.bytes.size.toLong(),
                            durationMs = file.durationMs,
                        )
                        room--
                    }

                    is ChatFileResult.TooLarge -> error = error ?: ChatToastKind.FileTooLarge
                    ChatFileResult.Unsupported, ChatFileResult.Unreadable ->
                        error = error ?: ChatToastKind.FileUnsupported
                }
            }
            if (added.isNotEmpty()) {
                pendingAttachments.update { it + added }
            }
            error?.let { mutableEffects.tryEmit(ChatEffect.Toast(it)) }
        }
    }

    fun removePendingAttachment(id: String) {
        pendingAttachments.update { current -> current.filterNot { it.id == id } }
        pendingAttachmentData.remove(id)
    }

    fun startEdit(messageId: String) {
        val message = currentMessages().firstOrNull { it.id == messageId } ?: return
        if (message.senderId != session.currentUserId) return
        flushDraft()
        updateLinkPreview("")
        mutableUiState.update { state ->
            state.copy(
                composer = state.composer.copy(
                    text = message.text,
                    editingMessageId = messageId,
                    quote = null,
                    quoteAuthor = "",
                    quotePreview = "",
                    attachments = emptyList(),
                    canSend = message.text.isNotBlank(),
                    linkPreview = null,
                    linkPreviewUrl = "",
                ),
            )
        }
        pendingAttachments.value = emptyList()
        pendingAttachmentData.clear()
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

    fun editLastOwnMessage() {
        val composer = mutableUiState.value.composer
        if (composer.isBlocked) return
        if (composer.editingMessageId != null || composer.quote != null || composer.text.isNotBlank()) return
        if (pendingAttachments.value.isNotEmpty()) return
        val myId = session.currentUserId
        val message = currentMessages().lastOrNull { candidate ->
            candidate.senderId == myId &&
                candidate.delivery == MessageDelivery.Sent &&
                candidate.scheduledAtMillis == null &&
                candidate.serviceEvent == null &&
                stripGameInviteMarkers(stripImageMarkers(candidate.text)).isNotBlank()
        } ?: return
        startEdit(message.id)
    }

    fun startQuote(messageId: String, selection: String) {
        val message = currentMessages().firstOrNull { it.id == messageId } ?: return
        val conversation = currentConversation()
        val myId = session.currentUserId
        val isOwn = message.senderId == myId
        val attachmentName = message.allAttachments
            .firstOrNull { attachmentKind(it.mime) != AttachmentKind.Image }
            ?.name
            .orEmpty()
        val text = selection.trim()
            .ifBlank { stripGameInviteMarkers(stripImageMarkers(message.text)) }
            .ifBlank { attachmentName }
        val hasImage = message.images.isNotEmpty()
        if (text.isBlank() && !hasImage) return
        val author = when {
            isOwn -> ""
            conversation?.isGroup == true -> groupMemberName(message.senderId)
            else -> conversation?.peerUsername.orEmpty()
        }
        val payloadUsername = when {
            isOwn -> ownUsername
            else -> author
        }
        val draft = MessageQuoteDraft(
            messageId = message.id,
            senderId = message.senderId,
            username = payloadUsername,
            text = text,
            hasImage = hasImage,
        )
        mutableUiState.update { state ->
            val updated = state.composer.copy(
                editingMessageId = null,
                quote = draft,
                quoteAuthor = author,
                quotePreview = text,
            )
            state.copy(
                composer = updated.copy(canSend = computeCanSend(updated)),
            )
        }
    }

    fun cancelQuote() {
        mutableUiState.update { state ->
            state.copy(
                composer = state.composer.copy(
                    quote = null,
                    quoteAuthor = "",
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

    private fun loadEmojiCatalog() {
        if (emojiCatalogLoading) return
        emojiCatalogLoading = true
        viewModelScope.launch {
            val collected = mutableMapOf<String, String>()
            var page = 1
            while (page <= MaxEmojiCatalogPages) {
                val payload = when (val result = emojisRepository.fetchPage(page = page, limit = EmojiPageSize)) {
                    is AuthResult.Success -> result.value
                    is AuthResult.Failure -> break
                }
                if (page == 1 && emojisState.value.isEmpty()) {
                    emojisState.value = payload.items
                }
                payload.items.forEach { emoji ->
                    val name = emoji.name.trim().lowercase()
                    if (name.isNotEmpty() && emoji.url.isNotBlank()) {
                        collected[name] = emoji.url
                    }
                }
                if (page >= payload.totalPages) break
                page += 1
            }
            if (collected.isNotEmpty()) {
                emojiUrlsState.value = emojiUrlsState.value + collected
            }
            emojiCatalogLoading = false
        }
    }

    fun loadMoreEmojis() {
        if (emojisLoading) return
        viewModelScope.launch {
            val nextPage = emojisState.value.size / EmojiPageSize + 1
            val result = emojisRepository.fetchPage(page = nextPage, limit = EmojiPageSize)
            if (result is AuthResult.Success) {
                val existing = emojisState.value.map { it.id }.toSet()
                val fresh = result.value.items.filter { it.id !in existing }
                if (fresh.isNotEmpty()) emojisState.value = emojisState.value + fresh
                val urls = result.value.items.associate { it.name.lowercase() to it.url }
                emojiUrlsState.value = emojiUrlsState.value + urls
            }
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
                composer = state.composer.copy(text = next, canSend = computeCanSend(state.composer.copy(text = next))),
            )
        }
        session.notifyTyping(conversationId)
        scheduleDraftSave()
        updateLinkPreview(mutableUiState.value.composer.text)
    }

    fun deleteMessage(messageId: String) {
        if (messageId in poofingIds.value) return
        if (mutableUiState.value.composer.editingMessageId == messageId) cancelEdit()
        poofingIds.update { it + messageId }
        viewModelScope.launch {
            delay(PoofDeleteMillis)
            session.deleteMessage(conversationId, messageId)
            poofingIds.update { it - messageId }
        }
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
        clearSelection()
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
        if (targets.isEmpty()) return
        poofingIds.update { it + targets }
        viewModelScope.launch {
            delay(PoofDeleteMillis)
            targets.forEach { session.deleteMessage(conversationId, it) }
            poofingIds.update { it - targets.toSet() }
        }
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
        val textable = messages.filter {
            it.text.isNotBlank() || it.allAttachments.isNotEmpty()
        }
        if (textable.isEmpty()) return
        forwardingMessages.clear()
        forwardingMessages += textable.map { it.id }
        val targets = session.conversations.value
            .filterNot { it.id == conversationId }
            .filterNot { it.isBlocked }
            .map {
                ForwardTargetUi(
                    id = it.id,
                    peerUsername = it.peerUsername,
                    peerAvatar = if (it.isGroup) it.avatar else it.peerAvatar,
                    peerUserId = it.peerUserId,
                    isGroup = it.isGroup,
                    isNotes = it.isNotes,
                    isService = !it.isGroup && it.peerIsService,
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
                val files = message.allAttachments.mapNotNull { attachment ->
                    session.decryptAttachment(conversationId, message, attachment)?.let { bytes ->
                        OutgoingImage(
                            bytes = bytes,
                            mime = attachment.mime,
                            name = attachment.name,
                            originalSize = if (attachment.originalSize > 0) attachment.originalSize else bytes.size.toLong(),
                            durationMs = attachment.durationMs,
                            skipCompress = true,
                        )
                    }
                }
                val text = stripGameInviteMarkers(stripImageMarkers(message.text))
                if (text.isBlank() && files.isEmpty()) continue
                val sent = session.sendMessage(
                    conversationId = targetId,
                    text = text,
                    images = files,
                    quote = null,
                    forwarded = forwardedSnapshot(message),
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
        if (messageId.isBlank()) return
        viewModelScope.launch {
            var messages = currentMessages()
            var loadedPages = 0
            while (
                messages.none { it.id == messageId } &&
                session.hasOlder.value[conversationId] == true &&
                loadedPages < MessageJumpOlderPageLimit
            ) {
                var waitAttempts = 0
                while (session.isLoadingOlder.value && waitAttempts < MessageJumpWaitAttempts) {
                    delay(MessageJumpWaitMillis)
                    waitAttempts++
                }
                val before = messages.size
                session.loadOlderMessages(conversationId)
                messages = currentMessages()
                loadedPages++
                if (messages.size == before) break
            }
            val messageIndex = messages.indexOfFirst { it.id == messageId }
            if (messageIndex < 0) return@launch
            val neededWindow = messages.size - messageIndex
            if (neededWindow > renderedWindow) {
                renderedWindow = minOf(messages.size, neededWindow + RenderChunk)
            }
            rebuild()
            mutableEffects.tryEmit(ChatEffect.ScrollToMessage(messageId))
        }
    }

    fun openScheduledView() {
        dialogState.update { it.copy(isScheduledViewOpen = true) }
        viewModelScope.launch { session.loadScheduledMessages(conversationId) }
    }

    fun closeScheduledView() {
        dialogState.update { it.copy(isScheduledViewOpen = false) }
    }

    fun cancelScheduled(messageId: String) {
        viewModelScope.launch {
            val ok = session.cancelScheduledMessage(conversationId, messageId)
            mutableEffects.tryEmit(
                ChatEffect.Toast(
                    if (ok) ChatToastKind.ScheduledCancelled else ChatToastKind.CancelScheduledFailed,
                ),
            )
        }
    }

    fun transcribeVoice(messageId: String, attachmentIndex: Int) {
        val key = "$messageId:$attachmentIndex"
        if (key in transcribingState.value) return
        transcribingState.update { it + key }
        viewModelScope.launch {
            val ok = session.transcribeVoice(conversationId, messageId, attachmentIndex)
            transcribingState.update { it - key }
            if (!ok) mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.TranscribeFailed))
        }
    }

    fun notifyRecordingStarted() {
        session.notifyRecording(conversationId)
    }

    fun notifyRecordingStopped() {
        session.stopRecording(conversationId)
    }

    fun sendVoice(bytes: ByteArray, mime: String, durationMs: Long) {
        if (bytes.isEmpty()) return
        session.stopRecording(conversationId)
        viewModelScope.launch {
            val ok = session.sendMessage(
                conversationId = conversationId,
                text = "",
                images = listOf(
                    OutgoingImage(
                        bytes = bytes,
                        mime = mime.ifBlank { VoiceMime },
                        name = "",
                        originalSize = bytes.size.toLong(),
                        durationMs = durationMs,
                        skipCompress = true,
                    ),
                ),
            )
            if (ok) {
                session.stopTyping(conversationId)
                mutableEffects.tryEmit(ChatEffect.ScrollToBottom(animate = true))
            } else {
                mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.SendFailed))
            }
        }
    }

    suspend fun loadAttachment(messageId: String, attachmentIndex: Int): ByteArray? {
        val message = currentMessages().firstOrNull { it.id == messageId } ?: return null
        val attachment = message.allAttachments.getOrNull(attachmentIndex) ?: return null
        return session.decryptAttachment(conversationId, message, attachment)
    }

    suspend fun loadFile(messageId: String, attachmentIndex: Int): LoadedFile? {
        val message = currentMessages().firstOrNull { it.id == messageId } ?: return null
        val attachment = message.allAttachments.getOrNull(attachmentIndex) ?: return null
        val bytes = session.decryptAttachment(conversationId, message, attachment) ?: return null
        return LoadedFile(
            bytes = bytes,
            mime = attachment.mime,
            name = attachment.name.ifBlank {
                attachment.mime.substringAfterLast('/').ifBlank { "file" }
            },
        )
    }

    suspend fun loadImage(messageId: String, attachmentIndex: Int): ByteArray? =
        loadAttachment(messageId, attachmentIndex)

    fun openGroupInfo() {
        dialogState.update { it.copy(isGroupInfoOpen = true) }
        viewModelScope.launch { session.fetchGroup(conversationId) }
    }

    fun closeGroupInfo() {
        dialogState.update { it.copy(isGroupInfoOpen = false) }
    }

    fun openGroupEdit() {
        groupError.value = null
        dialogState.update { it.copy(isGroupInfoOpen = false, isGroupEditOpen = true) }
    }

    fun closeGroupEdit() {
        dialogState.update { it.copy(isGroupEditOpen = false) }
    }

    fun openGroupInvite() {
        groupError.value = null
        selectedMemberIds.value = emptySet()
        memberCandidates.value = emptyList()
        memberCandidatesOffset = 0
        memberCandidatesQuery = ""
        dialogState.update { it.copy(isGroupInfoOpen = false, isGroupInviteOpen = true) }
        loadMemberCandidates("", reset = true)
    }

    fun closeGroupInvite() {
        dialogState.update { it.copy(isGroupInviteOpen = false) }
        selectedMemberIds.value = emptySet()
    }

    fun requestLeaveGroup() {
        groupError.value = null
        dialogState.update { it.copy(isGroupInfoOpen = false, isLeaveGroupOpen = true) }
    }

    fun dismissLeaveGroup() {
        dialogState.update { it.copy(isLeaveGroupOpen = false) }
    }

    fun toggleMemberCandidate(userId: String) {
        selectedMemberIds.update { current ->
            if (userId in current) current - userId else current + userId
        }
    }

    fun clearGroupError() {
        groupError.value = null
    }

    fun loadMemberCandidates(query: String, reset: Boolean) {
        if (memberCandidatesLoading.value && !reset) return
        if (reset) {
            memberCandidatesOffset = 0
            memberCandidates.value = emptyList()
            memberCandidatesHasMore.value = true
            memberCandidatesLoading.value = false
        }
        if (!memberCandidatesHasMore.value) return
        memberCandidatesQuery = query
        val token = ++memberCandidatesRequest
        memberCandidatesLoading.value = true
        viewModelScope.launch {
            when (
                val result = messagesRepository.fetchMemberCandidates(
                    query = query.trim(),
                    limit = MemberCandidatesPageSize,
                    offset = memberCandidatesOffset,
                    conversationId = conversationId,
                )
            ) {
                is AuthResult.Success -> {
                    if (token != memberCandidatesRequest) return@launch
                    val existing = memberCandidates.value.map { it.id }.toSet()
                    val fresh = result.value.users.filter { it.id !in existing }.map { it.toUi() }
                    memberCandidates.value = memberCandidates.value + fresh
                    memberCandidatesOffset += MemberCandidatesPageSize
                    memberCandidatesHasMore.value = result.value.hasMore
                }

                is AuthResult.Failure -> {
                    if (token == memberCandidatesRequest) memberCandidatesHasMore.value = false
                }
            }
            if (token == memberCandidatesRequest) memberCandidatesLoading.value = false
        }
    }

    fun updateGroup(title: String, description: String, avatarUri: String?) {
        if (groupBusy.value) return
        groupBusy.value = true
        groupError.value = null
        viewModelScope.launch {
            var avatar: String? = null
            if (!avatarUri.isNullOrBlank()) {
                avatar = when (val upload = communityRepository.uploadImage(avatarUri)) {
                    is ImageUploadResult.Success -> upload.image.url
                    else -> {
                        groupBusy.value = false
                        groupError.value = "avatar"
                        return@launch
                    }
                }
            }
            val ok = session.updateGroup(
                conversationId = conversationId,
                title = title,
                description = description,
                avatar = avatar ?: currentConversation()?.avatar.orEmpty(),
            )
            groupBusy.value = false
            if (ok) {
                dialogState.update { it.copy(isGroupEditOpen = false) }
                mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.GroupUpdated))
            } else {
                groupError.value = "update"
                mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.GroupFailed))
            }
        }
    }

    fun inviteSelectedMembers() {
        val ids = selectedMemberIds.value.toList()
        if (ids.isEmpty() || groupBusy.value) return
        groupBusy.value = true
        groupError.value = null
        viewModelScope.launch {
            val ok = session.inviteGroupMembers(conversationId, ids)
            groupBusy.value = false
            if (ok) {
                selectedMemberIds.value = emptySet()
                dialogState.update { it.copy(isGroupInviteOpen = false) }
                mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.MembersInvited))
            } else {
                groupError.value = "invite"
                mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.GroupFailed))
            }
        }
    }

    fun removeGroupMember(userId: String) {
        if (groupBusy.value) return
        groupBusy.value = true
        groupError.value = null
        viewModelScope.launch {
            val ok = session.removeGroupMember(conversationId, userId)
            groupBusy.value = false
            if (ok) {
                if (userId == session.currentUserId) {
                    dialogState.update { it.copy(isGroupInfoOpen = false) }
                    mutableEffects.tryEmit(ChatEffect.Close)
                } else {
                    mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.MemberRemoved))
                }
            } else {
                groupError.value = "remove"
                mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.GroupFailed))
            }
        }
    }

    fun leaveGroup() {
        if (groupBusy.value) return
        groupBusy.value = true
        groupError.value = null
        viewModelScope.launch {
            val ok = session.leaveGroup(conversationId)
            groupBusy.value = false
            if (ok) {
                dialogState.update { it.copy(isLeaveGroupOpen = false, isGroupInfoOpen = false) }
                mutableEffects.tryEmit(ChatEffect.Close)
            } else {
                groupError.value = "leave"
                mutableEffects.tryEmit(ChatEffect.Toast(ChatToastKind.GroupFailed))
            }
        }
    }

    fun retryLoad() {
        refresh()
    }

    fun consumeError() {
        mutableUiState.update { it.copy(error = null) }
    }

    internal fun extractLink(text: String): String = extractFirstLink(text)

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
            pendingAttachments.value.isNotEmpty() ||
            composer.quote != null
        if (!hasContent) return false
        return session.canSendMessage(conversationId) || composer.editingMessageId != null
    }

    private fun rebuild() {
        val conversation = currentConversation()
        val messages = currentMessages()
        val pinnedMessages = session.pinned.value[conversationId].orEmpty()
        val scheduledMessages = session.scheduled.value[conversationId].orEmpty()
        val typing = session.typing.value[conversationId] == true
        val presence = peerPresence.value
        val myId = session.currentUserId
        val selected = selectedIds.value
        val composer = mutableUiState.value.composer
        val dialogs = dialogState.value
        val groupTypingIds = if (conversation?.isGroup == true) {
            session.groupTypingUsers.value[conversationId].orEmpty()
        } else {
            emptyList()
        }
        val typingMembers = session.groupMembers.value[conversationId]
            ?: conversation?.members.orEmpty()
        val typingUsers = resolveGroupTypingUsers(groupTypingIds, typingMembers)

        if (conversation != null) {
            watchCurrentPresence()
        }

        val header = conversation?.let {
            toHeader(
                conversation = it,
                presence = presence,
                typing = typing,
                typingUsers = typingUsers,
                typingUserCount = groupTypingIds.size,
            )
        }
        val tailMessage = messages.lastOrNull()
        val tailId = tailMessage?.id
        val newTail = lastTrackedTailId != null && lastTrackedTailId != tailId && messages.size > lastTrackedCount
        if (newTail) {
            renderedWindow = minOf(messages.size, renderedWindow + (messages.size - lastTrackedCount))
        }
        lastTrackedTailId = tailId
        lastTrackedCount = messages.size
        // Своё сообщение, отправленное с другого устройства, показываем так же,
        // как локальную отправку: прокручиваем ленту к нему вниз.
        if (newTail && tailMessage != null &&
            tailMessage.senderId == myId && tailMessage.delivery == MessageDelivery.Sent
        ) {
            mutableEffects.tryEmit(ChatEffect.ScrollToBottom(animate = true))
        }
        val window = messages.takeLast(renderedWindow.coerceAtLeast(1))
        resolveLinkPreviews(window)
        resolveGameInfos(window)
        resolveMentionProfiles(window, conversation)
        val feed = buildFeed(
            messages = window,
            conversation = conversation,
            myId = myId,
            selected = selected,
        )
        val pinnedUi = pinnedMessages.map { toMessageUi(it, conversation, myId, selected, forcedOwn = false) }
        val scheduledUi = scheduledMessages.map {
            toMessageUi(it, conversation, myId, emptySet(), forcedOwn = true, scheduled = true)
        }

        val selectedMessages = messages.filter { it.id in selected }
        val canEdit = selectedMessages.size == 1 && selectedMessages.first().senderId == myId
        val canDelete = selectedMessages.isNotEmpty() && selectedMessages.all { it.senderId == myId }
        val canPin = selectedMessages.size == 1 && selectedMessages.first().delivery == MessageDelivery.Sent
        val selectedPinned = selectedMessages.singleOrNull()?.pinnedAtMillis != null

        val updatedComposer = composer.copy(
            isBlocked = conversation?.isBlocked == true,
            isBlockedByMe = conversation?.blockState == ConversationBlockState.BlockedMe,
            canSend = computeCanSend(composer),
            attachments = pendingAttachments.value,
        )

        val membersUi = session.groupMembers.value[conversationId]?.map { it.toUi(myId) }
            ?: conversation?.members?.map { it.toUi(myId) }.orEmpty()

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
                isSubscribed = isSubscribed,
                mentionProfiles = mentionProfilesState.value,
                transcribing = transcribingState.value,
                scheduled = scheduledUi,
                isScheduledViewOpen = dialogs.isScheduledViewOpen,
                uploadingBatches = session.uploadingBatches.value[conversationId].orEmpty(),
                groupMembers = membersUi,
                isGroupInfoOpen = dialogs.isGroupInfoOpen,
                isGroupEditOpen = dialogs.isGroupEditOpen,
                isGroupInviteOpen = dialogs.isGroupInviteOpen,
                isLeaveGroupOpen = dialogs.isLeaveGroupOpen,
                memberCandidates = memberCandidates.value,
                memberCandidatesLoading = memberCandidatesLoading.value,
                memberCandidatesHasMore = memberCandidatesHasMore.value,
                selectedMemberIds = selectedMemberIds.value,
                groupBusy = groupBusy.value,
                groupError = groupError.value,
            )
        }
    }

    private fun toHeader(
        conversation: Conversation,
        presence: PeerPresence?,
        typing: Boolean,
        typingUsers: List<TypingUserUi>,
        typingUserCount: Int,
    ): ChatHeaderUi {
        val online = presence?.online ?: false
        val battery = presence?.battery?.takeIf { online }
        val recording = if (conversation.isGroup) {
            session.groupRecordingUsers.value[conversation.id].orEmpty().isNotEmpty()
        } else {
            session.recording.value[conversation.id] == true
        }
        val effectiveTyping = if (conversation.isGroup) {
            typingUserCount > 0
        } else {
            typing
        }
        return ChatHeaderUi(
            conversationId = conversation.id,
            peerUsername = conversation.peerUsername,
            peerAvatar = conversation.peerAvatar,
            peerUserId = conversation.peerUserId,
            online = online,
            away = online && presence?.away == true,
            device = presence?.device.orEmpty(),
            lastSeenMillis = presence?.lastSeenMillis ?: conversation.peerLastSeenMillis,
            lastSeenDevice = presence?.lastSeenDevice?.ifBlank { conversation.peerLastSeenDevice }
                ?: conversation.peerLastSeenDevice,
            typing = effectiveTyping,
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
            peerLowBattery = battery != null && battery < LowBatteryThreshold && !(presence?.batteryCharging ?: false),
            canWrite = session.canSendMessage(conversation.id),
            isGroup = conversation.isGroup,
            title = conversation.title,
            groupAvatar = conversation.avatar,
            onlineCount = conversation.onlineCount,
            isNotes = conversation.isNotes,
            isService = conversation.peerIsService,
            recording = recording,
            aiThinking = session.aiThinking.value[conversation.id] == true,
            isGroupOwner = conversation.isOwner || conversation.ownerId == session.currentUserId,
            groupDescription = conversation.description,
            memberCount = conversation.memberCount,
            typingUsers = if (conversation.isGroup) typingUsers.take(MaxGroupTypingUsers) else emptyList(),
            typingUserCount = if (conversation.isGroup) typingUserCount else 0,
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
        val isGroup = conversation?.isGroup == true
        messages.forEachIndexed { index, message ->
            val date = Instant.ofEpochMilli(message.createdAtMillis).atZone(zone).toLocalDate()
            if (date != currentDate) {
                currentDate = date
                items += ChatFeedItem.DateHeader(date = date, key = "date-$date")
            }
            val incomingGroup = isGroup && message.senderId != myId
            val previous = messages.getOrNull(index - 1)
            val next = messages.getOrNull(index + 1)
            items += ChatFeedItem.Bubble(
                toMessageUi(
                    message = message,
                    conversation = conversation,
                    myId = myId,
                    selected = selected,
                    forcedOwn = false,
                    showSenderName = incomingGroup && previous?.senderId != message.senderId,
                    showSenderAvatar = incomingGroup && next?.senderId != message.senderId,
                    senderAvatarSlot = incomingGroup,
                ),
            )
        }
        return items
    }

    private fun toMessageUi(
        message: DmMessage,
        conversation: Conversation?,
        myId: String?,
        selected: Set<String>,
        forcedOwn: Boolean,
        scheduled: Boolean = false,
        showSenderName: Boolean = false,
        showSenderAvatar: Boolean = false,
        senderAvatarSlot: Boolean = false,
    ): ChatMessageUi {
        val isOwn = forcedOwn || message.senderId == myId
        val quote = message.quote
        val quoteIsOwn = quote != null && quote.senderId == myId
        val quoteAuthor = when {
            quote == null -> ""
            quote.senderId == myId -> ""
            quote.username.isNotBlank() -> quote.username
            conversation?.isGroup == true -> groupMemberName(quote.senderId)
            else -> conversation?.peerUsername.orEmpty()
        }
        val text = stripGameInviteMarkers(stripImageMarkers(message.text))
        val myReaction = message.reactions.firstOrNull { myId != null && myId in it.userIds }?.name.orEmpty()
        val attachments = message.allAttachments.mapIndexed { index, attachment ->
            val kind = attachmentKind(attachment.mime)
            ChatAttachmentUi(
                index = index,
                kind = kind,
                url = attachment.url,
                mime = attachment.mime,
                name = attachment.name,
                size = if (attachment.originalSize > 0) attachment.originalSize else attachment.size,
                durationMs = attachment.durationMs,
                isVoice = kind == AttachmentKind.Audio && attachment.name.isBlank(),
                transcript = message.transcriptFor(index),
            )
        }
        val mentionsEnabled = conversation != null && !conversation.isNotes
        val mentionCardsEnabled = mentionsEnabled && !conversation.isGroup
        val senderMember = if (conversation?.isGroup == true && message.senderId != myId) {
            groupMemberFor(message.senderId, conversation)
        } else {
            null
        }
        val senderName = when {
            message.senderId == myId -> ""
            senderMember != null && senderMember.username.isNotBlank() -> senderMember.username
            conversation?.isGroup == true -> groupMemberNameFor(message.senderId, conversation)
            else -> conversation?.peerUsername.orEmpty()
        }
        val serviceEvent = message.serviceEvent?.takeIf { event ->
            !isOwn &&
                event.isSupported &&
                conversation != null &&
                conversation.peerIsService &&
                message.senderId == conversation.peerUserId
        }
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
            senderId = message.senderId,
            senderUsername = senderName,
            senderAvatar = senderMember?.avatar.orEmpty(),
            senderNameColor = senderMember?.nameColor.orEmpty(),
            senderNameAnimation = senderMember?.nameAnimation.orEmpty(),
            senderSubscribed = senderMember?.isSubscribed == true,
            showSenderName = showSenderName,
            showSenderAvatar = showSenderAvatar,
            senderAvatarSlot = senderAvatarSlot,
            quoteAuthor = quoteAuthor,
            quoteIsOwn = quoteIsOwn,
            quoteText = stripGameInviteMarkers(stripImageMarkers(quote?.text.orEmpty())),
            quoteMessageId = quote?.messageId.orEmpty(),
            quoteHasImage = quote?.hasImage == true,
            attachments = attachments,
            reactions = message.reactions,
            myReactionName = myReaction,
            isSelected = message.id in selected,
            undecryptable = text.isBlank() && attachments.isEmpty() && !message.forwarded &&
                parseGameInvite(message.text) == null && serviceEvent == null,
            linkPreview = if (message.noPreview) null else linkPreviewsState.value[extractFirstLink(text)],
            gameInvite = parseGameInvite(message.text)?.let { invite ->
                val game = gameInfoState.value[invite.gameId]
                GameInviteUi(
                    gameId = invite.gameId,
                    room = invite.room,
                    createdAtMillis = invite.createdAtMillis,
                    gameTitle = game?.title.orEmpty(),
                    iconUrl = game?.iconPath.orEmpty(),
                )
            },
            serviceEvent = serviceEvent,
            mentionLinks = mentionsEnabled,
            mentionCards = mentionCardsEnabled,
            scheduled = scheduled || message.scheduledAtMillis != null,
            poofing = message.id in poofingIds.value,
        )
    }

    private fun groupMemberName(userId: String): String =
        groupMemberNameFor(userId, currentConversation())

    private fun groupMemberFor(userId: String, conversation: Conversation?): GroupMember? {
        val members = session.groupMembers.value[conversationId]
            ?: conversation?.members
            ?: return null
        return members.firstOrNull { it.userId == userId }
    }

    private fun groupMemberNameFor(userId: String, conversation: Conversation?): String =
        groupMemberFor(userId, conversation)?.username.orEmpty()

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

    private fun resolveMessageEmojiUrls(messages: List<DmMessage>) {
        val texts = buildList {
            messages.forEach { message ->
                add(message.text)
                message.quote?.text?.let(::add)
            }
            add(mutableUiState.value.composer.text)
        }
        resolveEmojiUrls(texts)
    }

    private fun resolveEmojiUrls(texts: List<String>) {
        val names = buildSet {
            texts.forEach { text -> addAll(findEmojiNames(text)) }
        }
        val missing = names - emojiUrlsState.value.keys
        if (missing.isEmpty()) return
        viewModelScope.launch {
            val resolved = emojisRepository.resolveUrls(missing.take(EmojiLookupLimit))
            if (resolved.isNotEmpty()) {
                emojiUrlsState.value = emojiUrlsState.value + resolved
            }
        }
    }

    private fun resolveMentionProfiles(messages: List<DmMessage>, conversation: Conversation?) {
        if (conversation == null || conversation.isGroup || conversation.isNotes) return
        val names = messages.takeLast(MentionScanMessages).flatMap { message ->
            extractMentionedUsernames(stripImageMarkers(message.text), 3) +
                extractMentionedUsernames(message.quote?.text.orEmpty(), 3)
        }.filter { it !in mentionProfilesState.value.keys && requestedMentionNames.add(it) }
            .distinct()
            .take(MaxMentionProfiles)
        if (names.isEmpty()) return
        viewModelScope.launch {
            names.forEach { name ->
                when (val result = communityRepository.fetchProfile(name)) {
                    is AuthResult.Success -> {
                        val profile = result.value
                        mentionProfilesState.update { current ->
                            current + (
                                name.lowercase() to MentionProfileUi(
                                    id = profile.id,
                                    username = profile.username.ifBlank { name },
                                    avatar = profile.avatarPath,
                                    bio = profile.bio,
                                    isService = profile.isService,
                                    isSubscribed = profile.isSubscribed,
                                    nameColor = profile.nameColor,
                                    nameAnimation = profile.nameAnimation,
                                )
                                )
                        }
                    }

                    is AuthResult.Failure -> Unit
                }
            }
        }
    }

    private fun forwardedSnapshot(message: DmMessage): ForwardedSnapshot {
        if (message.forwarded && message.forwardedFrom.isNotBlank()) {
            return ForwardedSnapshot(
                username = message.forwardedFrom,
                avatar = message.forwardedAvatar,
                fromId = message.forwardedFromId,
                nameColor = message.forwardedNameColor,
                nameAnimation = message.forwardedNameAnimation,
            )
        }
        val me = (authRepository.session.value as? SessionState.Authorized)?.user
        if (me != null && message.senderId == me.id) {
            return ForwardedSnapshot(
                username = me.username,
                avatar = me.avatar,
                fromId = me.id,
                nameColor = if (me.isSubscribed) me.nameColor else "",
                nameAnimation = if (me.isSubscribed) me.nameAnimation else "",
            )
        }
        val conversation = session.conversations.value.firstOrNull { it.id == message.conversationId }
        val subscribed = conversation?.peerIsSubscribed == true
        return ForwardedSnapshot(
            username = conversation?.peerUsername.orEmpty(),
            avatar = conversation?.peerAvatar.orEmpty(),
            fromId = conversation?.peerUserId.orEmpty(),
            nameColor = if (subscribed) conversation?.peerNameColor.orEmpty() else "",
            nameAnimation = if (subscribed) conversation?.peerNameAnimation.orEmpty() else "",
        )
    }

    private fun resolveGameInfos(messages: List<DmMessage>) {
        if (messages.isEmpty()) return
        val ids = messages.mapNotNull { parseGameInvite(stripImageMarkers(it.text))?.gameId }
            .filter { it !in gameInfoState.value.keys && requestedGameIds.add(it) }
            .take(MaxGameInfos)
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { id ->
                when (val result = catalogRepository.fetchGame(id)) {
                    is AuthResult.Success -> gameInfoState.update { it + (id to result.value) }
                    is AuthResult.Failure -> Unit
                }
            }
        }
    }

    private fun resolveLinkPreviews(messages: List<DmMessage>) {
        if (messages.isEmpty()) return
        val urls = buildSet {
            messages.forEach { message ->
                if (message.noPreview) return@forEach
                val url = extractFirstLink(stripGameInviteMarkers(stripImageMarkers(message.text)))
                if (url.isNotBlank()) add(url)
            }
        }
        val pending = (urls - linkPreviewsState.value.keys).take(MaxLinkPreviews)
        if (pending.isEmpty()) return
        viewModelScope.launch {
            pending.forEach { url ->
                val preview = linkPreviewRepository.load(url)
                linkPreviewsState.update { current -> current + (url to preview) }
            }
        }
    }

    private fun watchCurrentPresence(force: Boolean = false) {
        val conversation = currentConversation() ?: return
        val username = conversation.peerUsername
        if (username.isBlank() || conversation.isGroup || conversation.isNotes) return
        if (!force && username == watchingUsername) return
        watchingUsername = username
        watchPresence(username)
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
            away = payload["away"]?.jsonPrimitive?.booleanOrNull ?: false,
            device = payload["device"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            lastSeenMillis = payload["last_seen"]?.jsonPrimitive?.contentOrNull
                ?.let { parseIsoMillis(it) },
            lastSeenDevice = payload["last_seen_device"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            battery = battery,
            batteryCharging = payload["battery_charging"]?.jsonPrimitive?.booleanOrNull ?: false,
            playingGame = payload["playing_game"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        )
        peerPresence.value = presence
    }

    private data class PeerPresence(
        val online: Boolean,
        val away: Boolean,
        val device: String,
        val lastSeenMillis: Long?,
        val lastSeenDevice: String,
        val battery: Int?,
        val batteryCharging: Boolean,
        val playingGame: String,
    )

    private data class GroupDialogs(
        val isScheduledViewOpen: Boolean = false,
        val isGroupInfoOpen: Boolean = false,
        val isGroupEditOpen: Boolean = false,
        val isGroupInviteOpen: Boolean = false,
        val isLeaveGroupOpen: Boolean = false,
    )

    companion object {
        private const val PresenceEventType = "presence"
        private const val DraftSaveDelayMillis = 700L
        private const val LinkPreviewDebounceMillis = 500L
        private const val PoofDeleteMillis = 400L
        private const val LowBatteryThreshold = 25
        private const val EmojiPageSize = 48
        private const val RenderChunk = 40
    private const val MessageJumpOlderPageLimit = 20
    private const val MessageJumpWaitAttempts = 50
    private const val MessageJumpWaitMillis = 16L
        private const val MaxLinkPreviews = 6
        private const val MaxGameInfos = 6
        private const val MaxEmojiCatalogPages = 10
        private const val EmojiLookupLimit = 24
        private const val MaxMentionProfiles = 6
        private const val MentionScanMessages = 30
        private const val MemberCandidatesPageSize = 20
        private const val VoiceMime = "audio/mp4"

        fun factory(conversationId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as AcinorevApplication
                ChatViewModel(
                    conversationId = conversationId,
                    session = application.container.messengerSession,
                    realtimeSocket = application.container.realtimeSocket,
                    chatFileSource = application.container.chatFileSource,
                    emojisRepository = application.container.emojisRepository,
                    linkPreviewRepository = application.container.linkPreviewRepository,
                    catalogRepository = application.container.catalogRepository,
                    authRepository = application.container.authRepository,
                    messagesRepository = application.container.messagesRepository,
                    communityRepository = application.container.communityRepository,
                )
            }
        }
    }
}

private fun parseIsoMillis(value: String): Long? =
    runCatching { java.time.OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()

private fun stripMarkers(text: String): String = stripGameInviteMarkers(stripImageMarkers(text))
