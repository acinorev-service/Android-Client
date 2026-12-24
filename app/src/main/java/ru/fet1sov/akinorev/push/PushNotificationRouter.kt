package ru.fet1sov.akinorev.push

import android.app.ActivityManager
import android.content.Context

object PushNotificationRouter {
    suspend fun handle(context: Context, message: PushMessage) {
        if (suppresses(context, message)) return
        NotificationPresenter.show(context, message)
    }

    private fun suppresses(context: Context, message: PushMessage): Boolean {
        val conversationId = message.conversationId?.takeIf { it.isNotBlank() } ?: return false
        if (ActiveChatTracker.conversationId != conversationId) return false
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
    }
}
