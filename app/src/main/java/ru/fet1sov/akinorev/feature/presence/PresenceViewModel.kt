package ru.fet1sov.akinorev.feature.presence

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.realtime.RealtimeSocket

class PresenceViewModel(
    private val authRepository: AuthRepository,
    private val realtimeSocket: RealtimeSocket,
) : ViewModel() {
    val isOnline: StateFlow<Boolean> = realtimeSocket.isConnected

    private var active = false
    private var away = false
    private var idleJob: Job? = null
    private var lastActivityAt = 0L

    init {
        viewModelScope.launch {
            authRepository.session.collect { state ->
                when (state) {
                    is SessionState.Authorized -> if (active) realtimeSocket.connect()
                    SessionState.Guest -> realtimeSocket.disconnect()
                    SessionState.Loading -> Unit
                }
            }
        }
        viewModelScope.launch {
            realtimeSocket.isConnected.collect { connected ->
                if (connected) sendAway()
            }
        }
    }

    fun start() {
        active = true
        away = false
        if (authRepository.session.value is SessionState.Authorized) {
            realtimeSocket.connect()
        }
        sendAway()
        armIdleTimer()
    }

    fun stop() {
        active = false
        away = false
        idleJob?.cancel()
        idleJob = null
        realtimeSocket.disconnect()
    }

    fun onUserActivity() {
        if (!active) return

        val now = SystemClock.uptimeMillis()
        if (now - lastActivityAt < ActivityThrottleMillis) return
        lastActivityAt = now

        if (away) {
            away = false
            sendAway()
        }
        armIdleTimer()
    }

    private fun armIdleTimer() {
        idleJob?.cancel()
        idleJob = viewModelScope.launch {
            delay(IdleTimeoutMillis)
            away = true
            sendAway()
        }
    }

    private fun sendAway() {
        val frame = buildJsonObject {
            put("type", "presence_away")
            put("away", away)
        }
        realtimeSocket.send(frame.toString())
    }

    companion object {
        private const val IdleTimeoutMillis = 3 * 60 * 1000L
        private const val ActivityThrottleMillis = 1_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                PresenceViewModel(
                    authRepository = application.container.authRepository,
                    realtimeSocket = application.container.realtimeSocket,
                )
            }
        }
    }
}
