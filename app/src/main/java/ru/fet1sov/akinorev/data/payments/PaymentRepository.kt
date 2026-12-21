package ru.fet1sov.akinorev.data.payments

import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.AppCurrency
import ru.fet1sov.akinorev.model.CreatedPayment
import ru.fet1sov.akinorev.model.PaymentErrorKind
import ru.fet1sov.akinorev.model.PaymentStatus

interface PaymentRepository {
    suspend fun createCrystalPayment(): AuthResult<CreatedPayment>

    suspend fun createTopUpPayment(amount: Double, currency: AppCurrency): AuthResult<CreatedPayment>

    suspend fun getPayment(paymentId: String): AuthResult<PaymentStatus>
}

fun AuthError.toPaymentErrorKind(): PaymentErrorKind = when (this) {
    is AuthError.Server -> when (code.lowercase()) {
        "payments_unavailable" -> PaymentErrorKind.Unavailable
        "unauthorized", "invalid_refresh" -> PaymentErrorKind.Auth
        "service_account" -> PaymentErrorKind.ServiceAccount
        else -> PaymentErrorKind.Generic
    }

    else -> PaymentErrorKind.Generic
}
