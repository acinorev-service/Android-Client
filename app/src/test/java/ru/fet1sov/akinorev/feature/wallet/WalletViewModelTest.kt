package ru.fet1sov.akinorev.feature.wallet

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ru.fet1sov.akinorev.MainDispatcherRule
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.AppCurrency
import ru.fet1sov.akinorev.model.PaymentKind
import ru.fet1sov.akinorev.testing.FakeAuthRepository
import ru.fet1sov.akinorev.testing.FakePaymentRepository
import ru.fet1sov.akinorev.testing.authorizedSession
import ru.fet1sov.akinorev.testing.authorizedUser

@OptIn(ExperimentalCoroutinesApi::class)
class WalletViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val paymentRepository = FakePaymentRepository()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    @Test
    fun authorizedSession_exposesBalanceAndCurrency() = runTest(mainDispatcher) {
        val authRepository = FakeAuthRepository(
            initial = authorizedSession(authorizedUser(wallet = 500.0, currency = "USD")),
        )
        val viewModel = WalletViewModel(authRepository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isAuthPending)
        assertTrue(state.isAuthenticated)
        assertEquals(500.0, state.balanceRub, 0.0)
        assertEquals(AppCurrency.Usd, state.currency)
    }

    @Test
    fun guestSessionShowsUnauthorized() = runTest(mainDispatcher) {
        val authRepository = FakeAuthRepository(initial = SessionState.Guest)
        val viewModel = WalletViewModel(authRepository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isAuthPending)
        assertFalse(state.isAuthenticated)
    }

    @Test
    fun submit_emptyAmountShowsError() = runTest(mainDispatcher) {
        val viewModel = createAuthorizedViewModel()
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(WalletError.Empty, viewModel.uiState.value.error)
        assertTrue(paymentRepository.topUpCalls.isEmpty())
    }

    @Test
    fun submit_belowMinimumShowsMinError() = runTest(mainDispatcher) {
        val viewModel = createAuthorizedViewModel()
        viewModel.onAmountChange("50")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(WalletError.Min, viewModel.uiState.value.error)
        assertTrue(paymentRepository.topUpCalls.isEmpty())
    }

    @Test
    fun submit_aboveMaximumShowsMaxError() = runTest(mainDispatcher) {
        val viewModel = createAuthorizedViewModel()
        viewModel.onAmountChange("200000")
        viewModel.submit()
        advanceUntilIdle()

        assertEquals(WalletError.Max, viewModel.uiState.value.error)
        assertTrue(paymentRepository.topUpCalls.isEmpty())
    }

    @Test
    fun submit_validAmountCreatesPaymentAndExposesLaunch() = runTest(mainDispatcher) {
        val viewModel = createAuthorizedViewModel()
        viewModel.onAmountChange("500")
        viewModel.submit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isSubmitting)
        assertNull(state.error)
        assertEquals(listOf(500.0 to AppCurrency.Rub), paymentRepository.topUpCalls)
        assertEquals("pay-topup", state.payment?.paymentId)
        assertEquals("https://yookassa.test/pay/topup", state.payment?.confirmationUrl)
        assertEquals(PaymentKind.WalletTopUp, state.payment?.kind)

        viewModel.onPaymentLaunched()
        assertNull(viewModel.uiState.value.payment)
    }

    @Test
    fun submit_serverErrorsAreMapped() = runTest(mainDispatcher) {
        paymentRepository.topUpPaymentResult =
            AuthResult.Failure(AuthError.Server("amount_too_small", 400))
        val viewModel = createAuthorizedViewModel()
        viewModel.onAmountChange("100")
        viewModel.submit()
        advanceUntilIdle()
        assertEquals(WalletError.TooSmall, viewModel.uiState.value.error)

        paymentRepository.topUpPaymentResult =
            AuthResult.Failure(AuthError.Server("payments_unavailable", 503))
        viewModel.submit()
        advanceUntilIdle()
        assertEquals(WalletError.Unavailable, viewModel.uiState.value.error)

        paymentRepository.topUpPaymentResult =
            AuthResult.Failure(AuthError.Server("unsupported_currency", 400))
        viewModel.submit()
        advanceUntilIdle()
        assertEquals(WalletError.Currency, viewModel.uiState.value.error)
    }

    @Test
    fun onAmountChange_filtersInputAndClearsError() = runTest(mainDispatcher) {
        val viewModel = createAuthorizedViewModel()
        viewModel.submit()
        advanceUntilIdle()
        assertEquals(WalletError.Empty, viewModel.uiState.value.error)

        viewModel.onAmountChange("12a,5")

        assertEquals("12,5", viewModel.uiState.value.amountInput)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun selectQuickAmount_formatsForCurrency() = runTest(mainDispatcher) {
        val authRepository = FakeAuthRepository(
            initial = authorizedSession(authorizedUser(wallet = 100.0, currency = "KZT")),
        )
        val viewModel = WalletViewModel(authRepository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.selectQuickAmount(1600.0)

        assertEquals("1600", viewModel.uiState.value.amountInput)
    }

    @Test
    fun selectCurrency_convertsAmountAndPersists() = runTest(mainDispatcher) {
        val viewModel = createAuthorizedViewModel()
        viewModel.onAmountChange("500")
        viewModel.selectCurrency(AppCurrency.Usd)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AppCurrency.Usd, state.currency)
        assertEquals("5.41", state.amountInput)
        assertEquals("USD", authRepository.lastUpdateCurrency)
        assertNull(state.error)
        assertFalse(state.isSavingCurrency)
    }

    @Test
    fun selectCurrency_failureRevertsCurrencyAndInput() = runTest(mainDispatcher) {
        val viewModel = createAuthorizedViewModel()
        viewModel.onAmountChange("500")
        authRepository.updateProfileSettingsResult = AuthResult.Failure(AuthError.Unexpected)

        viewModel.selectCurrency(AppCurrency.Usd)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AppCurrency.Rub, state.currency)
        assertEquals("500", state.amountInput)
        assertEquals(WalletError.SaveCurrency, state.error)
        assertFalse(state.isSavingCurrency)
    }

    @Test
    fun paymentClosedPaid_showsSuccessAndRefreshesUntilBalanceGrows() = runTest(mainDispatcher) {
        val viewModel = createAuthorizedViewModel()
        advanceUntilIdle()
        var fetchCalls = 0
        authRepository.onFetchProfile = {
            fetchCalls += 1
            AuthResult.Success(authorizedUser(wallet = if (fetchCalls == 1) 500.0 else 600.0))
        }

        viewModel.onPaymentScreenClosed(true)
        assertTrue(viewModel.uiState.value.showSuccess)
        assertTrue(viewModel.uiState.value.isRefreshingBalance)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(2, fetchCalls)
        assertEquals(600.0, state.balanceRub, 0.0)
        assertFalse(state.isRefreshingBalance)
    }

    @Test
    fun paymentClosedNotPaid_keepsState() = runTest(mainDispatcher) {
        val viewModel = createAuthorizedViewModel()
        viewModel.onPaymentScreenClosed(false)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showSuccess)
        assertFalse(viewModel.uiState.value.isRefreshingBalance)
    }

    private lateinit var authRepository: FakeAuthRepository

    private fun createAuthorizedViewModel(): WalletViewModel {
        if (!::authRepository.isInitialized) {
            authRepository = FakeAuthRepository(
                initial = authorizedSession(authorizedUser(wallet = 500.0, currency = "RUB")),
            )
        }
        return WalletViewModel(authRepository, paymentRepository)
    }
}
