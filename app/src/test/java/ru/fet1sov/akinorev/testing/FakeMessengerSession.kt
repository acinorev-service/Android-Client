package ru.fet1sov.akinorev.testing

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import ru.fet1sov.akinorev.data.messages.MessengerSession
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.DmAttachment
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.ForwardedSnapshot
import ru.fet1sov.akinorev.model.GroupMember
import ru.fet1sov.akinorev.model.MessageQuoteDraft
import ru.fet1sov.akinorev.model.OutgoingImage
import ru.fet1sov.akinorev.model.UploadingBatch

class FakeMessengerSession : MessengerSession {
    override var currentUserId: String? = "user-1"
    override val conversations = MutableStateFlow<List<Conversation>>(emptyList())
    override val messages = MutableStateFlow<Map<String, List<DmMessage>>>(emptyMap())
    override val pinned = MutableStateFlow<Map<String, List<DmMessage>>>(emptyMap())
    override val scheduled = MutableStateFlow<Map<String, List<DmMessage>>>(emptyMap())
    override val typing = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override val recording = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override val aiThinking = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override val groupTypingUsers = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    override val groupRecordingUsers = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    override val groupMembers = MutableStateFlow<Map<String, List<GroupMember>>>(emptyMap())
    override val drafts = MutableStateFlow<Map<String, String>>(emptyMap())
    override val uploadingImages = MutableStateFlow<Map<String, Int>>(emptyMap())
    override val uploadingBatches = MutableStateFlow<Map<String, List<UploadingBatch>>>(emptyMap())
    override val isLoadingList = MutableStateFlow(false)
    override val isLoadingHistory = MutableStateFlow(false)
    override val isLoadingOlder = MutableStateFlow(false)
    override val hasOlder = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    override val isConnected = MutableStateFlow(true)
    override val lastError = MutableStateFlow<String?>(null)

    var started = false
        private set
    var stopped = false
        private set
    var activeConversationId: String? = null
        private set
    var lastSentText: String? = null
    var lastScheduledAt: Long? = null
    var lastSentImages: List<OutgoingImage> = emptyList()
    var lastSentQuote: MessageQuoteDraft? = null
    var lastSentForwarded: ForwardedSnapshot? = null
    var sendCalls = 0
        private set
    var sendResult = true
    var deletedMessages = mutableListOf<Pair<String, String>>()
    var pinCalls = mutableListOf<Pair<String, String>>()
    var unpinCalls = mutableListOf<Pair<String, String>>()
    var reactionCalls = mutableListOf<Triple<String, String, String>>()
    var deletedConversations = mutableListOf<String>()
    var acceptedConversations = mutableListOf<String>()
    var notesResult: Conversation? = null
    var requestResult: Conversation? = null
    var createGroupResult: Conversation? = null
    var createGroupError: String? = null
    var createGroupCalls = mutableListOf<List<String>>()
    var transcribeCalls = mutableListOf<Triple<String, String, Int>>()
    var savedDrafts = mutableListOf<Pair<String, String>>()
    var loadConversationsBlock: (suspend () -> Unit)? = null

    override fun start() {
        started = true
    }

    override fun stop() {
        stopped = true
    }

    override fun setActiveConversation(conversationId: String?) {
        activeConversationId = conversationId
    }

    override suspend fun loadConversations() {
        loadConversationsBlock?.invoke()
    }

    override suspend fun openConversation(conversationId: String) = Unit

    override suspend fun loadOlderMessages(conversationId: String) = Unit

    override suspend fun sendMessage(
        conversationId: String,
        text: String,
        images: List<OutgoingImage>,
        quote: MessageQuoteDraft?,
        forwarded: ForwardedSnapshot?,
        noPreview: Boolean,
    ): Boolean {
        sendCalls += 1
        lastSentText = text
        lastSentImages = images
        lastSentQuote = quote
        lastSentForwarded = forwarded
        return sendResult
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
        lastSentText = text
        lastScheduledAt = scheduledAtMillis
        return true
    }

    override suspend fun loadScheduledMessages(conversationId: String) = Unit

    override suspend fun cancelScheduledMessage(conversationId: String, messageId: String): Boolean = true

    override suspend fun editMessage(conversationId: String, messageId: String, text: String): Boolean {
        lastSentText = text
        return true
    }

    override fun retryMessage(conversationId: String, messageId: String) = Unit

    override suspend fun deleteMessage(conversationId: String, messageId: String) {
        deletedMessages += conversationId to messageId
    }

    override suspend fun pinMessage(conversationId: String, messageId: String) {
        pinCalls += conversationId to messageId
    }

    override suspend fun unpinMessage(conversationId: String, messageId: String) {
        unpinCalls += conversationId to messageId
    }

    override suspend fun toggleReaction(conversationId: String, messageId: String, name: String) {
        reactionCalls += Triple(conversationId, messageId, name)
    }

    override suspend fun requestConversation(username: String): Conversation? = requestResult

    override suspend fun acceptConversation(conversationId: String) {
        acceptedConversations += conversationId
    }

    override suspend fun deleteConversation(conversationId: String) {
        deletedConversations += conversationId
    }

    override suspend fun ensureNotesConversation(): Conversation? = notesResult

    override suspend fun fetchGroup(conversationId: String): Conversation? = null

    override suspend fun createGroup(
        title: String,
        description: String,
        avatar: String,
        memberIds: List<String>,
    ): Conversation? {
        createGroupCalls += memberIds
        if (createGroupResult == null) {
            createGroupError?.let { lastError.value = it }
        }
        return createGroupResult
    }

    override suspend fun updateGroup(
        conversationId: String,
        title: String,
        description: String,
        avatar: String,
    ): Boolean = true

    override suspend fun inviteGroupMembers(conversationId: String, userIds: List<String>): Boolean = true

    override suspend fun removeGroupMember(conversationId: String, userId: String): Boolean = true

    override suspend fun leaveGroup(conversationId: String): Boolean = true

    override suspend fun transcribeVoice(conversationId: String, messageId: String, attachmentIndex: Int): Boolean {
        transcribeCalls += Triple(conversationId, messageId, attachmentIndex)
        return true
    }

    override fun markRead(conversationId: String, messageId: String) = Unit

    val markConversationReadCalls = mutableListOf<Pair<String, String?>>()

    override suspend fun markConversationRead(conversationId: String, messageId: String?) {
        markConversationReadCalls += conversationId to messageId
        conversations.value = conversations.value.map {
            if (it.id == conversationId) it.copy(unread = 0) else it
        }
    }

    override fun notifyTyping(conversationId: String) = Unit

    override fun stopTyping(conversationId: String?) = Unit

    override fun notifyRecording(conversationId: String) = Unit

    override fun stopRecording(conversationId: String?) = Unit

    override fun isBlocked(conversationId: String): Boolean = false

    override fun canSendMessage(conversationId: String): Boolean = true

    override suspend fun loadDrafts() = Unit

    override suspend fun saveDraft(conversationId: String, text: String) {
        savedDrafts += conversationId to text
    }

    override suspend fun decryptAttachment(
        conversationId: String,
        message: DmMessage,
        attachment: DmAttachment,
    ): ByteArray? = null

    override fun clearError() {
        lastError.value = null
    }
}
