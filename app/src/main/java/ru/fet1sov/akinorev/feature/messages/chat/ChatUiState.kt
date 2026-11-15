package ru.fet1sov.akinorev.feature.messages.chat

import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.DmReaction
import ru.fet1sov.akinorev.model.MessageDelivery
import ru.fet1sov.akinorev.model.MessageQuoteDraft
import java.time.LocalDate

data class ChatHeaderUi(
    val conversationId: String,
    val peerUsername: String,
    val peerAvatar: String,
    val peerUserId: String,
    val online: Boolean,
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
    val quoteAuthor: String,
    val quoteText: String,
    val quoteMessageId: String,
    val quoteHasImage: Boolean,
    val imageUrls: List<String>,
    val imageCount: Int,
    val reactions: List<DmReaction>,
    val myReactionName: String,
    val isSelected: Boolean,
    val undecryptable: Boolean,
) {
    val canPin: Boolean get() = delivery == MessageDelivery.Sent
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

data class PendingImageUi(
    val id: String,
    val uri: String,
)

data class ComposerUiState(
    val text: String = "",
    val editingMessageId: String? = null,
    val quote: MessageQuoteDraft? = null,
    val quoteAuthor: String = "",
    val quotePreview: String = "",
    val images: List<PendingImageUi> = emptyList(),
    val isSending: Boolean = false,
    val canSend: Boolean = false,
    val isBlocked: Boolean = false,
    val error: String? = null,
)

data class ChatUiState(
    val header: ChatHeaderUi? = null,
    val isLoadingHistory: Boolean = true,
    val isLoadingOlder: Boolean = false,
    val hasOlder: Boolean = false,
    val feed: List<ChatFeedItem> = emptyList(),
    val pinned: List<ChatMessageUi> = emptyList(),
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
)

data class ForwardTargetUi(
    val id: String,
    val peerUsername: String,
    val peerAvatar: String,
    val peerUserId: String,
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
    SendFailed,
    EmojiNotFound,
}

internal fun List<DmMessage>.ownMessage(id: String?): DmMessage? =
    if (id == null) null else firstOrNull { it.id == id }
