package ru.fet1sov.akinorev.data.realtime

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface RealtimeSocket {
    val isConnected: StateFlow<Boolean>

    val onlineCount: StateFlow<Int>

    val events: SharedFlow<RealtimeEvent>

    fun connect()

    fun disconnect()

    fun send(message: String): Boolean
}
