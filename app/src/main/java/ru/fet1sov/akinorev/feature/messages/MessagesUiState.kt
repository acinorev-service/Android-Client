package ru.fet1sov.akinorev.feature.messages

enum class MessagesPanel {
    Chats,
    Requests,
}

data class ChatListUi(
    val id: String,
    val peerUsername: String,
    val peerAvatar: String,
    val peerUserId: String,
    val online: Boolean,
    val device: String,
    val lastSeenMillis: Long?,
    val lastSeenDevice: String,
    val typing: Boolean,
    val isBlocked: Boolean,
    val blockedByPeer: Boolean,
    val unread: Int,
    val lastAtMillis: Long?,
    val preview: String,
    val hasImagePreview: Boolean,
    val draft: String,
    val isSubscribed: Boolean,
    val nameColor: String,
    val nameAnimation: String,
    val isActive: Boolean,
)

data class RequestListUi(
    val id: String,
    val peerUsername: String,
    val peerAvatar: String,
    val peerUserId: String,
    val isIncoming: Boolean,
    val isSubscribed: Boolean,
    val nameColor: String,
    val nameAnimation: String,
)

data class MessagesUiState(
    val isAuthPending: Boolean = true,
    val isAuthenticated: Boolean = false,
    val isLoading: Boolean = false,
    val panel: MessagesPanel = MessagesPanel.Chats,
    val chats: List<ChatListUi> = emptyList(),
    val requests: List<RequestListUi> = emptyList(),
    val incomingRequests: Int = 0,
    val activeConversationId: String? = null,
    val isRequestDialogOpen: Boolean = false,
    val isRequestSending: Boolean = false,
    val requestUsername: String = "",
    val requestError: String? = null,
    val isDeleteDialogOpen: Boolean = false,
    val deleteTargetId: String? = null,
    val error: String? = null,
)
