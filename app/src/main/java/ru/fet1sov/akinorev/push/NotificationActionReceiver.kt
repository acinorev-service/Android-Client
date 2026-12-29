package ru.fet1sov.akinorev.push

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PushConfig.ActionMarkRead) return
        val app = context.applicationContext as? AcinorevApplication ?: return
        val conversationId = intent.getStringExtra(PushConfig.ExtraConversationId)
            ?.takeIf { it.isNotBlank() } ?: return
        val messageId = intent.getStringExtra(PushConfig.ExtraMessageId)?.takeIf { it.isNotBlank() }
        val tag = intent.getStringExtra(PushConfig.ExtraNotificationTag)
        val notificationId = intent.getIntExtra(PushConfig.ExtraNotificationId, 0)
        NotificationPresenter.cancel(context, tag, notificationId)

        val pending = goAsync()
        app.applicationScope.launch {
            try {
                app.container.authRepository.restoreSession()
                app.container.messengerSession.markConversationRead(conversationId, messageId)
            } finally {
                pending.finish()
            }
        }
    }
}
