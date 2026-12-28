package ru.fet1sov.akinorev.data.update

import ru.fet1sov.akinorev.model.AppUpdate

enum class UpdateError {
    Network,
    Download,
    Verification,
    Install,
}

sealed interface UpdateJobState {
    data object Idle : UpdateJobState
    data class Downloading(val update: AppUpdate, val progress: Float?) : UpdateJobState
    data class Installing(val update: AppUpdate) : UpdateJobState
    data class NeedsPermission(val update: AppUpdate) : UpdateJobState
    data class Failed(val update: AppUpdate?, val error: UpdateError) : UpdateJobState
}
