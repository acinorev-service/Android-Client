package ru.fet1sov.akinorev.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import ru.fet1sov.akinorev.R

object PushInitializer {
    fun initialize(context: Context) {
        createChannels(context)
    }

    private fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            PushConfig.ChannelId,
            context.getString(R.string.notifications_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notifications_channel_description)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)

        val connectionChannel = NotificationChannel(
            PushConfig.ConnectionChannelId,
            context.getString(R.string.push_connection_channel_name),
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = context.getString(R.string.push_connection_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(connectionChannel)
    }
}
