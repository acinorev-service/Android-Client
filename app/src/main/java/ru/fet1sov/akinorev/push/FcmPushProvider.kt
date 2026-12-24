package ru.fet1sov.akinorev.push

import android.content.Context
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailabilityLight
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.suspendCancellableCoroutine
import ru.fet1sov.akinorev.BuildConfig
import ru.fet1sov.akinorev.data.push.PushConnection
import ru.fet1sov.akinorev.data.push.PushMqttConfig
import ru.fet1sov.akinorev.data.push.PushTokenSource
import kotlin.coroutines.resume

object FcmPushConfig {
    val isConfigured: Boolean
        get() = BuildConfig.FIREBASE_APP_ID.isNotBlank() &&
            BuildConfig.FIREBASE_API_KEY.isNotBlank() &&
            BuildConfig.FIREBASE_PROJECT_ID.isNotBlank() &&
            BuildConfig.FIREBASE_GCM_SENDER_ID.isNotBlank()

    fun initialize(context: Context): Boolean {
        if (!isConfigured) return false
        val app = context.applicationContext
        if (FirebaseApp.getApps(app).isNotEmpty()) return true
        val options = FirebaseOptions.Builder()
            .setApplicationId(BuildConfig.FIREBASE_APP_ID)
            .setApiKey(BuildConfig.FIREBASE_API_KEY)
            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
            .setGcmSenderId(BuildConfig.FIREBASE_GCM_SENDER_ID)
            .build()
        return runCatching { FirebaseApp.initializeApp(app, options) != null }.getOrDefault(false)
    }

    fun isAvailable(context: Context): Boolean {
        if (!isConfigured) return false
        val status = runCatching {
            GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(context)
        }.getOrDefault(ConnectionResult.SERVICE_MISSING)
        if (status != ConnectionResult.SUCCESS) return false
        return initialize(context)
    }
}

class FcmPushTokenSource(
    context: Context,
) : PushTokenSource {
    private val appContext = context.applicationContext

    override suspend fun currentToken(): String? {
        if (!FcmPushConfig.isAvailable(appContext)) return null
        return runCatching {
            suspendCancellableCoroutine<String?> { continuation ->
                FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                    if (!continuation.isActive) return@addOnCompleteListener
                    continuation.resume(if (task.isSuccessful) task.result else null)
                }
            }
        }.getOrNull()
    }
}

class FcmPushConnection : PushConnection {
    override val platform: String = "android"

    override fun start(token: String, config: PushMqttConfig) = Unit

    override fun stop() = Unit
}
