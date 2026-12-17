package ru.fet1sov.akinorev.data.messages

import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.ScheduleMessageRequest
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.ConversationDraft
import ru.fet1sov.akinorev.model.ConversationHistory
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.DmReaction
import ru.fet1sov.akinorev.model.DmTranscript
import ru.fet1sov.akinorev.model.GroupKeyEnvelope
import ru.fet1sov.akinorev.model.GroupPayload
import ru.fet1sov.akinorev.model.MemberCandidatesPage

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

    suspend fun fetchPinnedChats(): AuthResult<List<String>>

    suspend fun savePinnedChats(ids: List<String>): AuthResult<Unit>

    suspend fun ensureNotesConversation(): AuthResult<Conversation>

    suspend fun fetchMemberCandidates(
        query: String,
        limit: Int,
        offset: Int,
        conversationId: String?,
    ): AuthResult<MemberCandidatesPage>

    suspend fun fetchMemberKeys(ids: List<String>): AuthResult<Map<String, String>>

    suspend fun createGroup(
        title: String,
        description: String,
        avatar: String,
        memberIds: List<String>,
        keys: List<GroupKeyEnvelope>,
    ): AuthResult<GroupPayload>

    suspend fun fetchGroup(conversationId: String): AuthResult<GroupPayload>

    suspend fun updateGroup(
        conversationId: String,
        title: String,
        description: String,
        avatar: String,
    ): AuthResult<Conversation>

    suspend fun inviteGroupMembers(
        conversationId: String,
        memberIds: List<String>,
        keys: List<GroupKeyEnvelope>,
    ): AuthResult<GroupPayload>

    suspend fun removeGroupMember(conversationId: String, userId: String): AuthResult<GroupPayload>

    suspend fun leaveGroup(conversationId: String): AuthResult<Unit>

    suspend fun fetchScheduledMessages(conversationId: String): AuthResult<List<DmMessage>>

    suspend fun scheduleMessage(
        conversationId: String,
        request: ScheduleMessageRequest,
    ): AuthResult<DmMessage>

    suspend fun cancelScheduledMessage(conversationId: String, messageId: String): AuthResult<Unit>

    suspend fun transcribeVoiceMessage(
        conversationId: String,
        messageId: String,
        index: Int,
        audio: ByteArray,
        mime: String,
    ): AuthResult<List<DmTranscript>>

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
