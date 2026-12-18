package ru.fet1sov.akinorev.data.inventory

import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.UserInventoryItem

interface InventoryRepository {
    suspend fun fetchInventory(): AuthResult<List<UserInventoryItem>>
    suspend fun equip(userItemId: String, slot: Int): AuthResult<Unit>
    suspend fun unequip(userItemId: String): AuthResult<Unit>
    suspend fun reorder(order: List<String>): AuthResult<Unit>
}