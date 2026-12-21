package ru.fet1sov.akinorev.feature.payments

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import ru.fet1sov.akinorev.MainDispatcherRule
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.testing.FakeAuthRepository
import ru.fet1sov.akinorev.testing.FakePaymentRepository
import ru.fet1sov.akinorev.testing.authorizedSession
import ru.fet1sov.akinorev.testing.authorizedUser
import ru.fet1sov.akinorev.testing.paymentStatus

@OptIn(ExperimentalCoroutinesApi::class)
class PaymentViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val paymentRepository = FakePaymentRepository()
    private val authRepository = FakeAuthRepository(
        initial = authorizedSession(authorizedUser(wallet = 10.0)),
    )

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    private fun createViewModel() = PaymentViewModel(paymentRepository, authRepository, "pay-1")

    @Test
    fun returnToApp_succeededRefreshesProfile() = runTest(mainDispatcher) {
        var profileCalls = 0
        authRepository.onFetchProfile = {
            profileCalls += 1
            AuthResult.Success(authorizedUser(wallet = 110.0))
        }
        paymentRepository.paymentStatuses.addAll(
            listOf(
                AuthResult.Success(paymentStatus("pending")),
                AuthResult.Success(paymentStatus("succeeded", paid = true, wallet = 110.0)),
            ),
        )
        val viewModel = createViewModel()

        viewModel.onReturnToApp("http://localhost:5173/wallet?payment=success")
        assertEquals(PaymentWebViewPhase.Verifying, viewModel.uiState.value.phase)
        advanceUntilIdle()

        assertEquals(PaymentWebViewPhase.Succeeded, viewModel.uiState.value.phase)
        assertEquals(1, profileCalls)
        assertEquals(2, paymentRepository.getPaymentCalls)
    }

    @Test
    fun returnToApp_canceledDoesNotRefreshProfile() = runTest(mainDispatcher) {
        var profileCalls = 0
        authRepository.onFetchProfile = {
            profileCalls += 1
            AuthResult.Success(authorizedUser())
        }
        paymentRepository.defaultPaymentStatus = AuthResult.Success(paymentStatus("canceled"))
        val viewModel = createViewModel()

        viewModel.onReturnToApp("http://localhost:5173/?payment=cancel")
        advanceUntilIdle()

        assertEquals(PaymentWebViewPhase.Canceled, viewModel.uiState.value.phase)
        assertEquals(0, profileCalls)
        assertEquals(1, paymentRepository.getPaymentCalls)
    }

    @Test
    fun returnToApp_pendingAfterAllAttempts() = runTest(mainDispatcher) {
        paymentRepository.defaultPaymentStatus = AuthResult.Success(paymentStatus("pending"))
        val viewModel = createViewModel()

        viewModel.onReturnToApp("http://localhost:5173/wallet?payment=success")
        advanceUntilIdle()

        assertEquals(PaymentWebViewPhase.Pending, viewModel.uiState.value.phase)
        assertEquals(PaymentViewModel.PollAttempts, paymentRepository.getPaymentCalls)
    }

    @Test
    fun returnToApp_ignoresRepeatedCallbacks() = runTest(mainDispatcher) {
        paymentRepository.defaultPaymentStatus =
            AuthResult.Success(paymentStatus("succeeded", paid = true))
        val viewModel = createViewModel()

        viewModel.onReturnToApp("http://localhost:5173/wallet?payment=success")
        advanceUntilIdle()
        viewModel.onReturnToApp("http://localhost:5173/wallet?payment=success")
        advanceUntilIdle()

        assertEquals(PaymentWebViewPhase.Succeeded, viewModel.uiState.value.phase)
        assertEquals(1, paymentRepository.getPaymentCalls)
    }

    @Test
    fun retryPage_incrementsReloadKeyAndClearsError() = runTest(mainDispatcher) {
        val viewModel = createViewModel()

        viewModel.onPageError()
        assertFalse(viewModel.uiState.value.isPageLoading)
        assertEquals(true, viewModel.uiState.value.hasPageError)

        viewModel.retryPage()

        assertEquals(1, viewModel.uiState.value.reloadKey)
        assertEquals(true, viewModel.uiState.value.isPageLoading)
        assertFalse(viewModel.uiState.value.hasPageError)
    }
}
