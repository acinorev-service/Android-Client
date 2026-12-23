package ru.fet1sov.akinorev.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AppUpdateDto(
    @SerialName("update_available") val updateAvailable: Boolean = false,
    val platform: String? = null,
    @SerialName("version_code") val versionCode: Int = 0,
    @SerialName("version_name") val versionName: String? = null,
    @SerialName("release_notes") val releaseNotes: String? = null,
    @SerialName("download_url") val downloadUrl: String? = null,
    val sha256: String? = null,
    @SerialName("size_bytes") val sizeBytes: Long = 0,
    val force: Boolean = false,
    val required: Boolean = false,
    @SerialName("min_supported_version_code") val minSupportedVersionCode: Int = 0,
    @SerialName("published_at") val publishedAt: String? = null,
)
