package ru.fet1sov.akinorev.feature.messages.chat

import ru.fet1sov.akinorev.feature.messages.TypingUserUi
import ru.fet1sov.akinorev.model.AttachmentKind
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.DmReaction
import ru.fet1sov.akinorev.model.DmServiceEvent
import ru.fet1sov.akinorev.model.GroupMember
import ru.fet1sov.akinorev.model.LinkPreview
import ru.fet1sov.akinorev.model.MemberCandidate
import ru.fet1sov.akinorev.model.MessageDelivery
import ru.fet1sov.akinorev.model.MessageQuoteDraft
import ru.fet1sov.akinorev.model.UploadingBatch
import java.time.LocalDate

data class ChatHeaderUi(
    val conversationId: String,
    val peerUsername: String,
    val peerAvatar: String,
    val peerUserId: String,
    val online: Boolean,
    val away: Boolean,
    val device: String,
    val lastSeenMillis: Long?,
    val lastSeenDevice: String,
    val typing: Boolean,
    val isPending: Boolean,
    val isIncomingRequest: Boolean,
    val isBlocked: Boolean,
    val blockedByPeer: Boolean,
    val isConnected: Boolean,
    val playingGame: String,
    val isSubscribed: Boolean,
    val nameColor: String,
    val nameAnimation: String,
    val peerBatteryLevel: Int?,
    val peerLowBattery: Boolean,
    val canWrite: Boolean,
    val isGroup: Boolean = false,
    val title: String = "",
    val groupAvatar: String = "",
    val onlineCount: Int = 0,
    val isNotes: Boolean = false,
    val isService: Boolean = false,
    val recording: Boolean = false,
    val aiThinking: Boolean = false,
    val isGroupOwner: Boolean = false,
    val groupDescription: String = "",
    val memberCount: Int = 0,
    val typingUsers: List<TypingUserUi> = emptyList(),
    val typingUserCount: Int = 0,
)

data class ChatAttachmentUi(
    val index: Int,
    val kind: AttachmentKind,
    val url: String,
    val mime: String,
    val name: String,
    val size: Long,
    val durationMs: Long,
    val isVoice: Boolean,
    val transcript: String,
)

data class MentionProfileUi(
    val id: String,
    val username: String,
    val avatar: String,
    val bio: String,
    val isService: Boolean,
    val isSubscribed: Boolean,
    val nameColor: String,
    val nameAnimation: String,
)

data class GroupMemberUi(
    val userId: String,
    val username: String,
    val avatar: String,
    val isOwner: Boolean,
    val isSubscribed: Boolean,
    val nameColor: String,
    val nameAnimation: String,
    val isYou: Boolean,
)

data class MemberCandidateUi(
    val id: String,
    val username: String,
    val avatar: String,
    val bio: String,
    val canAdd: Boolean,
)

data class GameInviteUi(
    val gameId: String,
    val room: String,
    val createdAtMillis: Long,
    val gameTitle: String,
    val iconUrl: String,
)

data class ChatMessageUi(
    val id: String,
    val isOwn: Boolean,
    val text: String,
    val createdAtMillis: Long,
    val edited: Boolean,
    val pinned: Boolean,
    val delivery: MessageDelivery,
    val readAtMillis: Long?,
    val lowBattery: Boolean,
    val forwarded: Boolean,
    val forwardedFrom: String,
    val forwardedAvatar: String,
    val forwardedFromId: String,
    val forwardedNameColor: String,
    val forwardedNameAnimation: String,
    val senderId: String = "",
    val senderUsername: String = "",
    val senderAvatar: String = "",
    val senderNameColor: String = "",
    val senderNameAnimation: String = "",
    val senderSubscribed: Boolean = false,
    val showSenderName: Boolean = false,
    val showSenderAvatar: Boolean = false,
    val senderAvatarSlot: Boolean = false,
    val quoteAuthor: String,
    val quoteIsOwn: Boolean = false,
    val quoteText: String,
    val quoteMessageId: String,
    val quoteHasImage: Boolean,
    val attachments: List<ChatAttachmentUi>,
    val reactions: List<DmReaction>,
    val myReactionName: String,
    val isSelected: Boolean,
    val undecryptable: Boolean,
    val linkPreview: LinkPreview?,
    val gameInvite: GameInviteUi? = null,
    val serviceEvent: DmServiceEvent? = null,
    val mentionLinks: Boolean = false,
    val mentionCards: Boolean = false,
    val scheduled: Boolean = false,
    val poofing: Boolean = false,
) {
    val canPin: Boolean get() = delivery == MessageDelivery.Sent
    val images: List<ChatAttachmentUi> get() = attachments.filter { it.kind == AttachmentKind.Image }
    val nonImages: List<ChatAttachmentUi> get() = attachments.filter { it.kind != AttachmentKind.Image }
    val hasMedia: Boolean get() = attachments.isNotEmpty()
}

sealed interface ChatFeedItem {
    val key: String

