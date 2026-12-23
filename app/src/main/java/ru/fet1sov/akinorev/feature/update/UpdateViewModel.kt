package ru.fet1sov.akinorev.feature.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.update.ApkUpdateInstaller
import ru.fet1sov.akinorev.data.update.AppUpdateRepository
import ru.fet1sov.akinorev.data.update.InstallResult
import ru.fet1sov.akinorev.model.AppUpdate

enum class UpdateError {
    Network,
    Download,
    Verification,
    Install,
}

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val update: AppUpdate) : UpdateUiState
    data class Downloading(val update: AppUpdate, val progress: Float?) : UpdateUiState
    data class Installing(val update: AppUpdate) : UpdateUiState
    data class NeedsPermission(val update: AppUpdate) : UpdateUiState
    data class Failed(val update: AppUpdate?, val error: UpdateError) : UpdateUiState
}

class UpdateViewModel(
    private val repository: AppUpdateRepository,
    private val installer: ApkUpdateInstaller,
) : ViewModel() {
    private val mutableState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = mutableState.asStateFlow()

    fun checkForUpdates(manual: Boolean) {
        if (mutableState.value is UpdateUiState.Checking ||
            mutableState.value is UpdateUiState.Downloading ||
            mutableState.value is UpdateUiState.Installing
        ) {
            return
        }
        viewModelScope.launch {
            mutableState.value = UpdateUiState.Checking
            when (val result = repository.checkForUpdate()) {
                is AuthResult.Success -> {
                    val update = result.value
                    mutableState.value = when {
                        update != null -> UpdateUiState.Available(update)
                        manual -> UpdateUiState.UpToDate
                        else -> UpdateUiState.Idle
                    }
                }

                is AuthResult.Failure -> {
                    mutableState.value = if (manual) {
                        UpdateUiState.Failed(null, UpdateError.Network)
                    } else {
                        UpdateUiState.Idle
                    }
                }
            }
        }
    }

    fun startUpdate() {
        val update = activeUpdate() ?: return
        if (mutableState.value is UpdateUiState.Downloading ||
            mutableState.value is UpdateUiState.Installing
        ) {
            return
        }
        viewModelScope.launch {
            mutableState.value = UpdateUiState.Downloading(update, null)
            val apk = try {
                installer.download(update) { progress ->
                    mutableState.value = UpdateUiState.Downloading(update, progress)
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                val isVerification = error.message?.contains("sha256", ignoreCase = true) == true ||
                    error.message?.contains("incomplete", ignoreCase = true) == true
                mutableState.value = UpdateUiState.Failed(
                    update,
                    if (isVerification) UpdateError.Verification else UpdateError.Download,
                )
                return@launch
            }

            mutableState.value = UpdateUiState.Installing(update)
            when (val result = installer.install(apk)) {
                InstallResult.Started -> mutableState.value = UpdateUiState.Idle
                InstallResult.PermissionRequired -> mutableState.value = UpdateUiState.NeedsPermission(update)
                is InstallResult.Error -> mutableState.value = UpdateUiState.Failed(update, UpdateError.Install)
            }
        }
    }

    fun openInstallPermissionSettings() {
        installer.openInstallPermissionSettings()
    }

    fun dismiss() {
        val update = activeUpdate()
        if (update?.required == true) return
        if (mutableState.value is UpdateUiState.Checking ||
            mutableState.value is UpdateUiState.Downloading ||
            mutableState.value is UpdateUiState.Installing
        ) {
            return
        }
        mutableState.value = UpdateUiState.Idle
    }

    fun resetStatus() {
        if (mutableState.value is UpdateUiState.UpToDate || mutableState.value is UpdateUiState.Failed) {
            if (activeUpdate() == null) mutableState.value = UpdateUiState.Idle
        }
    }

    private fun activeUpdate(): AppUpdate? = when (val current = mutableState.value) {
        is UpdateUiState.Available -> current.update
        is UpdateUiState.Downloading -> current.update
        is UpdateUiState.Installing -> current.update
        is UpdateUiState.NeedsPermission -> current.update
        is UpdateUiState.Failed -> current.update
        else -> null
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                UpdateViewModel(
                    repository = application.container.appUpdateRepository,
                    installer = application.container.apkUpdateInstaller,
                )
            }
        }
    }
}
