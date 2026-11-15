package ru.fet1sov.akinorev.feature.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.messages.MessengerSession
import ru.fet1sov.akinorev.data.realtime.RealtimeSocket
import ru.fet1sov.akinorev.data.realtime.parsePresenceEvent
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.ConversationBlockState
import ru.fet1sov.akinorev.model.DmMessage

class MessagesViewModel(
    private val authRepository: AuthRepository,
    private val session: MessengerSession,
    private val realtimeSocket: RealtimeSocket,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(MessagesUiState())
    val uiState: StateFlow<MessagesUiState> = mutableUiState.asStateFlow()

    private val presenceByUsername = MutableStateFlow<Map<String, PeerPresence>>(emptyMap())
    private var watchedUsernames: Set<String> = emptySet()
    private var sessionStarted = false
    private var requestedUsername: String = ""

    init {
        viewModelScope.launch {
            authRepository.session.collect { state ->
                val authorized = state is SessionState.Authorized
                mutableUiState.update {
                    it.copy(
                        isAuthPending = state is SessionState.Loading,
                        isAuthenticated = authorized,
                    )
                }
                when {
                    authorized && !sessionStarted -> {
                        sessionStarted = true
                        session.start()
                        refresh()
                    }

                    state is SessionState.Guest -> {
                        sessionStarted = false
                        session.stop()
                        mutableUiState.value = MessagesUiState(isAuthPending = false)
                    }
                }
            }
        }

        viewModelScope.launch { authRepository.restoreSession() }

        viewModelScope.launch {
            realtimeSocket.events.collect { event ->
                if (event.type == PresenceEventType) {
                    val payload = event.payload as? JsonObject ?: return@collect
                    val presence = parsePresenceEvent(payload) ?: return@collect
                    presenceByUsername.update { current ->
                        val previous = current[presence.username]
                        current + (
                            presence.username to PeerPresence(
                                online = presence.online,
                                device = presence.device.ifBlank { previous?.device.orEmpty() },
                                lastSeenMillis = presence.lastSeenMillis ?: previous?.lastSeenMillis,
                                lastSeenDevice = presence.lastSeenDevice.ifBlank {
                                    previous?.lastSeenDevice.orEmpty()
                                },
                            )
                            )
                    }
                    rebuild()
                }
            }
        }

        viewModelScope.launch {
            session.conversations.collect {
                watchPresence()
                rebuild()
            }
        }
        viewModelScope.launch { session.messages.collect { rebuild() } }
        viewModelScope.launch { session.typing.collect { rebuild() } }
        viewModelScope.launch { session.drafts.collect { rebuild() } }
        viewModelScope.launch { session.isLoadingList.collect { loading ->
            mutableUiState.update { it.copy(isLoading = loading) }
        } }
        viewModelScope.launch { session.lastError.collect { code ->
            if (code != null) {
                mutableUiState.update { it.copy(error = code) }
                session.clearError()
            }
        } }
    }

    fun refresh() {
        if (authRepository.session.value !is SessionState.Authorized) return
        viewModelScope.launch { session.loadConversations() }
    }

    fun selectPanel(panel: MessagesPanel) {
        mutableUiState.update { it.copy(panel = panel) }
    }

    fun openConversation(conversationId: String) {
        mutableUiState.update { state ->
            state.copy(activeConversationId = conversationId, panel = MessagesPanel.Chats)
        }
        session.setActiveConversation(conversationId)
        rebuild()
        viewModelScope.launch { session.openConversation(conversationId) }
    }

    fun closeConversation() {
        mutableUiState.update { it.copy(activeConversationId = null) }
        session.setActiveConversation(null)
        rebuild()
    }

    fun openRequestDialog() {
        requestedUsername = ""
        mutableUiState.update {
            it.copy(isRequestDialogOpen = true, requestUsername = "", requestError = null)
        }
    }

    fun closeRequestDialog() {
        mutableUiState.update { it.copy(isRequestDialogOpen = false, requestError = null) }
    }

    fun updateRequestUsername(value: String) {
        requestedUsername = value
        mutableUiState.update { it.copy(requestUsername = value, requestError = null) }
    }

    fun submitRequest() {
        val username = requestedUsername.trim()
        if (username.isEmpty()) return
        if (mutableUiState.value.isRequestSending) return
        mutableUiState.update { it.copy(isRequestSending = true, requestError = null) }
        viewModelScope.launch {
            val conversation = session.requestConversation(username)
            mutableUiState.update {
                if (conversation == null) {
                    it.copy(isRequestSending = false, requestError = "user_not_found")
                } else {
                    it.copy(
                        isRequestSending = false,
                        isRequestDialogOpen = false,
                        requestUsername = "",
                        panel = MessagesPanel.Chats,
                    )
                }
            }
        }
    }

    fun acceptRequest(conversationId: String) {
        viewModelScope.launch {
            session.acceptConversation(conversationId)
            mutableUiState.update { it.copy(panel = MessagesPanel.Chats) }
        }
    }

    fun rejectRequest(conversationId: String) {
        viewModelScope.launch { session.deleteConversation(conversationId) }
    }

    fun requestDeleteConversation(conversationId: String) {
        mutableUiState.update { it.copy(isDeleteDialogOpen = true, deleteTargetId = conversationId) }
    }

    fun dismissDeleteConversation() {
        mutableUiState.update { it.copy(isDeleteDialogOpen = false, deleteTargetId = null) }
    }

    fun confirmDeleteConversation() {
        val target = mutableUiState.value.deleteTargetId ?: return
        mutableUiState.update { it.copy(isDeleteDialogOpen = false, deleteTargetId = null) }
        if (mutableUiState.value.activeConversationId == target) {
            mutableUiState.update { it.copy(activeConversationId = null) }
            session.setActiveConversation(null)
        }
        viewModelScope.launch { session.deleteConversation(target) }
    }

    fun consumeError() {
        mutableUiState.update { it.copy(error = null) }
    }

    private fun watchPresence() {
        val usernames = session.conversations.value
            .map { it.peerUsername }
            .filter { it.isNotBlank() }
            .toSet()
        if (usernames.isEmpty() || usernames == watchedUsernames) return
        watchedUsernames = usernames
        val frame = buildJsonObject {
            put("type", "watch_presence")
            put(
                "usernames",
                JsonArray(usernames.map { kotlinx.serialization.json.JsonPrimitive(it) }),
            )
        }
        realtimeSocket.send(frame.toString())
    }

    private fun rebuild() {
        val conversations = session.conversations.value
        val messages = session.messages.value
        val typing = session.typing.value
        val drafts = session.drafts.value
        val presence = presenceByUsername.value
        val activeId = mutableUiState.value.activeConversationId
        val myId = session.currentUserId.orEmpty()

        val chats = conversations
            .filterNot { it.isPending }
            .map { conversation ->
                toChatUi(
                    conversation = conversation,
                    presence = presence[conversation.peerUsername],
                    lastMessage = messages[conversation.id]?.lastOrNull(),
                    typing = typing[conversation.id] == true,
                    draft = drafts[conversation.id].orEmpty(),
                    activeId = activeId,
                )
            }
        val requests = conversations
            .filter { it.isPending }
            .filterNot { it.isIncoming && conversationBlockedFor(conversation = it, myId = myId) }
            .map { conversation ->
                RequestListUi(
                    id = conversation.id,
                    peerUsername = conversation.peerUsername,
                    peerAvatar = conversation.peerAvatar,
                    peerUserId = conversation.peerUserId,
                    isIncoming = conversation.isIncoming,
                    isSubscribed = conversation.peerIsSubscribed,
                    nameColor = conversation.peerNameColor,
                    nameAnimation = conversation.peerNameAnimation,
                )
            }

        mutableUiState.update { state ->
            state.copy(
                chats = chats,
                requests = requests,
                incomingRequests = requests.count { it.isIncoming },
            )
        }
    }

    private fun conversationBlockedFor(conversation: Conversation, myId: String): Boolean =
        conversation.blockState != ConversationBlockState.None && myId.isNotBlank()

    private fun toChatUi(
        conversation: Conversation,
        presence: PeerPresence?,
        lastMessage: DmMessage?,
        typing: Boolean,
        draft: String,
        activeId: String?,
    ): ChatListUi {
        val online = presence?.online ?: false
        val preview = lastMessage?.text?.let(::stripImageMarkers).orEmpty()
        val hasImage = preview.isBlank() && lastMessage != null &&
            (lastMessage.images.isNotEmpty())

        return ChatListUi(
            id = conversation.id,
            peerUsername = conversation.peerUsername,
            peerAvatar = conversation.peerAvatar,
            peerUserId = conversation.peerUserId,
            online = online,
            device = presence?.device.orEmpty(),
            lastSeenMillis = presence?.lastSeenMillis ?: conversation.peerLastSeenMillis,
            lastSeenDevice = presence?.lastSeenDevice?.ifBlank { conversation.peerLastSeenDevice }
                ?: conversation.peerLastSeenDevice,
            typing = typing,
            isBlocked = conversation.isBlocked,
            blockedByPeer = conversation.blockState == ConversationBlockState.BlockedMe,
            unread = conversation.unread,
            lastAtMillis = conversation.lastAtMillis,
            preview = preview,
            hasImagePreview = hasImage,
            draft = draft,
            isSubscribed = conversation.peerIsSubscribed,
            nameColor = conversation.peerNameColor,
            nameAnimation = conversation.peerNameAnimation,
            isActive = activeId == conversation.id,
        )
    }

    private data class PeerPresence(
        val online: Boolean,
        val device: String,
        val lastSeenMillis: Long?,
        val lastSeenDevice: String,
    )

    companion object {
        private const val PresenceEventType = "presence"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as AcinorevApplication
                MessagesViewModel(
                    authRepository = application.container.authRepository,
                    session = application.container.messengerSession,
                    realtimeSocket = application.container.realtimeSocket,
                )
            }
        }
    }
}

private val ImageMarkerPattern = Regex("\\[\\[img:\\d+]]")

internal fun stripImageMarkers(text: String): String =
    text.replace(ImageMarkerPattern, "").trim()
