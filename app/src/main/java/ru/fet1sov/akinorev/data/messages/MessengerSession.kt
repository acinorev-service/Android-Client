package ru.fet1sov.akinorev.data.messages

import kotlinx.coroutines.flow.StateFlow
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.DmAttachment
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.MessageQuoteDraft
import ru.fet1sov.akinorev.model.OutgoingImage

interface MessengerSession {
    val currentUserId: String?
    val conversations: StateFlow<List<Conversation>>
    val messages: StateFlow<Map<String, List<DmMessage>>>
    val pinned: StateFlow<Map<String, List<DmMessage>>>
    val typing: StateFlow<Map<String, Boolean>>
    val drafts: StateFlow<Map<String, String>>
    val uploadingImages: StateFlow<Map<String, Int>>
    val isLoadingList: StateFlow<Boolean>
    val isLoadingHistory: StateFlow<Boolean>
    val isLoadingOlder: StateFlow<Boolean>
    val hasOlder: StateFlow<Map<String, Boolean>>
    val isConnected: StateFlow<Boolean>
    val lastError: StateFlow<String?>

    fun start()

    fun stop()

    fun setActiveConversation(conversationId: String?)

    suspend fun loadConversations()

    suspend fun openConversation(conversationId: String)

    suspend fun loadOlderMessages(conversationId: String)

    suspend fun sendMessage(
        conversationId: String,
        text: String,
        images: List<OutgoingImage> = emptyList(),
        quote: MessageQuoteDraft? = null,
    ): Boolean

    suspend fun editMessage(conversationId: String, messageId: String, text: String): Boolean

    fun retryMessage(conversationId: String, messageId: String)

    suspend fun deleteMessage(conversationId: String, messageId: String)

    suspend fun pinMessage(conversationId: String, messageId: String)

    suspend fun unpinMessage(conversationId: String, messageId: String)

    suspend fun toggleReaction(conversationId: String, messageId: String, name: String)

    suspend fun requestConversation(username: String): Conversation?

    suspend fun acceptConversation(conversationId: String)

    suspend fun deleteConversation(conversationId: String)

    fun markRead(conversationId: String, messageId: String)

    fun notifyTyping(conversationId: String)

    fun stopTyping(conversationId: String? = null)

    fun isBlocked(conversationId: String): Boolean

    fun canSendMessage(conversationId: String): Boolean

    suspend fun loadDrafts()

    suspend fun saveDraft(conversationId: String, text: String)

    suspend fun decryptAttachment(
        conversationId: String,
        message: DmMessage,
        attachment: DmAttachment,
    ): ByteArray?

    fun clearError()
}
