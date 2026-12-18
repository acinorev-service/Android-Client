package ru.fet1sov.akinorev.model

import ru.fet1sov.akinorev.R

enum class InventoryItemType(val wire: String) {
    Badge("badge"),
    Item("item"),
    Unknown("");

    companion object {
        fun fromWire(value: String?): InventoryItemType =
            entries.firstOrNull { it.wire == value } ?: Unknown
    }
}

enum class InventoryRarity(val wire: String, val titleRes: Int) {
    Common("common", R.string.acy_rarity_common),
    Good("good", R.string.acy_rarity_good),
    Incredible("incredible", R.string.acy_rarity_incredible),
    Legendary("legendary", R.string.acy_rarity_legendary),
    Unreal("unreal", R.string.acy_rarity_unreal),
    Unknown("", R.string.acy_rarity_common);

    companion object {
        fun fromWire(value: String?): InventoryRarity =
            entries.firstOrNull { it.wire == value } ?: Common
    }
}

data class InventoryItem(
    val id: String,
    val slug: String,
    val name: String,
    val type: InventoryItemType,
    val rarity: InventoryRarity,
    val icon: String,
) {
    val isBadge: Boolean get() = type == InventoryItemType.Badge
}

data class UserInventoryItem(
    val id: String,
    val itemId: String,
    val equippedOrder: Int?,
    val item: InventoryItem?,
) {
    val badge: Boolean get() = item?.isBadge == true
}