package ru.fet1sov.akinorev.model

enum class ConversationStatus(val wire: String) {
    Pending("pending"),
    Active("active"),
    ;

    companion object {
        fun fromWire(value: String?): ConversationStatus =
            if (value == Pending.wire) Pending else Active
    }
}

enum class ConversationBlockState(val wire: String) {
    None(""),
    Blocked("blocked"),
    BlockedMe("blocked_me"),
    ;

    companion object {
        fun fromWire(value: String?): ConversationBlockState = when (value) {
            Blocked.wire -> Blocked
            BlockedMe.wire -> BlockedMe
            else -> None
        }
    }
}

data class Conversation(
    val id: String,
    val peerUserId: String,
    val peerUsername: String,
    val peerAvatar: String,
    val peerDhPubKey: String,
    val peerLastSeenMillis: Long?,
    val peerLastSeenDevice: String,
    val peerIsSubscribed: Boolean,
    val peerNameColor: String,
    val peerNameAnimation: String,
    val status: ConversationStatus,
    val lastAtMillis: Long?,
    val unread: Int,
    val requesterId: String,
    val isIncoming: Boolean,
    val blockState: ConversationBlockState,
) {
    val isPending: Boolean get() = status == ConversationStatus.Pending
    val isBlocked: Boolean get() = blockState != ConversationBlockState.None
}

data class DmAttachment(
    val url: String,
    val iv: String,
    val mime: String,
    val size: Long,
    val hash: String,
)

data class DmQuote(
    val messageId: String,
    val senderId: String,
    val username: String,
    val ciphertext: String,
    val iv: String,
    val hasImage: Boolean,
    val text: String,
)

data class DmReaction(
    val name: String,
    val url: String,
    val count: Int,
    val userIds: List<String>,
)

enum class MessageDelivery {
    Sent,
    Pending,
    Failed,
}

data class DmMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val ciphertext: String,
    val iv: String,
    val createdAtMillis: Long,
    val readAtMillis: Long?,
    val editedAtMillis: Long?,
    val pinnedAtMillis: Long?,
    val imageUrl: String,
    val imageIv: String,
    val imageMime: String,
    val imageSize: Long,
    val attachments: List<DmAttachment>,
    val quote: DmQuote?,
    val noPreview: Boolean,
    val lowBattery: Boolean,
    val forwarded: Boolean,
    val forwardedFrom: String,
    val forwardedAvatar: String,
    val forwardedFromId: String,
    val forwardedNameColor: String,
    val forwardedNameAnimation: String,
    val reactions: List<DmReaction>,
    val delivery: MessageDelivery,
    val text: String,
) {
    val isPinned: Boolean get() = pinnedAtMillis != null

    val images: List<DmAttachment>
        get() = when {
            attachments.isNotEmpty() -> attachments
            imageUrl.isNotBlank() && imageIv.isNotBlank() -> listOf(
                DmAttachment(
                    url = imageUrl,
                    iv = imageIv,
                    mime = imageMime,
                    size = imageSize,
                    hash = "",
                ),
            )

            else -> emptyList()
        }
}

data class ConversationDraft(
    val conversationId: String,
    val ciphertext: String,
    val iv: String,
    val text: String,
)

data class ConversationHistory(
    val conversation: Conversation?,
    val messages: List<DmMessage>,
    val pins: List<DmMessage>,
    val hasOlder: Boolean,
)

data class MessageQuoteDraft(
    val messageId: String,
    val senderId: String,
    val username: String,
    val text: String,
    val hasImage: Boolean,
)

data class OutgoingImage(
    val bytes: ByteArray,
    val mime: String,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OutgoingImage) return false
        return mime == other.mime && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int = 31 * bytes.contentHashCode() + mime.hashCode()
}
