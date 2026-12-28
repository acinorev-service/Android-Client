package ru.fet1sov.akinorev.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.fet1sov.akinorev.model.AppUpdate
import java.io.File
import java.security.MessageDigest

sealed interface InstallResult {
    data object Started : InstallResult
    data object PermissionRequired : InstallResult
    data class Error(val message: String) : InstallResult
}

class ApkUpdateInstaller(
    private val context: Context,
    private val client: OkHttpClient,
) {
    fun apkFile(update: AppUpdate): File =
        File(updatesDir(), "akinorev-${update.versionCode}.apk")

    suspend fun download(
        update: AppUpdate,
        onProgress: (Float?) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val dir = updatesDir().apply { mkdirs() }
        val target = apkFile(update)

        if (target.isFile && target.length() > 0) {
            val existingHash = sha256(target)
            if (update.sha256.isBlank() || existingHash.equals(update.sha256, ignoreCase = true)) {
                onProgress(1f)
                return@withContext target
            }
            target.delete()
        }

        val request = Request.Builder().url(update.downloadUrl).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("download failed: HTTP ${response.code}")
            }
            val body = response.body
            val total: Long = body.contentLength().takeIf { it > 0L } ?: update.sizeBytes

            val part = File(dir, target.name + ".part")
            part.delete()
            val digest = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastReported = -1

            body.byteStream().use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        val percent = if (total > 0) ((downloaded * 100) / total).toInt() else -1
                        if (percent != lastReported) {
                            lastReported = percent
                            onProgress(if (percent >= 0) (percent / 100f).coerceIn(0f, 1f) else null)
                        }
                    }
                }
            }

            if (total > 0 && downloaded != total) {
                part.delete()
                throw IllegalStateException("incomplete download: $downloaded of $total")
            }
            if (update.sha256.isNotBlank()) {
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(update.sha256, ignoreCase = true)) {
                    part.delete()
                    throw IllegalStateException("sha256 mismatch")
                }
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.delete()
                throw IllegalStateException("cannot save apk")
            }
            onProgress(1f)
        }
        target
    }

    fun install(apk: File): InstallResult {
        if (!isInstallPermissionGranted()) {
            return InstallResult.PermissionRequired
        }
        val intent = buildInstallIntent(apk)
            ?: return InstallResult.Error("cannot build install intent")
        return try {
            context.startActivity(intent)
            InstallResult.Started
        } catch (error: Exception) {
            InstallResult.Error(error.message ?: "install failed")
        }
    }

    fun buildInstallIntent(apk: File): Intent? = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk,
        )
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }.getOrNull()

    fun isInstallPermissionGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun deleteApk(update: AppUpdate) {
        val target = apkFile(update)
        target.delete()
        File(target.parentFile, target.name + ".part").delete()
    }

    fun cleanupObsolete(currentVersionCode: Int) {
        val dir = updatesDir()
        if (!dir.isDirectory) return
        val pattern = Regex("""akinorev-(\d+)\.apk(?:\.part)?""")
        dir.listFiles()?.forEach { file ->
            val match = pattern.matchEntire(file.name) ?: return@forEach
            val version = match.groupValues[1].toIntOrNull() ?: return@forEach
            if (version <= currentVersionCode) file.delete()
        }
    }

    private fun updatesDir(): File = File(context.cacheDir, UPDATES_DIR)

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val UPDATES_DIR = "updates"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}
