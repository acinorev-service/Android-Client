package ru.fet1sov.akinorev.di

import android.content.Context
import android.os.BatteryManager
import ru.fet1sov.akinorev.BuildConfig
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.DefaultAuthRepository
import ru.fet1sov.akinorev.data.auth.EncryptedSessionStorage
import ru.fet1sov.akinorev.data.auth.SessionManager
import ru.fet1sov.akinorev.data.catalog.CatalogRepository
import ru.fet1sov.akinorev.data.catalog.DefaultCatalogRepository
import ru.fet1sov.akinorev.data.community.CommunityRepository
import ru.fet1sov.akinorev.data.community.DefaultCommunityRepository
import ru.fet1sov.akinorev.data.developer.DefaultDeveloperRepository
import ru.fet1sov.akinorev.data.developer.DeveloperRepository
import ru.fet1sov.akinorev.data.emojis.ContentResolverEmojiFileSource
import ru.fet1sov.akinorev.data.emojis.DefaultEmojisRepository
import ru.fet1sov.akinorev.data.emojis.EmojiFileSource
import ru.fet1sov.akinorev.data.emojis.EmojisRepository
import ru.fet1sov.akinorev.data.files.ChatFileSource
import ru.fet1sov.akinorev.data.files.ContentResolverChatFileSource
import ru.fet1sov.akinorev.data.files.ContentResolverImageFileSource
import ru.fet1sov.akinorev.data.files.ImageFileSource
import ru.fet1sov.akinorev.data.inventory.DefaultInventoryRepository
import ru.fet1sov.akinorev.data.inventory.InventoryRepository
import ru.fet1sov.akinorev.data.legal.DefaultLegalRepository
import ru.fet1sov.akinorev.data.legal.LegalRepository
import ru.fet1sov.akinorev.data.library.DefaultLibraryRepository
import ru.fet1sov.akinorev.data.library.LibraryRepository
import ru.fet1sov.akinorev.data.links.DefaultLinkPreviewRepository
import ru.fet1sov.akinorev.data.links.LinkPreviewRepository
import ru.fet1sov.akinorev.data.messages.ChatCrypto
import ru.fet1sov.akinorev.data.messages.DefaultMessagesRepository
import ru.fet1sov.akinorev.data.messages.DefaultMessengerSession
import ru.fet1sov.akinorev.data.messages.MessagesRepository
import ru.fet1sov.akinorev.data.messages.MessengerSession
import ru.fet1sov.akinorev.data.messages.PinnedChatsStore
import ru.fet1sov.akinorev.data.messages.SharedPreferencesE2eKeyStore
import ru.fet1sov.akinorev.data.messages.E2eKeyStore
import ru.fet1sov.akinorev.data.navigation.InMemoryNavigationRepository
import ru.fet1sov.akinorev.data.payments.DefaultPaymentRepository
import ru.fet1sov.akinorev.data.payments.PaymentRepository
import ru.fet1sov.akinorev.data.navigation.NavigationRepository
import ru.fet1sov.akinorev.data.notifications.DefaultNotificationPreferencesRepository
import ru.fet1sov.akinorev.data.notifications.DefaultNotificationsRepository
import ru.fet1sov.akinorev.data.notifications.NotificationPreferencesRepository
import ru.fet1sov.akinorev.data.notifications.NotificationsRepository
import ru.fet1sov.akinorev.data.notifications.NotificationsUnreadStore
import ru.fet1sov.akinorev.data.play.DefaultGamePlatformRepository
import ru.fet1sov.akinorev.data.play.DefaultGameUrlResolver
import ru.fet1sov.akinorev.data.play.DefaultPlaySessionRepository
import ru.fet1sov.akinorev.data.play.GamePlatformRepository
import ru.fet1sov.akinorev.data.play.GameUrlResolver
import ru.fet1sov.akinorev.data.play.PlaySessionRepository
import ru.fet1sov.akinorev.data.push.DefaultPushDeviceRepository
import ru.fet1sov.akinorev.data.push.DevicePushTokenSource
import ru.fet1sov.akinorev.data.push.PushConnection
import ru.fet1sov.akinorev.data.push.PushRegistrar
import ru.fet1sov.akinorev.data.push.PushTokenSource
import ru.fet1sov.akinorev.data.push.PushTokenStore
import ru.fet1sov.akinorev.data.push.SharedPreferencesPushTokenStore
import ru.fet1sov.akinorev.data.realtime.DefaultRealtimeSocket
import ru.fet1sov.akinorev.data.realtime.RealtimeSocket
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.NetworkModule
import ru.fet1sov.akinorev.data.search.DefaultSearchRepository
import ru.fet1sov.akinorev.data.search.SearchRepository
import ru.fet1sov.akinorev.data.settings.AppSettingsRepository
import ru.fet1sov.akinorev.data.settings.DevicePermissionsRepository
import ru.fet1sov.akinorev.data.settings.SharedPreferencesAppSettingsRepository
import ru.fet1sov.akinorev.data.settings.SharedPreferencesDevicePermissionsRepository
import ru.fet1sov.akinorev.data.social.DefaultSuggestedUsersRepository
import ru.fet1sov.akinorev.data.social.SuggestedUsersRepository
import ru.fet1sov.akinorev.data.update.ApkUpdateInstaller
import ru.fet1sov.akinorev.data.update.AppUpdateRepository
import ru.fet1sov.akinorev.data.update.DefaultAppUpdateRepository
import ru.fet1sov.akinorev.data.update.UpdateManager
import ru.fet1sov.akinorev.data.update.UpdateStore
import ru.fet1sov.akinorev.push.FcmPushConfig
import ru.fet1sov.akinorev.push.FcmPushConnection
import ru.fet1sov.akinorev.push.FcmPushTokenSource
import ru.fet1sov.akinorev.push.MqttPushConnection

