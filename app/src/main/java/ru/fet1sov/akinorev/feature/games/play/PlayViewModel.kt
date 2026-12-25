package ru.fet1sov.akinorev.feature.games.play

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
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
import ru.fet1sov.akinorev.data.play.GamePaymentData
import ru.fet1sov.akinorev.data.play.GamePlatformRepository
import ru.fet1sov.akinorev.data.play.GameUrlResolver
import ru.fet1sov.akinorev.data.play.PlaySessionRepository
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.settings.AppSettingsRepository
import ru.fet1sov.akinorev.model.CatalogGame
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
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(
        PlayUiState(
            gameId = gameId,
            fallbackTitle = fallbackTitle,
            gameUrl = "",
        ),
    )
    val uiState: StateFlow<PlayUiState> = mutableUiState.asStateFlow()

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
        load()
        viewModelScope.launch { authRepository.restoreSession() }
    }

    fun retry() = load()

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

        fun factory(gameId: String, title: String): ViewModelProvider.Factory = viewModelFactory {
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
                )
            }
        }
    }
}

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
