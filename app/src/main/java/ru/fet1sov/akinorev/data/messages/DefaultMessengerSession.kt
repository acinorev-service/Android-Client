package ru.fet1sov.akinorev.data.messages

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.realtime.RealtimeEvent
import ru.fet1sov.akinorev.data.realtime.RealtimeSocket
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.CdnApi
import ru.fet1sov.akinorev.data.remote.dto.DmMessageDto
import ru.fet1sov.akinorev.data.remote.dto.MessageAttachmentDto
import ru.fet1sov.akinorev.data.remote.dto.MessageQuoteDto
import ru.fet1sov.akinorev.data.remote.dto.MessageReactionDto
import ru.fet1sov.akinorev.data.remote.dto.ScheduleMessageRequest
import ru.fet1sov.akinorev.model.AttachmentKind
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.ConversationBlockState
import ru.fet1sov.akinorev.model.ConversationKind
import ru.fet1sov.akinorev.model.ConversationStatus
import ru.fet1sov.akinorev.model.DmAttachment
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.DmQuote
import ru.fet1sov.akinorev.model.DmReaction
import ru.fet1sov.akinorev.model.ForwardedSnapshot
import ru.fet1sov.akinorev.model.GroupKeyEnvelope
import ru.fet1sov.akinorev.model.GroupMember
import ru.fet1sov.akinorev.model.MessageDelivery
import ru.fet1sov.akinorev.model.MessageQuoteDraft
import ru.fet1sov.akinorev.model.OutgoingImage
import ru.fet1sov.akinorev.model.UploadingBatch
import ru.fet1sov.akinorev.model.attachmentKind
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import kotlin.math.min
import kotlin.random.Random

