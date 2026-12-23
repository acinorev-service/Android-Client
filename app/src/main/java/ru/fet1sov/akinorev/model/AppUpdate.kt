package ru.fet1sov.akinorev.model

data class AppUpdate(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val sha256: String,
    val sizeBytes: Long,
    val required: Boolean,
)
