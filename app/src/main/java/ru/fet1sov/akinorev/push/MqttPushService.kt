package ru.fet1sov.akinorev.push

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttAsyncClient
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.data.push.PushMqttConfig

class MqttPushService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private var client: MqttAsyncClient? = null
    private var currentToken: String? = null
    private var currentUrl: String? = null
    private var topic: String = ""
    private var stopped = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        PushInitializer.initialize(applicationContext)
        startAsForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopClient()
            stopSelf()
            return START_NOT_STICKY
        }

        stopped = false
        startAsForeground()

        val token = intent?.getStringExtra(EXTRA_TOKEN) ?: loadPref(KEY_TOKEN)
        val url = intent?.getStringExtra(EXTRA_URL) ?: loadPref(KEY_URL)
        if (token.isNullOrBlank() || url.isNullOrBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        val config = PushMqttConfig(
            url = url,
            username = intent?.getStringExtra(EXTRA_USERNAME) ?: loadPref(KEY_USERNAME).orEmpty(),
            password = intent?.getStringExtra(EXTRA_PASSWORD) ?: loadPref(KEY_PASSWORD).orEmpty(),
            topicPrefix = intent?.getStringExtra(EXTRA_TOPIC_PREFIX) ?: loadPref(KEY_TOPIC_PREFIX).orEmpty(),
        )
        savePrefs(token, config)
        ensureConnected(token, config)
        return START_STICKY
    }

    override fun onDestroy() {
        stopped = true
        stopClient()
        scope.cancel()
        super.onDestroy()
    }

    private fun startAsForeground() {
        val notification = NotificationCompat.Builder(this, PushConfig.ConnectionChannelId)
            .setSmallIcon(R.drawable.ic_push_notification)
            .setContentTitle(getString(R.string.push_connection_notification_title))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                PushConfig.ConnectionNotificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(PushConfig.ConnectionNotificationId, notification)
        }
    }

    private fun ensureConnected(token: String, config: PushMqttConfig) {
        if (client != null && currentToken == token && currentUrl == config.url) return
        stopClient()
        currentToken = token
        currentUrl = config.url
        topic = normalizeTopic(config.topicPrefix, token)

        val mqtt = MqttAsyncClient(config.url, token, MemoryPersistence())
        mqtt.setCallback(object : MqttCallbackExtended {
            override fun connectComplete(reconnect: Boolean, serverURI: String?) {
                subscribe(mqtt)
            }

            override fun connectionLost(cause: Throwable?) = Unit

            override fun messageArrived(topic: String?, message: MqttMessage?) {
                handleMessage(message)
            }

            override fun deliveryComplete(token: IMqttDeliveryToken?) = Unit
        })
        client = mqtt

        val options = MqttConnectOptions().apply {
            isCleanSession = false
            userName = config.username.takeIf { it.isNotBlank() }
            if (config.password.isNotBlank()) password = config.password.toCharArray()
            isAutomaticReconnect = true
            keepAliveInterval = 60
            connectionTimeout = 20
            maxInflight = 200
            mqttVersion = MqttConnectOptions.MQTT_VERSION_3_1_1
        }

        try {
            mqtt.connect(options, null, object : IMqttActionListener {
                override fun onSuccess(asyncActionToken: IMqttToken?) {
                    subscribe(mqtt)
                }

                override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
                    scheduleReconnect(token, config)
                }
            })
        } catch (_: Exception) {
            scheduleReconnect(token, config)
        }
    }

    private fun subscribe(mqtt: MqttAsyncClient) {
        if (topic.isBlank() || stopped) return
        try {
            mqtt.subscribe(topic, 1)
        } catch (_: Exception) {
        }
    }

    private fun scheduleReconnect(token: String, config: PushMqttConfig) {
        if (stopped) return
        scope.launch {
            delay(15000)
            if (!stopped) {
                stopClient()
                ensureConnected(token, config)
            }
        }
    }

    private fun handleMessage(message: MqttMessage?) {
        val payload = message?.payload?.toString(Charsets.UTF_8) ?: return
        val data = parsePayload(payload) ?: return
        scope.launch {
            runCatching { NotificationPresenter.show(applicationContext, data) }
        }
    }

    private fun parsePayload(raw: String): Map<String, String>? = runCatching {
        val root = json.parseToJsonElement(raw).jsonObject
        val data = mutableMapOf<String, String>()
        fun putPrimitive(key: String, element: JsonElement?) {
            val primitive = element as? JsonPrimitive ?: return
            val value = primitive.contentOrNull ?: return
            data[key] = value
        }
        putPrimitive("title", root["title"])
        putPrimitive("body", root["body"])
        putPrimitive("tag", root["tag"])
        putPrimitive("url", root["url"])
        putPrimitive("type", root["type"])
        (root["data"] as? JsonObject)?.forEach { (key, value) -> putPrimitive(key, value) }
        data.takeIf { it.isNotEmpty() }
    }.getOrNull()

    private fun normalizeTopic(prefix: String, token: String): String {
        val base = prefix.ifBlank { "akinorev/push/" }
        return (if (base.endsWith("/")) base else "$base/") + token
    }

    private fun stopClient() {
        val current = client
        client = null
        if (current != null) {
            runCatching { current.disconnectForcibly(0, 500) }
            runCatching { current.close() }
        }
    }

    private fun prefs() = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun loadPref(key: String): String? = prefs().getString(key, null)

    private fun savePrefs(token: String, config: PushMqttConfig) {
        prefs().edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_URL, config.url)
            .putString(KEY_USERNAME, config.username)
            .putString(KEY_PASSWORD, config.password)
            .putString(KEY_TOPIC_PREFIX, config.topicPrefix)
            .apply()
    }

    companion object {
        private const val ACTION_STOP = "ru.fet1sov.akinorev.push.action.STOP"
        private const val EXTRA_TOKEN = "token"
        private const val EXTRA_URL = "url"
        private const val EXTRA_USERNAME = "username"
        private const val EXTRA_PASSWORD = "password"
        private const val EXTRA_TOPIC_PREFIX = "topic_prefix"
        private const val PREFS_NAME = "push_mqtt"
        private const val KEY_TOKEN = "token"
        private const val KEY_URL = "url"
        private const val KEY_USERNAME = "username"
        private const val KEY_PASSWORD = "password"
        private const val KEY_TOPIC_PREFIX = "topic_prefix"

        fun start(context: Context, token: String, config: PushMqttConfig) {
            val app = context.applicationContext
            val intent = Intent(app, MqttPushService::class.java).apply {
                putExtra(EXTRA_TOKEN, token)
                putExtra(EXTRA_URL, config.url)
                putExtra(EXTRA_USERNAME, config.username)
                putExtra(EXTRA_PASSWORD, config.password)
                putExtra(EXTRA_TOPIC_PREFIX, config.topicPrefix)
            }
            ContextCompat.startForegroundService(app, intent)
        }

        fun stop(context: Context) {
            val app = context.applicationContext
            app.stopService(Intent(app, MqttPushService::class.java))
            app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        }

        fun startIfSaved(context: Context) {
            val app = context.applicationContext
            val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val token = prefs.getString(KEY_TOKEN, null) ?: return
            val url = prefs.getString(KEY_URL, null) ?: return
            val config = PushMqttConfig(
                url = url,
                username = prefs.getString(KEY_USERNAME, null).orEmpty(),
                password = prefs.getString(KEY_PASSWORD, null).orEmpty(),
                topicPrefix = prefs.getString(KEY_TOPIC_PREFIX, null).orEmpty(),
            )
            runCatching { start(app, token, config) }
        }
    }
}