class DefaultMessengerSession(
    private val repository: MessagesRepository,
    private val cdnApi: CdnApi,
    private val authRepository: AuthRepository,
    private val realtimeSocket: RealtimeSocket,
    private val keyStore: E2eKeyStore,
    private val crypto: ChatCrypto = ChatCrypto(),
    private val httpClient: OkHttpClient,
    private val batteryLevel: () -> Int? = { null },
    private val batteryCharging: () -> Boolean = { false },
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true },
) : MessengerSession {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val groupKeys = mutableMapOf<String, String>()
    private val keyMutex = Mutex()
    private val attachmentCache = HashMap<String, ByteArray>()
    private val previewAttempts = ConcurrentHashMap<String, Long>()
    private val previewInFlight = ConcurrentHashMap.newKeySet<String>()
    private val groupMembersFetching = ConcurrentHashMap.newKeySet<String>()
    private val previewSemaphore = Semaphore(PreviewConcurrency)

    private val mutableConversations = MutableStateFlow<List<Conversation>>(emptyList())
    override val conversations: StateFlow<List<Conversation>> = mutableConversations.asStateFlow()

    private val mutableMessages = MutableStateFlow<Map<String, List<DmMessage>>>(emptyMap())
    override val messages: StateFlow<Map<String, List<DmMessage>>> = mutableMessages.asStateFlow()

    private val mutablePinned = MutableStateFlow<Map<String, List<DmMessage>>>(emptyMap())
    override val pinned: StateFlow<Map<String, List<DmMessage>>> = mutablePinned.asStateFlow()

    private val mutableScheduled = MutableStateFlow<Map<String, List<DmMessage>>>(emptyMap())
    override val scheduled: StateFlow<Map<String, List<DmMessage>>> = mutableScheduled.asStateFlow()

    private val mutableTyping = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override val typing: StateFlow<Map<String, Boolean>> = mutableTyping.asStateFlow()

    private val mutableRecording = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override val recording: StateFlow<Map<String, Boolean>> = mutableRecording.asStateFlow()

    private val mutableAiThinking = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override val aiThinking: StateFlow<Map<String, Boolean>> = mutableAiThinking.asStateFlow()

    private val mutableGroupTypingUsers = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    override val groupTypingUsers: StateFlow<Map<String, List<String>>> =
        mutableGroupTypingUsers.asStateFlow()

    private val mutableGroupRecordingUsers = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    override val groupRecordingUsers: StateFlow<Map<String, List<String>>> =
        mutableGroupRecordingUsers.asStateFlow()

    private val mutableGroupMembers = MutableStateFlow<Map<String, List<GroupMember>>>(emptyMap())
    override val groupMembers: StateFlow<Map<String, List<GroupMember>>> = mutableGroupMembers.asStateFlow()

    private val mutableDrafts = MutableStateFlow<Map<String, String>>(emptyMap())
    override val drafts: StateFlow<Map<String, String>> = mutableDrafts.asStateFlow()

    private val mutableUploadingImages = MutableStateFlow<Map<String, Int>>(emptyMap())
    override val uploadingImages: StateFlow<Map<String, Int>> = mutableUploadingImages.asStateFlow()

    private val mutableUploadingBatches = MutableStateFlow<Map<String, List<UploadingBatch>>>(emptyMap())
    override val uploadingBatches: StateFlow<Map<String, List<UploadingBatch>>> =
        mutableUploadingBatches.asStateFlow()

    private val mutableIsLoadingList = MutableStateFlow(false)
    override val isLoadingList: StateFlow<Boolean> = mutableIsLoadingList.asStateFlow()

    private val mutableIsLoadingHistory = MutableStateFlow(false)
    override val isLoadingHistory: StateFlow<Boolean> = mutableIsLoadingHistory.asStateFlow()

    private val mutableIsLoadingOlder = MutableStateFlow(false)
    override val isLoadingOlder: StateFlow<Boolean> = mutableIsLoadingOlder.asStateFlow()

    private val mutableHasOlder = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override val hasOlder: StateFlow<Map<String, Boolean>> = mutableHasOlder.asStateFlow()

    private val mutableLastError = MutableStateFlow<String?>(null)
    override val lastError: StateFlow<String?> = mutableLastError.asStateFlow()

    private val typingExpiries = HashMap<String, Job>()
    private val recordingExpiries = HashMap<String, Job>()
    private val aiThinkingExpiries = HashMap<String, Job>()
    private val pendingSends = HashMap<String, PendingSend>()
    private val sendJobs = HashMap<String, Job>()
    private val typingState = TypingState()
    private var recordingConvId: String? = null
    private var recordingLastSentAt = 0L
    private var recordingJob: Job? = null

    private var eventsJob: Job? = null
    private var connectionJob: Job? = null
    private var started = false
    private var reportedViewId: String? = null
    private var activeConversationId: String? = null

    override val currentUserId: String?
        get() = (authRepository.session.value as? SessionState.Authorized)?.user?.id

    override val isConnected: StateFlow<Boolean>
        get() = realtimeSocket.isConnected

    override fun start() {
        if (started) return
        started = true
        realtimeSocket.connect()
        eventsJob = scope.launch {
            realtimeSocket.events.collect { event -> handleEvent(event) }
        }
        connectionJob = scope.launch {
            var wasConnected = false
            realtimeSocket.isConnected.collect { connected ->
                if (connected && !wasConnected) onReconnected()
                wasConnected = connected
            }
        }
    }

    override fun stop() {
        if (!started) return
        started = false
        stopTyping()
        stopRecording()
        clearTypingIndicators()
        recordingExpiries.values.forEach { it.cancel() }
        recordingExpiries.clear()
        aiThinkingExpiries.values.forEach { it.cancel() }
        aiThinkingExpiries.clear()
        mutableRecording.value = emptyMap()
        mutableGroupTypingUsers.value = emptyMap()
        mutableGroupRecordingUsers.value = emptyMap()
        mutableAiThinking.value = emptyMap()
        eventsJob?.cancel()
        connectionJob?.cancel()
        eventsJob = null
        connectionJob = null
        reportedViewId = null
        realtimeSocket.disconnect()
    }

    private suspend fun onReconnected() {
        if (currentUserId == null) return
        refreshConversations()
        activeConversationId?.let { refreshHistory(it) }
        reportedViewId = null
        reportView()
        resendPending()
    }

    override fun setActiveConversation(conversationId: String?) {
        if (conversationId == activeConversationId) return
        activeConversationId = conversationId
        reportedViewId = null
        reportView()
    }

    private fun reportView() {
        if (reportedViewId == activeConversationId) return
        reportedViewId = activeConversationId
        sendFrame(
            buildJsonObject {
                put("type", "dm_view")
                put("conversation_id", activeConversationId.orEmpty())
            },
        )
    }

    override suspend fun loadConversations() {
        mutableIsLoadingList.value = true
        try {
            refreshConversations()
            loadDrafts()
        } finally {
            mutableIsLoadingList.value = false
        }
    }

    private suspend fun refreshConversations() {
        if (currentUserId == null) return
        when (val result = repository.fetchConversations()) {
            is AuthResult.Success -> {
                val myId = currentUserId.orEmpty()
                val active = activeConversationId
                val normalized = result.value.map { conversation ->
                    normalizeConversation(conversation, myId, active)
                }
                mutableConversations.value = normalized
                prefetchPreviews(normalized)
            }

            is AuthResult.Failure -> mutableLastError.value = result.error.codeText
        }
    }

    private suspend fun prefetchPreviews(conversations: List<Conversation>) {
        val loaded = mutableMessages.value
        val candidates = conversations.filter { conversation ->
            if (conversation.isPending) return@filter false
            val list = loaded[conversation.id].orEmpty()
            val lastAt = conversation.lastAtMillis
            val needsFetch = if (list.isEmpty()) {
                previewAttempts[conversation.id] != (lastAt ?: -1L)
            } else {
                val lastLoadedAt = list.lastOrNull()?.createdAtMillis
                lastAt != null && lastLoadedAt != null && lastAt > lastLoadedAt
            }
            needsFetch && previewInFlight.add(conversation.id)
        }
        if (candidates.isEmpty()) return
        coroutineScope {
            candidates.forEach { conversation ->
                launch {
                    try {
                        previewSemaphore.withPermit {
                            val result = repository.fetchHistory(conversation.id, limit = PreviewLimit)
                            if (result is AuthResult.Success) {
                                val last = result.value.messages.lastOrNull()
                                if (last != null) {
                                    val decrypted = decryptMessages(conversation.id, listOf(last))
                                        .firstOrNull() ?: last
                                    mutableMessages.update { current ->
                                        val existing = current[conversation.id].orEmpty()
                                        when {
                                            existing.isEmpty() ->
                                                current + (conversation.id to listOf(decrypted))

                                            existing.any { it.id == decrypted.id } -> current

                                            existing.last().createdAtMillis <= decrypted.createdAtMillis ->
                                                current + (conversation.id to (existing + decrypted))

                                            else -> current
                                        }
                                    }
                                }
                                previewAttempts[conversation.id] = conversation.lastAtMillis ?: -1L
                            }
                        }
                    } finally {
                        previewInFlight.remove(conversation.id)
                    }
                }
            }
        }
    }

    private fun normalizeConversation(
        conversation: Conversation,
        myId: String,
        activeId: String?,
    ): Conversation {
        val incoming = when {
            !conversation.isPending -> conversation.isIncoming
            conversation.requesterId.isNotBlank() &&
                conversation.requesterId != NilUuid -> conversation.requesterId != myId

            else -> {
                val first = mutableMessages.value[conversation.id]?.firstOrNull()
                first != null && first.senderId != myId
            }
        }
        val unread = if (activeId == conversation.id) 0 else conversation.unread
        val base = conversation.copy(isIncoming = incoming, unread = unread)
        if (!base.isNotes) return base
        val me = (authRepository.session.value as? SessionState.Authorized)?.user
        return base.copy(
            peerUserId = me?.id?.takeIf { it.isNotBlank() } ?: base.peerUserId,
            peerDhPubKey = me?.dhPubKey?.takeIf { it.isNotBlank() } ?: base.peerDhPubKey,
            peerIsService = false,
        )
    }

    override suspend fun openConversation(conversationId: String) {
        mutableIsLoadingHistory.value = true
        try {
            val history = when (val result = repository.fetchHistory(conversationId)) {
                is AuthResult.Success -> result.value
                is AuthResult.Failure -> {
                    mutableLastError.value = result.error.codeText
                    return
                }
            }
            addLoadedConversation(history.conversation)
            if (history.conversation?.isGroup == true && history.conversation.members.isNotEmpty()) {
                mutableGroupMembers.update { it + (conversationId to history.conversation.members) }
            }
            val decrypted = decryptMessages(conversationId, history.messages)
            mutableMessages.update { current ->
                current + (conversationId to mergePending(conversationId, decrypted))
            }
            mutablePinned.update { current ->
                current + (conversationId to decryptMessages(conversationId, history.pins))
            }
            mutableHasOlder.update { current -> current + (conversationId to history.hasOlder) }
            markConversationReadLocally(conversationId)
            loadScheduledMessages(conversationId)
        } finally {
            mutableIsLoadingHistory.value = false
        }
    }

    private suspend fun refreshHistory(conversationId: String) {
        if (mutableIsLoadingHistory.value) return
        val history = when (val result = repository.fetchHistory(conversationId)) {
            is AuthResult.Success -> result.value
            is AuthResult.Failure -> return
        }
        val decrypted = decryptMessages(conversationId, history.messages)
        val merged = mergeLatest(conversationId, decrypted)
        mutableMessages.update { it + (conversationId to merged) }
        mutablePinned.update { it + (conversationId to decryptMessages(conversationId, history.pins)) }
        mutableHasOlder.update { it + (conversationId to history.hasOlder) }
    }

    override suspend fun loadOlderMessages(conversationId: String) {
        if (mutableIsLoadingOlder.value) return
        if (mutableHasOlder.value[conversationId] != true) return
        val current = mutableMessages.value[conversationId].orEmpty()
        val first = current.firstOrNull() ?: return
        mutableIsLoadingOlder.value = true
        try {
            val history = when (
                val result = repository.fetchHistory(conversationId, before = first.id)
            ) {
                is AuthResult.Success -> result.value
                is AuthResult.Failure -> return
            }
            val older = decryptMessages(conversationId, history.messages)
            mutableMessages.update { state ->
                state + (conversationId to (older + (state[conversationId] ?: current)))
            }
            mutableHasOlder.update { it + (conversationId to history.hasOlder) }
        } finally {
            mutableIsLoadingOlder.value = false
        }
    }

    private fun addLoadedConversation(conversation: Conversation?) {
        val loaded = conversation ?: return
        val myId = currentUserId.orEmpty()
        val normalized = normalizeConversation(loaded, myId, activeConversationId)
        mutableConversations.update { current ->
            if (current.any { it.id == normalized.id }) {
                current.map {
                    if (it.id == normalized.id) {
                        normalized.copy(
                            unread = it.unread,
                            memberCount = if (normalized.memberCount > 0) normalized.memberCount else it.memberCount,
                            members = normalized.members.ifEmpty { it.members },
                        )
                    } else {
                        it
                    }
                }
            } else {
                listOf(normalized) + current
            }
        }
        if (normalized.members.isNotEmpty()) {
            mutableGroupMembers.update { it + (normalized.id to normalized.members) }
        }
    }

    private data class BuiltMessage(
        val markedText: String,
        val ciphertext: String,
        val iv: String,
        val attachments: List<DmAttachment>,
        val quoteModel: DmQuote?,
        val quotePayload: JsonObject?,
        val lowBattery: Boolean,
        val firstImage: DmAttachment?,
    )

    override suspend fun sendMessage(
        conversationId: String,
        text: String,
        images: List<OutgoingImage>,
        quote: MessageQuoteDraft?,
        forwarded: ForwardedSnapshot?,
        noPreview: Boolean,
    ): Boolean {
        val myId = currentUserId ?: return false
        if (!canSendMessage(conversationId)) return false
        if (isBlocked(conversationId)) return false
        val conversation = conversationById(conversationId) ?: return false
        val built = buildMessage(conversation, text, images, quote) ?: return false

        val clientId = UUID.randomUUID().toString()
        val optimistic = DmMessage(
            id = clientId,
            conversationId = conversationId,
            senderId = myId,
            ciphertext = built.ciphertext,
            iv = built.iv,
            createdAtMillis = System.currentTimeMillis(),
            readAtMillis = null,
            editedAtMillis = null,
            pinnedAtMillis = null,
            imageUrl = built.firstImage?.url.orEmpty(),
            imageIv = built.firstImage?.iv.orEmpty(),
            imageMime = built.firstImage?.mime.orEmpty(),
            imageSize = built.firstImage?.size ?: 0,
            attachments = built.attachments,
            quote = built.quoteModel,
            noPreview = noPreview,
            lowBattery = built.lowBattery,
            forwarded = forwarded != null,
            forwardedFrom = forwarded?.username.orEmpty(),
            forwardedAvatar = forwarded?.avatar.orEmpty(),
            forwardedFromId = forwarded?.fromId.orEmpty(),
            forwardedNameColor = forwarded?.nameColor.orEmpty(),
            forwardedNameAnimation = forwarded?.nameAnimation.orEmpty(),
            reactions = emptyList(),
            delivery = MessageDelivery.Pending,
            text = built.markedText,
        )

        appendMessage(conversationId, optimistic)

        val frame = buildSendFrame(
            type = "dm_send",
            conversationId = conversationId,
            clientId = clientId,
            built = built,
            noPreview = noPreview,
            forwarded = forwarded,
        )
        enqueueSend(clientId, conversationId, frame)
        if (conversation.peerIsService && !conversation.isNotes) startAiThinking(conversationId)
        return true
    }

    private fun buildSendFrame(
        type: String,
        conversationId: String,
        clientId: String,
        built: BuiltMessage,
        noPreview: Boolean,
        forwarded: ForwardedSnapshot?,
    ): JsonObject = buildJsonObject {
        put("type", type)
        put("conversation_id", conversationId)
        if (type == "dm_send") {
            put("client_id", clientId)
            put("image_url", built.firstImage?.url.orEmpty())
            put("image_iv", built.firstImage?.iv.orEmpty())
            put("image_mime", built.firstImage?.mime.orEmpty())
            put("image_size", built.firstImage?.size ?: 0)
        }
        put("ciphertext", built.ciphertext)
        put("iv", built.iv)
        put(
            "attachments",
            buildJsonArray {
                built.attachments.forEach { attachment ->
                    add(
                        buildJsonObject {
                            put("url", attachment.url)
                            put("iv", attachment.iv)
                            put("mime", attachment.mime)
                            put("public_size", attachment.size)
                            put("size", attachment.size)
                            put("hash", attachment.hash)
                            if (attachment.name.isNotBlank()) put("name", attachment.name)
                            if (attachment.encoding.isNotBlank()) put("encoding", attachment.encoding)
                            put("original_size", attachment.originalSize)
                            if (attachment.durationMs > 0) put("duration_ms", attachment.durationMs)
                        },
                    )
                }
            },
        )
        built.quotePayload?.let { put("quote", it) }
        put("no_preview", noPreview)
        put("low_battery", built.lowBattery)
        put("forwarded", forwarded != null)
        put("forwarded_from", forwarded?.username.orEmpty())
        put("forwarded_avatar", forwarded?.avatar.orEmpty())
        put("forwarded_from_id", forwarded?.fromId.orEmpty())
        put("forwarded_name_color", forwarded?.nameColor.orEmpty())
        put("forwarded_name_animation", forwarded?.nameAnimation.orEmpty())
    }

    private suspend fun buildMessage(
        conversation: Conversation,
        text: String,
        images: List<OutgoingImage>,
        quote: MessageQuoteDraft?,
    ): BuiltMessage? {
        val conversationId = conversation.id
        val keys = ensureKeys() ?: return null
        val groupKey = if (conversation.isGroup) ensureGroupKey(conversation) else ""
        if (conversation.isGroup && groupKey.isBlank()) return null
        if (!conversation.isGroup && conversation.peerDhPubKey.isBlank()) return null
        fun encryptText(plain: String) = if (conversation.isGroup) {
            crypto.encryptGroup(plain, groupKey)
        } else {
            crypto.encrypt(keys.privateJwk, conversation.peerDhPubKey, conversation.peerUserId, plain)
        }

        val trimmed = text.trim()
        val hasQuote = quote != null && (quote.text.isNotBlank() || quote.hasImage)
        if (trimmed.isEmpty() && images.isEmpty() && !hasQuote) return null

        val attachments = uploadAttachments(conversationId, conversation, keys, images)
        if (attachments.isEmpty() && trimmed.isEmpty() && !hasQuote) return null

        var markedText = trimmed
        if (attachments.isNotEmpty()) {
            val existing = ImageMarkerIndexRegex.findAll(markedText)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .toSet()
            attachments.forEachIndexed { index, attachment ->
                if (attachmentKind(attachment.mime) != AttachmentKind.Image) return@forEachIndexed
                if (index in existing) return@forEachIndexed
                markedText += if (markedText.isEmpty()) "" else "\n"
                markedText += "[[img:$index]]"
            }
        }

        val quoteEnvelope = quote?.takeIf { hasQuote }?.let { draft -> encryptText(draft.text) }
        val quoteModel = if (quote != null && quoteEnvelope != null) {
            DmQuote(
                messageId = quote.messageId,
                senderId = quote.senderId,
                username = quote.username,
                ciphertext = quoteEnvelope.ciphertext,
                iv = quoteEnvelope.iv,
                hasImage = quote.hasImage,
                text = quote.text,
            )
        } else {
            null
        }
        val quotePayload = if (quote != null && quoteEnvelope != null) {
            buildJsonObject {
                put("message_id", quote.messageId)
                put("sender_id", quote.senderId)
                put("username", quote.username)
                put("ciphertext", quoteEnvelope.ciphertext)
                put("iv", quoteEnvelope.iv)
                put("has_image", quote.hasImage)
            }
        } else {
            null
        }

        val encrypted = if (markedText.isNotEmpty() || attachments.isNotEmpty() || quoteModel != null) {
            encryptText(markedText)
        } else {
            E2eEnvelope(ciphertext = "", iv = "")
        }
        val lowBattery = (batteryLevel() ?: 100) < LowBatteryThreshold && !batteryCharging()
        val firstImage = attachments.firstOrNull { attachmentKind(it.mime) == AttachmentKind.Image }
        return BuiltMessage(
            markedText = markedText,
            ciphertext = encrypted.ciphertext,
            iv = encrypted.iv,
            attachments = attachments,
            quoteModel = quoteModel,
            quotePayload = quotePayload,
            lowBattery = lowBattery,
            firstImage = firstImage,
        )
    }

    override suspend fun scheduleMessage(
        conversationId: String,
        text: String,
        scheduledAtMillis: Long,
        images: List<OutgoingImage>,
        quote: MessageQuoteDraft?,
        forwarded: ForwardedSnapshot?,
        noPreview: Boolean,
    ): Boolean {
        if (scheduledAtMillis <= System.currentTimeMillis()) return false
        if (isBlocked(conversationId)) return false
        val conversation = conversationById(conversationId) ?: return false
        val built = buildMessage(conversation, text, images, quote) ?: return false
        val request = ScheduleMessageRequest(
            id = UUID.randomUUID().toString(),
            ciphertext = built.ciphertext,
            iv = built.iv,
            attachments = built.attachments.map { attachment ->
                MessageAttachmentDto(
                    url = attachment.url,
                    iv = attachment.iv,
                    mime = attachment.mime,
                    size = attachment.size,
                    hash = attachment.hash,
                    name = attachment.name,
                    encoding = attachment.encoding,
                    originalSize = attachment.originalSize,
                    durationMs = attachment.durationMs,
                )
            },
            quote = built.quoteModel?.let { quoteModel ->
                MessageQuoteDto(
                    messageId = quoteModel.messageId,
                    senderId = quoteModel.senderId,
                    username = quoteModel.username,
                    ciphertext = quoteModel.ciphertext,
                    iv = quoteModel.iv,
                    hasImage = quoteModel.hasImage,
                )
            },
            noPreview = noPreview,
            lowBattery = built.lowBattery,
            forwarded = forwarded != null,
            forwardedFrom = forwarded?.username.orEmpty(),
            forwardedAvatar = forwarded?.avatar.orEmpty(),
            forwardedFromId = forwarded?.fromId.orEmpty(),
            forwardedNameColor = forwarded?.nameColor.orEmpty(),
            forwardedNameAnimation = forwarded?.nameAnimation.orEmpty(),
            scheduledAt = formatIsoTimestamp(scheduledAtMillis),
        )
        return when (val result = repository.scheduleMessage(conversationId, request)) {
            is AuthResult.Success -> {
                val saved = result.value
                val item = DmMessage(
                    id = saved.id.ifBlank { request.id },
                    conversationId = conversationId,
                    senderId = currentUserId.orEmpty(),
                    ciphertext = request.ciphertext,
                    iv = request.iv,
                    createdAtMillis = scheduledAtMillis,
                    readAtMillis = null,
                    editedAtMillis = null,
                    pinnedAtMillis = null,
                    imageUrl = built.firstImage?.url.orEmpty(),
                    imageIv = built.firstImage?.iv.orEmpty(),
                    imageMime = built.firstImage?.mime.orEmpty(),
                    imageSize = built.firstImage?.size ?: 0,
                    attachments = built.attachments,
                    quote = built.quoteModel,
                    noPreview = noPreview,
                    lowBattery = built.lowBattery,
                    forwarded = forwarded != null,
                    forwardedFrom = forwarded?.username.orEmpty(),
                    forwardedAvatar = forwarded?.avatar.orEmpty(),
                    forwardedFromId = forwarded?.fromId.orEmpty(),
                    forwardedNameColor = forwarded?.nameColor.orEmpty(),
                    forwardedNameAnimation = forwarded?.nameAnimation.orEmpty(),
                    reactions = emptyList(),
                    delivery = MessageDelivery.Sent,
                    text = built.markedText,
                    scheduledAtMillis = scheduledAtMillis,
                )
                addScheduledItem(conversationId, item)
                true
            }

            is AuthResult.Failure -> {
                mutableLastError.value = result.error.codeText
                false
            }
        }
    }

    override suspend fun loadScheduledMessages(conversationId: String) {
        val list = when (val result = repository.fetchScheduledMessages(conversationId)) {
            is AuthResult.Success -> result.value
            is AuthResult.Failure -> return
        }
        val decrypted = decryptMessages(conversationId, list).map { message ->
            val scheduledAt = message.scheduledAtMillis
            if (scheduledAt != null) message.copy(createdAtMillis = scheduledAt) else message
        }
        mutableScheduled.update { it + (conversationId to sortScheduled(decrypted)) }
    }

    override suspend fun cancelScheduledMessage(conversationId: String, messageId: String): Boolean =
        when (val result = repository.cancelScheduledMessage(conversationId, messageId)) {
            is AuthResult.Success -> {
                mutableScheduled.update { state ->
                    val current = state[conversationId] ?: return@update state
                    state + (conversationId to current.filterNot { it.id == messageId })
                }
                true
            }

            is AuthResult.Failure -> {
                mutableLastError.value = result.error.codeText
                false
            }
        }

    private fun addScheduledItem(conversationId: String, item: DmMessage) {
        mutableScheduled.update { state ->
            val current = state[conversationId].orEmpty().filterNot { it.id == item.id }
            state + (conversationId to sortScheduled(current + item))
        }
    }

    private fun dropScheduledMessage(conversationId: String, messageId: String) {
        mutableScheduled.update { state ->
            val current = state[conversationId] ?: return@update state
            if (current.none { it.id == messageId }) return@update state
            state + (conversationId to current.filterNot { it.id == messageId })
        }
    }

    private fun sortScheduled(list: List<DmMessage>): List<DmMessage> =
        list.sortedBy { it.scheduledAtMillis ?: it.createdAtMillis }

    private suspend fun uploadAttachments(
        conversationId: String,
        conversation: Conversation,
        keys: E2eKeyMaterial,
        images: List<OutgoingImage>,
    ): List<DmAttachment> {
        if (images.isEmpty()) return emptyList()
        val batch = UploadingBatch(
            id = UUID.randomUUID().toString(),
            kinds = images.map { attachmentKind(it.mime) },
        )
        mutableUploadingBatches.update { state ->
            state + (conversationId to ((state[conversationId] ?: emptyList()) + batch))
        }
        bumpUploading(conversationId, 1)
        try {
            val result = mutableListOf<DmAttachment>()
            for (image in images) {
                val encrypted = if (conversation.isGroup) {
                    val groupKey = ensureGroupKey(conversation)
                    if (groupKey.isBlank()) continue
                    crypto.encryptBinaryGroup(image.bytes, groupKey)
                } else {
                    crypto.encryptBinary(
                        myPrivateJwk = keys.privateJwk,
                        peerPublicJwk = conversation.peerDhPubKey,
                        recipientId = conversation.peerUserId,
                        data = image.bytes,
                    )
                }
                val upload = uploadBytes(encrypted.bytes) ?: continue
                result += DmAttachment(
                    url = upload,
                    iv = encrypted.iv,
                    mime = image.mime.ifBlank { DefaultImageMime },
                    size = encrypted.bytes.size.toLong(),
                    hash = "",
                    name = image.name.take(160),
                    originalSize = image.originalSize,
                    durationMs = image.durationMs,
                )
            }
            return result
        } finally {
            mutableUploadingBatches.update { state ->
                val current = state[conversationId] ?: return@update state
                val rest = current.filterNot { it.id == batch.id }
                if (rest.isEmpty()) state - conversationId else state + (conversationId to rest)
            }
            bumpUploading(conversationId, -1)
        }
    }

    private suspend fun uploadBytes(bytes: ByteArray): String? {
        val body = bytes.toRequestBody(OctetStream)
        val part = MultipartBody.Part.createFormData("file", "${UUID.randomUUID()}.bin", body)
        return when (val result = runCatching { cdnApi.uploadFile(part) }.getOrNull()) {
            null -> null
            else -> {
                val data = result.body()?.data
                if (result.isSuccessful && data != null) {
                    data.url.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
        }
    }

    private fun bumpUploading(conversationId: String, delta: Int) {
        mutableUploadingImages.update { current ->
            val next = (current[conversationId] ?: 0) + delta
            if (next <= 0) current - conversationId else current + (conversationId to next)
        }
    }

    private fun enqueueSend(clientId: String, conversationId: String, frame: JsonObject) {
        pendingSends[clientId] = PendingSend(conversationId = conversationId, frame = frame)
        scheduleSend(clientId)
    }

    private fun scheduleSend(clientId: String, delayMillis: Long = 0L) {
        sendJobs.remove(clientId)?.cancel()
        sendJobs[clientId] = scope.launch {
            if (delayMillis > 0) delay(delayMillis)
            flushSend(clientId)
        }
    }

    private fun flushSend(clientId: String) {
        val pending = pendingSends[clientId] ?: return
        if (!realtimeSocket.send(pending.frame.toString())) {
            pending.attempts += 1
            if (pending.attempts >= MaxSendAttempts) {
                markFailed(pending.conversationId, clientId)
            } else {
                scheduleSend(clientId, retryDelay(pending.attempts))
            }
            return
        }
        pending.attempts += 1
        if (pending.attempts >= MaxSendAttempts) {
            markFailed(pending.conversationId, clientId)
            return
        }
        scheduleSend(clientId, retryDelay(pending.attempts))
    }

    private fun retryDelay(attempts: Int): Long {
        val base = min(SendRetryMaxMillis, SendAckTimeoutMillis * (1L shl (attempts - 1).coerceAtLeast(0)))
        return base + Random.nextLong(1_000L)
    }

    private fun markFailed(conversationId: String, clientId: String) {
        sendJobs.remove(clientId)?.cancel()
        updateMessage(conversationId, clientId) { it.copy(delivery = MessageDelivery.Failed) }
    }

    private fun resendPending() {
        pendingSends.forEach { (clientId, pending) ->
            if (pending.attempts > 0) scheduleSend(clientId)
        }
    }

    override suspend fun editMessage(
        conversationId: String,
        messageId: String,
        text: String,
    ): Boolean {
        val myId = currentUserId ?: return false
        val conversation = conversationById(conversationId) ?: return false
        val message = mutableMessages.value[conversationId]?.firstOrNull { it.id == messageId } ?: return false
        if (message.senderId != myId) return false
        val keys = ensureKeys() ?: return false
        val plaintext = text.trim()
        if (plaintext.isEmpty()) return false
        val groupKey = if (conversation.isGroup) ensureGroupKey(conversation) else ""
        if (conversation.isGroup && groupKey.isBlank()) return false
        val envelope = if (conversation.isGroup) {
            crypto.encryptGroup(plaintext, groupKey)
        } else {
            crypto.encrypt(
                myPrivateJwk = keys.privateJwk,
                peerPublicJwk = conversation.peerDhPubKey,
                recipientId = conversation.peerUserId,
                plaintext = plaintext,
            )
        }
        return when (
            repository.editMessage(conversationId, messageId, envelope.ciphertext, envelope.iv)
        ) {
            is AuthResult.Success -> {
                updateMessage(conversationId, messageId) {
                    it.copy(
                        ciphertext = envelope.ciphertext,
                        iv = envelope.iv,
                        text = plaintext,
                        editedAtMillis = System.currentTimeMillis(),
                    )
                }
                true
            }

            is AuthResult.Failure -> false
        }
    }

    override fun retryMessage(conversationId: String, messageId: String) {
        val pending = pendingSends[messageId]
        if (pending == null) {
            updateMessage(conversationId, messageId) { it.copy(delivery = MessageDelivery.Failed) }
            return
        }
        pending.attempts = 0
        updateMessage(conversationId, messageId) { it.copy(delivery = MessageDelivery.Pending) }
        scheduleSend(messageId)
    }

    override suspend fun deleteMessage(conversationId: String, messageId: String) {
        val myId = currentUserId ?: return
        val message = mutableMessages.value[conversationId]?.firstOrNull { it.id == messageId } ?: return
        if (message.senderId != myId) return
        if (message.delivery != MessageDelivery.Sent || pendingSends.containsKey(messageId)) {
            pendingSends.remove(messageId)
            sendJobs.remove(messageId)?.cancel()
            removeMessage(conversationId, messageId)
            return
        }
        if (repository.deleteMessage(conversationId, messageId) is AuthResult.Success) {
            removeMessage(conversationId, messageId)
        }
    }

    override suspend fun pinMessage(conversationId: String, messageId: String) {
        when (val result = repository.pinMessage(conversationId, messageId)) {
            is AuthResult.Success -> applyPinned(conversationId, messageId, result.value)
            is AuthResult.Failure -> mutableLastError.value = result.error.codeText
        }
    }

    override suspend fun unpinMessage(conversationId: String, messageId: String) {
        when (val result = repository.unpinMessage(conversationId, messageId)) {
            is AuthResult.Success -> applyPinned(conversationId, messageId, null)
            is AuthResult.Failure -> mutableLastError.value = result.error.codeText
        }
    }

    override suspend fun toggleReaction(conversationId: String, messageId: String, name: String) {
        val myId = currentUserId ?: return
        val message = mutableMessages.value[conversationId]?.firstOrNull { it.id == messageId } ?: return
        if (message.delivery != MessageDelivery.Sent) return
        val current = message.reactions.firstOrNull { myId in it.userIds }?.name.orEmpty()
        val result = if (current == name) {
            repository.removeReaction(conversationId, messageId)
        } else {
            repository.addReaction(conversationId, messageId, name)
        }
        when (result) {
            is AuthResult.Success -> applyReactions(conversationId, messageId, result.value)
            is AuthResult.Failure -> mutableLastError.value = result.error.codeText
        }
    }

    override suspend fun requestConversation(username: String): Conversation? =
        when (val result = repository.requestConversation(username.trim())) {
            is AuthResult.Success -> {
                refreshConversations()
                conversationById(result.value.id) ?: result.value
            }

            is AuthResult.Failure -> {
                mutableLastError.value = result.error.codeText
                null
            }
        }

    override suspend fun acceptConversation(conversationId: String) {
        when (val result = repository.acceptConversation(conversationId)) {
            is AuthResult.Success -> {
                mutableConversations.update { current ->
                    current.map { if (it.id == conversationId) it.copy(status = ConversationStatus.Active) else it }
                }
                refreshConversations()
            }

            is AuthResult.Failure -> mutableLastError.value = result.error.codeText
        }
    }

    override suspend fun deleteConversation(conversationId: String) {
        when (val result = repository.deleteConversation(conversationId)) {
            is AuthResult.Success -> removeConversationLocally(conversationId)
            is AuthResult.Failure -> mutableLastError.value = result.error.codeText
        }
    }

    override suspend fun ensureNotesConversation(): Conversation? {
        mutableConversations.value.firstOrNull { it.isNotes }?.let { return it }
        return when (val result = repository.ensureNotesConversation()) {
            is AuthResult.Success -> {
                addLoadedConversation(result.value.copy(isNotes = true))
                conversationById(result.value.id) ?: result.value.copy(isNotes = true)
            }

            is AuthResult.Failure -> {
                mutableLastError.value = result.error.codeText
                null
            }
        }
    }

    override suspend fun fetchGroup(conversationId: String): Conversation? {
        return when (val result = repository.fetchGroup(conversationId)) {
            is AuthResult.Success -> {
                val payload = result.value
                val conversation = payload.conversation?.copy(
                    kind = ConversationKind.Group,
                    members = payload.members,
                )
                if (conversation != null) {
                    addLoadedConversation(conversation)
                    ensureGroupKey(conversation)
                }
                if (payload.members.isNotEmpty() || conversation != null) {
                    mutableGroupMembers.update { it + (conversationId to payload.members) }
                }
                conversationById(conversationId) ?: conversation
            }

            is AuthResult.Failure -> null
        }
    }

    override suspend fun createGroup(
        title: String,
        description: String,
        avatar: String,
        memberIds: List<String>,
    ): Conversation? {
        val myId = currentUserId ?: return null
        val keys = ensureKeys() ?: return null
        val members = (listOf(myId) + memberIds).filter { it.isNotBlank() }.distinct()
        val dhKeys = fetchMemberKeys(members)
        if (dhKeys.values.any { it.isBlank() }) return null
        val groupKey = crypto.generateGroupKey()
        val envelopes = members.map { id ->
            val envelope = crypto.encrypt(
                myPrivateJwk = keys.privateJwk,
                peerPublicJwk = dhKeys[id].orEmpty(),
                recipientId = id,
                plaintext = groupKey,
            )
            GroupKeyEnvelope(userId = id, ciphertext = envelope.ciphertext, iv = envelope.iv)
        }
        val payload = when (
            val result = repository.createGroup(
                title = title.trim(),
                description = description.trim(),
                avatar = avatar.trim(),
                memberIds = members.filter { it != myId },
                keys = envelopes,
            )
        ) {
            is AuthResult.Success -> result.value
            is AuthResult.Failure -> {
                mutableLastError.value = result.error.codeText
                return null
            }
        }
        val created = payload.conversation ?: return null
        groupKeys[created.id] = groupKey
        val group = created.copy(kind = ConversationKind.Group, members = payload.members)
        addLoadedConversation(group)
        refreshConversations()
        fetchGroup(created.id)
        return conversationById(created.id) ?: group
    }

    override suspend fun updateGroup(
        conversationId: String,
        title: String,
        description: String,
        avatar: String,
    ): Boolean = when (
        val result = repository.updateGroup(conversationId, title, description, avatar)
    ) {
        is AuthResult.Success -> {
            addLoadedConversation(result.value.copy(kind = ConversationKind.Group))
            true
        }

        is AuthResult.Failure -> {
            mutableLastError.value = result.error.codeText
            false
        }
    }

    override suspend fun inviteGroupMembers(conversationId: String, userIds: List<String>): Boolean {
        val ids = userIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return false
        val conversation = conversationById(conversationId) ?: return false
        val groupKey = ensureGroupKey(conversation)
        if (groupKey.isBlank()) return false
        val keys = ensureKeys() ?: return false
        val dhKeys = fetchMemberKeys(ids)
        if (dhKeys.values.any { it.isBlank() }) return false
        val envelopes = ids.map { id ->
            val envelope = crypto.encrypt(
                myPrivateJwk = keys.privateJwk,
                peerPublicJwk = dhKeys[id].orEmpty(),
                recipientId = id,
                plaintext = groupKey,
            )
            GroupKeyEnvelope(userId = id, ciphertext = envelope.ciphertext, iv = envelope.iv)
        }
        return when (val result = repository.inviteGroupMembers(conversationId, ids, envelopes)) {
            is AuthResult.Success -> {
                val members = result.value.members
                mutableGroupMembers.update { it + (conversationId to members) }
                result.value.conversation?.let { addLoadedConversation(it.copy(kind = ConversationKind.Group, members = members)) }
                refreshConversations()
                true
            }

            is AuthResult.Failure -> {
                mutableLastError.value = result.error.codeText
                false
            }
        }
    }

    override suspend fun removeGroupMember(conversationId: String, userId: String): Boolean =
        when (val result = repository.removeGroupMember(conversationId, userId)) {
            is AuthResult.Success -> {
                if (userId == currentUserId) {
                    removeConversationLocally(conversationId)
                } else {
                    val existing = mutableGroupMembers.value[conversationId]
                        ?: conversationById(conversationId)?.members.orEmpty()
                    val members = result.value.members.ifEmpty {
                        existing.filterNot { it.userId == userId }
                    }
                    mutableGroupMembers.update { it + (conversationId to members) }
                    mutableConversations.update { current ->
                        current.map {
                            if (it.id == conversationId) {
                                it.copy(
                                    members = members,
                                    memberCount = if (members.isNotEmpty()) members.size else it.memberCount,
                                )
                            } else {
                                it
                            }
                        }
                    }
                    refreshConversations()
                }
                true
            }

            is AuthResult.Failure -> {
                mutableLastError.value = result.error.codeText
                false
            }
        }

    override suspend fun leaveGroup(conversationId: String): Boolean =
        when (val result = repository.leaveGroup(conversationId)) {
            is AuthResult.Success -> {
                removeConversationLocally(conversationId)
                true
            }

            is AuthResult.Failure -> {
                mutableLastError.value = result.error.codeText
                false
            }
        }

    override suspend fun transcribeVoice(
        conversationId: String,
        messageId: String,
        attachmentIndex: Int,
    ): Boolean {
        val message = mutableMessages.value[conversationId]?.firstOrNull { it.id == messageId } ?: return false
        val attachment = message.allAttachments.getOrNull(attachmentIndex) ?: return false
        val bytes = decryptAttachment(conversationId, message, attachment) ?: return false
        return when (
            val result = repository.transcribeVoiceMessage(
                conversationId = conversationId,
                messageId = messageId,
                index = attachmentIndex,
                audio = bytes,
                mime = attachment.mime.ifBlank { "audio/mp4" },
            )
        ) {
            is AuthResult.Success -> {
                updateMessage(conversationId, messageId) { it.copy(transcripts = result.value) }
                true
            }

            is AuthResult.Failure -> {
                mutableLastError.value = result.error.codeText
                false
            }
        }
    }

    private suspend fun fetchMemberKeys(ids: List<String>): Map<String, String> {
        if (ids.isEmpty()) return emptyMap()
        return when (val result = repository.fetchMemberKeys(ids)) {
            is AuthResult.Success -> result.value
            is AuthResult.Failure -> emptyMap()
        }
    }

    private fun startAiThinking(conversationId: String) {
        if (conversationId.isBlank()) return
        mutableAiThinking.update { it + (conversationId to true) }
        aiThinkingExpiries.remove(conversationId)?.cancel()
        aiThinkingExpiries[conversationId] = scope.launch {
            delay(AiThinkingTtlMillis)
            stopAiThinking(conversationId)
        }
    }

    private fun stopAiThinking(conversationId: String) {
        aiThinkingExpiries.remove(conversationId)?.cancel()
        mutableAiThinking.update { current ->
            if (current[conversationId] == true) current + (conversationId to false) else current
        }
    }

    override fun markRead(conversationId: String, messageId: String) {
        if (activeConversationId != conversationId) return
        val conversation = conversationById(conversationId)
        if (conversation?.isNotes == true) {
            markConversationReadLocally(conversationId)
            return
        }
        sendFrame(
            buildJsonObject {
                put("type", "dm_read")
                put("conversation_id", conversationId)
                put("message_id", messageId)
            },
        )
        val list = mutableMessages.value[conversationId].orEmpty()
        val index = list.indexOfFirst { it.id == messageId }
        if (index < 0) return
        val hasNewerPeer = list.drop(index + 1).any { it.senderId != currentUserId }
        if (!hasNewerPeer) markConversationReadLocally(conversationId)
    }

    override suspend fun markConversationRead(conversationId: String, messageId: String?) {
        if (conversationId.isBlank()) return
        val frame = buildJsonObject {
            put("type", "dm_read")
            put("conversation_id", conversationId)
            if (!messageId.isNullOrBlank()) put("message_id", messageId)
        }
        if (sendFrame(frame)) {
            markConversationReadLocally(conversationId)
            return
        }
        val wasStarted = started
        if (!wasStarted) realtimeSocket.connect()
        val connected = withTimeoutOrNull(MarkReadConnectTimeoutMillis) {
            realtimeSocket.isConnected.first { it }
        } == true
        if (connected && sendFrame(frame)) {
            markConversationReadLocally(conversationId)
        }
        if (!wasStarted) realtimeSocket.disconnect()
    }

    override fun notifyTyping(conversationId: String) {
        if (conversationId.isBlank()) return
        if (typingState.conversationId != null && typingState.conversationId != conversationId) {
            stopTyping(typingState.conversationId)
        }
        val now = System.currentTimeMillis()
        if (typingState.conversationId != conversationId ||
            now - typingState.lastSentAt >= TypingHeartbeatMillis
        ) {
            sendFrame(
                buildJsonObject {
                    put("type", "dm_typing")
                    put("conversation_id", conversationId)
                    put("is_typing", true)
                },
            )
            typingState.conversationId = conversationId
            typingState.lastSentAt = now
        }
        typingState.idleJob?.cancel()
        typingState.idleJob = scope.launch {
            delay(TypingIdleMillis)
            stopTyping(conversationId)
        }
    }

    override fun stopTyping(conversationId: String?) {
        val target = conversationId ?: typingState.conversationId
        typingState.idleJob?.cancel()
        typingState.idleJob = null
        val wasSent = typingState.conversationId != null
        typingState.conversationId = null
        typingState.lastSentAt = 0
        if (wasSent && target != null) {
            sendFrame(
                buildJsonObject {
                    put("type", "dm_typing")
                    put("conversation_id", target)
                    put("is_typing", false)
                },
            )
        }
    }

    override fun notifyRecording(conversationId: String) {
        if (conversationId.isBlank()) return
        if (recordingConvId != null && recordingConvId != conversationId) {
            stopRecording(recordingConvId)
        }
        val now = System.currentTimeMillis()
        val needFrame = recordingConvId != conversationId ||
            now - recordingLastSentAt >= RecordingHeartbeatMillis
        if (needFrame) {
            sendFrame(
                buildJsonObject {
                    put("type", "dm_recording")
                    put("conversation_id", conversationId)
                    put("is_recording", true)
                },
            )
            recordingConvId = conversationId
            recordingLastSentAt = now
        }
        recordingJob?.cancel()
        recordingJob = scope.launch {
            while (recordingConvId == conversationId) {
                delay(RecordingHeartbeatMillis)
                if (recordingConvId != conversationId) break
                recordingLastSentAt = System.currentTimeMillis()
                sendFrame(
                    buildJsonObject {
                        put("type", "dm_recording")
                        put("conversation_id", conversationId)
                        put("is_recording", true)
                    },
                )
            }
        }
    }

    override fun stopRecording(conversationId: String?) {
        val target = conversationId ?: recordingConvId
        recordingJob?.cancel()
        recordingJob = null
        val wasRecording = recordingConvId != null
        recordingConvId = null
        recordingLastSentAt = 0L
        if (wasRecording && target != null) {
            sendFrame(
                buildJsonObject {
                    put("type", "dm_recording")
                    put("conversation_id", target)
                    put("is_recording", false)
                },
            )
        }
    }

    override fun isBlocked(conversationId: String): Boolean =
        conversationById(conversationId)?.isBlocked ?: false

    override fun canSendMessage(conversationId: String): Boolean {
        val conversation = conversationById(conversationId) ?: return false
        if (!conversation.isPending) return true
        if (conversation.isIncoming) return false
        val myId = currentUserId.orEmpty()
        val ownMessages = mutableMessages.value[conversationId].orEmpty().count { it.senderId == myId }
        return ownMessages < 1
    }

    override fun clearError() {
        mutableLastError.value = null
    }

    override suspend fun loadDrafts() {
        val keys = ensureKeys() ?: return
        val draftsResult = when (val result = repository.fetchDrafts()) {
            is AuthResult.Success -> result.value
            is AuthResult.Failure -> return
        }
        val resolved = LinkedHashMap<String, String>()
        for (draft in draftsResult) {
            val conversation = conversationById(draft.conversationId) ?: continue
            val text = if (conversation.isGroup) {
                val groupKey = ensureGroupKey(conversation)
                if (groupKey.isBlank()) continue
                crypto.decryptGroup(draft.ciphertext, draft.iv, groupKey)
            } else {
                if (conversation.peerDhPubKey.isBlank()) continue
                crypto.decrypt(
                    myPrivateJwk = keys.privateJwk,
                    senderPublicJwk = conversation.peerDhPubKey,
                    myId = conversation.peerUserId,
                    ciphertext = draft.ciphertext,
                    iv = draft.iv,
                )
            }
            if (text.isNotBlank()) resolved[draft.conversationId] = text
        }
        mutableDrafts.value = resolved
    }

    override suspend fun saveDraft(conversationId: String, text: String) {
        val conversation = conversationById(conversationId) ?: return
        val value = text
        if (value.isBlank()) {
            if (mutableDrafts.value[conversationId] == null) return
            mutableDrafts.update { it - conversationId }
            runCatching { repository.saveDraft(conversationId, "", "") }
            return
        }
        if (mutableDrafts.value[conversationId] == text) return
        mutableDrafts.update { it + (conversationId to value) }
        val envelope = if (conversation.isGroup) {
            val groupKey = ensureGroupKey(conversation)
            if (groupKey.isBlank()) return
            crypto.encryptGroup(value, groupKey)
        } else {
            val keys = ensureKeys() ?: return
            if (conversation.peerDhPubKey.isBlank()) return
            crypto.encrypt(
                myPrivateJwk = keys.privateJwk,
                peerPublicJwk = conversation.peerDhPubKey,
                recipientId = conversation.peerUserId,
                plaintext = value,
            )
        }
        runCatching { repository.saveDraft(conversationId, envelope.ciphertext, envelope.iv) }
    }

    override suspend fun decryptAttachment(
        conversationId: String,
        message: DmMessage,
        attachment: DmAttachment,
    ): ByteArray? = withContext(Dispatchers.IO) {
        val cacheKey = "${message.id}:${attachment.url}:${attachment.iv}"
        attachmentCache[cacheKey]?.let { return@withContext it }
        val keys = ensureKeys() ?: return@withContext null
        val conversation = conversationById(conversationId) ?: return@withContext null
        val encrypted = download(attachment.url) ?: return@withContext null
        val groupKey = if (conversation.isGroup) ensureGroupKey(conversation) else ""
        val decrypted = if (groupKey.isNotBlank()) {
            crypto.decryptBinaryGroup(encrypted, attachment.iv, groupKey)
        } else {
            val recipientId = if (message.senderId != currentUserId) {
                currentUserId.orEmpty()
            } else {
                conversation.peerUserId
            }
            crypto.decryptBinary(
                myPrivateJwk = keys.privateJwk,
                senderPublicJwk = conversation.peerDhPubKey,
                myId = recipientId,
                data = encrypted,
                iv = attachment.iv,
            )
        } ?: return@withContext null
        val bytes = if (attachment.encoding.equals("gzip", ignoreCase = true)) {
            gunzip(decrypted) ?: return@withContext null
        } else {
            decrypted
        }
        attachmentCache[cacheKey] = bytes
        bytes
    }

    private fun gunzip(data: ByteArray): ByteArray? = runCatching {
        GZIPInputStream(data.inputStream()).use { input ->
            val output = ByteArrayOutputStream()
            input.copyTo(output)
            output.toByteArray()
        }
    }.getOrNull()

    private fun download(url: String): ByteArray? {
        if (url.isBlank()) return null
        val request = Request.Builder().url(url).get().build()
        return try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body.bytes()
            }
        } catch (_: IOException) {
            null
        }
    }

    private fun conversationById(conversationId: String): Conversation? =
        mutableConversations.value.firstOrNull { it.id == conversationId }

    private fun sendFrame(frame: JsonObject): Boolean = realtimeSocket.send(frame.toString())

    private suspend fun handleEvent(event: RealtimeEvent) {
        if (event.type == "dm_request") {
            refreshConversations()
            return
        }
        val payload = event.payload as? JsonObject ?: return
        when (event.type) {
            "dm_message" -> onIncomingMessage(payload)
            "dm_sent" -> onSent(payload)
            "dm_accepted" -> onAccepted(payload)
            "dm_deleted" -> payload.payloadString("conversation_id")?.let(::removeConversationLocally)
            "dm_typing" -> onTyping(payload)
            "dm_recording" -> onRecording(payload)
            "dm_read" -> onRead(payload)
            "dm_edited" -> onEdited(payload)
            "dm_message_deleted" -> onMessageDeleted(payload)
            "dm_pinned" -> onPinned(payload)
            "dm_reaction" -> onReaction(payload)
            "dm_error" -> onError(payload)
            "dm_group_updated" -> onGroupUpdated(payload)
            "dm_group_presence" -> onGroupPresence(payload)
        }
    }

    private suspend fun onIncomingMessage(payload: JsonObject) {
        val conversationId = payload.payloadString("conversation_id") ?: return
        val raw = payload["message"] as? JsonObject ?: return
        val dto = runCatching {
            json.decodeFromJsonElement(DmMessageDto.serializer(), raw)
        }.getOrNull() ?: return
        val domain = dto.toDomain() ?: return
        val myId = currentUserId
        val isOwn = myId != null && domain.senderId == myId
        // Своё сообщение с другого устройства может прийти раньше, чем на этом
        // устройстве загружен список переписок: без переписки нечем расшифровать
        // текст и определить собеседника — сначала подтягиваем список.
        if (conversationById(conversationId) == null) refreshConversations()
        val decrypted = decryptMessages(conversationId, listOf(domain)).firstOrNull() ?: domain

        mutableMessages.update { state ->
            val list = state[conversationId].orEmpty()
            val existing = list.firstOrNull { it.id == decrypted.id }
            when {
                existing == null ->
                    state + (conversationId to (list + decrypted).sortedBy { it.createdAtMillis })

                // Локальная копия ещё в очереди отправки, а сервер уже прислал
                // подтверждённое сообщение (например, эхо из «Заметок») —
                // заменяем оптимистичную запись серверной.
                existing.delivery != MessageDelivery.Sent -> {
                    val confirmed = decrypted.copy(
                        text = decrypted.text.ifBlank { existing.text },
                        quote = decrypted.quote ?: existing.quote,
                    )
                    state + (
                        conversationId to list.map {
                            if (it.id == confirmed.id) confirmed else it
                        }
                        )
                }

                else -> state
            }
        }
        dropScheduledMessage(conversationId, decrypted.id)

        if (!isOwn && mutableAiThinking.value[conversationId] == true) {
            stopAiThinking(conversationId)
        }
        refreshConversations()

        if (!isOwn && activeConversationId == conversationId) {
            markRead(conversationId, decrypted.id)
            markConversationReadLocally(conversationId)
        }
    }

    private fun onSent(payload: JsonObject) {
        val conversationId = payload.payloadString("conversation_id") ?: return
        val clientId = payload.payloadString("client_id") ?: return
        pendingSends.remove(clientId)
        sendJobs.remove(clientId)?.cancel()
        val raw = payload["message"] as? JsonObject
        val dto = raw?.let {
            runCatching { json.decodeFromJsonElement(DmMessageDto.serializer(), it) }.getOrNull()
        }
        val local = mutableMessages.value[conversationId]?.firstOrNull { it.id == clientId }
        if (dto == null) {
            updateMessage(conversationId, clientId) { it.copy(delivery = MessageDelivery.Sent) }
            return
        }
        val confirmed = dto.toDomain() ?: return
        updateMessage(conversationId, clientId) { current ->
            current.copy(
                id = confirmed.id,
                ciphertext = confirmed.ciphertext,
                iv = confirmed.iv,
                createdAtMillis = confirmed.createdAtMillis,
                readAtMillis = confirmed.readAtMillis,
                pinnedAtMillis = confirmed.pinnedAtMillis,
                delivery = MessageDelivery.Sent,
                text = local?.text ?: current.text,
                quote = current.quote,
                noPreview = current.noPreview || confirmed.noPreview,
                attachments = if (confirmed.attachments.isNotEmpty()) {
                    confirmed.attachments.mapIndexed { index, attachment ->
                        val localAttachment = current.attachments.getOrNull(index)
                        if (localAttachment != null) {
                            attachment.copy(
                                name = attachment.name.ifBlank { localAttachment.name },
                                durationMs = if (attachment.durationMs > 0) {
                                    attachment.durationMs
                                } else {
                                    localAttachment.durationMs
                                },
                                originalSize = if (attachment.originalSize > 0) {
                                    attachment.originalSize
                                } else {
                                    localAttachment.originalSize
                                },
                            )
                        } else {
                            attachment
                        }
                    }
                } else {
                    current.attachments
                },
            )
        }
    }

    private fun onAccepted(payload: JsonObject) {
        val conversationId = payload.payloadString("conversation_id") ?: return
        mutableConversations.update { current ->
            current.map {
                if (it.id == conversationId) it.copy(status = ConversationStatus.Active) else it
            }
        }
        scope.launch { refreshConversations() }
    }

    private fun onTyping(payload: JsonObject) {
        val conversationId = payload.payloadString("conversation_id") ?: return
        val isTyping = payload["is_typing"]?.jsonPrimitive?.contentOrNull == "true"
        val conversation = conversationById(conversationId)
        if (conversation?.isGroup == true) {
            val senderId = payload.payloadString("sender_id").orEmpty()
            if (senderId.isNotBlank()) {
                setGroupActivityUser(mutableGroupTypingUsers, conversationId, senderId, isTyping)
                if (isTyping) ensureGroupMembersLoaded(conversationId, conversation)
            }
            return
        }
        setPeerTyping(conversationId, isTyping)
    }

    private fun ensureGroupMembersLoaded(conversationId: String, conversation: Conversation?) {
        val loaded = mutableGroupMembers.value[conversationId].orEmpty()
        if (loaded.isNotEmpty() || conversation?.members?.isNotEmpty() == true) return
        if (!groupMembersFetching.add(conversationId)) return
        scope.launch {
            try {
                fetchGroup(conversationId)
            } finally {
                groupMembersFetching.remove(conversationId)
            }
        }
    }

    private fun onRecording(payload: JsonObject) {
        val conversationId = payload.payloadString("conversation_id") ?: return
        val isRecording = payload["is_recording"]?.jsonPrimitive?.contentOrNull == "true"
        val conversation = conversationById(conversationId)
        if (conversation?.isGroup == true) {
            val senderId = payload.payloadString("sender_id").orEmpty()
            if (senderId.isNotBlank()) {
                setGroupActivityUser(mutableGroupRecordingUsers, conversationId, senderId, isRecording)
            }
            return
        }
        setPeerRecording(conversationId, isRecording)
    }

    private fun setPeerTyping(conversationId: String, isTyping: Boolean) {
        typingExpiries.remove(conversationId)?.cancel()
        if (!isTyping) {
            mutableTyping.update { it + (conversationId to false) }
            return
        }
        mutableTyping.update { it + (conversationId to true) }
        typingExpiries[conversationId] = scope.launch {
            delay(PeerTypingTtlMillis)
            mutableTyping.update { it + (conversationId to false) }
        }
    }

    private fun setPeerRecording(conversationId: String, isRecording: Boolean) {
        recordingExpiries.remove(conversationId)?.cancel()
        if (!isRecording) {
            mutableRecording.update { it + (conversationId to false) }
            return
        }
        mutableRecording.update { it + (conversationId to true) }
        recordingExpiries[conversationId] = scope.launch {
            delay(PeerTypingTtlMillis)
            mutableRecording.update { it + (conversationId to false) }
        }
    }

    private fun setGroupActivityUser(
        target: MutableStateFlow<Map<String, List<String>>>,
        conversationId: String,
        userId: String,
        active: Boolean,
    ) {
        target.update { current ->
            val set = (current[conversationId] ?: emptyList()).toMutableList()
            if (active) {
                if (userId !in set) set += userId
            } else {
                set.remove(userId)
            }
            if (set.isEmpty()) current - conversationId else current + (conversationId to set)
        }
    }

    private suspend fun onGroupUpdated(payload: JsonObject) {
        val conversationId = payload.payloadString("conversation_id") ?: return
        refreshConversations()
        if (mutableConversations.value.any { it.id == conversationId }) {
            fetchGroup(conversationId)
        } else {
            removeConversationLocally(conversationId)
        }
    }

    private fun onGroupPresence(payload: JsonObject) {
        val conversationId = payload.payloadString("conversation_id") ?: return
        val count = payload["online_count"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: return
        mutableConversations.update { current ->
            current.map { if (it.id == conversationId) it.copy(onlineCount = count) else it }
        }
    }

    private fun clearTypingIndicators() {
        typingExpiries.values.forEach { it.cancel() }
        typingExpiries.clear()
        mutableTyping.value = mutableTyping.value.mapValues { false }
    }

    private fun onRead(payload: JsonObject) {
        val conversationId = payload.payloadString("conversation_id") ?: return
        val ids = (payload["message_ids"] as? JsonArray)
            ?.mapNotNull { it.jsonPrimitive.contentOrNull }
            ?.toSet()
            ?: emptySet()
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        mutableMessages.update { state ->
            val list = state[conversationId] ?: return@update state
            state + (
                conversationId to list.map { message ->
                    if (message.id in ids && message.readAtMillis == null) {
                        message.copy(readAtMillis = now)
                    } else {
                        message
                    }
                }
                )
        }
    }

    private fun onEdited(payload: JsonObject) {
        val conversationId = payload.payloadString("conversation_id") ?: return
        val raw = payload["message"] as? JsonObject ?: return
        val messageId = raw.payloadString("id") ?: return
        val current = mutableMessages.value[conversationId]?.firstOrNull { it.id == messageId } ?: return
        updateMessage(conversationId, messageId) {
            current.copy(
                ciphertext = raw.payloadString("ciphertext") ?: current.ciphertext,
                iv = raw.payloadString("iv") ?: current.iv,
                editedAtMillis = System.currentTimeMillis(),
            )
        }
        scope.launch {
            val decrypted = decryptMessages(conversationId, listOf(current)).firstOrNull()
            if (decrypted != null) {
                updateMessage(conversationId, messageId) { it.copy(text = decrypted.text) }
            }
        }
    }

    private fun onMessageDeleted(payload: JsonObject) {
        val conversationId = payload.payloadString("conversation_id") ?: return
        val messageId = payload.payloadString("message_id") ?: return
        removeMessage(conversationId, messageId)
        dropScheduledMessage(conversationId, messageId)
        mutablePinned.update { state ->
            val list = state[conversationId] ?: return@update state
            state + (conversationId to list.filterNot { it.id == messageId })
        }
    }

    private fun onPinned(payload: JsonObject) {
        val conversationId = payload.payloadString("conversation_id") ?: return
        val messageId = payload.payloadString("message_id") ?: return
        val pinnedAt = payload.payloadString("pinned_at")?.let(::parseTimestamp) ?: System.currentTimeMillis()
        applyPinned(conversationId, messageId, pinnedAt)
    }

    private fun onReaction(payload: JsonObject) {
        val conversationId = payload.payloadString("conversation_id") ?: return
        val messageId = payload.payloadString("message_id") ?: return
        val raw = payload["reactions"] as? JsonArray ?: return
        val reactions = raw.mapNotNull { element ->
            (element as? JsonObject)?.let {
                runCatching {
                    json.decodeFromJsonElement(MessageReactionDto.serializer(), it).toDomain()
                }.getOrNull()
            }
        }
        applyReactions(conversationId, messageId, reactions)
    }

    private fun onError(payload: JsonObject) {
        val conversationId = payload.payloadString("conversation_id") ?: return
        val clientId = payload.payloadString("client_id").orEmpty()
        val code = payload.payloadString("code").orEmpty()
        if (code == "blocked") {
            mutableConversations.update { current ->
                current.map {
                    if (it.id == conversationId) {
                        it.copy(blockState = ConversationBlockState.BlockedMe)
                    } else {
                        it
                    }
                }
            }
            if (clientId.isNotBlank()) {
                pendingSends.remove(clientId)
                sendJobs.remove(clientId)?.cancel()
                removeMessage(conversationId, clientId)
            }
            mutableLastError.value = code
            return
        }
        mutableLastError.value = code.ifBlank { "failed" }
        if (clientId.isNotBlank()) markFailed(conversationId, clientId)
    }

    private fun applyPinned(conversationId: String, messageId: String, pinnedAtMillis: Long?) {
        updateMessage(conversationId, messageId) { it.copy(pinnedAtMillis = pinnedAtMillis) }
        if (pinnedAtMillis == null) {
            mutablePinned.update { state ->
                val list = state[conversationId] ?: return@update state
                state + (conversationId to list.filterNot { it.id == messageId })
            }
            return
        }
        val current = mutablePinned.value[conversationId].orEmpty()
        val source = mutableMessages.value[conversationId]?.firstOrNull { it.id == messageId }
            ?: current.firstOrNull { it.id == messageId }
            ?: return
        val updated = (current.filterNot { it.id == messageId } + source.copy(pinnedAtMillis = pinnedAtMillis))
            .sortedBy { it.createdAtMillis }
        mutablePinned.update { it + (conversationId to updated) }
    }

    private fun applyReactions(conversationId: String, messageId: String, reactions: List<DmReaction>) {
        updateMessage(conversationId, messageId) { it.copy(reactions = reactions) }
        mutablePinned.update { state ->
            val list = state[conversationId] ?: return@update state
            state + (
                conversationId to list.map {
                    if (it.id == messageId) it.copy(reactions = reactions) else it
                }
                )
        }
    }

    private fun appendMessage(conversationId: String, message: DmMessage) {
        mutableMessages.update { state ->
            val list = state[conversationId].orEmpty()
            if (list.any { it.id == message.id }) state else state + (conversationId to (list + message))
        }
    }

    private fun removeMessage(conversationId: String, messageId: String) {
        mutableMessages.update { state ->
            val list = state[conversationId] ?: return@update state
            state + (conversationId to list.filterNot { it.id == messageId })
        }
    }

    private fun updateMessage(
        conversationId: String,
        messageId: String,
        transform: (DmMessage) -> DmMessage,
    ) {
        mutableMessages.update { state ->
            val list = state[conversationId] ?: return@update state
            state + (
                conversationId to list.map {
                    if (it.id == messageId) transform(it) else it
                }
                )
        }
    }

    private fun mergePending(conversationId: String, serverList: List<DmMessage>): List<DmMessage> {
        val pending = mutableMessages.value[conversationId].orEmpty()
            .filter { it.delivery != MessageDelivery.Sent && serverList.none { s -> s.id == it.id } }
        if (pending.isEmpty()) return serverList
        return (serverList + pending).sortedBy { it.createdAtMillis }
    }

    private fun mergeLatest(conversationId: String, incoming: List<DmMessage>): List<DmMessage> {
        val existing = mutableMessages.value[conversationId].orEmpty()
        val serverIds = incoming.mapTo(HashSet()) { it.id }
        val serverKeys = incoming.mapTo(HashSet()) { "${it.senderId}|${it.iv}" }
        val merged = LinkedHashMap<String, DmMessage>()
        for (message in existing) {
            val confirmed = serverIds.contains(message.id) ||
                serverKeys.contains("${message.senderId}|${message.iv}")
            if (message.delivery != MessageDelivery.Sent && confirmed) continue
            merged[message.id] = message
        }
        for (message in incoming) {
            val previous = existing.firstOrNull { it.id == message.id }
            merged[message.id] = if (previous != null && previous.text.isNotBlank() && message.text.isBlank()) {
                message.copy(text = previous.text, quote = message.quote ?: previous.quote)
            } else {
                message
            }
        }
        return merged.values.sortedBy { it.createdAtMillis }
    }

    private suspend fun decryptMessages(
        conversationId: String,
        list: List<DmMessage>,
    ): List<DmMessage> {
        if (list.isEmpty()) return list
        val keys = ensureKeys()
        val conversation = conversationById(conversationId)
        if (keys == null || conversation == null) return list
        if (conversation.isGroup) {
            val groupKey = ensureGroupKey(conversation)
            if (groupKey.isBlank()) return list
            return list.map { message ->
                val text = crypto.decryptGroup(message.ciphertext, message.iv, groupKey)
                val quote = message.quote?.let { current ->
                    if (current.text.isNotBlank() || current.ciphertext.isBlank()) {
                        current
                    } else {
                        current.copy(text = crypto.decryptGroup(current.ciphertext, current.iv, groupKey))
                    }
                }
                message.copy(text = text, quote = quote)
            }
        }
        if (conversation.peerDhPubKey.isBlank()) {
            return list
        }
        val myId = currentUserId.orEmpty()
        return list.map { message ->
            val incoming = message.senderId != myId
            val text = crypto.decrypt(
                myPrivateJwk = keys.privateJwk,
                senderPublicJwk = conversation.peerDhPubKey,
                myId = if (incoming) myId else conversation.peerUserId,
                ciphertext = message.ciphertext,
                iv = message.iv,
            )
            val quote = message.quote?.let { current ->
                if (current.text.isNotBlank() || current.ciphertext.isBlank()) {
                    current
                } else {
                    val quoteText = crypto.decrypt(
                        myPrivateJwk = keys.privateJwk,
                        senderPublicJwk = conversation.peerDhPubKey,
                        myId = if (message.senderId != myId) myId else conversation.peerUserId,
                        ciphertext = current.ciphertext,
                        iv = current.iv,
                    )
                    current.copy(text = quoteText)
                }
            }
            message.copy(text = text, quote = quote)
        }
    }

    private fun markConversationReadLocally(conversationId: String) {
        mutableConversations.update { current ->
            current.map { if (it.id == conversationId && it.unread != 0) it.copy(unread = 0) else it }
        }
    }

    private fun removeConversationLocally(conversationId: String) {
        mutableConversations.update { current -> current.filterNot { it.id == conversationId } }
        mutableMessages.update { it - conversationId }
        mutablePinned.update { it - conversationId }
        mutableScheduled.update { it - conversationId }
        mutableDrafts.update { it - conversationId }
        mutableHasOlder.update { it - conversationId }
        mutableTyping.update { it - conversationId }
        mutableRecording.update { it - conversationId }
        mutableAiThinking.update { it - conversationId }
        mutableGroupMembers.update { it - conversationId }
        mutableGroupTypingUsers.update { it - conversationId }
        mutableGroupRecordingUsers.update { it - conversationId }
        groupKeys.remove(conversationId)
        pendingSends.filterValues { it.conversationId == conversationId }
            .forEach { (clientId, _) ->
                pendingSends.remove(clientId)
                sendJobs.remove(clientId)?.cancel()
            }
        if (activeConversationId == conversationId) {
            activeConversationId = null
            reportedViewId = null
            reportView()
        }
    }

    // Групповой ключ лежит в переписке, завёрнутый на наш DH-ключ владельцем группы.
    private suspend fun ensureGroupKey(conversation: Conversation): String {
        groupKeys[conversation.id]?.let { return it }
        if (!conversation.isGroup) return ""
        if (conversation.myKeyCiphertext.isBlank() || conversation.keyOwnerDhPubKey.isBlank()) return ""
        val keys = ensureKeys() ?: return ""
        val plain = crypto.decrypt(
            myPrivateJwk = keys.privateJwk,
            senderPublicJwk = conversation.keyOwnerDhPubKey,
            myId = currentUserId.orEmpty(),
            ciphertext = conversation.myKeyCiphertext,
            iv = conversation.myKeyIv,
        )
        if (plain.isBlank()) return ""
        groupKeys[conversation.id] = plain
        return plain
    }

    private suspend fun ensureKeys(): E2eKeyMaterial? = keyMutex.withLock {
        val userId = currentUserId ?: return@withLock null
        keyStore.read(userId)?.let { cached ->
            if ((authRepository.session.value as? SessionState.Authorized)?.user?.dhPubKey != cached.publicJwk) {
                runCatching { authRepository.updateProfile(dhPubKey = cached.publicJwk) }
            }
            return@withLock cached
        }
        val custodyPrivateKey = when (val result = authRepository.fetchKeyCustody()) {
            is AuthResult.Success -> result.value.privateKey?.takeIf { it.isNotBlank() }
            is AuthResult.Failure -> null
        }
        val privateJwk = custodyPrivateKey ?: bootstrapKeyPair() ?: return@withLock null
        val publicJwk = crypto.publicJwkFromPrivate(privateJwk)
        if (publicJwk.isBlank()) return@withLock null
        val material = E2eKeyMaterial(privateJwk = privateJwk, publicJwk = publicJwk)
        keyStore.write(userId, material)
        runCatching { authRepository.updateProfile(dhPubKey = publicJwk) }
        material
    }

    private suspend fun bootstrapKeyPair(): String? {
        val generated = crypto.generateKeyPair()
        return when (
            val result = authRepository.depositKeyCustody(
                privateKey = generated.privateJwk,
                dhPubKey = generated.publicJwk,
            )
        ) {
            is AuthResult.Success -> result.value.privateKey?.takeIf { it.isNotBlank() }
                ?: generated.privateJwk

            is AuthResult.Failure -> null
        }
    }

    private data class PendingSend(
        val conversationId: String,
        val frame: JsonObject,
        var attempts: Int = 0,
    )

    private class TypingState(
        var conversationId: String? = null,
        var lastSentAt: Long = 0,
        var idleJob: Job? = null,
    )

    private companion object {
        const val NilUuid = "00000000-0000-0000-0000-000000000000"
        const val LowBatteryThreshold = 25
        const val DefaultImageMime = "image/jpeg"
        const val SendAckTimeoutMillis = 5_000L
        const val SendRetryMaxMillis = 60_000L
        const val PreviewLimit = 1
        const val PreviewConcurrency = 4
        const val MaxSendAttempts = 6
        const val TypingIdleMillis = 4_000L
        const val TypingHeartbeatMillis = 3_000L
        const val RecordingHeartbeatMillis = 3_000L
        const val MarkReadConnectTimeoutMillis = 8_000L
        const val PeerTypingTtlMillis = 9_000L
        const val AiThinkingTtlMillis = 60_000L
        val ImageMarkerIndexRegex = Regex("\\[\\[img:(\\d+)]]")
        val OctetStream = "application/octet-stream".toMediaType()
    }
}

private fun formatIsoTimestamp(millis: Long): String =
    java.time.Instant.ofEpochMilli(millis).toString()

private fun JsonObject.payloadString(key: String): String? =
    this[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

private val AuthError.codeText: String
    get() = when (this) {
        is AuthError.Server -> code
        AuthError.Network -> "network"
        AuthError.Unexpected -> "failed"
    }
