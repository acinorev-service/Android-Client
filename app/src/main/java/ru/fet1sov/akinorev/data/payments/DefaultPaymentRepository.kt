package ru.fet1sov.akinorev.data.payments

import ru.fet1sov.akinorev.data.remote.AcinorevApi
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.CreatedPaymentDto
import ru.fet1sov.akinorev.data.remote.dto.PaymentStatusDto
import ru.fet1sov.akinorev.data.remote.dto.TopUpRequest
import ru.fet1sov.akinorev.model.AppCurrency
import ru.fet1sov.akinorev.model.CreatedPayment
import ru.fet1sov.akinorev.model.PaymentStatus

class DefaultPaymentRepository(
    private val api: AcinorevApi,
    private val client: ApiClient,
) : PaymentRepository {
    override suspend fun createCrystalPayment(): AuthResult<CreatedPayment> =
        when (val result = client.execute { api.createCrystalPayment() }) {
            is AuthResult.Success -> result.value.toDomain()
            is AuthResult.Failure -> result
        }

    override suspend fun createTopUpPayment(
        amount: Double,
        currency: AppCurrency,
    ): AuthResult<CreatedPayment> =
        when (
            val result = client.execute {
                api.createTopUpPayment(TopUpRequest(amount = amount, currency = currency.code))
            }
        ) {
            is AuthResult.Success -> result.value.toDomain()
            is AuthResult.Failure -> result
        }

    override suspend fun getPayment(paymentId: String): AuthResult<PaymentStatus> =
        when (val result = client.execute { api.getPayment(paymentId) }) {
            is AuthResult.Success -> AuthResult.Success(result.value.toDomain())
            is AuthResult.Failure -> result
        }

    private fun CreatedPaymentDto.toDomain(): AuthResult<CreatedPayment> {
        if (paymentId.isBlank() || confirmationUrl.isBlank()) {
            return AuthResult.Failure(AuthError.Unexpected)
        }
        return AuthResult.Success(
            CreatedPayment(
                paymentId = paymentId,
                confirmationUrl = confirmationUrl,
                status = status,
            ),
        )
    }

    private fun PaymentStatusDto.toDomain(): PaymentStatus = PaymentStatus(
        id = id,
        status = status,
        paid = paid,
        amountKopecks = amountKopecks,
        grantedKopecks = grantedKopecks,
        wallet = wallet,
        subscriptionActive = subscription?.isSubscribed == true,
        subscriptionExpiresAt = subscription?.expiresAt,
    )
}
