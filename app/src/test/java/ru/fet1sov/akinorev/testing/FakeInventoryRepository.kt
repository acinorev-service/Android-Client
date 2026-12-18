package ru.fet1sov.akinorev.testing

import ru.fet1sov.akinorev.data.inventory.InventoryRepository
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.InventoryItem
import ru.fet1sov.akinorev.model.InventoryItemType
import ru.fet1sov.akinorev.model.InventoryRarity
import ru.fet1sov.akinorev.model.UserInventoryItem

class FakeInventoryRepository : InventoryRepository {
    var fetchResult: AuthResult<List<UserInventoryItem>> = AuthResult.Success(emptyList())
    var equipResult: AuthResult<Unit> = AuthResult.Success(Unit)
    var unequipResult: AuthResult<Unit> = AuthResult.Success(Unit)
    var reorderResult: AuthResult<Unit> = AuthResult.Success(Unit)

    var fetchCount = 0
    private set
    val equipCalls = mutableListOf<Pair<String, Int>>()
    val unequipCalls = mutableListOf<String>()
    val reorderCalls = mutableListOf<List<String>>()

    override suspend fun fetchInventory(): AuthResult<List<UserInventoryItem>> {
        fetchCount += 1
        return fetchResult
    }

    override suspend fun equip(userItemId: String, slot: Int): AuthResult<Unit> {
        equipCalls += userItemId to slot
        return equipResult
    }

    override suspend fun unequip(userItemId: String): AuthResult<Unit> {
        unequipCalls += userItemId
        return unequipResult
    }

    override suspend fun reorder(order: List<String>): AuthResult<Unit> {
        reorderCalls += order
        return reorderResult
    }
}

fun inventoryItem(
    id: String,
    slug: String = "badge-$id",
    name: String = slug,
    type: InventoryItemType = InventoryItemType.Badge,
    rarity: InventoryRarity = InventoryRarity.Good,
    icon: String = slug,
): InventoryItem = InventoryItem(
    id = id,
    slug = slug,
    name = name,
    type = type,
    rarity = rarity,
    icon = icon,
)

fun userItem(
    id: String,
    item: InventoryItem? = null,
    equippedOrder: Int? = null,
): UserInventoryItem = UserInventoryItem(
    id = id,
    itemId = item?.id.orEmpty(),
    equippedOrder = equippedOrder,
    item = item,
)