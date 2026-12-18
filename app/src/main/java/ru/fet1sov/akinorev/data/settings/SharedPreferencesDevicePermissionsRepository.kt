package ru.fet1sov.akinorev.data.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SharedPreferencesDevicePermissionsRepository(
    context: Context,
) : DevicePermissionsRepository {
    private val preferences = context.applicationContext
        .getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)

    private val mutableReadable = MutableStateFlow(
        preferences.getBoolean(ReadableKey, false),
    )
    override val isReadable: StateFlow<Boolean> = mutableReadable.asStateFlow()

    private val mutableMicrophone = MutableStateFlow<Boolean?>(null)
    override val microphoneGranted: StateFlow<Boolean?> = mutableMicrophone.asStateFlow()

    override fun setReadable(enabled: Boolean) {
        preferences.edit().putBoolean(ReadableKey, enabled).apply()
        mutableReadable.update { enabled }
    }

    override fun reportMicrophone(granted: Boolean) {
        mutableMicrophone.update { granted }
    }

    companion object {
        const val PreferencesName = "device_permissions"
        private const val ReadableKey = "battery_access_enabled"
    }
}