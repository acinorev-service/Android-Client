package ru.fet1sov.akinorev.feature.update

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.BuildConfig
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.update.ApkUpdateInstaller
import ru.fet1sov.akinorev.data.update.AppUpdateRepository
import ru.fet1sov.akinorev.data.update.UpdateError
import ru.fet1sov.akinorev.data.update.UpdateJobState
import ru.fet1sov.akinorev.data.update.UpdateManager
import ru.fet1sov.akinorev.data.update.UpdateNotifications
import ru.fet1sov.akinorev.model.AppUpdate

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val update: AppUpdate) : UpdateUiState
    data class Downloading(val update: AppUpdate, val progress: Float?) : UpdateUiState
    data class Installing(val update: AppUpdate) : UpdateUiState
    data class NeedsPermission(val update: AppUpdate) : UpdateUiState
    data class Downloaded(val update: AppUpdate) : UpdateUiState
    data class Failed(val update: AppUpdate?, val error: UpdateError) : UpdateUiState
}

class UpdateViewModel(
    application: Application,
    private val repository: AppUpdateRepository,
    private val manager: UpdateManager,
    private val installer: ApkUpdateInstaller,
) : AndroidViewModel(application) {
    private val mutableState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = mutableState.asStateFlow()

    private val mutableMinimized = MutableStateFlow(false)
    val minimized: StateFlow<Boolean> = mutableMinimized.asStateFlow()

    private var checkingJob: Job? = null

    init {
        viewModelScope.launch {
            manager.state.collect(::applyJobState)
        }
    }

    fun checkForUpdates(manual: Boolean) {
        val jobState = manager.state.value
        if (jobState is UpdateJobState.Downloading || jobState is UpdateJobState.Installing) return
        if (mutableState.value is UpdateUiState.Checking) return
        checkingJob?.cancel()
        checkingJob = viewModelScope.launch {
            val downloaded = withContext(Dispatchers.IO) {
                manager.findDownloaded(BuildConfig.VERSION_CODE)
            }
            if (downloaded != null) {
                if (!isJobActive()) {
                    mutableState.value = UpdateUiState.Downloaded(downloaded)
                    mutableMinimized.value = false
                    notifyAvailable(downloaded)
                }
                if (!manual) return@launch
            } else if (!isJobActive()) {
                mutableState.value = UpdateUiState.Checking
            }

            val result = repository.checkForUpdate()
            if (isJobActive()) return@launch

            when (result) {
                is AuthResult.Success -> {
                    val update = result.value
                    when {
                        update != null && downloaded != null && update.versionCode > downloaded.versionCode -> {
                            withContext(Dispatchers.IO) { manager.discardDownloaded() }
                            mutableState.value = UpdateUiState.Available(update)
                            mutableMinimized.value = false
                            notifyAvailable(update)
                        }

                        update != null && downloaded != null && update.versionCode == downloaded.versionCode -> {
                            mutableState.value = UpdateUiState.Downloaded(update)
                            mutableMinimized.value = false
                            notifyAvailable(update)
                        }

                        update != null && downloaded != null && downloaded.versionCode > update.versionCode -> {
                            mutableState.value = UpdateUiState.Downloaded(downloaded)
                            mutableMinimized.value = false
                            notifyAvailable(downloaded)
                        }

                        update != null -> {
                            mutableState.value = UpdateUiState.Available(update)
                            mutableMinimized.value = false
                            notifyAvailable(update)
                        }

                        downloaded != null -> {
                            mutableState.value = UpdateUiState.Downloaded(downloaded)
                            mutableMinimized.value = false
                            notifyAvailable(downloaded)
                        }

                        else -> {
                            mutableState.value = if (manual) UpdateUiState.UpToDate else UpdateUiState.Idle
                            mutableMinimized.value = false
                        }
                    }
                }

                is AuthResult.Failure -> {
                    mutableState.value = when {
                        downloaded != null -> UpdateUiState.Downloaded(downloaded)
                        manual -> UpdateUiState.Failed(null, UpdateError.Network)
                        else -> UpdateUiState.Idle
                    }
                    mutableMinimized.value = false
                }
            }
        }
    }

    fun startUpdate() {
        val update = activeUpdate() ?: return
        val jobState = manager.state.value
        if (jobState is UpdateJobState.Downloading || jobState is UpdateJobState.Installing) return
        checkingJob?.cancel()
        UpdateNotifications.cancelAvailable(getApplication())
        manager.startUpdate(update)
    }

    fun openInstallPermissionSettings() {
        installer.openInstallPermissionSettings()
    }

    fun minimize() {
        if (activeUpdate() == null) return
        mutableMinimized.value = true
    }

    fun expand() {
        mutableMinimized.value = false
    }

    fun dismiss() {
        val update = activeUpdate()
        if (update?.required == true) return
        when (mutableState.value) {
            is UpdateUiState.Checking,
            is UpdateUiState.Downloading,
            is UpdateUiState.Installing,
            -> return
            else -> Unit
        }
        mutableState.value = UpdateUiState.Idle
        mutableMinimized.value = false
    }

    fun resetStatus() {
        if (mutableState.value is UpdateUiState.UpToDate || mutableState.value is UpdateUiState.Failed) {
            if (activeUpdate() == null) mutableState.value = UpdateUiState.Idle
        }
    }

    private fun applyJobState(job: UpdateJobState) {
        when (job) {
            UpdateJobState.Idle -> {
                val current = mutableState.value
                if (current is UpdateUiState.Downloading || current is UpdateUiState.Installing) {
                    mutableState.value = UpdateUiState.Idle
                }
                mutableMinimized.value = false
            }

            is UpdateJobState.Downloading -> {
                mutableState.value = UpdateUiState.Downloading(job.update, job.progress)
            }

            is UpdateJobState.Installing -> {
                mutableState.value = UpdateUiState.Installing(job.update)
            }

            is UpdateJobState.NeedsPermission -> {
                mutableState.value = UpdateUiState.NeedsPermission(job.update)
                mutableMinimized.value = false
            }

            is UpdateJobState.Failed -> {
                mutableState.value = UpdateUiState.Failed(job.update, job.error)
                mutableMinimized.value = false
            }
        }
    }

    private fun isJobActive(): Boolean {
        val jobState = manager.state.value
        return jobState is UpdateJobState.Downloading || jobState is UpdateJobState.Installing
    }

    private fun notifyAvailable(update: AppUpdate) {
        UpdateNotifications.notifyAvailable(getApplication(), update)
    }

    private fun activeUpdate(): AppUpdate? = mutableState.value.activeUpdate()

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                UpdateViewModel(
                    application = application,
                    repository = application.container.appUpdateRepository,
                    manager = application.container.updateManager,
                    installer = application.container.apkUpdateInstaller,
                )
            }
        }
    }
}
