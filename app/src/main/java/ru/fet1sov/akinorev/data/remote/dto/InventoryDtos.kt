package ru.fet1sov.akinorev.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ru.fet1sov.akinorev.model.InventoryItem
import ru.fet1sov.akinorev.model.InventoryItemType
import ru.fet1sov.akinorev.model.InventoryRarity
import ru.fet1sov.akinorev.model.UserInventoryItem

@Serializable
data class InventoryItemDto(
    val id: String = "",
    val slug: String = "",
    val name: String = "",
    val type: String? = null,
    val rarity: String? = null,
    val icon: String? = null,
)

@Serializable
data class UserInventoryItemDto(
    val id: String = "",
    @SerialName("item_id") val itemId: String = "",
    @SerialName("equipped_order") val equippedOrder: Int? = null,
    val item: InventoryItemDto? = null,
)

@Serializable
data class InventoryPayloadDto(
    val items: List<UserInventoryItemDto> = emptyList(),
)

@Serializable
data class EquipBadgeRequest(
    @SerialName("equipped_order") val equippedOrder: Int,
)

@Serializable
data class ReorderBadgesRequest(
    val order: List<String>,
)

@Serializable
data class EquipPayloadDto(
    val item: UserInventoryItemDto? = null,
)

internal fun UserInventoryItemDto.toDomain(): UserInventoryItem? {
    val id = id.takeIf { it.isNotBlank() } ?: return null
    val itemId = itemId.takeIf { it.isNotBlank() } ?: return null

    return UserInventoryItem(
        id = id,
        itemId = itemId,
        equippedOrder = equippedOrder?.takeIf { it in 1..3 },
        item = item?.toDomain(),
    )
}

internal fun InventoryItemDto.toDomain(): InventoryItem? {
    val id = id.takeIf { it.isNotBlank() } ?: return null

    return InventoryItem(
        id = id,
        slug = slug,
        name = name,
        type = InventoryItemType.fromWire(type),
        rarity = InventoryRarity.fromWire(rarity),
        icon = icon.orEmpty(),
    )
}