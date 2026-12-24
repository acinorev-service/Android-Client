package ru.fet1sov.akinorev.push

import ru.fet1sov.akinorev.BuildConfig

object PushConfig {
    const val ChannelId = "acinorev_notifications"
    const val ConnectionChannelId = "acinorev_push_connection"
    const val ConnectionNotificationId = 4201
    const val ExtraOpenNotifications = "ru.fet1sov.akinorev.extra.OPEN_NOTIFICATIONS"
    const val ExtraConversationId = "ru.fet1sov.akinorev.extra.CONVERSATION_ID"
    const val DataAvatar = "avatar"
    const val DataAvatarUserId = "avatar_user_id"

    val isConfigured: Boolean
        get() = BuildConfig.API_BASE_URL.isNotBlank()
}
