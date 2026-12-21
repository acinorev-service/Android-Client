package ru.fet1sov.akinorev.data.payments

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.fet1sov.akinorev.data.auth.SessionManager
import ru.fet1sov.akinorev.data.auth.asDomain
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.CreatedPaymentDto
import ru.fet1sov.akinorev.data.remote.dto.PaymentStatusDto
import ru.fet1sov.akinorev.data.remote.dto.PaymentSubscriptionDto
import ru.fet1sov.akinorev.data.remote.dto.TopUpRequest
import ru.fet1sov.akinorev.model.AppCurrency
import ru.fet1sov.akinorev.testing.ApiFixtures
import ru.fet1sov.akinorev.testing.FakeAcinorevApi
import ru.fet1sov.akinorev.testing.InMemorySessionStorage

class DefaultPaymentRepositoryTest {
    private val api = FakeAcinorevApi()
    private val sessionManager = SessionManager(InMemorySessionStorage())
    private val repository = DefaultPaymentRepository(api, ApiClient(api, sessionManager))

    @Test
    fun createCrystalPayment_mapsConfirmationUrl() = runTest {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        api.onCreateCrystalPayment = {
            ApiFixtures.success(
                CreatedPaymentDto(
                    paymentId = "local-1",
                    externalId = "remote-1",
                    status = "pending",
                    confirmationUrl = "https://yookassa.test/confirm/1",
                ),
            )
        }

        val result = repository.createCrystalPayment()

        val payment = (result as AuthResult.Success).value
        assertEquals("local-1", payment.paymentId)
        assertEquals("https://yookassa.test/confirm/1", payment.confirmationUrl)
        assertEquals("pending", payment.status)
    }

    @Test
    fun createCrystalPayment_missingConfirmationUrlFails() = runTest {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        api.onCreateCrystalPayment = {
            ApiFixtures.success(CreatedPaymentDto(paymentId = "local-1", status = "pending"))
        }

        val result = repository.createCrystalPayment()

        assertEquals(AuthError.Unexpected, (result as AuthResult.Failure).error)
    }

    @Test
    fun createTopUpPayment_sendsAmountAndCurrency() = runTest {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        var captured: TopUpRequest? = null
        api.onCreateTopUpPayment = { body ->
            captured = body
            ApiFixtures.success(
                CreatedPaymentDto(
                    paymentId = "local-2",
                    status = "pending",
                    confirmationUrl = "https://yookassa.test/confirm/2",
                ),
            )
        }

        val result = repository.createTopUpPayment(15.5, AppCurrency.Usd)

        assertTrue(result is AuthResult.Success)
        assertEquals(TopUpRequest(amount = 15.5, currency = "USD"), captured)
        assertEquals("local-2", (result as AuthResult.Success).value.paymentId)
    }

    @Test
    fun createTopUpPayment_mapsServerErrorCode() = runTest {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        api.onCreateTopUpPayment = { ApiFixtures.error(400, "amount_too_small") }

        val result = repository.createTopUpPayment(1.0, AppCurrency.Rub)

        val error = (result as AuthResult.Failure).error as AuthError.Server
        assertEquals("amount_too_small", error.code)
        assertEquals(400, error.status)
    }

    @Test
    fun getPayment_mapsStatusAndSubscription() = runTest {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        api.onGetPayment = { id ->
            ApiFixtures.success(
                PaymentStatusDto(
                    id = id,
                    status = "succeeded",
                    paid = true,
                    amountKopecks = 19900,
                    grantedKopecks = 19900,
                    wallet = 150.0,
                    subscription = PaymentSubscriptionDto(
                        isSubscribed = true,
                        expiresAt = "2026-12-31T00:00:00Z",
                    ),
                ),
            )
        }

        val result = repository.getPayment("local-1")

        val status = (result as AuthResult.Success).value
        assertEquals("local-1", status.id)
        assertTrue(status.isSucceeded)
        assertEquals(150.0, status.wallet, 0.0)
        assertTrue(status.subscriptionActive)
        assertEquals("2026-12-31T00:00:00Z", status.subscriptionExpiresAt)
    }

    @Test
    fun getPayment_mapsNetworkFailure() = runTest {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        api.onGetPayment = { throw java.io.IOException("offline") }

        val result = repository.getPayment("local-1")

        assertEquals(AuthError.Network, (result as AuthResult.Failure).error)
    }
}
