package ru.fet1sov.akinorev.feature.payments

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
import ru.fet1sov.akinorev.data.payments.PaymentRepository
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.PaymentStatus

enum class PaymentWebViewPhase {
    Paying,
    Verifying,
    Succeeded,
    Canceled,
    Pending,
}

data class PaymentWebViewUiState(
    val phase: PaymentWebViewPhase = PaymentWebViewPhase.Paying,
    val isPageLoading: Boolean = true,
    val hasPageError: Boolean = false,
    val reloadKey: Int = 0,
) {
    val isFinished: Boolean
        get() = phase == PaymentWebViewPhase.Succeeded || phase == PaymentWebViewPhase.Pending

    val isReturnedToApp: Boolean
        get() = phase != PaymentWebViewPhase.Paying
}

class PaymentViewModel(
    private val paymentRepository: PaymentRepository,
    private val authRepository: AuthRepository,
    private val paymentId: String,
) : ViewModel() {
    private val mutableState = MutableStateFlow(PaymentWebViewUiState())
    val uiState: StateFlow<PaymentWebViewUiState> = mutableState.asStateFlow()

    fun onPageStarted() {
        mutableState.update { it.copy(isPageLoading = true, hasPageError = false) }
    }

    fun onPageFinished() {
        mutableState.update { it.copy(isPageLoading = false) }
    }

    fun onPageError() {
        mutableState.update { it.copy(isPageLoading = false, hasPageError = true) }
    }

    fun retryPage() {
        mutableState.update {
            it.copy(isPageLoading = true, hasPageError = false, reloadKey = it.reloadKey + 1)
        }
    }

    fun onReturnToApp(url: String) {
        if (mutableState.value.phase != PaymentWebViewPhase.Paying) return
        mutableState.update { it.copy(phase = PaymentWebViewPhase.Verifying, isPageLoading = false) }
        viewModelScope.launch {
            when (val status = pollPayment()) {
                null -> mutableState.update { it.copy(phase = PaymentWebViewPhase.Pending) }

                else -> when {
                    status.isSucceeded -> {
                        authRepository.fetchProfile()
                        mutableState.update { it.copy(phase = PaymentWebViewPhase.Succeeded) }
                    }

                    status.isCanceled -> mutableState.update { it.copy(phase = PaymentWebViewPhase.Canceled) }

                    else -> mutableState.update { it.copy(phase = PaymentWebViewPhase.Pending) }
                }
            }
        }
    }

    private suspend fun pollPayment(): PaymentStatus? {
        repeat(PollAttempts) { attempt ->
            when (val result = paymentRepository.getPayment(paymentId)) {
                is AuthResult.Success -> {
                    if (result.value.isSucceeded || result.value.isCanceled) return result.value
                }

                is AuthResult.Failure -> Unit
            }
            if (attempt < PollAttempts - 1) delay(PollDelayMillis)
        }
        return null
    }

    companion object {
        const val PollAttempts = 6
        const val PollDelayMillis = 1_500L

        fun factory(paymentId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                PaymentViewModel(
                    paymentRepository = application.container.paymentRepository,
                    authRepository = application.container.authRepository,
                    paymentId = paymentId,
                )
            }
        }
    }
}
