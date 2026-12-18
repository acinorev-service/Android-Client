package ru.fet1sov.akinorev.feature.settings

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
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.notifications.NotificationPreferencesRepository
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.settings.AppSettingsRepository
import ru.fet1sov.akinorev.data.settings.DevicePermissionsRepository
import ru.fet1sov.akinorev.model.AppCurrency
import ru.fet1sov.akinorev.model.AppLanguage
import ru.fet1sov.akinorev.model.AppTheme
import ru.fet1sov.akinorev.model.NotificationPreferenceKey
import ru.fet1sov.akinorev.model.NotificationPreferences
import ru.fet1sov.akinorev.model.QrSession
import ru.fet1sov.akinorev.ui.icons.AppIconKind

enum class SettingsTab(
    val labelRes: Int,
    val icon: AppIconKind,
) {
    Appearance(ru.fet1sov.akinorev.R.string.settings_tabs_appearance, AppIconKind.Appearance),
    Notifications(ru.fet1sov.akinorev.R.string.settings_tabs_notifications, AppIconKind.Notifications),
    Permissions(ru.fet1sov.akinorev.R.string.settings_tabs_permissions, AppIconKind.Lock),
    Account(ru.fet1sov.akinorev.R.string.settings_tabs_account, AppIconKind.Account),
}

enum class SettingsNotificationMessage {
    LoadFailed,
    SaveFailed,
}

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

data class SettingsUiState(
    val activeTab: SettingsTab = SettingsTab.Appearance,
    val theme: AppTheme = AppTheme.System,
    val language: AppLanguage = AppLanguage.System,
    val animationsEnabled: Boolean = true,
    val notificationSoundEnabled: Boolean = true,
    val isAuthPending: Boolean = true,
    val isAuthenticated: Boolean = false,
    val currency: AppCurrency = AppCurrency.Rub,
    val showOnline: Boolean = true,
    val autoAcceptMessageRequests: Boolean = false,
    val allowGroupInvites: Boolean = true,
    val batteryAccessEnabled: Boolean = false,
    val batteryLevel: Int? = null,
    val batteryCharging: Boolean = false,
    val microphoneGranted: Boolean? = null,
    val qrStage: QrStage = QrStage.Closed,
    val qrSession: QrSession? = null,
    val qrError: QrLoginError? = null,
    val qrLoading: Boolean = false,
    val notifications: NotificationPreferences = NotificationPreferences.Default,
    val isNotificationsLoading: Boolean = false,
    val savingPreference: NotificationPreferenceKey? = null,
    val notificationMessage: SettingsNotificationMessage? = null,
)

