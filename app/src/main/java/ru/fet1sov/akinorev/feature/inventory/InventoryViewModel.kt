package ru.fet1sov.akinorev.feature.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.inventory.InventoryRepository
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.InventoryItem
import ru.fet1sov.akinorev.model.UserInventoryItem

enum class InventoryTab { Equipped, Badges, Items }

data class EquippedSlotUi(
    val slot: Int,
    val badge: InventoryUiItem?,
)

data class InventoryUiItem(
    val id: String,
    val item: InventoryItem?,
    val equippedOrder: Int?,
) {
    val isEquipped: Boolean get() = equippedOrder != null
}

data class InventoryUiState(
    val isAuthPending: Boolean = true,
    val isAuthenticated: Boolean = false,
    val isLoading: Boolean = false,
    val activeTab: InventoryTab = InventoryTab.Equipped,
    val items: List<InventoryUiItem> = emptyList(),
    val isUnavailable: Boolean = false,
    val busyId: String? = null,
    val feedback: String? = null,
    val feedbackError: String? = null,
    val feedbackMessage: InventoryFeedback = InventoryFeedback.None,
) {
    val badges: List<InventoryUiItem>
        get() = items.filter { it.item?.isBadge == true }

    val regularItems: List<InventoryUiItem>
        get() = items.filter { it.item?.isBadge == false }

    val equippedOrdered: List<InventoryUiItem>
        get() = badges
            .filter { it.isEquipped }
            .sortedBy { it.equippedOrder }

    val equippedCount: Int
        get() = equippedOrdered.size

    val slots: List<EquippedSlotUi>
        get() = List(3) { slot ->
            val badge = equippedOrdered.firstOrNull { it.equippedOrder == slot + 1 }
            EquippedSlotUi(slot = slot + 1, badge = badge)
        }
}

enum class InventoryFeedback { None, Equipped, Unequipped, Reordered, NoFreeSlots, NotEquippable, RateLimited, BadRequest, Unauthorized, NetworkError, ServerError, Unknown }

