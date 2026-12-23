package ru.fet1sov.akinorev.model

enum class QrSessionMode {
    Login,
    Link,
}

data class QrSessionUser(
    val id: String,
    val username: String,
    val avatar: String,
    val isSubscribed: Boolean,
    val nameColor: String,
    val nameAnimation: String,
)

data class QrSession(
    val token: String,
    val mode: QrSessionMode,
    val ip: String = "",
    val userAgent: String = "",
    val createdAt: String = "",
    val user: QrSessionUser? = null,
) {
    val isLink: Boolean
        get() = mode == QrSessionMode.Link
}