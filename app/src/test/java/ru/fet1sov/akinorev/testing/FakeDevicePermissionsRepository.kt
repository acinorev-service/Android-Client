package ru.fet1sov.akinorev.testing

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ru.fet1sov.akinorev.data.settings.DevicePermissionsRepository

class FakeDevicePermissionsRepository : DevicePermissionsRepository {
    private val mutableReadable = MutableStateFlow(false)
    override val isReadable: StateFlow<Boolean> = mutableReadable.asStateFlow()

    private val mutableMicrophone = MutableStateFlow<Boolean?>(null)
    override val microphoneGranted: StateFlow<Boolean?> = mutableMicrophone.asStateFlow()

    override fun setReadable(enabled: Boolean) {
        mutableReadable.value = enabled
    }

    override fun reportMicrophone(granted: Boolean) {
        mutableMicrophone.value = granted
    }
}