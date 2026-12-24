package ru.fet1sov.akinorev.data.push

import ru.fet1sov.akinorev.BuildConfig
import ru.fet1sov.akinorev.data.remote.AuthResult
import java.util.Locale

class PushRegistrar(
    private val store: PushTokenStore,
    private val tokenSource: PushTokenSource,
    private val repository: PushDeviceRepository,
    private val connection: PushConnection = NoopPushConnection,
) {
    suspend fun sync(token: String? = null): Boolean {
        val resolved = token ?: tokenSource.currentToken() ?: store.token() ?: return false
        store.save(resolved)

        val registered = repository.register(
            token = resolved,
            appVersion = BuildConfig.VERSION_NAME,
            locale = Locale.getDefault().language,
            platform = connection.platform,
        ) is AuthResult.Success
        if (!registered) return false

        when (val config = repository.config()) {
            is AuthResult.Success -> connection.start(resolved, config.value)
            is AuthResult.Failure -> Unit
        }
        return true
    }

    suspend fun unregister() {
        connection.stop()
        val token = store.token() ?: tokenSource.currentToken() ?: return
        repository.unregister(token)
        store.clear()
    }
}
