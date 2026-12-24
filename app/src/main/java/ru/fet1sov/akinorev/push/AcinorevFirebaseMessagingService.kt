package ru.fet1sov.akinorev.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication

class AcinorevFirebaseMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val app = applicationContext as? AcinorevApplication ?: return
        app.applicationScope.launch {
            runCatching { app.container.pushRegistrar.sync(token) }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val push = PushPayloadParser.fromData(
            values = message.data,
            fallbackTitle = message.notification?.title,
            fallbackBody = message.notification?.body,
        ) ?: return
        val app = applicationContext as? AcinorevApplication ?: return
        app.applicationScope.launch {
            runCatching { PushNotificationRouter.handle(applicationContext, push) }
        }
    }
}
