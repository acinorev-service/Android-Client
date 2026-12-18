package ru.fet1sov.akinorev.feature.inventory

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
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.InventoryItem
import ru.fet1sov.akinorev.model.InventoryItemType
import ru.fet1sov.akinorev.model.InventoryRarity
import ru.fet1sov.akinorev.testing.FakeAuthRepository
import ru.fet1sov.akinorev.testing.FakeInventoryRepository
import ru.fet1sov.akinorev.testing.authorizedSession
import ru.fet1sov.akinorev.testing.inventoryItem
import ru.fet1sov.akinorev.testing.userItem

@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val inventory = FakeInventoryRepository()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    private fun viewModel(sessionState: ru.fet1sov.akinorev.data.auth.SessionState = authorizedSession()): InventoryViewModel {
        val auth = FakeAuthRepository(sessionState)
        return InventoryViewModel(auth, inventory)
    }

    @Test
    fun guest_clearsContentAndStaysUnauthenticated() = runTest(mainDispatcher) {
        val vm = viewModel(sessionState = ru.fet1sov.akinorev.data.auth.SessionState.Guest)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isAuthenticated)
        assertTrue(vm.uiState.value.items.isEmpty())
    }

    @Test
    fun authorized_loadsInventory() = runTest(mainDispatcher) {
        val badge = inventoryItem(id = "b1", rarity = InventoryRarity.Legendary)
        inventory.fetchResult = AuthResult.Success(
            listOf(
                userItem(id = "ui1", item = badge, equippedOrder = 1),
                userItem(id = "ui2", item = inventoryItem(id = "token", type = InventoryItemType.Item, rarity = InventoryRarity.Common), equippedOrder = null),
            ),
        )

        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.isAuthenticated)
        assertEquals(2, state.items.size)
        assertEquals(1, state.badges.size)
        assertEquals(1, state.regularItems.size)
        assertEquals(1, state.equippedCount)
        assertEquals(1, inventory.fetchCount)
    }

    @Test
    fun equip_badgesPutsIntoSlotAndClearsPrevious() = runTest(mainDispatcher) {
        inventory.fetchResult = AuthResult.Success(
            listOf(
                userItem(id = "ui1", item = inventoryItem(id = "b1"), equippedOrder = 1),
                userItem(id = "ui2", item = inventoryItem(id = "b2"), equippedOrder = null),
            ),
        )

        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        advanceUntilIdle()

        val item = vm.uiState.value.items.first { it.id == "ui2" }
        vm.equip(item, 1)
        advanceUntilIdle()

        assertEquals(listOf("ui2" to 1), inventory.equipCalls)
        val state = vm.uiState.value
        assertNull(state.items.first { it.id == "ui1" }.equippedOrder)
        assertEquals(1, state.items.first { it.id == "ui2" }.equippedOrder)
        assertEquals(InventoryFeedback.Equipped, state.feedbackMessage)
    }

    @Test
    fun equip_nonBadge_rejects() = runTest(mainDispatcher) {
        inventory.fetchResult = AuthResult.Success(
            listOf(
                userItem(id = "token", item = inventoryItem(id = "t", type = InventoryItemType.Item), equippedOrder = null),
            ),
        )

        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        advanceUntilIdle()

        val item = vm.uiState.value.items.first()
        vm.equip(item, 1)
        advanceUntilIdle()

        assertTrue(inventory.equipCalls.isEmpty())
        assertEquals(InventoryFeedback.NotEquippable, vm.uiState.value.feedbackMessage)
    }

    @Test
    fun equipBadgeNext_usesFirstFreeSlotAndRejectsWhenFull() = runTest(mainDispatcher) {
        val badges = (1..3).map { n ->
            userItem(id = "ui$n", item = inventoryItem(id = "b$n"), equippedOrder = n)
        }
        inventory.fetchResult = AuthResult.Success(badges)

        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        advanceUntilIdle()

        vm.equipBadgeNext(vm.uiState.value.items.first())
        advanceUntilIdle()

        assertTrue(inventory.equipCalls.isEmpty())
        assertEquals(InventoryFeedback.NoFreeSlots, vm.uiState.value.feedbackMessage)
    }

    @Test
    fun unequip_clearsSlot() = runTest(mainDispatcher) {
        inventory.fetchResult = AuthResult.Success(
            listOf(
                userItem(id = "ui1", item = inventoryItem(id = "b1"), equippedOrder = 2),
            ),
        )

        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        advanceUntilIdle()

        vm.unequip(vm.uiState.value.items.first())
        advanceUntilIdle()

        assertEquals(listOf("ui1"), inventory.unequipCalls)
        assertNull(vm.uiState.value.items.first().equippedOrder)
        assertEquals(InventoryFeedback.Unequipped, vm.uiState.value.feedbackMessage)
    }

    @Test
    fun moveEquipped_reordersSlots() = runTest(mainDispatcher) {
        inventory.fetchResult = AuthResult.Success(
            listOf(
                userItem(id = "ui1", item = inventoryItem(id = "b1"), equippedOrder = 1),
                userItem(id = "ui2", item = inventoryItem(id = "b2"), equippedOrder = 2),
            ),
        )

        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        advanceUntilIdle()

        val second = vm.uiState.value.items.first { it.id == "ui2" }
        vm.moveEquipped(second, -1)
        advanceUntilIdle()

        assertEquals(listOf(listOf("ui2", "ui1")), inventory.reorderCalls)
        assertEquals(1, vm.uiState.value.items.first { it.id == "ui2" }.equippedOrder)
        assertEquals(2, vm.uiState.value.items.first { it.id == "ui1" }.equippedOrder)
        assertEquals(InventoryFeedback.Reordered, vm.uiState.value.feedbackMessage)
    }

    @Test
    fun loadFailure_marksUnavailableWhenEmpty() = runTest(mainDispatcher) {
        inventory.fetchResult = AuthResult.Failure(AuthError.Network)

        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.isUnavailable)
        assertTrue(state.items.isEmpty())
    }

    @Test
    fun slots_bindBadgesByEquippedOrder() = runTest(mainDispatcher) {
        inventory.fetchResult = AuthResult.Success(
            listOf(
                userItem(id = "ui-first", item = inventoryItem(id = "b1"), equippedOrder = 2),
                userItem(id = "ui-second", item = inventoryItem(id = "b2"), equippedOrder = 3),
            ),
        )

        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }
        advanceUntilIdle()

        val slots = vm.uiState.value.slots
        assertNull(slots[0].badge)
        assertEquals("ui-first", slots[1].badge?.id)
        assertEquals("ui-second", slots[2].badge?.id)
    }
}