class InventoryViewModel(
    private val authRepository: AuthRepository,
    private val repository: InventoryRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(InventoryUiState())
    val uiState: StateFlow<InventoryUiState> = mutableUiState.asStateFlow()

    private var loaded = false
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            authRepository.session.collect { state ->
                val authorized = state is SessionState.Authorized
                mutableUiState.update {
                    it.copy(
                        isAuthPending = state is SessionState.Loading,
                        isAuthenticated = authorized,
                    )
                }
                when {
                    authorized && !loaded -> {
                        loaded = true
                        load()
                    }

                    state is SessionState.Guest -> {
                        loaded = false
                        mutableUiState.update {
                            it.copy(
                                isAuthenticated = false,
                                isAuthPending = false,
                                items = emptyList(),
                                isUnavailable = false,
                                feedback = null,
                                feedbackError = null,
                                feedbackMessage = InventoryFeedback.None,
                            )
                        }
                    }
                }
            }
        }

        viewModelScope.launch { authRepository.restoreSession() }
    }

    fun selectTab(tab: InventoryTab) {
        if (mutableUiState.value.activeTab == tab) return
        mutableUiState.update { it.copy(activeTab = tab) }
    }

    fun refresh() {
        val state = mutableUiState.value
        if (state.isLoading || !state.isAuthenticated) return
        load()
    }

    fun retry() = refresh()

    fun dismissFeedback() {
        mutableUiState.update {
            it.copy(feedback = null, feedbackError = null, feedbackMessage = InventoryFeedback.None)
        }
    }

    fun equip(item: InventoryUiItem, slot: Int) {
        if (mutableUiState.value.busyId != null) return
        if (item.item?.isBadge != true) {
            flashError(InventoryFeedback.NotEquippable)
            return
        }
        viewModelScope.launch {
            mutableUiState.update { it.copy(busyId = item.id, feedbackError = null) }
            when (val result = repository.equip(item.id, slot)) {
                is AuthResult.Success -> {
                    mutableUiState.update { state ->
                        state.copy(
                            items = state.items.map { ui ->
                                when {
                                    ui.id == item.id -> ui.copy(equippedOrder = slot)
                                    ui.equippedOrder == slot -> ui.copy(equippedOrder = null)
                                    else -> ui
                                }
                            },
                        )
                    }
                    flash(InventoryFeedback.Equipped)
                }

                is AuthResult.Failure -> flashError(mapError(result.error))
            }
            mutableUiState.update { it.copy(busyId = null) }
        }
    }

    fun equipBadgeNext(item: InventoryUiItem) {
        if (mutableUiState.value.busyId != null) return
        if (item.item?.isBadge != true) {
            flashError(InventoryFeedback.NotEquippable)
            return
        }
        val occupied = mutableUiState.value.equippedOrdered
            .mapNotNull { it.equippedOrder }
            .toSet()
        val free = (1..MaxSlots).firstOrNull { it !in occupied }
        if (free == null) {
            flashError(InventoryFeedback.NoFreeSlots)
            return
        }
        equip(item, free)
    }

    fun unequip(item: InventoryUiItem) {
        if (mutableUiState.value.busyId != null) return
        viewModelScope.launch {
            mutableUiState.update { it.copy(busyId = item.id, feedbackError = null) }
            when (val result = repository.unequip(item.id)) {
                is AuthResult.Success -> {
                    mutableUiState.update { state ->
                        state.copy(
                            items = state.items.map { ui ->
                                if (ui.id == item.id) ui.copy(equippedOrder = null) else ui
                            },
                        )
                    }
                    flash(InventoryFeedback.Unequipped)
                }

                is AuthResult.Failure -> flashError(mapError(result.error))
            }
            mutableUiState.update { it.copy(busyId = null) }
        }
    }

    fun moveEquipped(item: InventoryUiItem, delta: Int) {
        val order = mutableUiState.value.equippedOrdered.map { it.id }
        val from = order.indexOf(item.id)
        val to = from + delta
        if (from == -1 || to < 0 || to >= order.size) return
        val reordered = order.toMutableList().apply {
            val id = removeAt(from)
            add(to, id)
        }
        persistOrder(reordered)
    }

    private fun persistOrder(order: List<String>) {
        if (mutableUiState.value.busyId != null) return
        viewModelScope.launch {
            mutableUiState.update { it.copy(feedbackError = null) }
            when (val result = repository.reorder(order)) {
                is AuthResult.Success -> {
                    mutableUiState.update { state ->
                        state.copy(
                            items = state.items.map { ui ->
                                val index = order.indexOf(ui.id)
                                if (index != -1) ui.copy(equippedOrder = index + 1) else ui
                            },
                        )
                    }
                    flash(InventoryFeedback.Reordered)
                }

                is AuthResult.Failure -> flashError(mapError(result.error))
            }
        }
    }

    private fun load() {
        loadJob?.cancel()
        val hasItems = mutableUiState.value.items.isNotEmpty()
        mutableUiState.update {
            it.copy(
                isLoading = !hasItems,
                isUnavailable = false,
            )
        }

        loadJob = viewModelScope.launch {
            when (val result = repository.fetchInventory()) {
                is AuthResult.Success -> mutableUiState.update {
                    it.copy(
                        items = result.value.map(UserInventoryItem::toUi),
                        isLoading = false,
                        isUnavailable = false,
                    )
                }

                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(
                        isLoading = false,
                        isUnavailable = it.items.isEmpty(),
                    )
                }
            }
        }
    }

    private fun flash(feedback: InventoryFeedback) {
        mutableUiState.update {
            it.copy(
                feedbackMessage = feedback,
                feedback = null,
                feedbackError = null,
            )
        }
    }

    private fun flashError(feedback: InventoryFeedback) {
        mutableUiState.update {
            it.copy(
                feedbackMessage = feedback,
                feedback = null,
                feedbackError = "",
            )
        }
    }

    private fun mapError(error: ru.fet1sov.akinorev.data.remote.AuthError): InventoryFeedback {
        return when (error) {
            is ru.fet1sov.akinorev.data.remote.AuthError.Server -> when (error.status) {
                401 -> InventoryFeedback.Unauthorized
                429 -> InventoryFeedback.RateLimited
                400 -> when (error.code) {
                    "not_equippable" -> InventoryFeedback.NotEquippable
                    "no_free_slots" -> InventoryFeedback.NoFreeSlots
                    else -> InventoryFeedback.BadRequest
                }
                in 500..599 -> InventoryFeedback.ServerError
                else -> InventoryFeedback.Unknown
            }

            ru.fet1sov.akinorev.data.remote.AuthError.Network -> InventoryFeedback.NetworkError
            ru.fet1sov.akinorev.data.remote.AuthError.Unexpected -> InventoryFeedback.Unknown
        }
    }

    companion object {
        const val MaxSlots = 3

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                InventoryViewModel(
                    authRepository = application.container.authRepository,
                    repository = application.container.inventoryRepository,
                )
            }
        }
    }
}

internal fun UserInventoryItem.toUi(): InventoryUiItem = InventoryUiItem(
    id = id,
    item = item,
    equippedOrder = equippedOrder,
)