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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.notifications.NotificationsUnreadStore
import ru.fet1sov.akinorev.data.payments.PaymentRepository
import ru.fet1sov.akinorev.data.payments.toPaymentErrorKind
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.PaymentErrorKind
import ru.fet1sov.akinorev.model.PaymentKind
import ru.fet1sov.akinorev.model.PaymentLaunch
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
    val isCreatingCrystalPayment: Boolean = false,
    val crystalPayment: PaymentLaunch? = null,
    val crystalError: PaymentErrorKind? = null,
    val notificationUnread: Int = 0,
) {
    val isAuthenticated: Boolean
        get() = profile != null

    val subscriptionExpiry: String
        get() = formatSubscriptionExpiry(profile?.subscriptionExpiresAt)

    val visibleEntries: List<MenuEntry>
        get() = groups.flatMap(MenuGroupUi::entries)
}

private data class CrystalPaymentState(
    val isLoading: Boolean = false,
    val payment: PaymentLaunch? = null,
    val error: PaymentErrorKind? = null,
)

class MenuViewModel(
    private val repository: AuthRepository,
    private val paymentRepository: PaymentRepository,
    unreadStore: NotificationsUnreadStore = NotificationsUnreadStore(),
) : ViewModel() {
    private val loggingOut = MutableStateFlow(false)
    private val qrState = MutableStateFlow(QrLoginUiState())
    private val crystalPaymentState = MutableStateFlow(CrystalPaymentState())

    val uiState: StateFlow<MenuUiState> = combine(
        repository.session,
        loggingOut,
        qrState,
        crystalPaymentState,
        unreadStore.unread,
    ) { state, isLoggingOut, qr, crystalPayment, notificationUnread ->
        val authenticated = state is SessionState.Authorized
        MenuUiState(
            isAuthPending = state is SessionState.Loading,
            profile = (state as? SessionState.Authorized)?.user?.toProfileSummary(),
            isLoggingOut = isLoggingOut,
            groups = buildMenuGroups(authenticated),
            qr = qr,
            isCreatingCrystalPayment = crystalPayment.isLoading,
            crystalPayment = crystalPayment.payment,
            crystalError = crystalPayment.error,
            notificationUnread = notificationUnread,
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

    fun startCrystalPayment() {
        if (crystalPaymentState.value.isLoading) return
        crystalPaymentState.value = CrystalPaymentState(isLoading = true)
        viewModelScope.launch {
            when (val result = paymentRepository.createCrystalPayment()) {
                is AuthResult.Success -> crystalPaymentState.value = CrystalPaymentState(
                    payment = PaymentLaunch(
                        paymentId = result.value.paymentId,
                        confirmationUrl = result.value.confirmationUrl,
                        kind = PaymentKind.Crystal,
                    ),
                )

                is AuthResult.Failure -> crystalPaymentState.value = CrystalPaymentState(
                    error = result.error.toPaymentErrorKind(),
                )
            }
        }
    }

    fun onCrystalPaymentLaunched() {
        crystalPaymentState.update { it.copy(payment = null) }
    }

    fun clearCrystalPaymentError() {
        crystalPaymentState.update { it.copy(error = null) }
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
                MenuViewModel(
                    repository = application.container.authRepository,
                    paymentRepository = application.container.paymentRepository,
                    unreadStore = application.container.notificationsUnreadStore,
                )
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
