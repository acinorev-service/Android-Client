package ru.fet1sov.akinorev.push

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.withTimeoutOrNull
import ru.fet1sov.akinorev.NavigationActivity
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.components.AvatarImage
import ru.fet1sov.akinorev.ui.components.RemoteImageLoader
import ru.fet1sov.akinorev.ui.components.resolveAvatarUrl

object NotificationPresenter {
    private const val AvatarTimeoutMs = 2500L
private const val ServiceFlag = "service"
private const val ServiceAvatarPath = "/veronica-avatar.png"

    suspend fun show(context: Context, message: PushMessage) {
        if (!canPostNotifications(context)) return

        val title = message.title.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.app_name)
        val body = message.body
        val tag = message.tag?.takeIf { it.isNotBlank() }
            ?: message.notificationId?.takeIf { it.isNotBlank() }
        val conversationId = message.conversationId?.takeIf { it.isNotBlank() }
        val id = notificationId(tag)

        val contentIntent = PendingIntent.getActivity(
            context,
            requestCode(id, RequestSlotContent),
            Intent(context, NavigationActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(PushConfig.ExtraOpenNotifications, conversationId == null)
                if (conversationId != null) {
                    putExtra(PushConfig.ExtraConversationId, conversationId)
                }
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, PushConfig.ChannelId)
            .setSmallIcon(R.drawable.ic_push_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        if (conversationId != null && message.isMessageNotification()) {
            val messageId = message.data[PushConfig.DataMessageId]?.takeIf { it.isNotBlank() }
            val replyIntent = PendingIntent.getActivity(
                context,
                requestCode(id, RequestSlotReply),
                Intent(context, NavigationActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(PushConfig.ExtraConversationId, conversationId)
                    putExtra(PushConfig.ExtraOpenNotifications, false)
                    putExtra(PushConfig.ExtraNotificationTag, tag)
                    putExtra(PushConfig.ExtraNotificationId, id)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                0,
                context.getString(R.string.notification_action_reply),
                replyIntent,
            )

            val markReadIntent = PendingIntent.getBroadcast(
                context,
                requestCode(id, RequestSlotMarkRead),
                Intent(context, NotificationActionReceiver::class.java).apply {
                    action = PushConfig.ActionMarkRead
                    putExtra(PushConfig.ExtraConversationId, conversationId)
                    putExtra(PushConfig.ExtraMessageId, messageId)
                    putExtra(PushConfig.ExtraNotificationTag, tag)
                    putExtra(PushConfig.ExtraNotificationId, id)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                0,
                context.getString(R.string.notification_action_mark_read),
                markReadIntent,
            )
        }

        actorIcon(context, message)?.let(builder::setLargeIcon)

        runCatching {
            NotificationManagerCompat.from(context).notify(tag, id, builder.build())
        }
    }

    fun cancel(context: Context, tag: String?, notificationId: Int) {
        if (notificationId == 0) return
        runCatching {
            val manager = NotificationManagerCompat.from(context)
            if (tag.isNullOrBlank()) {
                manager.cancel(notificationId)
            } else {
                manager.cancel(tag, notificationId)
            }
        }
    }

    internal fun PushMessage.isMessageNotification(): Boolean =
        type == TypeMessage || type == TypeMention

    private fun requestCode(notificationId: Int, slot: Int): Int =
        notificationId * RequestSlots + slot

    private suspend fun actorIcon(context: Context, message: PushMessage): Bitmap? {
        if (message.isServiceAccount()) {
            return BitmapFactory.decodeResource(context.resources, R.drawable.veronica_avatar)
        }
        val userId = message.avatarUserId?.takeIf { it.isNotBlank() } ?: return null

        val url = resolveAvatarUrl(message.avatar.orEmpty(), userId)
        if (url.isNotEmpty()) {
            val image = withTimeoutOrNull(AvatarTimeoutMs) { RemoteImageLoader.load(url) }
            image?.toBitmap()?.let { return it }
        }
        return BitmapFactory.decodeResource(context.resources, R.drawable.no_avatar_notification)
    }

    private fun PushMessage.isServiceAccount(): Boolean =
        data[ServiceFlag] == "true" || avatar == ServiceAvatarPath

    private fun AvatarImage.toBitmap(): Bitmap? = when (this) {
        is AvatarImage.Still -> bitmap
        is AvatarImage.Animated -> runCatching {
            val width = drawable.intrinsicWidth.coerceAtLeast(1)
            val height = drawable.intrinsicHeight.coerceAtLeast(1)
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                drawable.setBounds(0, 0, width, height)
                drawable.draw(Canvas(bitmap))
            }
        }.getOrNull()
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun notificationId(tag: String?): Int =
        tag?.hashCode() ?: (System.currentTimeMillis() and Int.MAX_VALUE.toLong()).toInt()

    private const val RequestSlotContent = 0
    private const val RequestSlotReply = 1
    private const val RequestSlotMarkRead = 2
    private const val RequestSlots = 3
    private const val TypeMessage = "message"
    private const val TypeMention = "mention"
}