interface AppContainer {
    val navigationRepository: NavigationRepository
    val authRepository: AuthRepository
    val notificationPreferencesRepository: NotificationPreferencesRepository
    val notificationsRepository: NotificationsRepository
    val notificationsUnreadStore: NotificationsUnreadStore
    val emojisRepository: EmojisRepository
    val emojiFileSource: EmojiFileSource
    val libraryRepository: LibraryRepository
    val catalogRepository: CatalogRepository
    val developerRepository: DeveloperRepository
    val playSessionRepository: PlaySessionRepository
    val gamePlatformRepository: GamePlatformRepository
    val gameUrlResolver: GameUrlResolver
    val searchRepository: SearchRepository
    val communityRepository: CommunityRepository
    val suggestedUsersRepository: SuggestedUsersRepository
    val imageFileSource: ImageFileSource
    val chatFileSource: ChatFileSource
    val appSettingsRepository: AppSettingsRepository
    val devicePermissionsRepository: DevicePermissionsRepository
    val realtimeSocket: RealtimeSocket
    val pushRegistrar: PushRegistrar
    val messagesRepository: MessagesRepository
    val messengerSession: MessengerSession
    val pinnedChatsStore: PinnedChatsStore
    val linkPreviewRepository: LinkPreviewRepository
    val inventoryRepository: InventoryRepository
    val legalRepository: LegalRepository
    val paymentRepository: PaymentRepository
    val appUpdateRepository: AppUpdateRepository
    val apkUpdateInstaller: ApkUpdateInstaller
    val updateStore: UpdateStore
    val updateManager: UpdateManager
}