class SettingsViewModel(
    private val authRepository: AuthRepository,
    private val appSettingsRepository: AppSettingsRepository,
    private val notificationPreferencesRepository: NotificationPreferencesRepository,
    private val devicePermissionsRepository: DevicePermissionsRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = mutableUiState.asStateFlow()

    private var notificationsLoaded = false

    init {
        mutableUiState.update {
            it.copy(
                batteryAccessEnabled = devicePermissionsRepository.isReadable.value,
                microphoneGranted = devicePermissionsRepository.microphoneGranted.value,
            )
        }
        val settings = appSettingsRepository.settings.value
        mutableUiState.update {
            it.copy(
                theme = settings.theme,
                language = settings.language,
                animationsEnabled = settings.animationsEnabled,
                notificationSoundEnabled = settings.notificationSoundEnabled,
            )
        }

        viewModelScope.launch {
            appSettingsRepository.settings.collect { value ->
                mutableUiState.update {
                    it.copy(
                        theme = value.theme,
                        language = value.language,
                        animationsEnabled = value.animationsEnabled,
                        notificationSoundEnabled = value.notificationSoundEnabled,
                    )
                }
            }
        }

        viewModelScope.launch {
            authRepository.session.collect { state ->
                val user = (state as? SessionState.Authorized)?.user
                mutableUiState.update {
                    it.copy(
                        isAuthPending = state is SessionState.Loading,
                        isAuthenticated = state is SessionState.Authorized,
                        currency = user?.currency?.let(AppCurrency::fromCode) ?: it.currency,
                        showOnline = user?.showOnline ?: it.showOnline,
                        autoAcceptMessageRequests = user?.autoAcceptMessageRequests ?: it.autoAcceptMessageRequests,
                        allowGroupInvites = user?.allowGroupInvites ?: it.allowGroupInvites,
                    )
                }
                if (state is SessionState.Authorized && !notificationsLoaded) {
                    loadNotificationPreferences()
                }
                if (state is SessionState.Guest) {
                    notificationsLoaded = false
                    mutableUiState.update {
                        it.copy(
                            notifications = NotificationPreferences.Default,
                            isNotificationsLoading = false,
                            notificationMessage = null,
                        )
                    }
                }
            }
        }

        viewModelScope.launch { authRepository.restoreSession() }
    }

    fun selectTab(tab: SettingsTab) {
        mutableUiState.update { it.copy(activeTab = tab) }
    }

    fun setTheme(theme: AppTheme) {
        appSettingsRepository.setTheme(theme)
    }

    fun setLanguage(language: AppLanguage) {
        appSettingsRepository.setLanguage(language)
        if (language.tag.isBlank()) return
        viewModelScope.launch { authRepository.updateLocale(language.tag) }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        appSettingsRepository.setAnimationsEnabled(enabled)
    }

    fun setNotificationSoundEnabled(enabled: Boolean) {
        appSettingsRepository.setNotificationSoundEnabled(enabled)
    }

    fun setBatteryAccessEnabled(enabled: Boolean) {
        devicePermissionsRepository.setReadable(enabled)
        mutableUiState.update { it.copy(batteryAccessEnabled = enabled) }
    }

    fun updateBattery(level: Int?, charging: Boolean) {
        mutableUiState.update {
            it.copy(
                batteryLevel = level,
                batteryCharging = charging,
                batteryAccessEnabled = devicePermissionsRepository.isReadable.value,
            )
        }
    }

    fun setMicrophoneGranted(granted: Boolean) {
        devicePermissionsRepository.reportMicrophone(granted)
        mutableUiState.update { it.copy(microphoneGranted = granted) }
    }

    fun openQrScanner() {
        mutableUiState.update {
            it.copy(
                qrStage = QrStage.Scan,
                qrSession = null,
                qrError = null,
                qrLoading = false,
            )
        }
    }

    fun closeQrScanner() {
        mutableUiState.update {
            it.copy(
                qrStage = QrStage.Closed,
                qrSession = null,
                qrError = null,
                qrLoading = false,
            )
        }
    }

    fun inspectQr(token: String) {
        if (mutableUiState.value.qrLoading) return
        mutableUiState.update { it.copy(qrLoading = true, qrError = null) }
        viewModelScope.launch {
            when (val result = authRepository.inspectQrLogin(token)) {
                is AuthResult.Success -> {
                    val session = result.value
                    if (session.isLink || mutableUiState.value.isAuthenticated) {
                        mutableUiState.update {
                            it.copy(
                                qrSession = session,
                                qrStage = QrStage.Confirm,
                                qrLoading = false,
                            )
                        }
                    } else {
                        mutableUiState.update {
                            it.copy(
                                qrError = QrLoginError.LoginRequired,
                                qrStage = QrStage.Scan,
                                qrLoading = false,
                            )
                        }
                    }
                }

                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(
                        qrError = mapQrError(result.error),
                        qrStage = QrStage.Scan,
                        qrLoading = false,
                    )
                }
            }
        }
    }

    fun approveQr() {
        val session = mutableUiState.value.qrSession ?: return
        if (mutableUiState.value.qrLoading) return
        mutableUiState.update { it.copy(qrLoading = true, qrError = null) }
        viewModelScope.launch {
            when (val result = authRepository.approveQrLogin(session.token)) {
                is AuthResult.Success -> mutableUiState.update {
                    it.copy(qrLoading = false, qrStage = QrStage.Closed, qrSession = null)
                }

                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(qrLoading = false, qrError = mapQrError(result.error))
                }
            }
        }
    }

    fun rejectQr() {
        val session = mutableUiState.value.qrSession ?: run {
            closeQrScanner()
            return
        }
        if (mutableUiState.value.qrLoading) return
        mutableUiState.update { it.copy(qrLoading = true, qrError = null) }
        viewModelScope.launch {
            authRepository.rejectQrLogin(session.token)
            mutableUiState.update {
                it.copy(qrLoading = false, qrStage = QrStage.Closed, qrSession = null)
            }
        }
    }

    fun linkQr() {
        val session = mutableUiState.value.qrSession ?: return
        if (mutableUiState.value.qrLoading) return
        mutableUiState.update { it.copy(qrLoading = true, qrError = null) }
        viewModelScope.launch {
            when (val result = authRepository.linkQrLogin(session.token)) {
                is AuthResult.Success -> mutableUiState.update {
                    it.copy(qrLoading = false, qrStage = QrStage.Closed, qrSession = null)
                }

                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(qrLoading = false, qrError = mapQrError(result.error))
                }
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

    fun setCurrency(currency: AppCurrency) {
        if (mutableUiState.value.currency == currency) return
        val previous = mutableUiState.value.currency
        mutableUiState.update { it.copy(currency = currency) }
        viewModelScope.launch {
            when (val result = authRepository.updateProfileSettings(currency = currency.code)) {
                is AuthResult.Success -> Unit
                is AuthResult.Failure -> mutableUiState.update { it.copy(currency = previous) }
            }
        }
    }

    fun setShowOnline(enabled: Boolean) {
        updatePrivacy(showOnline = enabled)
    }

    fun setAutoAcceptRequests(enabled: Boolean) {
        updatePrivacy(autoAcceptMessageRequests = enabled)
    }

    fun setAllowGroupInvites(enabled: Boolean) {
        updatePrivacy(allowGroupInvites = enabled)
    }

    private fun updatePrivacy(
        showOnline: Boolean? = null,
        autoAcceptMessageRequests: Boolean? = null,
        allowGroupInvites: Boolean? = null,
    ) {
        val current = mutableUiState.value
        val nextShow = showOnline ?: current.showOnline
        val nextAuto = autoAcceptMessageRequests ?: current.autoAcceptMessageRequests
        val nextGroups = allowGroupInvites ?: current.allowGroupInvites
        if (showOnline == null && autoAcceptMessageRequests == null && allowGroupInvites == null) return
        if (nextShow == current.showOnline && nextAuto == current.autoAcceptMessageRequests &&
            nextGroups == current.allowGroupInvites
        ) return

        mutableUiState.update {
            it.copy(
                showOnline = nextShow,
                autoAcceptMessageRequests = nextAuto,
                allowGroupInvites = nextGroups,
            )
        }

        viewModelScope.launch {
            when (val result = authRepository.updateProfileSettings(
                showOnline = showOnline,
                autoAcceptMessageRequests = autoAcceptMessageRequests,
                allowGroupInvites = allowGroupInvites,
            )) {
                is AuthResult.Success -> Unit
                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(showOnline = current.showOnline, autoAcceptMessageRequests = current.autoAcceptMessageRequests, allowGroupInvites = current.allowGroupInvites)
                }
            }
        }
    }

    fun setNotificationPreference(key: NotificationPreferenceKey, enabled: Boolean) {
        val current = mutableUiState.value
        if (current.savingPreference == key || current.notifications[key] == enabled) return

        mutableUiState.update {
            it.copy(
                notifications = it.notifications.updated(key, enabled),
                savingPreference = key,
                notificationMessage = null,
            )
        }

        viewModelScope.launch {
            when (val result = notificationPreferencesRepository.updatePreference(key, enabled)) {
                is AuthResult.Success -> mutableUiState.update {
                    it.copy(
                        notifications = result.value,
                        savingPreference = null,
                    )
                }

                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(
                        notifications = it.notifications.updated(key, !enabled),
                        savingPreference = null,
                        notificationMessage = SettingsNotificationMessage.SaveFailed,
                    )
                }
            }
        }
    }

    fun retryNotificationPreferences() {
        notificationsLoaded = false
        viewModelScope.launch { loadNotificationPreferences() }
    }

    fun logout() {
        viewModelScope.launch { authRepository.logout() }
    }

    private suspend fun loadNotificationPreferences() {
        notificationsLoaded = true
        mutableUiState.update {
            it.copy(isNotificationsLoading = true, notificationMessage = null)
        }
        when (val result = notificationPreferencesRepository.fetchPreferences()) {
            is AuthResult.Success -> mutableUiState.update {
                it.copy(
                    notifications = result.value,
                    isNotificationsLoading = false,
                )
            }

            is AuthResult.Failure -> {
                notificationsLoaded = false
                mutableUiState.update {
                    it.copy(
                        isNotificationsLoading = false,
                        notificationMessage = SettingsNotificationMessage.LoadFailed,
                    )
                }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                SettingsViewModel(
                    authRepository = application.container.authRepository,
                    appSettingsRepository = application.container.appSettingsRepository,
                    notificationPreferencesRepository = application.container.notificationPreferencesRepository,
                    devicePermissionsRepository = application.container.devicePermissionsRepository,
                )
            }
        }
    }
}
