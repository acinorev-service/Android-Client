package ru.fet1sov.akinorev.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ConversationDto(
    val id: String = "",
    @SerialName("peer_user_id") val peerUserId: String = "",
    @SerialName("peer_username") val peerUsername: String = "",
    @SerialName("peer_avatar") val peerAvatar: String? = null,
    @SerialName("peer_dh_pub_key") val peerDhPubKey: String? = null,
    @SerialName("peer_last_seen") val peerLastSeen: String? = null,
    @SerialName("peer_last_seen_device") val peerLastSeenDevice: String? = null,
    @SerialName("peer_is_subscribed") val peerIsSubscribed: Boolean = false,
    @SerialName("peer_name_color") val peerNameColor: String? = null,
    @SerialName("peer_name_animation") val peerNameAnimation: String? = null,
    val status: String = "",
    @SerialName("requester_id") val requesterId: String? = null,
    @SerialName("last_at") val lastAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("block_state") val blockState: String? = null,
    val unread: Int = 0,
    @SerialName("is_incoming") val isIncoming: Boolean = false,
)

@Serializable
data class ConversationListDto(
    val conversations: List<ConversationDto> = emptyList(),
)

@Serializable
data class ConversationPayloadDto(
    val conversation: ConversationDto? = null,
)

@Serializable
data class MessageAttachmentDto(
    val url: String = "",
    val iv: String = "",
    val mime: String = "",
    val size: Long = 0,
    val hash: String? = null,
)

@Serializable
data class MessageQuoteDto(
    @SerialName("message_id") val messageId: String = "",
    @SerialName("sender_id") val senderId: String = "",
    val username: String? = null,
    val ciphertext: String = "",
    val iv: String = "",
    @SerialName("has_image") val hasImage: Boolean = false,
)

@Serializable
data class MessageReactionDto(
    val name: String = "",
    val url: String = "",
    val count: Int = 0,
    @SerialName("user_ids") val userIds: List<String> = emptyList(),
)

@Serializable
data class DmMessageDto(
    val id: String = "",
    @SerialName("conversation_id") val conversationId: String = "",
    @SerialName("sender_id") val senderId: String = "",
    val ciphertext: String = "",
    val iv: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("edited_at") val editedAt: String? = null,
    @SerialName("pinned_at") val pinnedAt: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("image_iv") val imageIv: String? = null,
    @SerialName("image_mime") val imageMime: String? = null,
    @SerialName("image_size") val imageSize: Long? = null,
    val attachments: List<MessageAttachmentDto> = emptyList(),
    val quote: MessageQuoteDto? = null,
    @SerialName("no_preview") val noPreview: Boolean = false,
    @SerialName("low_battery") val lowBattery: Boolean = false,
    val forwarded: Boolean = false,
    @SerialName("forwarded_from") val forwardedFrom: String? = null,
    @SerialName("forwarded_avatar") val forwardedAvatar: String? = null,
    @SerialName("forwarded_from_id") val forwardedFromId: String? = null,
    @SerialName("forwarded_name_color") val forwardedNameColor: String? = null,
    @SerialName("forwarded_name_animation") val forwardedNameAnimation: String? = null,
    val reactions: List<MessageReactionDto> = emptyList(),
)

@Serializable
data class MessageHistoryDto(
    val conversation: ConversationDto? = null,
    val messages: List<DmMessageDto> = emptyList(),
    val pins: List<DmMessageDto> = emptyList(),
    @SerialName("has_older") val hasOlder: Boolean = false,
)

@Serializable
data class ConversationDraftDto(
    @SerialName("conversation_id") val conversationId: String = "",
    val ciphertext: String = "",
    val iv: String = "",
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class DraftListDto(
    val drafts: List<ConversationDraftDto> = emptyList(),
)

@Serializable
data class DraftRequest(
    val ciphertext: String,
    val iv: String,
)

@Serializable
data class RequestConversationRequest(
    val username: String,
)

@Serializable
data class EditMessageRequest(
    val ciphertext: String,
    val iv: String,
)

@Serializable
data class MessagePinDto(
    @SerialName("message_id") val messageId: String = "",
    @SerialName("pinned_at") val pinnedAt: String? = null,
)

@Serializable
data class MessageReactionsDto(
    @SerialName("message_id") val messageId: String = "",
    val reactions: List<MessageReactionDto> = emptyList(),
)

@Serializable
data class MessageReactionRequest(
    val name: String,
)

@Serializable
data class MessagePayloadDto(
    val message: DmMessageDto? = null,
)
