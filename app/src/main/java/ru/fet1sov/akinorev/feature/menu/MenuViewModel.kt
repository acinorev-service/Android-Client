package ru.fet1sov.akinorev.feature.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.QrSession
import ru.fet1sov.akinorev.model.UserProfileSummary
import ru.fet1sov.akinorev.model.toProfileSummary
import ru.fet1sov.akinorev.ui.format.formatSubscriptionExpiry

enum class QrStage {
    Closed,
    Scan,
    Confirm,
}

enum class QrLoginError {
    Invalid,
    Expired,
    Used,
    NotFound,
    LoginRequired,
    InspectFailed,
    ApproveFailed,
    RejectFailed,
    LinkFailed,
}

data class QrLoginUiState(
    val stage: QrStage = QrStage.Closed,
    val session: QrSession? = null,
    val error: QrLoginError? = null,
    val isLoading: Boolean = false,
)

data class MenuGroupUi(
    val category: MenuCategory?,
    val entries: List<MenuEntry>,
)

data class MenuUiState(
    val isAuthPending: Boolean = true,
    val profile: UserProfileSummary? = null,
    val isLoggingOut: Boolean = false,
    val groups: List<MenuGroupUi> = emptyList(),
    val qr: QrLoginUiState = QrLoginUiState(),
) {
    val isAuthenticated: Boolean
        get() = profile != null

    val subscriptionExpiry: String
        get() = formatSubscriptionExpiry(profile?.subscriptionExpiresAt)

    val visibleEntries: List<MenuEntry>
        get() = groups.flatMap(MenuGroupUi::entries)
}

class MenuViewModel(
    private val repository: AuthRepository,
) : ViewModel() {
    private val loggingOut = MutableStateFlow(false)
    private val qrState = MutableStateFlow(QrLoginUiState())

    val uiState: StateFlow<MenuUiState> = combine(
        repository.session,
        loggingOut,
        qrState,
    ) { state, isLoggingOut, qr ->
        val authenticated = state is SessionState.Authorized
        MenuUiState(
            isAuthPending = state is SessionState.Loading,
            profile = (state as? SessionState.Authorized)?.user?.toProfileSummary(),
            isLoggingOut = isLoggingOut,
            groups = buildMenuGroups(authenticated),
            qr = qr,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(UI_STATE_SUBSCRIPTION_TIMEOUT_MILLIS),
        initialValue = MenuUiState(groups = buildMenuGroups(authenticated = false)),
    )

    init {
        viewModelScope.launch { repository.restoreSession() }
    }

    fun refreshProfile() {
        viewModelScope.launch { repository.fetchProfile() }
    }

    fun logout() {
        if (loggingOut.value) return
        loggingOut.value = true
        viewModelScope.launch {
            repository.logout()
            loggingOut.value = false
        }
    }

    fun openQrScanner() {
        qrState.value = QrLoginUiState(stage = QrStage.Scan)
    }

    fun closeQrScanner() {
        qrState.value = QrLoginUiState()
    }

    fun inspectQr(token: String) {
        if (qrState.value.isLoading) return
        qrState.value = qrState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            when (val result = repository.inspectQrLogin(token)) {
                is AuthResult.Success -> {
                    val session = result.value
                    if (session.isLink || repository.session.value is SessionState.Authorized) {
                        qrState.value = qrState.value.copy(
                            session = session,
                            stage = QrStage.Confirm,
                            isLoading = false,
                        )
                    } else {
                        qrState.value = qrState.value.copy(
                            error = QrLoginError.LoginRequired,
                            stage = QrStage.Scan,
                            isLoading = false,
                        )
                    }
                }

                is AuthResult.Failure -> qrState.value = qrState.value.copy(
                    error = mapQrError(result.error),
                    stage = QrStage.Scan,
                    isLoading = false,
                )
            }
        }
    }

    fun approveQr() {
        val session = qrState.value.session ?: return
        if (qrState.value.isLoading) return
        qrState.value = qrState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            when (val result = repository.approveQrLogin(session.token)) {
                is AuthResult.Success -> qrState.value = QrLoginUiState()

                is AuthResult.Failure -> qrState.value = qrState.value.copy(
                    error = mapQrError(result.error),
                    isLoading = false,
                )
            }
        }
    }

    fun rejectQr() {
        val session = qrState.value.session ?: run {
            closeQrScanner()
            return
        }
        if (qrState.value.isLoading) return
        qrState.value = qrState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            repository.rejectQrLogin(session.token)
            qrState.value = QrLoginUiState()
        }
    }

    fun linkQr() {
        val session = qrState.value.session ?: return
        if (qrState.value.isLoading) return
        qrState.value = qrState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            when (val result = repository.linkQrLogin(session.token)) {
                is AuthResult.Success -> qrState.value = QrLoginUiState()

                is AuthResult.Failure -> qrState.value = qrState.value.copy(
                    error = mapQrError(result.error),
                    isLoading = false,
                )
            }
        }
    }

    private fun mapQrError(error: AuthError): QrLoginError? {
        val code = (error as? AuthError.Server)?.code?.lowercase() ?: return QrLoginError.InspectFailed
        return when {
            "qr_expired" in code -> QrLoginError.Expired
            "qr_used" in code -> QrLoginError.Used
            "qr_not_found" in code -> QrLoginError.NotFound
            "unauthorized" in code -> QrLoginError.LoginRequired
            else -> QrLoginError.InspectFailed
        }
    }

    companion object {
        private const val UI_STATE_SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                MenuViewModel(application.container.authRepository)
            }
        }
    }
}

internal fun buildMenuGroups(authenticated: Boolean): List<MenuGroupUi> {
    val visible = MenuEntry.entries.filter { entry -> !entry.requiresAuth || authenticated }
    val grouped = LinkedHashMap<MenuCategory?, MutableList<MenuEntry>>()
    visible.forEach { entry ->
        grouped.getOrPut(entry.category) { mutableListOf() }.add(entry)
    }
    return grouped.map { (category, entries) -> MenuGroupUi(category = category, entries = entries) }
}