class DefaultAppContainer(
    context: Context,
) : AppContainer {
    private val applicationContext = context.applicationContext

    private val sessionManager by lazy {
        SessionManager(EncryptedSessionStorage(applicationContext))
    }

    private val networkModule by lazy {
        NetworkModule(
            baseUrl = BuildConfig.API_BASE_URL,
            cdnBaseUrl = BuildConfig.CDN_BASE_URL,
            sessionManager = sessionManager,
        )
    }

    private val pushTokenStore: PushTokenStore by lazy {
        SharedPreferencesPushTokenStore(applicationContext)
    }

    private val apiClient by lazy {
        ApiClient(api = networkModule.api, sessionManager = sessionManager)
    }

    override val pinnedChatsStore: PinnedChatsStore by lazy { PinnedChatsStore() }

    override val navigationRepository: NavigationRepository by lazy {
        InMemoryNavigationRepository()
    }

    override val authRepository: AuthRepository by lazy {
        DefaultAuthRepository(
            api = networkModule.api,
            sessionManager = sessionManager,
            client = apiClient,
            onLogout = { runCatching { pushRegistrar.unregister() } },
        )
    }

    override val notificationPreferencesRepository: NotificationPreferencesRepository by lazy {
        DefaultNotificationPreferencesRepository(
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val notificationsRepository: NotificationsRepository by lazy {
        DefaultNotificationsRepository(
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val notificationsUnreadStore: NotificationsUnreadStore by lazy {
        NotificationsUnreadStore()
    }

    override val emojisRepository: EmojisRepository by lazy {
        DefaultEmojisRepository(
            api = networkModule.api,
            cdnApi = networkModule.cdnApi,
            client = apiClient,
        )
    }

    override val emojiFileSource: EmojiFileSource by lazy {
        ContentResolverEmojiFileSource(applicationContext)
    }

    override val linkPreviewRepository: LinkPreviewRepository by lazy {
        DefaultLinkPreviewRepository(
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val libraryRepository: LibraryRepository by lazy {
        DefaultLibraryRepository(
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val catalogRepository: CatalogRepository by lazy {
        DefaultCatalogRepository(
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val developerRepository: DeveloperRepository by lazy {
        DefaultDeveloperRepository(
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val playSessionRepository: PlaySessionRepository by lazy {
        DefaultPlaySessionRepository(
            socket = realtimeSocket,
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val gamePlatformRepository: GamePlatformRepository by lazy {
        DefaultGamePlatformRepository(
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val gameUrlResolver: GameUrlResolver by lazy {
        DefaultGameUrlResolver(client = networkModule.httpClient)
    }

    override val searchRepository: SearchRepository by lazy {
        DefaultSearchRepository(
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val imageFileSource: ImageFileSource by lazy {
        ContentResolverImageFileSource(applicationContext)
    }

    override val chatFileSource: ChatFileSource by lazy {
        ContentResolverChatFileSource(applicationContext)
    }

    override val communityRepository: CommunityRepository by lazy {
        DefaultCommunityRepository(
            api = networkModule.api,
            cdnApi = networkModule.cdnApi,
            client = apiClient,
            imageFileSource = imageFileSource,
        )
    }

    override val suggestedUsersRepository: SuggestedUsersRepository by lazy {
        DefaultSuggestedUsersRepository(
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val appSettingsRepository: AppSettingsRepository by lazy {
        SharedPreferencesAppSettingsRepository(applicationContext)
    }

    override val devicePermissionsRepository: DevicePermissionsRepository by lazy {
        SharedPreferencesDevicePermissionsRepository(applicationContext)
    }

    override val realtimeSocket: RealtimeSocket by lazy {
        DefaultRealtimeSocket(
            sessionManager = sessionManager,
            authRepository = authRepository,
        )
    }

    override val pushRegistrar: PushRegistrar by lazy {
        val useFcm = FcmPushConfig.isAvailable(applicationContext)
        val tokenSource: PushTokenSource = if (useFcm) {
            FcmPushTokenSource(applicationContext)
        } else {
            DevicePushTokenSource(pushTokenStore)
        }
        val connection: PushConnection = if (useFcm) {
            FcmPushConnection()
        } else {
            MqttPushConnection(applicationContext)
        }
        PushRegistrar(
            store = pushTokenStore,
            tokenSource = tokenSource,
            repository = DefaultPushDeviceRepository(
                api = networkModule.api,
                client = apiClient,
            ),
            connection = connection,
        )
    }

    private val e2eKeyStore: E2eKeyStore by lazy {
        SharedPreferencesE2eKeyStore(applicationContext)
    }

    override val messagesRepository: MessagesRepository by lazy {
        DefaultMessagesRepository(
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val messengerSession: MessengerSession by lazy {
        DefaultMessengerSession(
            repository = messagesRepository,
            cdnApi = networkModule.cdnApi,
            authRepository = authRepository,
            realtimeSocket = realtimeSocket,
            keyStore = e2eKeyStore,
            crypto = ChatCrypto(),
            httpClient = networkModule.httpClient,
            batteryLevel = ::currentBatteryLevel,
            batteryCharging = ::currentBatteryCharging,
        )
    }

    override val inventoryRepository: InventoryRepository by lazy {
        DefaultInventoryRepository(
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val legalRepository: LegalRepository by lazy {
        DefaultLegalRepository(applicationContext)
    }

    override val paymentRepository: PaymentRepository by lazy {
        DefaultPaymentRepository(
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val appUpdateRepository: AppUpdateRepository by lazy {
        DefaultAppUpdateRepository(
            api = networkModule.api,
            client = apiClient,
        )
    }

    override val apkUpdateInstaller: ApkUpdateInstaller by lazy {
        ApkUpdateInstaller(
            context = applicationContext,
            client = networkModule.downloadClient,
        )
    }

    override val updateStore: UpdateStore by lazy {
        UpdateStore(applicationContext)
    }

    override val updateManager: UpdateManager by lazy {
        UpdateManager(
            context = applicationContext,
            store = updateStore,
            installer = apkUpdateInstaller,
        )
    }

    private fun currentBatteryLevel(): Int? {
        val manager = applicationContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            ?: return null
        val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return level.takeIf { it in 0..100 }
    }

    private fun currentBatteryCharging(): Boolean {
        val manager = applicationContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            ?: return false
        val status = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS)
        return status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
    }
}
