package ru.fet1sov.akinorev.data.push

data class PushMqttConfig(
    val url: String,
    val username: String,
    val password: String,
    val topicPrefix: String,
)

interface PushConnection {
    val platform: String

    fun start(token: String, config: PushMqttConfig)

    fun stop()
}

object NoopPushConnection : PushConnection {
    override val platform: String = "android_mqtt"

    override fun start(token: String, config: PushMqttConfig) = Unit

    override fun stop() = Unit
}
