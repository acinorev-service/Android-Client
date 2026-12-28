package ru.fet1sov.akinorev.feature.games.play

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.BuildConfig
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.catalog.CatalogRepository
import ru.fet1sov.akinorev.data.messages.MessengerSession
import ru.fet1sov.akinorev.data.play.GamePaymentData
import ru.fet1sov.akinorev.data.play.GamePlatformRepository
import ru.fet1sov.akinorev.data.play.GameUrlResolver
import ru.fet1sov.akinorev.data.play.PlaySessionRepository
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.search.SearchRepository
import ru.fet1sov.akinorev.data.settings.AppSettingsRepository
import ru.fet1sov.akinorev.model.CatalogGame
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.SearchCategory
import ru.fet1sov.akinorev.model.SearchResult
import ru.fet1sov.akinorev.ui.components.apiOrigin
import java.security.SecureRandom
import java.util.Locale

data class PlayUiState(
    val gameId: String,
    val fallbackTitle: String,
    val isLoading: Boolean = true,
    val isUnavailable: Boolean = false,
    val game: CatalogGame? = null,
    val players: Int = 0,
    val roomCode: String = "",
    val gameUrl: String = "",
    val inviteLink: String = "",
    val isReleasePending: Boolean = false,
    val isFullscreen: Boolean = false,
    val isSessionActive: Boolean = false,
    val paymentRequest: GamePaymentData? = null,
    val paymentProcessing: Boolean = false,
    val paymentErrorCode: String = "",
) {
    val title: String
        get() = game?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle
}

