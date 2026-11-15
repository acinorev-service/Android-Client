package ru.fet1sov.akinorev.data.messages

import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.ConversationDraft
import ru.fet1sov.akinorev.model.ConversationHistory
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.DmReaction

interface MessagesRepository {
    suspend fun fetchConversations(): AuthResult<List<Conversation>>

    suspend fun fetchHistory(
        conversationId: String,
        limit: Int = DefaultLimit,
        before: String? = null,
    ): AuthResult<ConversationHistory>

    suspend fun requestConversation(username: String): AuthResult<Conversation>

    suspend fun acceptConversation(conversationId: String): AuthResult<Conversation>

    suspend fun deleteConversation(conversationId: String): AuthResult<Unit>

    suspend fun editMessage(
        conversationId: String,
        messageId: String,
        ciphertext: String,
        iv: String,
    ): AuthResult<DmMessage>

    suspend fun deleteMessage(conversationId: String, messageId: String): AuthResult<Unit>

    suspend fun pinMessage(conversationId: String, messageId: String): AuthResult<Long>

    suspend fun unpinMessage(conversationId: String, messageId: String): AuthResult<Unit>

    suspend fun addReaction(
        conversationId: String,
        messageId: String,
        name: String,
    ): AuthResult<List<DmReaction>>

    suspend fun removeReaction(
        conversationId: String,
        messageId: String,
    ): AuthResult<List<DmReaction>>

    suspend fun fetchDrafts(): AuthResult<List<ConversationDraft>>

    suspend fun saveDraft(
        conversationId: String,
        ciphertext: String,
        iv: String,
    ): AuthResult<Unit>

    companion object {
        const val DefaultLimit = 50
    }
}
