package ru.fet1sov.akinorev.data.push

import java.util.UUID

interface PushTokenSource {
    suspend fun currentToken(): String?
}

class DevicePushTokenSource(
    private val store: PushTokenStore,
) : PushTokenSource {
    override suspend fun currentToken(): String? {
        store.token()?.let { return it }
        val token = UUID.randomUUID().toString()
        store.save(token)
        return token
    }
}
