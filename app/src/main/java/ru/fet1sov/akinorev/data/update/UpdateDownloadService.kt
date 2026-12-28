package ru.fet1sov.akinorev.data.update

import android.app.ActivityManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.BuildConfig
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.di.AppContainer
import ru.fet1sov.akinorev.model.AppUpdate
import ru.fet1sov.akinorev.ui.system.AppLocale

class UpdateDownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    override fun attachBaseContext(newBase: Context) {
        val language = (newBase.applicationContext as? AcinorevApplication)
            ?.container
            ?.appSettingsRepository
            ?.settings
            ?.value
            ?.language
        super.attachBaseContext(if (language != null) AppLocale.wrap(newBase, language) else newBase)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        UpdateNotifications.ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as AcinorevApplication).container
        val update = readUpdate(intent) ?: container.updateStore.read()?.update
        if (update == null || update.versionCode <= BuildConfig.VERSION_CODE) {
            container.updateStore.clear()
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(
            UpdateNotifications.ProgressNotificationId,
            UpdateNotifications.buildProgress(this, update, null),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
        )
        if (job?.isActive != true) {
            job = scope.launch { runUpdate(update, container) }
        }
        return START_STICKY
    }

    private suspend fun runUpdate(update: AppUpdate, container: AppContainer) {
        val manager = container.updateManager
        val installer = container.apkUpdateInstaller
        try {
            manager.onDownloading(update, null)
            UpdateNotifications.notifyProgress(this, update, null)
            val apk = installer.download(update) { progress ->
                manager.onDownloading(update, progress)
                UpdateNotifications.notifyProgress(this, update, progress)
            }
            manager.onDownloaded(update, apk)
            manager.onInstalling(update)
            UpdateNotifications.notifyInstalling(this, update)
            val foreground = isAppForeground()
            when (val result = installer.install(apk)) {
                InstallResult.Started -> {
                    manager.onInstallStarted()
                    if (foreground) {
                        UpdateNotifications.cancelResult(this)
                    } else {
                        UpdateNotifications.notifyReadyToInstall(
                            context = this,
                            installIntent = installer.buildInstallIntent(apk),
                        )
                    }
                }

                InstallResult.PermissionRequired -> {
                    manager.onPermissionRequired(update)
                    UpdateNotifications.notifyPermissionRequired(this)
                }

                is InstallResult.Error -> {
                    manager.onFailed(update, UpdateError.Install)
                    UpdateNotifications.notifyFailed(
                        this,
                        R.string.update_notification_install_failed_title,
                        R.string.update_dialog_error_install,
                    )
                }
            }
        } catch (cancel: CancellationException) {
            manager.onJobCancelled(update)
            throw cancel
        } catch (error: Exception) {
            val isVerification = error.message?.contains("sha256", ignoreCase = true) == true ||
                error.message?.contains("incomplete", ignoreCase = true) == true
            manager.onFailed(
                update,
                if (isVerification) UpdateError.Verification else UpdateError.Download,
            )
            UpdateNotifications.notifyFailed(
                this,
                R.string.update_notification_download_failed_title,
                if (isVerification) R.string.update_dialog_error_verify else R.string.update_dialog_error_download,
            )
        } finally {
            UpdateNotifications.cancelProgress(this)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun isAppForeground(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
    }

    override fun onDestroy() {
        job?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun readUpdate(intent: Intent?): AppUpdate? {
        if (intent == null) return null
        val versionCode = intent.getIntExtra(EXTRA_VERSION_CODE, 0)
        val downloadUrl = intent.getStringExtra(EXTRA_DOWNLOAD_URL)?.takeIf { it.isNotBlank() }
            ?: return null
        return AppUpdate(
            versionCode = versionCode,
            versionName = intent.getStringExtra(EXTRA_VERSION_NAME).orEmpty(),
            releaseNotes = intent.getStringExtra(EXTRA_RELEASE_NOTES).orEmpty(),
            downloadUrl = downloadUrl,
            sha256 = intent.getStringExtra(EXTRA_SHA256).orEmpty(),
            sizeBytes = intent.getLongExtra(EXTRA_SIZE_BYTES, 0L),
            required = intent.getBooleanExtra(EXTRA_REQUIRED, false),
        )
    }

    companion object {
        private const val EXTRA_VERSION_CODE = "version_code"
        private const val EXTRA_VERSION_NAME = "version_name"
        private const val EXTRA_RELEASE_NOTES = "release_notes"
        private const val EXTRA_DOWNLOAD_URL = "download_url"
        private const val EXTRA_SHA256 = "sha256"
        private const val EXTRA_SIZE_BYTES = "size_bytes"
        private const val EXTRA_REQUIRED = "required"

        fun start(context: Context, update: AppUpdate) {
            val app = context.applicationContext
            val intent = Intent(app, UpdateDownloadService::class.java).apply {
                putExtra(EXTRA_VERSION_CODE, update.versionCode)
                putExtra(EXTRA_VERSION_NAME, update.versionName)
                putExtra(EXTRA_RELEASE_NOTES, update.releaseNotes)
                putExtra(EXTRA_DOWNLOAD_URL, update.downloadUrl)
                putExtra(EXTRA_SHA256, update.sha256)
                putExtra(EXTRA_SIZE_BYTES, update.sizeBytes)
                putExtra(EXTRA_REQUIRED, update.required)
            }
            ContextCompat.startForegroundService(app, intent)
        }
    }
}
