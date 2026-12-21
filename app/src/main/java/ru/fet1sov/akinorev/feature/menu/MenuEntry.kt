package ru.fet1sov.akinorev.feature.menu

import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.icons.AppIconKind

enum class MenuCategory(val titleRes: Int) {
    Main(R.string.navigation_categories_main),
    Entertainment(R.string.navigation_categories_entertainment),
    Creation(R.string.navigation_categories_creation),
}

enum class MenuEntry(
    val labelRes: Int,
    val icon: AppIconKind,
    val category: MenuCategory?,
    val requiresAuth: Boolean,
) {
    Notifications(
        labelRes = R.string.nav_notifications,
        icon = AppIconKind.Notifications,
        category = MenuCategory.Main,
        requiresAuth = true,
    ),
    Messages(
        labelRes = R.string.nav_messages,
        icon = AppIconKind.Messages,
        category = MenuCategory.Main,
        requiresAuth = true,
    ),
    Wallet(
        labelRes = R.string.nav_wallet,
        icon = AppIconKind.Wallet,
        category = MenuCategory.Main,
        requiresAuth = true,
    ),
    Community(
        labelRes = R.string.nav_community,
        icon = AppIconKind.Community,
        category = MenuCategory.Main,
        requiresAuth = true,
    ),
    Games(
        labelRes = R.string.nav_games,
        icon = AppIconKind.Games,
        category = MenuCategory.Entertainment,
        requiresAuth = true,
    ),
    Inventory(
        labelRes = R.string.navigation_inventory,
        icon = AppIconKind.Inventory,
        category = MenuCategory.Entertainment,
        requiresAuth = true,
    ),
    Emojis(
        labelRes = R.string.nav_emojis,
        icon = AppIconKind.Emojis,
        category = MenuCategory.Creation,
        requiresAuth = true,
    ),
    LegalInfo(
        labelRes = R.string.legal_info_title,
        icon = AppIconKind.File,
        category = null,
        requiresAuth = false,
    ),
    Settings(
        labelRes = R.string.nav_settings,
        icon = AppIconKind.Settings,
        category = null,
        requiresAuth = false,
    ),
}
