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
    val away: Boolean,
    val device: String,
    val lastSeenMillis: Long?,
    val lastSeenDevice: String,
    val typing: Boolean,
    val recording: Boolean = false,
    val groupTyping: Boolean = false,
    val groupRecording: Boolean = false,
    val isBlocked: Boolean,
    val blockedByPeer: Boolean,
    val unread: Int,
    val lastAtMillis: Long?,
    val preview: String,
    val previewFromMe: Boolean = false,
    val hasImagePreview: Boolean = false,
    val draft: String,
    val isSubscribed: Boolean,
    val nameColor: String,
    val nameAnimation: String,
    val emojiUrls: Map<String, String>,
    val isPinned: Boolean = false,
    val isGroup: Boolean = false,
    val title: String = "",
    val groupAvatar: String = "",
    val onlineCount: Int = 0,
    val isNotes: Boolean = false,
    val isService: Boolean = false,
    val typingUsers: List<TypingUserUi> = emptyList(),
    val typingUserCount: Int = 0,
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
    val isService: Boolean = false,
)

data class UserSearchResultUi(
    val id: String,
    val username: String,
    val avatar: String,
    val bio: String,
    val isService: Boolean,
    val isSubscribed: Boolean,
    val nameColor: String,
    val nameAnimation: String,
)

data class GroupCandidateUi(
    val id: String,
    val username: String,
    val avatar: String,
    val bio: String,
    val canAdd: Boolean,
)

data class GroupCreateUi(
    val step: Int = 1,
    val title: String = "",
    val description: String = "",
    val avatarUri: String? = null,
    val avatarUrl: String = "",
    val avatarUploading: Boolean = false,
    val search: String = "",
    val candidates: List<GroupCandidateUi> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val loading: Boolean = false,
    val hasMore: Boolean = true,
    val busy: Boolean = false,
    val error: String? = null,
)

sealed interface MessagesEffect {
    data class OpenConversation(val conversationId: String) : MessagesEffect

    data class Toast(val kind: MessagesToastKind) : MessagesEffect
}

enum class MessagesToastKind {
    GroupCreated,
    GroupCreateFailed,
    GroupKeyMissing,
    NotesFailed,
    RequestFailed,
}

data class MessagesUiState(
    val isAuthPending: Boolean = true,
    val isAuthenticated: Boolean = false,
    val isLoading: Boolean = false,
    val isInitialLoading: Boolean = false,
    val panel: MessagesPanel = MessagesPanel.Chats,
    val chats: List<ChatListUi> = emptyList(),
    val requests: List<RequestListUi> = emptyList(),
    val incomingRequests: Int = 0,
    val isRequestDialogOpen: Boolean = false,
    val isRequestSending: Boolean = false,
    val requestUsername: String = "",
    val requestError: String? = null,
    val requestProfile: UserSearchResultUi? = null,
    val requestGreeting: String = "",
    val requestSuggestions: List<UserSearchResultUi> = emptyList(),
    val requestSuggestionsLoading: Boolean = false,
    val isDeleteDialogOpen: Boolean = false,
    val deleteTargetId: String? = null,
    val deleteTargetIds: List<String> = emptyList(),
    val error: String? = null,
    val searchQuery: String = "",
    val isSearchOpen: Boolean = false,
    val userSearchResults: List<UserSearchResultUi> = emptyList(),
    val usersSearchLoading: Boolean = false,
    val usersSearchExpanded: Boolean = false,
    val selectedConversationIds: Set<String> = emptySet(),
    val isGroupCreateOpen: Boolean = false,
    val groupCreate: GroupCreateUi = GroupCreateUi(),
)
