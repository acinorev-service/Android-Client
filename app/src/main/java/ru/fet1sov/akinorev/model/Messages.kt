package ru.fet1sov.akinorev.model

enum class ConversationKind(val wire: String) {
    Dm("dm"),
    Group("group"),
    ;

    companion object {
        fun fromWire(value: String?): ConversationKind =
            if (value == Group.wire) Group else Dm
    }
}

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

data class GroupMember(
    val userId: String,
    val username: String,
    val avatar: String,
    val role: String,
    val isOwner: Boolean,
    val isSubscribed: Boolean,
    val nameColor: String,
    val nameAnimation: String,
)

data class MemberCandidate(
    val id: String,
    val username: String,
    val avatar: String,
    val bio: String,
    val dhPubKey: String,
) {
    val canAdd: Boolean get() = dhPubKey.isNotBlank()
}

data class MemberCandidatesPage(
    val users: List<MemberCandidate>,
    val hasMore: Boolean,
)

data class GroupPayload(
    val conversation: Conversation?,
    val members: List<GroupMember>,
)

data class GroupKeyEnvelope(
    val userId: String,
    val ciphertext: String,
    val iv: String,
)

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
    val kind: ConversationKind = ConversationKind.Dm,
    val title: String = "",
    val description: String = "",
    val avatar: String = "",
    val onlineCount: Int = 0,
    val myRole: String = "",
    val ownerId: String = "",
    val myKeyCiphertext: String = "",
    val myKeyIv: String = "",
    val keyOwnerId: String = "",
    val keyOwnerDhPubKey: String = "",
    val isNotes: Boolean = false,
    val peerIsService: Boolean = false,
    val memberCount: Int = 0,
    val members: List<GroupMember> = emptyList(),
) {
    val isPending: Boolean get() = status == ConversationStatus.Pending
    val isBlocked: Boolean get() = blockState != ConversationBlockState.None
    val isGroup: Boolean get() = kind == ConversationKind.Group
    val displayName: String get() = when {
        isNotes -> ""
        isGroup -> title.ifBlank { peerUsername }
        else -> peerUsername
    }
    val isOwner: Boolean get() = isGroup && myRole == "owner"
}

data class DmAttachment(
    val url: String,
    val iv: String,
    val mime: String,
    val size: Long,
    val hash: String,
    val name: String = "",
    val encoding: String = "",
    val originalSize: Long = 0,
    val durationMs: Long = 0,
)

enum class AttachmentKind {
    Image,
    Audio,
    Video,
    Document,
}

fun attachmentKind(mime: String): AttachmentKind {
    val value = mime.lowercase()
    return when {
        value.startsWith("image/") || value.isBlank() -> AttachmentKind.Image
        value.startsWith("audio/") -> AttachmentKind.Audio
        value.startsWith("video/") -> AttachmentKind.Video
        else -> AttachmentKind.Document
    }
}

data class DmTranscript(
    val index: Int,
    val text: String,
    val language: String = "",
)

data class UploadingBatch(
    val id: String,
    val kinds: List<AttachmentKind>,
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

data class DmServiceEvent(
    val kind: String,
    val gameId: String = "",
    val gameTitle: String = "",
    val gameIcon: String = "",
    val versionName: String = "",
    val comment: String = "",
) {
    val isVersion: Boolean
        get() = kind == "version_approved" || kind == "version_rejected"

    val isRejected: Boolean
        get() = kind == "game_rejected" || kind == "version_rejected"

    val isSupported: Boolean
        get() = kind == "game_approved" || kind == "game_rejected" ||
            kind == "version_approved" || kind == "version_rejected"
}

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
    val transcripts: List<DmTranscript> = emptyList(),
    val scheduledAtMillis: Long? = null,
    val serviceEvent: DmServiceEvent? = null,
) {
    val isPinned: Boolean get() = pinnedAtMillis != null

    val allAttachments: List<DmAttachment>
        get() = when {
            attachments.isNotEmpty() -> attachments
            imageUrl.isNotBlank() && imageIv.isNotBlank() -> listOf(
                DmAttachment(
                    url = imageUrl,
                    iv = imageIv,
                    mime = imageMime.ifBlank { "image/jpeg" },
                    size = imageSize,
                    hash = "",
                ),
            )

            else -> emptyList()
        }

    val images: List<DmAttachment>
        get() = allAttachments.filter { attachmentKind(it.mime) == AttachmentKind.Image }

    val files: List<DmAttachment>
        get() = allAttachments.filter { attachmentKind(it.mime) != AttachmentKind.Image }

    fun transcriptFor(attachmentIndex: Int): String =
        transcripts.firstOrNull { it.index == attachmentIndex }?.text.orEmpty()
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

data class ForwardedSnapshot(
    val username: String,
    val avatar: String,
    val fromId: String,
    val nameColor: String,
    val nameAnimation: String,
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
    val name: String = "",
    val originalSize: Long = bytes.size.toLong(),
    val durationMs: Long = 0,
    val skipCompress: Boolean = true,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OutgoingImage) return false
        return mime == other.mime &&
            name == other.name &&
            durationMs == other.durationMs &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = 31 * bytes.contentHashCode() + mime.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + durationMs.hashCode()
        return result
    }
}
