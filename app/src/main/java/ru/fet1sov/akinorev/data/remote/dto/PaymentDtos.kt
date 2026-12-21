package ru.fet1sov.akinorev.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TopUpRequest(
    val amount: Double,
    val currency: String,
)

@Serializable
data class CreatedPaymentDto(
    @SerialName("payment_id") val paymentId: String = "",
    @SerialName("external_id") val externalId: String = "",
    val status: String = "",
    @SerialName("confirmation_url") val confirmationUrl: String = "",
)

@Serializable
data class PaymentSubscriptionDto(
    @SerialName("is_subscribed") val isSubscribed: Boolean = false,
    @SerialName("expires_at") val expiresAt: String? = null,
)

@Serializable
data class PaymentStatusDto(
    val id: String = "",
    @SerialName("external_id") val externalId: String = "",
    val status: String = "",
    val paid: Boolean = false,
    @SerialName("amount_kopecks") val amountKopecks: Long = 0,
    @SerialName("granted_kopecks") val grantedKopecks: Long = 0,
    val wallet: Double = 0.0,
    @SerialName("display_currency") val displayCurrency: String? = null,
    @SerialName("confirmation_url") val confirmationUrl: String? = null,
    val subscription: PaymentSubscriptionDto? = null,
)
