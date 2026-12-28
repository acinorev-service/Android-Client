package ru.fet1sov.akinorev.feature.games.play

data class InvitePeerUi(
    val id: String,
    val userId: String,
    val username: String,
    val avatar: String,
)

data class InviteFoundUserUi(
    val id: String,
    val username: String,
    val avatar: String,
    val bio: String,
) {
    val key: String get() = id.ifBlank { username }
}

data class GameInviteUiState(
    val isOpen: Boolean = false,
    val isAuthPending: Boolean = false,
    val isAuthenticated: Boolean = false,
    val conversations: List<InvitePeerUi> = emptyList(),
    val isLoadingConversations: Boolean = false,
    val selected: List<InvitePeerUi> = emptyList(),
    val query: String = "",
    val found: List<InviteFoundUserUi> = emptyList(),
    val isSearching: Boolean = false,
    val addingUserKey: String? = null,
    val isSending: Boolean = false,
    val failed: Boolean = false,
    val isCopied: Boolean = false,
)

sealed interface PlayEvent {
    data class InviteSent(val count: Int) : PlayEvent
}
