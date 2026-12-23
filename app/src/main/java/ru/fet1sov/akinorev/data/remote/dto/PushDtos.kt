package ru.fet1sov.akinorev.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RegisterPushDeviceRequest(
    val token: String,
    val platform: String = "android_mqtt",
    @SerialName("app_version") val appVersion: String? = null,
    val locale: String? = null,
)

@Serializable
data class UnregisterPushDeviceRequest(
    val token: String,
)

@Serializable
data class PushDeviceResponse(
    val ok: Boolean = true,
)

@Serializable
data class PushConfigDto(
    @SerialName("vapid_public_key") val vapidPublicKey: String = "",
    val enabled: Boolean = false,
    val android: Boolean = false,
    @SerialName("mqtt_url") val mqttUrl: String = "",
    @SerialName("mqtt_username") val mqttUsername: String = "",
    @SerialName("mqtt_password") val mqttPassword: String = "",
    @SerialName("mqtt_topic_prefix") val mqttTopicPrefix: String = "",
)
