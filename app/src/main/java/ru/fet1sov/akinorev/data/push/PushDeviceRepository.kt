package ru.fet1sov.akinorev.data.push

import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult

interface PushDeviceRepository {
    suspend fun register(
        token: String,
        appVersion: String,
        locale: String,
        platform: String = "android_mqtt",
    ): AuthResult<Unit>

    suspend fun unregister(token: String): AuthResult<Unit>

    suspend fun config(): AuthResult<PushMqttConfig> =
        AuthResult.Failure(AuthError.Unexpected)
}
