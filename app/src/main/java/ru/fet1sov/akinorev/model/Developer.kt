package ru.fet1sov.akinorev.model

data class DeveloperProfile(
    val id: String,
    val name: String,
    val handle: String,
    val avatarPath: String,
    val website: String,
    val createdAtMillis: Long?,
)

data class DeveloperPage(
    val developer: DeveloperProfile,
    val games: List<CatalogGame>,
    val total: Int,
)
