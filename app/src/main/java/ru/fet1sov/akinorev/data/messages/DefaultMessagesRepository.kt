package ru.fet1sov.akinorev.data.messages

import ru.fet1sov.akinorev.data.remote.AcinorevApi
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.ConversationDraftDto
import ru.fet1sov.akinorev.data.remote.dto.ConversationDto
import ru.fet1sov.akinorev.data.remote.dto.DmMessageDto
import ru.fet1sov.akinorev.data.remote.dto.DraftRequest
import ru.fet1sov.akinorev.data.remote.dto.EditMessageRequest
import ru.fet1sov.akinorev.data.remote.dto.MessageAttachmentDto
import ru.fet1sov.akinorev.data.remote.dto.MessageQuoteDto
import ru.fet1sov.akinorev.data.remote.dto.MessageReactionDto
import ru.fet1sov.akinorev.data.remote.dto.MessageReactionRequest
import ru.fet1sov.akinorev.data.remote.dto.RequestConversationRequest
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.ConversationBlockState
import ru.fet1sov.akinorev.model.ConversationDraft
import ru.fet1sov.akinorev.model.ConversationHistory
import ru.fet1sov.akinorev.model.ConversationStatus
import ru.fet1sov.akinorev.model.DmAttachment
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.DmQuote
import ru.fet1sov.akinorev.model.DmReaction
import ru.fet1sov.akinorev.model.MessageDelivery
import java.time.Instant
import java.time.OffsetDateTime

class DefaultMessagesRepository(
    private val api: AcinorevApi,
    private val client: ApiClient,
) : MessagesRepository {
    override suspend fun fetchConversations(): AuthResult<List<Conversation>> =
        when (val result = client.execute { api.getConversations() }) {
            is AuthResult.Success -> AuthResult.Success(
                result.value.conversations.mapNotNull { it.toDomain() },
            )

            is AuthResult.Failure -> result
        }

    override suspend fun fetchHistory(
        conversationId: String,
        limit: Int,
        before: String?,
    ): AuthResult<ConversationHistory> =
        when (val result = client.execute { api.getMessages(conversationId, limit, before) }) {
            is AuthResult.Success -> AuthResult.Success(
                ConversationHistory(
                    conversation = result.value.conversation?.toDomain(),
                    messages = result.value.messages.mapNotNull { it.toDomain() },
                    pins = result.value.pins.mapNotNull { it.toDomain() },
                    hasOlder = result.value.hasOlder,
                ),
            )

            is AuthResult.Failure -> result
        }

    override suspend fun requestConversation(username: String): AuthResult<Conversation> =
        when (
            val result = client.execute {
                api.requestConversation(RequestConversationRequest(username = username))
            }
        ) {
            is AuthResult.Success -> {
                val conversation = result.value.conversation?.toDomain()
                if (conversation == null) {
                    AuthResult.Failure(ru.fet1sov.akinorev.data.remote.AuthError.Unexpected)
                } else {
                    AuthResult.Success(conversation)
                }
            }

            is AuthResult.Failure -> result
        }

    override suspend fun acceptConversation(conversationId: String): AuthResult<Conversation> =
        when (val result = client.execute { api.acceptConversation(conversationId) }) {
            is AuthResult.Success -> {
                val conversation = result.value.conversation?.toDomain()
                if (conversation == null) {
                    AuthResult.Failure(ru.fet1sov.akinorev.data.remote.AuthError.Unexpected)
                } else {
                    AuthResult.Success(conversation.copy(status = ConversationStatus.Active))
                }
            }

            is AuthResult.Failure -> result
        }

    override suspend fun deleteConversation(conversationId: String): AuthResult<Unit> =
        client.executeNoContent { api.deleteConversation(conversationId) }

    override suspend fun editMessage(
        conversationId: String,
        messageId: String,
        ciphertext: String,
        iv: String,
    ): AuthResult<DmMessage> =
        when (
            val result = client.execute {
                api.editMessage(
                    conversationId,
                    messageId,
                    EditMessageRequest(ciphertext = ciphertext, iv = iv),
                )
            }
        ) {
            is AuthResult.Success -> {
                val message = result.value.message?.toDomain()
                if (message == null) {
                    AuthResult.Failure(ru.fet1sov.akinorev.data.remote.AuthError.Unexpected)
                } else {
                    AuthResult.Success(message)
                }
            }

            is AuthResult.Failure -> result
        }

    override suspend fun deleteMessage(conversationId: String, messageId: String): AuthResult<Unit> =
        client.executeNoContent { api.deleteMessage(conversationId, messageId) }

    override suspend fun pinMessage(conversationId: String, messageId: String): AuthResult<Long> =
        when (val result = client.execute { api.pinMessage(conversationId, messageId) }) {
            is AuthResult.Success -> AuthResult.Success(
                parseTimestamp(result.value.pinnedAt) ?: System.currentTimeMillis(),
            )

            is AuthResult.Failure -> result
        }

    override suspend fun unpinMessage(conversationId: String, messageId: String): AuthResult<Unit> =
        client.executeNoContent { api.unpinMessage(conversationId, messageId) }

    override suspend fun addReaction(
        conversationId: String,
        messageId: String,
        name: String,
    ): AuthResult<List<DmReaction>> =
        when (
            val result = client.execute {
                api.addReaction(conversationId, messageId, MessageReactionRequest(name = name))
            }
        ) {
            is AuthResult.Success -> AuthResult.Success(result.value.reactions.map { it.toDomain() })
            is AuthResult.Failure -> result
        }

    override suspend fun removeReaction(
        conversationId: String,
        messageId: String,
    ): AuthResult<List<DmReaction>> =
        when (val result = client.execute { api.removeReaction(conversationId, messageId) }) {
            is AuthResult.Success -> AuthResult.Success(result.value.reactions.map { it.toDomain() })
            is AuthResult.Failure -> result
        }

    override suspend fun fetchDrafts(): AuthResult<List<ConversationDraft>> =
        when (val result = client.execute { api.getDrafts() }) {
            is AuthResult.Success -> AuthResult.Success(result.value.drafts.map { it.toDomain() })
            is AuthResult.Failure -> result
        }

    override suspend fun saveDraft(
        conversationId: String,
        ciphertext: String,
        iv: String,
    ): AuthResult<Unit> =
        client.executeNoContent {
            api.saveDraft(conversationId, DraftRequest(ciphertext = ciphertext, iv = iv))
        }
}

