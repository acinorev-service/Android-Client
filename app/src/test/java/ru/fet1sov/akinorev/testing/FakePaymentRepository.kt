package ru.fet1sov.akinorev.testing

import ru.fet1sov.akinorev.data.payments.PaymentRepository
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.AppCurrency
import ru.fet1sov.akinorev.model.CreatedPayment
import ru.fet1sov.akinorev.model.PaymentStatus

class FakePaymentRepository : PaymentRepository {
    var crystalPaymentResult: AuthResult<CreatedPayment> = AuthResult.Success(
        CreatedPayment(
            paymentId = "pay-crystal",
            confirmationUrl = "https://yookassa.test/pay/crystal",
            status = "pending",
        ),
    )
    var topUpPaymentResult: AuthResult<CreatedPayment> = AuthResult.Success(
        CreatedPayment(
            paymentId = "pay-topup",
            confirmationUrl = "https://yookassa.test/pay/topup",
            status = "pending",
        ),
    )
    var defaultPaymentStatus: AuthResult<PaymentStatus> = AuthResult.Success(paymentStatus())
    val paymentStatuses: ArrayDeque<AuthResult<PaymentStatus>> = ArrayDeque()
    val topUpCalls: MutableList<Pair<Double, AppCurrency>> = mutableListOf()
    var crystalCalls: Int = 0
        private set
    var getPaymentCalls: Int = 0
        private set

    override suspend fun createCrystalPayment(): AuthResult<CreatedPayment> {
        crystalCalls += 1
        return crystalPaymentResult
    }

    override suspend fun createTopUpPayment(
        amount: Double,
        currency: AppCurrency,
    ): AuthResult<CreatedPayment> {
        topUpCalls += amount to currency
        return topUpPaymentResult
    }

    override suspend fun getPayment(paymentId: String): AuthResult<PaymentStatus> {
        getPaymentCalls += 1
        return if (paymentStatuses.isNotEmpty()) paymentStatuses.removeFirst() else defaultPaymentStatus
    }
}

fun paymentStatus(
    status: String = "pending",
    paid: Boolean = false,
    wallet: Double = 0.0,
    subscriptionActive: Boolean = false,
): PaymentStatus = PaymentStatus(
    id = "pay-1",
    status = status,
    paid = paid,
    amountKopecks = 10000,
    grantedKopecks = 0,
    wallet = wallet,
    subscriptionActive = subscriptionActive,
    subscriptionExpiresAt = null,
)
