package ru.fet1sov.akinorev.data.update

import android.content.Context
import ru.fet1sov.akinorev.model.AppUpdate

data class StoredUpdate(
    val update: AppUpdate,
    val apkPath: String?,
    val downloaded: Boolean,
)

class UpdateStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savePending(update: AppUpdate) {
        val previous = read()
        val keepDownloaded = previous != null &&
            previous.update.versionCode == update.versionCode &&
            previous.downloaded &&
            !previous.apkPath.isNullOrBlank()
        val editor = baseEditor(update)
            .putBoolean(KEY_DOWNLOADED, keepDownloaded)
        if (keepDownloaded) {
            editor.putString(KEY_APK_PATH, previous?.apkPath)
        } else {
            editor.remove(KEY_APK_PATH)
        }
        editor.apply()
    }

    fun saveDownloaded(update: AppUpdate, apkPath: String) {
        baseEditor(update)
            .putBoolean(KEY_DOWNLOADED, true)
            .putString(KEY_APK_PATH, apkPath)
            .apply()
    }

    fun markNotDownloaded() {
        prefs.edit()
            .putBoolean(KEY_DOWNLOADED, false)
            .remove(KEY_APK_PATH)
            .apply()
    }

    fun read(): StoredUpdate? {
        if (!prefs.contains(KEY_VERSION_CODE)) return null
        val url = prefs.getString(KEY_DOWNLOAD_URL, null)?.takeIf { it.isNotBlank() } ?: return null
        val update = AppUpdate(
            versionCode = prefs.getInt(KEY_VERSION_CODE, 0),
            versionName = prefs.getString(KEY_VERSION_NAME, null).orEmpty(),
            releaseNotes = prefs.getString(KEY_RELEASE_NOTES, null).orEmpty(),
            downloadUrl = url,
            sha256 = prefs.getString(KEY_SHA256, null).orEmpty(),
            sizeBytes = prefs.getLong(KEY_SIZE_BYTES, 0L),
            required = prefs.getBoolean(KEY_REQUIRED, false),
        )
        return StoredUpdate(
            update = update,
            apkPath = prefs.getString(KEY_APK_PATH, null),
            downloaded = prefs.getBoolean(KEY_DOWNLOADED, false),
        )
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun baseEditor(update: AppUpdate) = prefs.edit()
        .putInt(KEY_VERSION_CODE, update.versionCode)
        .putString(KEY_VERSION_NAME, update.versionName)
        .putString(KEY_RELEASE_NOTES, update.releaseNotes)
        .putString(KEY_DOWNLOAD_URL, update.downloadUrl)
        .putString(KEY_SHA256, update.sha256)
        .putLong(KEY_SIZE_BYTES, update.sizeBytes)
        .putBoolean(KEY_REQUIRED, update.required)

    private companion object {
        const val PREFS_NAME = "app_update"
        const val KEY_VERSION_CODE = "version_code"
        const val KEY_VERSION_NAME = "version_name"
        const val KEY_RELEASE_NOTES = "release_notes"
        const val KEY_DOWNLOAD_URL = "download_url"
        const val KEY_SHA256 = "sha256"
        const val KEY_SIZE_BYTES = "size_bytes"
        const val KEY_REQUIRED = "required"
        const val KEY_APK_PATH = "apk_path"
        const val KEY_DOWNLOADED = "downloaded"
    }
}
