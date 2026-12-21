package ru.fet1sov.akinorev.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LinkPreviewDto(
    val url: String = "",
    val type: String = "",
    val title: String? = null,
    val description: String? = null,
    @SerialName("site_name") val siteName: String? = null,
    val image: String? = null,
    val video: String? = null,
    val icon: String? = null,
)
