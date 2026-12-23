package ru.fet1sov.akinorev.data.messages

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import ru.fet1sov.akinorev.data.remote.AcinorevApi
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.ConversationDraftDto
import ru.fet1sov.akinorev.data.remote.dto.ConversationDto
import ru.fet1sov.akinorev.data.remote.dto.CreateGroupRequest
import ru.fet1sov.akinorev.data.remote.dto.DmMessageDto
import ru.fet1sov.akinorev.data.remote.dto.DraftRequest
import ru.fet1sov.akinorev.data.remote.dto.EditMessageRequest
import ru.fet1sov.akinorev.data.remote.dto.GroupKeyEntryDto
import ru.fet1sov.akinorev.data.remote.dto.GroupMemberDto
import ru.fet1sov.akinorev.data.remote.dto.GroupPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.InviteGroupMembersRequest
import ru.fet1sov.akinorev.data.remote.dto.MemberCandidateDto
import ru.fet1sov.akinorev.data.remote.dto.MessageAttachmentDto
import ru.fet1sov.akinorev.data.remote.dto.MessageQuoteDto
import ru.fet1sov.akinorev.data.remote.dto.MessageReactionDto
import ru.fet1sov.akinorev.data.remote.dto.MessageReactionRequest
import ru.fet1sov.akinorev.data.remote.dto.MessageServiceEventDto
import ru.fet1sov.akinorev.data.remote.dto.MessageTranscriptDto
import ru.fet1sov.akinorev.data.remote.dto.RequestConversationRequest
import ru.fet1sov.akinorev.data.remote.dto.SavePinnedChatsRequest
import ru.fet1sov.akinorev.data.remote.dto.ScheduleMessageRequest
import ru.fet1sov.akinorev.data.remote.dto.UpdateGroupRequest
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.ConversationBlockState
import ru.fet1sov.akinorev.model.ConversationDraft
import ru.fet1sov.akinorev.model.ConversationHistory
import ru.fet1sov.akinorev.model.ConversationKind
import ru.fet1sov.akinorev.model.ConversationStatus
import ru.fet1sov.akinorev.model.DmAttachment
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.DmQuote
import ru.fet1sov.akinorev.model.DmReaction
import ru.fet1sov.akinorev.model.DmServiceEvent
import ru.fet1sov.akinorev.model.DmTranscript
import ru.fet1sov.akinorev.model.GroupKeyEnvelope
import ru.fet1sov.akinorev.model.GroupMember
import ru.fet1sov.akinorev.model.GroupPayload
import ru.fet1sov.akinorev.model.MemberCandidate
import ru.fet1sov.akinorev.model.MemberCandidatesPage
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

    override suspend fun fetchPinnedChats(): AuthResult<List<String>> =
        when (val result = client.execute { api.getPinnedChats() }) {
            is AuthResult.Success -> AuthResult.Success(result.value.pinned)
            is AuthResult.Failure -> result
        }

    override suspend fun savePinnedChats(ids: List<String>): AuthResult<Unit> =
        client.executeNoContent { api.savePinnedChats(SavePinnedChatsRequest(ids)) }

    override suspend fun ensureNotesConversation(): AuthResult<Conversation> =
        when (val result = client.execute { api.ensureNotesConversation() }) {
            is AuthResult.Success -> {
                val conversation = result.value.conversation?.toDomain()
                if (conversation == null) {
                    AuthResult.Failure(AuthError.Unexpected)
                } else {
                    AuthResult.Success(conversation.copy(isNotes = true))
                }
            }

            is AuthResult.Failure -> result
        }

    override suspend fun fetchMemberCandidates(
        query: String,
        limit: Int,
        offset: Int,
        conversationId: String?,
    ): AuthResult<MemberCandidatesPage> =
        when (
            val result = client.execute {
                api.getMemberCandidates(query, limit, offset, conversationId)
            }
        ) {
            is AuthResult.Success -> AuthResult.Success(
                MemberCandidatesPage(
                    users = result.value.users.map { it.toDomain() },
                    hasMore = result.value.hasMore,
                ),
            )

            is AuthResult.Failure -> result
        }

    override suspend fun fetchMemberKeys(ids: List<String>): AuthResult<Map<String, String>> =
        when (val result = client.execute { api.getMemberKeys(ids.joinToString(",")) }) {
            is AuthResult.Success -> AuthResult.Success(
                result.value.users
                    .filter { it.userId.isNotBlank() }
                    .associate { it.userId to it.dhPubKey.orEmpty() },
            )

            is AuthResult.Failure -> result
        }

    override suspend fun createGroup(
        title: String,
        description: String,
        avatar: String,
        memberIds: List<String>,
        keys: List<GroupKeyEnvelope>,
    ): AuthResult<GroupPayload> =
        when (
            val result = client.execute {
                api.createGroup(
                    CreateGroupRequest(
                        title = title,
                        description = description,
                        avatar = avatar,
                        memberIds = memberIds,
                        keys = keys.map { it.toDto() },
                    ),
                )
            }
        ) {
            is AuthResult.Success -> AuthResult.Success(result.value.toDomain())
            is AuthResult.Failure -> result
        }

    override suspend fun fetchGroup(conversationId: String): AuthResult<GroupPayload> =
        when (val result = client.execute { api.getGroup(conversationId) }) {
            is AuthResult.Success -> AuthResult.Success(result.value.toDomain())
            is AuthResult.Failure -> result
        }

    override suspend fun updateGroup(
        conversationId: String,
        title: String,
        description: String,
        avatar: String,
    ): AuthResult<Conversation> =
        when (
            val result = client.execute {
                api.updateGroup(conversationId, UpdateGroupRequest(title, description, avatar))
            }
        ) {
            is AuthResult.Success -> {
                val conversation = result.value.conversation?.toDomain()
                if (conversation == null) {
                    AuthResult.Failure(AuthError.Unexpected)
                } else {
                    AuthResult.Success(conversation.copy(kind = ConversationKind.Group))
                }
            }

            is AuthResult.Failure -> result
        }

    override suspend fun inviteGroupMembers(
        conversationId: String,
        memberIds: List<String>,
        keys: List<GroupKeyEnvelope>,
    ): AuthResult<GroupPayload> =
        when (
            val result = client.execute {
                api.inviteGroupMembers(
                    conversationId,
                    InviteGroupMembersRequest(memberIds, keys.map { it.toDto() }),
                )
            }
        ) {
            is AuthResult.Success -> AuthResult.Success(result.value.toDomain())
            is AuthResult.Failure -> result
        }

    override suspend fun removeGroupMember(
        conversationId: String,
        userId: String,
    ): AuthResult<GroupPayload> =
        when (val result = client.execute { api.removeGroupMember(conversationId, userId) }) {
            is AuthResult.Success -> AuthResult.Success(result.value.toDomain())
            is AuthResult.Failure -> result
        }

    override suspend fun leaveGroup(conversationId: String): AuthResult<Unit> =
        client.executeNoContent { api.leaveGroup(conversationId) }

    override suspend fun fetchScheduledMessages(conversationId: String): AuthResult<List<DmMessage>> =
        when (val result = client.execute { api.getScheduledMessages(conversationId) }) {
            is AuthResult.Success -> AuthResult.Success(
                result.value.messages.mapNotNull { dto ->
                    dto.toDomain()?.let { message ->
                        message.copy(
                            createdAtMillis = message.scheduledAtMillis ?: message.createdAtMillis,
                        )
                    }
                },
            )

            is AuthResult.Failure -> result
        }

    override suspend fun scheduleMessage(
        conversationId: String,
        request: ScheduleMessageRequest,
    ): AuthResult<DmMessage> =
        when (val result = client.execute { api.scheduleMessage(conversationId, request) }) {
            is AuthResult.Success -> {
                val message = result.value.message?.toDomain()
                if (message == null) {
                    AuthResult.Failure(AuthError.Unexpected)
                } else {
                    AuthResult.Success(message)
                }
            }

            is AuthResult.Failure -> result
        }

    override suspend fun cancelScheduledMessage(
        conversationId: String,
        messageId: String,
    ): AuthResult<Unit> = client.executeNoContent {
        api.cancelScheduledMessage(conversationId, messageId)
    }

    override suspend fun transcribeVoiceMessage(
        conversationId: String,
        messageId: String,
        index: Int,
        audio: ByteArray,
        mime: String,
    ): AuthResult<List<DmTranscript>> {
        val filePart = MultipartBody.Part.createFormData(
            "file",
            "voice.m4a",
            audio.toRequestBody(mime.toMediaTypeOrNull() ?: "application/octet-stream".toMediaType()),
        )
        val indexPart = index.toString().toRequestBody("text/plain".toMediaType())
        return when (
            val result = client.execute {
                api.transcribeVoiceMessage(conversationId, messageId, indexPart, filePart)
            }
        ) {
            is AuthResult.Success -> AuthResult.Success(result.value.transcripts.map { it.toDomain() })
            is AuthResult.Failure -> result
        }
    }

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
        kind = ConversationKind.fromWire(kind),
        title = title,
        description = description,
        avatar = avatar.orEmpty(),
        onlineCount = onlineCount.coerceAtLeast(0),
        myRole = myRole.orEmpty(),
        ownerId = ownerId.orEmpty(),
        myKeyCiphertext = myKeyCiphertext.orEmpty(),
        myKeyIv = myKeyIv.orEmpty(),
        keyOwnerId = keyOwnerId.orEmpty(),
        keyOwnerDhPubKey = keyOwnerDhPubKey.orEmpty(),
        isNotes = isNotes,
        peerIsService = peerIsService,
        memberCount = memberCount.coerceAtLeast(0),
        members = members.map { it.toDomain() },
    )
}

