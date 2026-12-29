package ru.fet1sov.akinorev.data.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.AppUpdate

object UpdateNotifications {
    const val ChannelId = "acinorev_updates"
    const val ProgressNotificationId = 4301
    const val ResultNotificationId = 4302
    const val AvailableNotificationId = 4303

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            ChannelId,
            context.getString(R.string.update_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.update_notification_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    fun notifyAvailable(context: Context, update: AppUpdate) {
        val notes = update.releaseNotes.trim()
        val text = if (notes.isBlank()) {
            context.getString(R.string.update_notification_available_text, update.versionName)
        } else {
            notes
        }
        val builder = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(R.drawable.ic_push_notification)
            .setContentTitle(context.getString(R.string.update_notification_available_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
        appLaunchPendingIntent(context)?.let(builder::setContentIntent)
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(AvailableNotificationId, builder.build())
        }
    }

    fun cancelAvailable(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(AvailableNotificationId)
        }
    }

    fun buildProgress(context: Context, update: AppUpdate, progress: Float?): Notification {
        val percent = progress?.let { (it * 100).toInt().coerceIn(0, 100) }
        val text = if (percent != null) {
            context.getString(R.string.update_notification_downloading_percent, percent)
        } else {
            context.getString(R.string.update_dialog_downloading)
        }
        val builder = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(R.drawable.ic_push_notification)
            .setContentTitle(context.getString(R.string.update_notification_downloading_title, update.versionName))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        if (percent != null) {
            builder.setProgress(100, percent, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        appLaunchPendingIntent(context)?.let(builder::setContentIntent)
        return builder.build()
    }

    fun buildInstalling(context: Context, update: AppUpdate): Notification {
        val builder = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(R.drawable.ic_push_notification)
            .setContentTitle(context.getString(R.string.update_dialog_installing))
            .setContentText(context.getString(R.string.update_dialog_version, update.versionName))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(0, 0, true)
        appLaunchPendingIntent(context)?.let(builder::setContentIntent)
        return builder.build()
    }

    fun notifyProgress(context: Context, update: AppUpdate, progress: Float?) {
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(ProgressNotificationId, buildProgress(context, update, progress))
        }
    }

    fun notifyInstalling(context: Context, update: AppUpdate) {
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(ProgressNotificationId, buildInstalling(context, update))
        }
    }

    fun notifyReadyToInstall(context: Context, installIntent: Intent?) {
        val contentPending = installIntent?.let { pendingActivity(context, ResultNotificationId, it) }
            ?: appLaunchPendingIntent(context)
        val builder = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(R.drawable.ic_push_notification)
            .setContentTitle(context.getString(R.string.update_notification_ready_title))
            .setContentText(context.getString(R.string.update_notification_ready_text))
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
        contentPending?.let(builder::setContentIntent)
        if (installIntent != null) {
            val actionPending = pendingActivity(context, ResultNotificationId + 1, installIntent)
            builder.addAction(
                0,
                context.getString(R.string.update_notification_install_action),
                actionPending,
            )
        }
        notifyResult(context, builder.build())
    }

    fun notifyPermissionRequired(context: Context) {
        val settingsIntent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = pendingActivity(context, ResultNotificationId, settingsIntent)
        val permissionText = context.getString(R.string.update_dialog_permission_text)
        val builder = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(R.drawable.ic_push_notification)
            .setContentTitle(context.getString(R.string.update_notification_permission_title))
            .setContentText(permissionText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(permissionText))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .addAction(0, context.getString(R.string.update_notification_open_settings), pending)
        notifyResult(context, builder.build())
    }

    fun notifyFailed(context: Context, titleRes: Int, textRes: Int) {
        val builder = NotificationCompat.Builder(context, ChannelId)
            .setSmallIcon(R.drawable.ic_push_notification)
            .setContentTitle(context.getString(titleRes))
            .setContentText(context.getString(textRes))
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        appLaunchPendingIntent(context)?.let(builder::setContentIntent)
        notifyResult(context, builder.build())
    }

    fun cancelProgress(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(ProgressNotificationId)
        }
    }

    fun cancelResult(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(ResultNotificationId)
        }
    }

    private fun notifyResult(context: Context, notification: Notification) {
        runCatching {
            NotificationManagerCompat.from(context).notify(ResultNotificationId, notification)
        }
    }

    private fun pendingActivity(context: Context, requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun appLaunchPendingIntent(context: Context): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        } ?: return null
        return pendingActivity(context, ResultNotificationId, intent)
    }
}
