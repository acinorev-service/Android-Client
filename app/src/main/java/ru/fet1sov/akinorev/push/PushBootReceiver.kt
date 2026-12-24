package ru.fet1sov.akinorev.push

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PushBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            MqttPushService.startIfSaved(context)
        }
    }
}
