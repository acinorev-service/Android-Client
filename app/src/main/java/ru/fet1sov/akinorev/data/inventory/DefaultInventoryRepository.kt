package ru.fet1sov.akinorev.data.inventory

import ru.fet1sov.akinorev.data.remote.AcinorevApi
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.EquipBadgeRequest
import ru.fet1sov.akinorev.data.remote.dto.ReorderBadgesRequest
import ru.fet1sov.akinorev.data.remote.dto.UserInventoryItemDto
import ru.fet1sov.akinorev.data.remote.dto.toDomain
import ru.fet1sov.akinorev.model.UserInventoryItem

class DefaultInventoryRepository(
    private val api: AcinorevApi,
    private val client: ApiClient,
) : InventoryRepository {
    override suspend fun fetchInventory(): AuthResult<List<UserInventoryItem>> =
        when (val result = client.execute { api.getInventory() }) {
            is AuthResult.Success -> AuthResult.Success(
                result.value.items.mapNotNull(UserInventoryItemDto::toDomain),
            )

            is AuthResult.Failure -> result
        }

    override suspend fun equip(userItemId: String, slot: Int): AuthResult<Unit> =
        when (val result = client.execute { api.equipBadge(userItemId, EquipBadgeRequest(slot)) }) {
            is AuthResult.Success -> AuthResult.Success(Unit)
            is AuthResult.Failure -> result
        }

    override suspend fun unequip(userItemId: String): AuthResult<Unit> =
        when (val result = client.execute { api.unequipBadge(userItemId) }) {
            is AuthResult.Success -> AuthResult.Success(Unit)
            is AuthResult.Failure -> result
        }

    override suspend fun reorder(order: List<String>): AuthResult<Unit> =
        client.executeNoContent { api.reorderBadges(ReorderBadgesRequest(order)) }
}