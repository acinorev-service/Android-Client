package ru.fet1sov.akinorev.model

enum class QrSessionMode {
    Login,
    Link,
}

data class QrSession(
    val token: String,
    val mode: QrSessionMode,
    val ip: String = "",
    val userAgent: String = "",
    val createdAt: String = "",
) {
    val isLink: Boolean
        get() = mode == QrSessionMode.Link
}