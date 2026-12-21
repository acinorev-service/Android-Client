package ru.fet1sov.akinorev.feature.wallet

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
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.payments.PaymentRepository
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.AppCurrency
import ru.fet1sov.akinorev.model.PaymentKind
import ru.fet1sov.akinorev.model.PaymentLaunch
import ru.fet1sov.akinorev.ui.format.convertAmount
import ru.fet1sov.akinorev.ui.format.maxTopUpAmount
import ru.fet1sov.akinorev.ui.format.minTopUpAmount
import ru.fet1sov.akinorev.ui.format.parseAmountInput
import ru.fet1sov.akinorev.ui.format.roundForInput

sealed interface WalletError {
    data object Empty : WalletError
    data object Min : WalletError
    data object Max : WalletError
    data object TooSmall : WalletError
    data object TooLarge : WalletError
    data object Currency : WalletError
    data object Unavailable : WalletError
    data object Auth : WalletError
    data object Generic : WalletError
    data object SaveCurrency : WalletError
}

data class WalletUiState(
    val isAuthPending: Boolean = true,
    val isAuthenticated: Boolean = false,
    val balanceRub: Double = 0.0,
    val currency: AppCurrency = AppCurrency.Rub,
    val amountInput: String = "",
    val isSubmitting: Boolean = false,
    val isSavingCurrency: Boolean = false,
    val isRefreshingBalance: Boolean = false,
    val showSuccess: Boolean = false,
    val error: WalletError? = null,
    val payment: PaymentLaunch? = null,
)

class WalletViewModel(
    private val authRepository: AuthRepository,
    private val paymentRepository: PaymentRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(WalletUiState())
    val uiState: StateFlow<WalletUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch { authRepository.restoreSession() }
        viewModelScope.launch {
            authRepository.session.collect { state ->
                when (state) {
                    SessionState.Loading -> mutableState.update { it.copy(isAuthPending = true) }

                    SessionState.Guest -> mutableState.update {
                        it.copy(
                            isAuthPending = false,
                            isAuthenticated = false,
                            balanceRub = 0.0,
                            showSuccess = false,
                            isRefreshingBalance = false,
                            payment = null,
                            error = null,
                        )
                    }

                    is SessionState.Authorized -> {
                        val user = state.user
                        mutableState.update {
                            it.copy(
                                isAuthPending = false,
                                isAuthenticated = true,
                                balanceRub = user.wallet,
                                currency = if (it.isSavingCurrency) it.currency else AppCurrency.fromCode(user.currency),
                            )
                        }
                    }
                }
            }
        }
    }

    fun onAmountChange(value: String) {
        val filtered = value.filter { it.isDigit() || it == ',' || it == '.' || it == ' ' }.take(MaxInputLength)
        mutableState.update { it.copy(amountInput = filtered, error = null) }
    }

    fun selectQuickAmount(value: Double) {
        mutableState.update {
            it.copy(amountInput = roundForInput(value, it.currency), error = null)
        }
    }

    fun selectCurrency(next: AppCurrency) {
        val current = mutableState.value
        if (next == current.currency || current.isSavingCurrency) return
        val previousCurrency = current.currency
        val previousInput = current.amountInput
        val convertedInput = convertAmount(parseAmountInput(previousInput), previousCurrency, next)
        mutableState.update {
            it.copy(
                currency = next,
                amountInput = convertedInput,
                isSavingCurrency = true,
                error = null,
            )
        }
        viewModelScope.launch {
            when (authRepository.updateProfileSettings(currency = next.code)) {
                is AuthResult.Success -> mutableState.update { it.copy(isSavingCurrency = false) }

                is AuthResult.Failure -> mutableState.update {
                    it.copy(
                        currency = previousCurrency,
                        amountInput = previousInput,
                        isSavingCurrency = false,
                        error = WalletError.SaveCurrency,
                    )
                }
            }
        }
    }

    fun submit() {
        val current = mutableState.value
        if (current.isSubmitting) return
        val parsed = parseAmountInput(current.amountInput)
        if (parsed <= 0) {
            mutableState.update { it.copy(error = WalletError.Empty) }
            return
        }
        if (parsed < minTopUpAmount(current.currency)) {
            mutableState.update { it.copy(error = WalletError.Min) }
            return
        }
        if (parsed > maxTopUpAmount(current.currency)) {
            mutableState.update { it.copy(error = WalletError.Max) }
            return
        }

        mutableState.update { it.copy(isSubmitting = true, error = null) }
        viewModelScope.launch {
            when (val result = paymentRepository.createTopUpPayment(parsed, current.currency)) {
                is AuthResult.Success -> mutableState.update {
                    it.copy(
                        isSubmitting = false,
                        payment = PaymentLaunch(
                            paymentId = result.value.paymentId,
                            confirmationUrl = result.value.confirmationUrl,
                            kind = PaymentKind.WalletTopUp,
                        ),
                    )
                }

                is AuthResult.Failure -> mutableState.update {
                    it.copy(
                        isSubmitting = false,
                        error = mapTopUpError(result.error),
                    )
                }
            }
        }
    }

    fun onPaymentLaunched() {
        mutableState.update { it.copy(payment = null) }
    }

    fun onPaymentScreenClosed(paid: Boolean) {
        if (!paid) return
        mutableState.update { it.copy(showSuccess = true, error = null) }
        refreshWalletAfterPayment()
    }

    private fun refreshWalletAfterPayment() {
        if (mutableState.value.isRefreshingBalance) return
        val before = mutableState.value.balanceRub
        mutableState.update { it.copy(isRefreshingBalance = true) }
        viewModelScope.launch {
            try {
                repeat(RefreshAttempts) { attempt ->
                    when (val result = authRepository.fetchProfile()) {
                        is AuthResult.Success -> {
                            val wallet = result.value.wallet
                            mutableState.update {
                                it.copy(
                                    balanceRub = wallet,
                                    currency = if (it.isSavingCurrency) {
                                        it.currency
                                    } else {
                                        AppCurrency.fromCode(result.value.currency)
                                    },
                                )
                            }
                            if (wallet > before) return@launch
                        }

                        is AuthResult.Failure -> Unit
                    }
                    if (attempt < RefreshAttempts - 1) delay(RefreshDelayMillis)
                }
            } finally {
                mutableState.update { it.copy(isRefreshingBalance = false) }
            }
        }
    }

    private fun mapTopUpError(error: AuthError): WalletError = when (error) {
        is AuthError.Server -> when (error.code.lowercase()) {
            "amount_too_small" -> WalletError.TooSmall
            "amount_too_large" -> WalletError.TooLarge
            "unsupported_currency" -> WalletError.Currency
            "payments_unavailable" -> WalletError.Unavailable
            "unauthorized", "invalid_refresh" -> WalletError.Auth
            else -> WalletError.Generic
        }

        else -> WalletError.Generic
    }

    companion object {
        private const val MaxInputLength = 20
        const val RefreshAttempts = 6
        const val RefreshDelayMillis = 2_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                WalletViewModel(
                    authRepository = application.container.authRepository,
                    paymentRepository = application.container.paymentRepository,
                )
            }
        }
    }
}
