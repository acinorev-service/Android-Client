package ru.fet1sov.akinorev.data.settings

import kotlinx.coroutines.flow.StateFlow

interface DevicePermissionsRepository {
    val isReadable: StateFlow<Boolean>
    val microphoneGranted: StateFlow<Boolean?>

    fun setReadable(enabled: Boolean)

    fun reportMicrophone(granted: Boolean)
}