internal fun GroupMemberDto.toDomain(): GroupMember = GroupMember(
    userId = userId,
    username = username,
    avatar = avatar.orEmpty(),
    role = role,
    isOwner = isOwner || role == "owner",
    isSubscribed = isSubscribed,
    nameColor = nameColor.orEmpty(),
    nameAnimation = nameAnimation.orEmpty(),
)

internal fun MemberCandidateDto.toDomain(): MemberCandidate = MemberCandidate(
    id = id,
    username = username.ifBlank { id },
    avatar = avatar.orEmpty(),
    bio = bio,
    dhPubKey = dhPubKey.orEmpty(),
)

private fun GroupPayloadDto.toDomain(): GroupPayload = GroupPayload(
    conversation = conversation?.toDomain()?.let { conversation ->
        if (conversation.kind == ConversationKind.Group) {
            conversation.copy(members = members.map { it.toDomain() })
        } else {
            conversation
        }
    },
    members = members.map { it.toDomain() },
)

private fun GroupKeyEnvelope.toDto(): GroupKeyEntryDto = GroupKeyEntryDto(
    userId = userId,
    ciphertext = ciphertext,
    iv = iv,
)

internal fun MessageTranscriptDto.toDomain(): DmTranscript = DmTranscript(
    index = index,
    text = text,
    language = language,
)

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
        transcripts = transcripts.map { it.toDomain() },
        scheduledAtMillis = parseTimestamp(scheduledAt),
        serviceEvent = serviceEvent?.toDomain(),
    )
}

internal fun MessageServiceEventDto.toDomain(): DmServiceEvent = DmServiceEvent(
    kind = kind,
    gameId = gameId,
    gameTitle = gameTitle,
    gameIcon = gameIcon,
    versionName = versionName,
    comment = comment,
)

internal fun MessageAttachmentDto.toDomain(): DmAttachment = DmAttachment(
    url = url,
    iv = iv,
    mime = mime,
    size = size,
    hash = hash.orEmpty(),
    name = name,
    encoding = encoding,
    originalSize = originalSize,
    durationMs = durationMs.coerceAtLeast(0),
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
