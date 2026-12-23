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
    val kind: String = "dm",
    val title: String = "",
    val description: String = "",
    val avatar: String? = null,
    @SerialName("online_count") val onlineCount: Int = 0,
    @SerialName("my_role") val myRole: String? = null,
    @SerialName("owner_id") val ownerId: String? = null,
    @SerialName("my_key_ciphertext") val myKeyCiphertext: String? = null,
    @SerialName("my_key_iv") val myKeyIv: String? = null,
    @SerialName("key_owner_id") val keyOwnerId: String? = null,
    @SerialName("key_owner_dh_pub_key") val keyOwnerDhPubKey: String? = null,
    @SerialName("is_notes") val isNotes: Boolean = false,
    @SerialName("peer_is_service") val peerIsService: Boolean = false,
    @SerialName("member_count") val memberCount: Int = 0,
    val members: List<GroupMemberDto> = emptyList(),
)

@Serializable
data class GroupMemberDto(
    @SerialName("user_id") val userId: String = "",
    val username: String = "",
    val avatar: String? = null,
    val role: String = "",
    @SerialName("is_owner") val isOwner: Boolean = false,
    @SerialName("is_subscribed") val isSubscribed: Boolean = false,
    @SerialName("name_color") val nameColor: String? = null,
    @SerialName("name_animation") val nameAnimation: String? = null,
)

@Serializable
data class ConversationListDto(
    val conversations: List<ConversationDto> = emptyList(),
)

@Serializable
data class PinnedChatsDto(
    val pinned: List<String> = emptyList(),
)

@Serializable
data class SavePinnedChatsRequest(
    @SerialName("conversation_ids") val conversationIds: List<String> = emptyList(),
)

@Serializable
data class ConversationPayloadDto(
    val conversation: ConversationDto? = null,
    val members: List<GroupMemberDto> = emptyList(),
)

@Serializable
data class GroupPayloadDto(
    val conversation: ConversationDto? = null,
    val members: List<GroupMemberDto> = emptyList(),
)

@Serializable
data class MemberCandidateDto(
    val id: String = "",
    val username: String = "",
    val avatar: String? = null,
    val bio: String = "",
    @SerialName("dh_pub_key") val dhPubKey: String? = null,
)

@Serializable
data class MemberCandidatesDto(
    val users: List<MemberCandidateDto> = emptyList(),
    @SerialName("has_more") val hasMore: Boolean = false,
)

@Serializable
data class MemberKeyDto(
    @SerialName("user_id") val userId: String = "",
    @SerialName("dh_pub_key") val dhPubKey: String? = null,
)

@Serializable
data class MemberKeysDto(
    val users: List<MemberKeyDto> = emptyList(),
)

@Serializable
data class GroupKeyEntryDto(
    @SerialName("user_id") val userId: String,
    val ciphertext: String,
    val iv: String,
)

@Serializable
data class CreateGroupRequest(
    val title: String,
    val description: String,
    val avatar: String,
    @SerialName("member_ids") val memberIds: List<String>,
    val keys: List<GroupKeyEntryDto>,
)

@Serializable
data class UpdateGroupRequest(
    val title: String,
    val description: String,
    val avatar: String,
)

@Serializable
data class InviteGroupMembersRequest(
    @SerialName("member_ids") val memberIds: List<String>,
    val keys: List<GroupKeyEntryDto>,
)

@Serializable
data class ScheduledMessagesDto(
    val messages: List<DmMessageDto> = emptyList(),
)

@Serializable
data class ScheduleMessageRequest(
    val id: String,
    val ciphertext: String,
    val iv: String,
    val attachments: List<MessageAttachmentDto> = emptyList(),
    val quote: MessageQuoteDto? = null,
    @SerialName("no_preview") val noPreview: Boolean = false,
    @SerialName("low_battery") val lowBattery: Boolean = false,
    val forwarded: Boolean = false,
    @SerialName("forwarded_from") val forwardedFrom: String = "",
    @SerialName("forwarded_avatar") val forwardedAvatar: String = "",
    @SerialName("forwarded_from_id") val forwardedFromId: String = "",
    @SerialName("forwarded_name_color") val forwardedNameColor: String = "",
    @SerialName("forwarded_name_animation") val forwardedNameAnimation: String = "",
    @SerialName("scheduled_at") val scheduledAt: String,
)

@Serializable
data class MessageAttachmentDto(
    val url: String = "",
    val iv: String = "",
    val mime: String = "",
    val size: Long = 0,
    val hash: String? = null,
    val name: String = "",
    val encoding: String = "",
    @SerialName("original_size") val originalSize: Long = 0,
    @SerialName("duration_ms") val durationMs: Long = 0,
)

@Serializable
data class MessageTranscriptDto(
    val index: Int = 0,
    val text: String = "",
    val language: String = "",
)

@Serializable
data class TranscriptsPayloadDto(
    val transcripts: List<MessageTranscriptDto> = emptyList(),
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
data class MessageServiceEventDto(
    val kind: String = "",
    @SerialName("game_id") val gameId: String = "",
    @SerialName("game_title") val gameTitle: String = "",
    @SerialName("game_icon") val gameIcon: String = "",
    @SerialName("version_name") val versionName: String = "",
    val comment: String = "",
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
    @SerialName("service_event") val serviceEvent: MessageServiceEventDto? = null,
    @SerialName("no_preview") val noPreview: Boolean = false,
    @SerialName("low_battery") val lowBattery: Boolean = false,
    val forwarded: Boolean = false,
    @SerialName("forwarded_from") val forwardedFrom: String? = null,
    @SerialName("forwarded_avatar") val forwardedAvatar: String? = null,
    @SerialName("forwarded_from_id") val forwardedFromId: String? = null,
    @SerialName("forwarded_name_color") val forwardedNameColor: String? = null,
    @SerialName("forwarded_name_animation") val forwardedNameAnimation: String? = null,
    val reactions: List<MessageReactionDto> = emptyList(),
    val transcripts: List<MessageTranscriptDto> = emptyList(),
    @SerialName("scheduled_at") val scheduledAt: String? = null,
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
