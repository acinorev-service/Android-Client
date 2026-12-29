package ru.fet1sov.akinorev.data.update

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ru.fet1sov.akinorev.model.AppUpdate
import java.io.File

class UpdateManager(
    context: Context,
    private val store: UpdateStore,
    private val installer: ApkUpdateInstaller,
) {
    private val appContext = context.applicationContext
    private val mutableState = MutableStateFlow<UpdateJobState>(UpdateJobState.Idle)
    val state: StateFlow<UpdateJobState> = mutableState.asStateFlow()

    fun startUpdate(update: AppUpdate) {
        val current = mutableState.value
        if (current is UpdateJobState.Downloading || current is UpdateJobState.Installing) {
            return
        }
        val previous = store.read()
        if (previous != null && previous.update.versionCode != update.versionCode) {
            installer.deleteApk(previous.update)
        }
        UpdateNotifications.cancelResult(appContext)
        UpdateNotifications.cancelAvailable(appContext)
        store.savePending(update)
        mutableState.value = UpdateJobState.Downloading(update, null)
        UpdateDownloadService.start(appContext, update)
    }

    fun findDownloaded(currentVersionCode: Int): AppUpdate? {
        installer.cleanupObsolete(currentVersionCode)
        val stored = store.read() ?: return null
        if (stored.update.versionCode <= currentVersionCode) {
            store.clear()
            UpdateNotifications.cancelResult(appContext)
            UpdateNotifications.cancelAvailable(appContext)
            return null
        }
        if (!stored.downloaded) return null
        val path = stored.apkPath ?: return null
        val file = File(path)
        if (!file.isFile || file.length() <= 0L) {
            store.markNotDownloaded()
            return null
        }
        return stored.update
    }

    fun discardDownloaded() {
        val stored = store.read()
        if (stored != null) installer.deleteApk(stored.update)
        store.clear()
        UpdateNotifications.cancelAvailable(appContext)
    }

    fun onDownloading(update: AppUpdate, progress: Float?) {
        mutableState.value = UpdateJobState.Downloading(update, progress)
    }

    fun onDownloaded(update: AppUpdate, apk: File) {
        store.saveDownloaded(update, apk.absolutePath)
    }

    fun onInstalling(update: AppUpdate) {
        mutableState.value = UpdateJobState.Installing(update)
    }

    fun onInstallStarted() {
        mutableState.value = UpdateJobState.Idle
    }

    fun onPermissionRequired(update: AppUpdate) {
        mutableState.value = UpdateJobState.NeedsPermission(update)
    }

    fun onFailed(update: AppUpdate, error: UpdateError) {
        if (error != UpdateError.Install) {
            store.markNotDownloaded()
        }
        mutableState.value = UpdateJobState.Failed(update, error)
    }

    fun onJobCancelled(update: AppUpdate) {
        val current = mutableState.value
        val sameVersion = when (current) {
            is UpdateJobState.Downloading -> current.update.versionCode == update.versionCode
            is UpdateJobState.Installing -> current.update.versionCode == update.versionCode
            else -> false
        }
        if (sameVersion) mutableState.value = UpdateJobState.Idle
    }
}