class PlayViewModel(
    private val gameId: String,
    private val fallbackTitle: String,
    private val catalogRepository: CatalogRepository,
    private val playSessionRepository: PlaySessionRepository,
    private val authRepository: AuthRepository,
    private val gameUrlResolver: GameUrlResolver,
    private val gamePlatformRepository: GamePlatformRepository,
    private val appSettingsRepository: AppSettingsRepository,
    private val messengerSession: MessengerSession,
    private val searchRepository: SearchRepository,
    private val initialRoom: String = "",
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(
        initialPlayUiState(),
    )
    val uiState: StateFlow<PlayUiState> = mutableUiState.asStateFlow()

    private val mutableInviteState = MutableStateFlow(
        GameInviteUiState(
            isAuthPending = authRepository.session.value is SessionState.Loading,
            isAuthenticated = authRepository.session.value is SessionState.Authorized,
        ),
    )
    val inviteState: StateFlow<GameInviteUiState> = mutableInviteState.asStateFlow()

    private val mutableEvents = MutableSharedFlow<PlayEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<PlayEvent> = mutableEvents

    private var searchJob: Job? = null
    private var copyJob: Job? = null

    private fun initialPlayUiState(): PlayUiState {
        val normalizedRoom = initialRoom.trim().uppercase()
        return PlayUiState(
            gameId = gameId,
            fallbackTitle = fallbackTitle,
            gameUrl = "",
            roomCode = normalizedRoom,
            inviteLink = if (normalizedRoom.isNotBlank()) buildInviteLink(gameId, normalizedRoom) else "",
        )
    }

    val platformBridge = GamePlatformBridge(
        gameId = gameId,
        repository = gamePlatformRepository,
        authRepository = authRepository,
        scope = viewModelScope,
        localeProvider = ::currentLocale,
        roomProvider = { mutableUiState.value.roomCode },
        onPaymentRequest = { request ->
            mutableUiState.update {
                it.copy(paymentRequest = request, paymentProcessing = false, paymentErrorCode = "")
            }
        },
        onPaymentProcessing = {
            mutableUiState.update { it.copy(paymentProcessing = true, paymentErrorCode = "") }
        },
        onPaymentError = { code ->
            mutableUiState.update { it.copy(paymentProcessing = false, paymentErrorCode = code) }
        },
        onPaymentClosed = {
            mutableUiState.update {
                it.copy(paymentRequest = null, paymentProcessing = false, paymentErrorCode = "")
            }
        },
        onRoomState = ::handleGameRoomState,
    )

    private var heartbeatJob: kotlinx.coroutines.Job? = null
    private var startedSession = false

    init {
        observePlayers()
        observeSession()
        observeInviteState()
        load()
        viewModelScope.launch { authRepository.restoreSession() }
    }

    fun retry() = load()

    fun openInvite() {
        ensureRoom()
        searchJob?.cancel()
        copyJob?.cancel()
        mutableInviteState.update {
            it.copy(
                isOpen = true,
                selected = emptyList(),
                query = "",
                found = emptyList(),
                isSearching = false,
                addingUserKey = null,
                isSending = false,
                failed = false,
                isCopied = false,
            )
        }
        val state = mutableInviteState.value
        if (!state.isAuthenticated) return
        messengerSession.start()
        if (state.conversations.isEmpty()) {
            viewModelScope.launch {
                runCatching { messengerSession.loadConversations() }
                    .onFailure { mutableInviteState.update { it.copy(failed = true) } }
            }
        }
    }

    fun closeInvite() {
        searchJob?.cancel()
        copyJob?.cancel()
        mutableInviteState.update {
            it.copy(isOpen = false, isSending = false, isCopied = false)
        }
    }

    fun onInviteLinkCopied() {
        mutableInviteState.update { it.copy(isCopied = true) }
        copyJob?.cancel()
        copyJob = viewModelScope.launch {
            delay(InviteCopiedResetMillis)
            mutableInviteState.update { it.copy(isCopied = false) }
        }
    }

    fun onInviteQueryChange(value: String) {
        searchJob?.cancel()
        val query = value.trim()
        mutableInviteState.update {
            it.copy(
                query = value,
                isSearching = false,
                found = if (query.length < InviteSearchMinQuery) emptyList() else it.found,
            )
        }
        if (query.length < InviteSearchMinQuery || !mutableInviteState.value.isAuthenticated) {
            mutableInviteState.update { it.copy(found = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(InviteSearchDebounceMillis)
            mutableInviteState.update { it.copy(isSearching = true) }
            val users = try {
                when (val result = searchRepository.search(query, InviteSearchLimit)) {
                    is AuthResult.Success -> {
                        val current = mutableInviteState.value
                        val selfId = (authRepository.session.value as? SessionState.Authorized)?.user?.id.orEmpty()
                        val knownNames = current.conversations.map { it.username.lowercase() }.toSet()
                        val userCategory = result.value.groups
                            .firstOrNull { it.category == SearchCategory.Users }
                        userCategory?.results
                            .orEmpty()
                            .filterIsInstance<SearchResult.User>()
                            .filter { !it.isService && it.id != selfId }
                            .filter { it.username.lowercase() !in knownNames }
                            .distinctBy { it.username.lowercase() }
                            .take(InviteSearchLimit)
                            .map { user ->
                                InviteFoundUserUi(
                                    id = user.id,
                                    username = user.username,
                                    avatar = user.avatarPath,
                                    bio = user.bio,
                                )
                            }
                    }

                    is AuthResult.Failure -> emptyList()
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (_: Throwable) {
                emptyList()
            }
            if (mutableInviteState.value.query.trim() != query) {
                mutableInviteState.update { it.copy(isSearching = false) }
                return@launch
            }
            mutableInviteState.update { it.copy(found = users, isSearching = false) }
        }
    }

    fun toggleInviteConversation(conversationId: String) {
        val state = mutableInviteState.value
        if (state.selected.any { it.id == conversationId }) {
            mutableInviteState.update { current ->
                current.copy(selected = current.selected.filterNot { it.id == conversationId })
            }
            return
        }
        val peer = state.conversations.firstOrNull { it.id == conversationId } ?: return
        mutableInviteState.update { current ->
            if (current.selected.any { it.id == peer.id }) current
            else current.copy(selected = current.selected + peer)
        }
    }

    fun toggleInviteFoundUser(user: InviteFoundUserUi) {
        val state = mutableInviteState.value
        if (state.selected.any { it.username.equals(user.username, ignoreCase = true) }) {
            mutableInviteState.update { current ->
                current.copy(
                    selected = current.selected.filterNot {
                        it.username.equals(user.username, ignoreCase = true)
                    },
                )
            }
            return
        }
        if (state.addingUserKey != null) return
        mutableInviteState.update { it.copy(addingUserKey = user.key, failed = false) }
        viewModelScope.launch {
            try {
                val conversation = messengerSession.requestConversation(user.username)
                if (conversation == null) {
                    mutableInviteState.update { it.copy(failed = true) }
                    return@launch
                }
                val peer = InvitePeerUi(
                    id = conversation.id,
                    userId = conversation.peerUserId,
                    username = conversation.peerUsername.ifBlank { user.username },
                    avatar = conversation.peerAvatar.ifBlank { user.avatar },
                )
                mutableInviteState.update { current ->
                    if (current.selected.any { it.id == peer.id }) current
                    else current.copy(selected = current.selected + peer)
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (_: Throwable) {
                mutableInviteState.update { it.copy(failed = true) }
            } finally {
                mutableInviteState.update { it.copy(addingUserKey = null) }
            }
        }
    }

    fun sendInvites(messageText: String) {
        val state = mutableInviteState.value
        if (!state.isAuthenticated || state.selected.isEmpty() || state.isSending) return
        if (mutableUiState.value.roomCode.isBlank() || messageText.isBlank()) return
        mutableInviteState.update { it.copy(isSending = true, failed = false) }
        viewModelScope.launch {
            var sent = 0
            try {
                for (peer in state.selected) {
                    if (!messengerSession.canSendMessage(peer.id)) continue
                    if (messengerSession.sendMessage(peer.id, messageText)) sent += 1
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (_: Throwable) {
                sent = 0
            }
            if (sent == 0) {
                mutableInviteState.update { it.copy(isSending = false, failed = true) }
                return@launch
            }
            mutableInviteState.update {
                it.copy(
                    isSending = false,
                    isOpen = false,
                    selected = emptyList(),
                    failed = false,
                )
            }
            mutableEvents.tryEmit(PlayEvent.InviteSent(sent))
        }
    }

    fun toggleFullscreen() {
        mutableUiState.update { it.copy(isFullscreen = !it.isFullscreen) }
    }

    fun exitFullscreen() {
        mutableUiState.update { it.copy(isFullscreen = false) }
    }

    fun onOrientationChanged(isLandscape: Boolean) {
        mutableUiState.update { it.copy(isFullscreen = isLandscape) }
    }

    fun confirmGamePayment() {
        platformBridge.confirmPayment()
    }

    fun cancelGamePayment() {
        platformBridge.cancelPayment()
    }

    fun dismissGamePayment() {
        platformBridge.dismissPayment()
    }

    private fun handleGameRoomState(room: String, active: Boolean) {
        if (!active) return
        val normalized = room.trim().uppercase()
        if (normalized.isBlank()) return
        mutableUiState.update { state ->
            if (state.roomCode == normalized) {
                state
            } else {
                state.copy(
                    roomCode = normalized,
                    inviteLink = buildInviteLink(gameId, normalized),
                )
            }
        }
    }

    private fun currentLocale(): String {
        val configured = appSettingsRepository.settings.value.language.tag
        if (configured.isNotBlank()) return configured
        val user = (authRepository.session.value as? SessionState.Authorized)?.user
        val userLocale = user?.locale.orEmpty().lowercase().take(2)
        if (userLocale == "ru" || userLocale == "en") return userLocale
        val system = Locale.getDefault().language.lowercase()
        return if (system == "ru") "ru" else "en"
    }

    fun ensureRoom(): String {
        val current = mutableUiState.value.roomCode
        if (current.isNotEmpty()) return current

        val room = createRoomCode()
        mutableUiState.update {
            it.copy(
                roomCode = room,
                inviteLink = buildInviteLink(gameId, room),
            )
        }
        viewModelScope.launch {
            val url = gameUrlResolver.resolve(gameId, room)
            mutableUiState.update { it.copy(gameUrl = url) }
        }
        return room
    }

    private fun load() {
        viewModelScope.launch {
            mutableUiState.update { it.copy(isLoading = true, isUnavailable = false) }

            when (val result = catalogRepository.fetchGame(gameId)) {
                is AuthResult.Success -> {
                    val game = result.value
                    val releaseAt = game.releaseAtMillis
                    val releasePending = releaseAt != null && releaseAt > System.currentTimeMillis()
                    val room = mutableUiState.value.roomCode.takeIf { it.isNotEmpty() }
                    val url = if (releasePending) "" else gameUrlResolver.resolve(gameId, room)
                    mutableUiState.update {
                        it.copy(
                            game = game,
                            gameUrl = url,
                            isLoading = false,
                            isUnavailable = false,
                            isReleasePending = releasePending,
                        )
                    }
                    playSessionRepository.watch(gameId)
                    val players = playSessionRepository.fetchPlayers(gameId)
                    mutableUiState.update { it.copy(players = players) }
                    if (!releasePending) startSessionIfNeeded()
                }

                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(isLoading = false, isUnavailable = true, isReleasePending = false)
                }
            }
        }
    }

    private fun observePlayers() {
        viewModelScope.launch {
            playSessionRepository.players.collect { counts ->
                val count = counts[gameId] ?: return@collect
                mutableUiState.update { it.copy(players = count) }
            }
        }
    }

    private fun observeSession() {
        viewModelScope.launch {
            authRepository.session.collect { state ->
                if (state is SessionState.Authorized) {
                    startSessionIfNeeded()
                }
            }
        }
    }

    private fun observeInviteState() {
        viewModelScope.launch {
            messengerSession.conversations.collect { list ->
                mutableInviteState.update { it.copy(conversations = list.toInvitePeers()) }
            }
        }
        viewModelScope.launch {
            messengerSession.isLoadingList.collect { loading ->
                mutableInviteState.update { it.copy(isLoadingConversations = loading) }
            }
        }
        viewModelScope.launch {
            authRepository.session.collect { state ->
                val pending = state is SessionState.Loading
                val authorized = state is SessionState.Authorized
                mutableInviteState.update { current ->
                    if (authorized) {
                        current.copy(isAuthPending = pending, isAuthenticated = true)
                    } else {
                        current.copy(
                            isAuthPending = pending,
                            isAuthenticated = false,
                            selected = emptyList(),
                            query = "",
                            found = emptyList(),
                            isSearching = false,
                            addingUserKey = null,
                            failed = false,
                        )
                    }
                }
            }
        }
    }

    private fun startSessionIfNeeded() {
        val state = mutableUiState.value
        if (startedSession || gameId.isBlank()) return
        if (authRepository.session.value !is SessionState.Authorized) return
        if (state.isReleasePending || state.game == null || state.game?.supportsMobile == false) return
        startedSession = true
        playSessionRepository.start(gameId)
        mutableUiState.update { it.copy(isSessionActive = true) }
        startHeartbeat()
    }

    private fun startHeartbeat() {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob = viewModelScope.launch {
            while (isActive) {
                delay(HeartbeatIntervalMillis)
                playSessionRepository.heartbeat(gameId)
            }
        }
    }

    override fun onCleared() {
        platformBridge.detach()
        searchJob?.cancel()
        copyJob?.cancel()
        heartbeatJob?.cancel()
        heartbeatJob = null
        if (startedSession) {
            playSessionRepository.end(gameId)
            startedSession = false
        }
        playSessionRepository.unwatch(gameId)
        super.onCleared()
    }

    companion object {
        private const val HeartbeatIntervalMillis = 60_000L
        private const val RoomLength = 6
        private const val RoomAlphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private const val InviteSearchDebounceMillis = 250L
        private const val InviteSearchMinQuery = 2
        private const val InviteSearchLimit = 5
        private const val InviteCopiedResetMillis = 2_000L

        fun factory(gameId: String, title: String, room: String = ""): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                PlayViewModel(
                    gameId = gameId,
                    fallbackTitle = title,
                    catalogRepository = application.container.catalogRepository,
                    playSessionRepository = application.container.playSessionRepository,
                    authRepository = application.container.authRepository,
                    gameUrlResolver = application.container.gameUrlResolver,
                    gamePlatformRepository = application.container.gamePlatformRepository,
                    appSettingsRepository = application.container.appSettingsRepository,
                    messengerSession = application.container.messengerSession,
                    searchRepository = application.container.searchRepository,
                    initialRoom = room,
                )
            }
        }
    }
}

private fun List<Conversation>.toInvitePeers(): List<InvitePeerUi> =
    filter { !it.peerIsService && !it.isBlocked && !it.isPending && !it.isNotes }
        .map { conversation ->
            InvitePeerUi(
                id = conversation.id,
                userId = if (conversation.isGroup) conversation.id else conversation.peerUserId,
                username = conversation.displayName,
                avatar = if (conversation.isGroup) conversation.avatar else conversation.peerAvatar,
            )
        }
        .filter { it.username.isNotBlank() }

internal fun buildGameUrl(gameId: String, room: String?): String {
    val origin = apiOrigin(BuildConfig.API_BASE_URL)
    val base = "$origin/game/$gameId"
    if (room.isNullOrBlank()) return base
    return "$base?room=$room&online=1"
}

internal fun buildInviteLink(gameId: String, room: String): String {
    val site = BuildConfig.SITE_URL.trimEnd('/')
    val base = "$site/play/$gameId"
    return if (room.isBlank()) base else "$base?room=$room"
}

internal fun createRoomCode(random: SecureRandom = SecureRandom()): String = buildString {
    repeat(6) {
        append("ABCDEFGHJKLMNPQRSTUVWXYZ23456789"[random.nextInt(32)])
    }
}