    data class DateHeader(
        val date: LocalDate,
        override val key: String,
    ) : ChatFeedItem

    data class Bubble(
        val message: ChatMessageUi,
        override val key: String = message.id,
    ) : ChatFeedItem
}

data class PendingAttachmentUi(
    val id: String,
    val uri: String,
    val kind: AttachmentKind,
    val name: String,
    val mime: String,
    val size: Long,
    val durationMs: Long,
)

data class ComposerUiState(
    val text: String = "",
    val editingMessageId: String? = null,
    val quote: MessageQuoteDraft? = null,
    val quoteAuthor: String = "",
    val quotePreview: String = "",
    val attachments: List<PendingAttachmentUi> = emptyList(),
    val isSending: Boolean = false,
    val canSend: Boolean = false,
    val isBlocked: Boolean = false,
    val isBlockedByMe: Boolean = false,
    val error: String? = null,
    val linkPreview: LinkPreview? = null,
    val linkPreviewUrl: String = "",
    val linkPreviewOff: Boolean = false,
)

data class ChatUiState(
    val header: ChatHeaderUi? = null,
    val isLoadingHistory: Boolean = true,
    val isLoadingOlder: Boolean = false,
    val hasOlder: Boolean = false,
    val feed: List<ChatFeedItem> = emptyList(),
    val pinned: List<ChatMessageUi> = emptyList(),
    val uploadingBatches: List<UploadingBatch> = emptyList(),
    val uploadingImages: Boolean = false,
    val isLoadingMoreConversations: Boolean = false,
    val selectionMode: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val canEditSelected: Boolean = false,
    val canDeleteSelected: Boolean = false,
    val canPinSelected: Boolean = false,
    val selectedPinned: Boolean = false,
    val selectedDeletableCount: Int = 0,
    val isDeleteSelectedOpen: Boolean = false,
    val isDeleteConversationOpen: Boolean = false,
    val isForwardOpen: Boolean = false,
    val forwardTargets: List<ForwardTargetUi> = emptyList(),
    val forwardCount: Int = 0,
    val isForwarding: Boolean = false,
    val composer: ComposerUiState = ComposerUiState(),
    val isEmojiPickerOpen: Boolean = false,
    val error: String? = null,
    val isSubscribed: Boolean = false,
    val mentionProfiles: Map<String, MentionProfileUi> = emptyMap(),
    val transcribing: Set<String> = emptySet(),
    val scheduled: List<ChatMessageUi> = emptyList(),
    val isScheduledViewOpen: Boolean = false,
    val groupMembers: List<GroupMemberUi> = emptyList(),
    val isGroupInfoOpen: Boolean = false,
    val isGroupEditOpen: Boolean = false,
    val isGroupInviteOpen: Boolean = false,
    val isLeaveGroupOpen: Boolean = false,
    val memberCandidates: List<MemberCandidateUi> = emptyList(),
    val memberCandidatesLoading: Boolean = false,
    val memberCandidatesHasMore: Boolean = false,
    val selectedMemberIds: Set<String> = emptySet(),
    val groupBusy: Boolean = false,
    val groupError: String? = null,
)

data class LoadedFile(
    val bytes: ByteArray,
    val mime: String,
    val name: String,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LoadedFile) return false
        return mime == other.mime && name == other.name && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + mime.hashCode()
        result = 31 * result + name.hashCode()
        return result
    }
}

data class ForwardTargetUi(
    val id: String,
    val peerUsername: String,
    val peerAvatar: String,
    val peerUserId: String,
    val isGroup: Boolean = false,
    val isNotes: Boolean = false,
    val isService: Boolean = false,
)

sealed interface ChatEffect {
    data class ScrollToBottom(val animate: Boolean) : ChatEffect

    data class ScrollToMessage(val messageId: String) : ChatEffect

    data class Toast(val kind: ChatToastKind) : ChatEffect

    data object Close : ChatEffect
}

enum class ChatToastKind {
    Forwarded,
    ForwardFailed,
    FileTooLarge,
    FileUnsupported,
    FileLimitReached,
    SendFailed,
    EmojiNotFound,
    Scheduled,
    ScheduleFailed,
    ScheduledCancelled,
    CancelScheduledFailed,
    TranscribeFailed,
    GroupFailed,
    GroupUpdated,
    MembersInvited,
    MemberRemoved,
    GroupLeft,
}

internal fun List<DmMessage>.ownMessage(id: String?): DmMessage? =
    if (id == null) null else firstOrNull { it.id == id }

internal fun GroupMember.toUi(myId: String?): GroupMemberUi = GroupMemberUi(
    userId = userId,
    username = username,
    avatar = avatar,
    isOwner = isOwner,
    isSubscribed = isSubscribed,
    nameColor = nameColor,
    nameAnimation = nameAnimation,
    isYou = userId == myId,
)

internal fun MemberCandidate.toUi(): MemberCandidateUi = MemberCandidateUi(
    id = id,
    username = username,
    avatar = avatar,
    bio = bio,
    canAdd = canAdd,
)