internal fun ConversationDto.toDomain(): Conversation? {
    val id = id.takeIf { it.isNotBlank() } ?: return null
    val requester = requesterId.orEmpty()
    return Conversation(
        id = id,
        peerUserId = peerUserId,
        peerUsername = peerUsername,
        peerAvatar = peerAvatar.orEmpty(),
        peerDhPubKey = peerDhPubKey.orEmpty(),
        peerLastSeenMillis = parseTimestamp(peerLastSeen),
        peerLastSeenDevice = peerLastSeenDevice.orEmpty(),
        peerIsSubscribed = peerIsSubscribed,
        peerNameColor = peerNameColor.orEmpty(),
        peerNameAnimation = peerNameAnimation.orEmpty(),
        status = ConversationStatus.fromWire(status),
        lastAtMillis = parseTimestamp(lastAt),
        unread = unread.coerceAtLeast(0),
        requesterId = requester,
        isIncoming = isIncoming,
        blockState = ConversationBlockState.fromWire(blockState),
    )
}

internal fun DmMessageDto.toDomain(): DmMessage? {
    val id = id.takeIf { it.isNotBlank() } ?: return null
    return DmMessage(
        id = id,
        conversationId = conversationId,
        senderId = senderId,
        ciphertext = ciphertext,
        iv = iv,
        createdAtMillis = parseTimestamp(createdAt) ?: System.currentTimeMillis(),
        readAtMillis = parseTimestamp(readAt),
        editedAtMillis = parseTimestamp(editedAt),
        pinnedAtMillis = parseTimestamp(pinnedAt),
        imageUrl = imageUrl.orEmpty(),
        imageIv = imageIv.orEmpty(),
        imageMime = imageMime.orEmpty(),
        imageSize = imageSize ?: 0,
        attachments = attachments.map { it.toDomain() },
        quote = quote?.toDomain(),
        noPreview = noPreview,
        lowBattery = lowBattery,
        forwarded = forwarded,
        forwardedFrom = forwardedFrom.orEmpty(),
        forwardedAvatar = forwardedAvatar.orEmpty(),
        forwardedFromId = forwardedFromId.orEmpty(),
        forwardedNameColor = forwardedNameColor.orEmpty(),
        forwardedNameAnimation = forwardedNameAnimation.orEmpty(),
        reactions = reactions.map { it.toDomain() },
        delivery = MessageDelivery.Sent,
        text = "",
    )
}

internal fun MessageAttachmentDto.toDomain(): DmAttachment = DmAttachment(
    url = url,
    iv = iv,
    mime = mime,
    size = size,
    hash = hash.orEmpty(),
)

internal fun MessageQuoteDto.toDomain(): DmQuote = DmQuote(
    messageId = messageId,
    senderId = senderId,
    username = username.orEmpty(),
    ciphertext = ciphertext,
    iv = iv,
    hasImage = hasImage,
    text = "",
)

internal fun MessageReactionDto.toDomain(): DmReaction = DmReaction(
    name = name,
    url = url,
    count = count,
    userIds = userIds,
)

internal fun ConversationDraftDto.toDomain(): ConversationDraft = ConversationDraft(
    conversationId = conversationId,
    ciphertext = ciphertext,
    iv = iv,
    text = "",
)

internal fun parseTimestamp(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    if (value == "0001-01-01T00:00:00Z") return null
    return runCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
}
