package ru.fet1sov.akinorev.feature.auth.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.feature.auth.AuthMessage
import ru.fet1sov.akinorev.feature.auth.toAuthMessage

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isInitializing: Boolean = true,
    val isRestoring: Boolean = true,
    val isSubmitting: Boolean = false,
    val isAuthenticated: Boolean = false,
    val isServerUnavailable: Boolean = false,
    val error: AuthMessage? = null,
) {
    val canSubmit: Boolean
        get() = !isInitializing && !isSubmitting && username.isNotBlank() && password.isNotEmpty()
}

class LoginViewModel(
    private val repository: AuthRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = mutableUiState.asStateFlow()
    private var retryJob: Job? = null

    init {
        viewModelScope.launch {
            repository.session.collect { state ->
                mutableUiState.update {
                    it.copy(
                        isInitializing = state is SessionState.Loading,
                        isAuthenticated = state is SessionState.Authorized,
                    )
                }
            }
        }
        viewModelScope.launch { restore() }
    }

    private suspend fun restore() {
        when (val result = repository.restoreSession()) {
            is AuthResult.Success -> {
                retryJob?.cancel()
                retryJob = null
                mutableUiState.update {
                    it.copy(isRestoring = false, isServerUnavailable = false)
                }
            }

            is AuthResult.Failure -> {
                val unavailable = result.error == AuthError.Network
                mutableUiState.update {
                    it.copy(isRestoring = false, isServerUnavailable = unavailable)
                }
                if (unavailable) scheduleRetry()
            }
        }
    }

    private fun scheduleRetry() {
        if (retryJob?.isActive == true) return
        retryJob = viewModelScope.launch {
            delay(RetryDelayMillis)
            restore()
        }
    }

    fun onUsernameChange(value: String) {
        mutableUiState.update { it.copy(username = value.take(24), error = null) }
    }

    fun onPasswordChange(value: String) {
        mutableUiState.update { it.copy(password = value, error = null) }
    }

    fun onTogglePasswordVisibility() {
        mutableUiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun onSubmit() {
        val state = mutableUiState.value
        if (state.isSubmitting || state.isInitializing) return

        val username = state.username.trim()
        if (username.isEmpty() || state.password.isEmpty()) {
            mutableUiState.update { it.copy(error = AuthMessage.EmptyFields) }
            return
        }

        viewModelScope.launch {
            mutableUiState.update { it.copy(isSubmitting = true, error = null) }
            when (val result = repository.login(username, state.password)) {
                is AuthResult.Success -> mutableUiState.update { it.copy(isSubmitting = false) }
                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(isSubmitting = false, error = result.error.toAuthMessage())
                }
            }
        }
    }

    companion object {
        private const val RetryDelayMillis = 4000L
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                LoginViewModel(application.container.authRepository)
            }
        }
    }
}
