package ru.fet1sov.akinorev.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DeveloperProfileDto(
    val id: String = "",
    val name: String = "",
    val handle: String = "",
    val avatar: String? = null,
    val website: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val games: List<CatalogGameDto> = emptyList(),
    val total: Int = 0,
    val limit: Int = 0,
    val offset: Int = 0,
)

@Serializable
data class DeveloperPayloadDto(
    val developer: DeveloperProfileDto? = null,
)
