package ru.fet1sov.akinorev.push

import android.content.Context
import ru.fet1sov.akinorev.data.push.PushConnection
import ru.fet1sov.akinorev.data.push.PushMqttConfig

class MqttPushConnection(
    context: Context,
) : PushConnection {
    private val appContext = context.applicationContext

    override val platform: String = "android_mqtt"

    override fun start(token: String, config: PushMqttConfig) {
        MqttPushService.start(appContext, token, config)
    }

    override fun stop() {
        MqttPushService.stop(appContext)
    }
}
