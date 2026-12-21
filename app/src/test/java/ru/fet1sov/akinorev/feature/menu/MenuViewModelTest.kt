package ru.fet1sov.akinorev.feature.menu

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ru.fet1sov.akinorev.MainDispatcherRule
import ru.fet1sov.akinorev.data.auth.DefaultAuthRepository
import ru.fet1sov.akinorev.data.auth.SessionManager
import ru.fet1sov.akinorev.data.auth.asDomain
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.ProfilePayloadDto
import ru.fet1sov.akinorev.model.PaymentErrorKind
import ru.fet1sov.akinorev.model.PaymentKind
import ru.fet1sov.akinorev.data.remote.dto.QrSessionDto
import ru.fet1sov.akinorev.testing.ApiFixtures
import ru.fet1sov.akinorev.testing.FakeAcinorevApi
import ru.fet1sov.akinorev.testing.FakePaymentRepository
import ru.fet1sov.akinorev.testing.InMemorySessionStorage

@OptIn(ExperimentalCoroutinesApi::class)
class MenuViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val api = FakeAcinorevApi()
    private val sessionManager = SessionManager(InMemorySessionStorage())
    private val repository = DefaultAuthRepository(api, sessionManager)
    private val paymentRepository = FakePaymentRepository()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    @Test
    fun uiState_isPendingUntilSessionRestored() = runTest(mainDispatcher) {
        val viewModel = MenuViewModel(repository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertTrue(viewModel.uiState.value.isAuthPending)

        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isAuthPending)
        assertNull(viewModel.uiState.value.profile)
    }

    @Test
    fun uiState_mapsAuthorizedAccount() = runTest(mainDispatcher) {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        api.onGetProfile = { ApiFixtures.success(ProfilePayloadDto(user = ApiFixtures.user)) }

        val viewModel = MenuViewModel(repository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        val profile = viewModel.uiState.value.profile
        assertNotNull(profile)
        assertEquals("fet1sov", profile?.username)
        assertEquals(ApiFixtures.user.wallet, profile?.wallet)
        assertFalse(profile?.isSubscribed ?: true)
    }

    @Test
    fun uiState_formatsSubscriptionExpiry() = runTest(mainDispatcher) {
        val subscriber = ApiFixtures.user.copy(
            isSubscribed = true,
            subscriptionExpiresAt = "2026-11-14T10:30:00Z",
        )
        sessionManager.save(subscriber.asDomain(), ApiFixtures.tokens.asDomain())
        api.onGetProfile = { ApiFixtures.success(ProfilePayloadDto(user = subscriber)) }

        val viewModel = MenuViewModel(repository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.profile?.isSubscribed == true)
        assertEquals("14-11-2026", viewModel.uiState.value.subscriptionExpiry)
    }

    @Test
    fun logout_clearsSession() = runTest(mainDispatcher) {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        api.onGetProfile = { ApiFixtures.success(ProfilePayloadDto(user = ApiFixtures.user)) }

        val viewModel = MenuViewModel(repository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.logout()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.profile)
        assertNull(sessionManager.accessToken())
        assertFalse(viewModel.uiState.value.isLoggingOut)
    }

    @Test
    fun guest_seesOnlyPublicEntriesWithoutCategoryHeaders() = runTest(mainDispatcher) {
        val viewModel = MenuViewModel(repository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(MenuEntry.LegalInfo, MenuEntry.Settings), state.visibleEntries)
        assertTrue(state.groups.all { group -> group.category == null })
        assertFalse(state.isAuthenticated)
    }

    @Test
    fun authorized_groupsEntriesByCategory() = runTest(mainDispatcher) {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        api.onGetProfile = { ApiFixtures.success(ProfilePayloadDto(user = ApiFixtures.user)) }

        val viewModel = MenuViewModel(repository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        val groups = viewModel.uiState.value.groups
        assertEquals(
            listOf(
                MenuCategory.Main,
                MenuCategory.Entertainment,
                MenuCategory.Creation,
                null,
            ),
            groups.map { it.category },
        )
        assertEquals(
            listOf(MenuEntry.Notifications, MenuEntry.Messages, MenuEntry.Wallet, MenuEntry.Community),
            groups.first { it.category == MenuCategory.Main }.entries,
        )
        assertEquals(
            listOf(MenuEntry.Games, MenuEntry.Inventory),
            groups.first { it.category == MenuCategory.Entertainment }.entries,
        )
        assertEquals(
            listOf(MenuEntry.Emojis),
            groups.first { it.category == MenuCategory.Creation }.entries,
        )
        assertEquals(
            listOf(MenuEntry.LegalInfo, MenuEntry.Settings),
            groups.last().entries,
        )
    }

    @Test
    fun qrScan_inspectsLoginSessionAndMovesToConfirm() = runTest(mainDispatcher) {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        api.onGetProfile = { ApiFixtures.success(ProfilePayloadDto(user = ApiFixtures.user)) }
        api.onInspectQrLogin = {
            ApiFixtures.success(
                QrSessionDto(status = "pending", mode = "login", ip = "1.1.1.1"),
            )
        }

        val viewModel = MenuViewModel(repository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.openQrScanner()
        viewModel.inspectQr("token-token")
        advanceUntilIdle()

        val state = viewModel.uiState.value.qr
        assertEquals(QrStage.Confirm, state.stage)
        assertEquals("token-token", state.session?.token)
        assertNull(state.error)
    }

    @Test
    fun qrScan_invalidTokenShowsError() = runTest(mainDispatcher) {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        api.onGetProfile = { ApiFixtures.success(ProfilePayloadDto(user = ApiFixtures.user)) }
        api.onInspectQrLogin = { ApiFixtures.error(404, "qr_not_found") }

        val viewModel = MenuViewModel(repository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.openQrScanner()
        viewModel.inspectQr("bad-token")
        advanceUntilIdle()

        val state = viewModel.uiState.value.qr
        assertEquals(QrStage.Scan, state.stage)
        assertEquals(QrLoginError.NotFound, state.error)
    }

    @Test
    fun qrApprove_closesScanner() = runTest(mainDispatcher) {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        api.onGetProfile = { ApiFixtures.success(ProfilePayloadDto(user = ApiFixtures.user)) }
        api.onInspectQrLogin = {
            ApiFixtures.success(
                QrSessionDto(status = "pending", mode = "login", ip = "1.1.1.1"),
            )
        }
        api.onApproveQrLogin = {
            ApiFixtures.success(QrSessionDto(status = "approved"))
        }

        val viewModel = MenuViewModel(repository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.openQrScanner()
        viewModel.inspectQr("token-token")
        advanceUntilIdle()
        assertEquals(QrStage.Confirm, viewModel.uiState.value.qr.stage)

        viewModel.approveQr()
        advanceUntilIdle()

        val state = viewModel.uiState.value.qr
        assertEquals(QrStage.Closed, state.stage)
        assertNull(state.session)
    }

    @Test
    fun startCrystalPayment_createsPaymentAndExposesLaunch() = runTest(mainDispatcher) {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        api.onGetProfile = { ApiFixtures.success(ProfilePayloadDto(user = ApiFixtures.user)) }

        val viewModel = MenuViewModel(repository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.startCrystalPayment()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isCreatingCrystalPayment)
        assertEquals("pay-crystal", state.crystalPayment?.paymentId)
        assertEquals("https://yookassa.test/pay/crystal", state.crystalPayment?.confirmationUrl)
        assertEquals(PaymentKind.Crystal, state.crystalPayment?.kind)
        assertNull(state.crystalError)
        assertEquals(1, paymentRepository.crystalCalls)

        viewModel.onCrystalPaymentLaunched()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.crystalPayment)
    }

    @Test
    fun startCrystalPayment_mapsUnavailableError() = runTest(mainDispatcher) {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
        api.onGetProfile = { ApiFixtures.success(ProfilePayloadDto(user = ApiFixtures.user)) }
        paymentRepository.crystalPaymentResult =
            AuthResult.Failure(AuthError.Server("payments_unavailable", 503))

        val viewModel = MenuViewModel(repository, paymentRepository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.startCrystalPayment()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.crystalPayment)
        assertFalse(state.isCreatingCrystalPayment)
        assertEquals(PaymentErrorKind.Unavailable, state.crystalError)

        viewModel.clearCrystalPaymentError()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.crystalError)
    }
}
