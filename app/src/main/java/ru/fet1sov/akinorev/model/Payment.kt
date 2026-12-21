package ru.fet1sov.akinorev.model

data class CreatedPayment(
    val paymentId: String,
    val confirmationUrl: String,
    val status: String,
)

data class PaymentStatus(
    val id: String,
    val status: String,
    val paid: Boolean,
    val amountKopecks: Long,
    val grantedKopecks: Long,
    val wallet: Double,
    val subscriptionActive: Boolean,
    val subscriptionExpiresAt: String?,
) {
    val isSucceeded: Boolean
        get() = status == "succeeded" || paid

    val isCanceled: Boolean
        get() = status == "canceled"
}

enum class PaymentKind(val routeValue: String) {
    Crystal("crystal"),
    WalletTopUp("topup"),
    ;

    companion object {
        fun fromRoute(value: String?): PaymentKind =
            entries.firstOrNull { it.routeValue == value } ?: WalletTopUp
    }
}

data class PaymentLaunch(
    val paymentId: String,
    val confirmationUrl: String,
    val kind: PaymentKind,
)

enum class PaymentErrorKind {
    Unavailable,
    Auth,
    ServiceAccount,
    Generic,
}
