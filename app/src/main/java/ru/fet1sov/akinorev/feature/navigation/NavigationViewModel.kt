package ru.fet1sov.akinorev.feature.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.messages.MessengerSession
import ru.fet1sov.akinorev.data.navigation.NavigationRepository
import ru.fet1sov.akinorev.data.notifications.NotificationsRepository
import ru.fet1sov.akinorev.data.notifications.NotificationsUnreadStore
import ru.fet1sov.akinorev.data.notifications.toDomain
import ru.fet1sov.akinorev.data.realtime.RealtimeSocket
import ru.fet1sov.akinorev.data.remote.AcinorevJson
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.NotificationDto
import ru.fet1sov.akinorev.model.MenuDestination
import ru.fet1sov.akinorev.model.MessagesDestination
import kotlinx.serialization.json.JsonElement

class NavigationViewModel(
    navigationRepository: NavigationRepository,
    messengerSession: MessengerSession,
    private val authRepository: AuthRepository? = null,
    private val notificationsRepository: NotificationsRepository? = null,
    private val realtimeSocket: RealtimeSocket? = null,
    private val unreadStore: NotificationsUnreadStore = NotificationsUnreadStore(),
) : ViewModel() {
    init {
        messengerSession.start()
        if (authRepository != null && notificationsRepository != null && realtimeSocket != null) {
            viewModelScope.launch {
                authRepository.session.collect { state ->
                    when (state) {
                        is SessionState.Authorized -> refreshNotificationUnread()
                        is SessionState.Guest -> unreadStore.clear()
                        SessionState.Loading -> Unit
                    }
                }
            }
            viewModelScope.launch {
                realtimeSocket.events.collect { event ->
                    if (event.type == NotificationEventType) {
                        onIncomingNotification(event.payload)
                    }
                }
            }
        }
    }

    val uiState: StateFlow<NavigationUiState> = combine(
        navigationRepository.observeBadges(),
        messengerSession.conversations,
        unreadStore.unread,
    ) { badges, conversations, unreadNotifications ->
        val unreadMessages = conversations.sumOf { it.unread }
        val nextBadges = badges.toMutableMap()
        if (unreadMessages > 0) nextBadges[MessagesDestination] = unreadMessages
        if (unreadNotifications > 0) nextBadges[MenuDestination] = unreadNotifications
        NavigationUiState(badges = nextBadges)
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(UI_STATE_SUBSCRIPTION_TIMEOUT_MILLIS),
            initialValue = NavigationUiState(),
        )

    private suspend fun refreshNotificationUnread() {
        val repository = notificationsRepository ?: return
        when (val result = repository.fetchPage(limit = 1, offset = 0)) {
            is AuthResult.Success -> unreadStore.setUnread(result.value.unread)
            is AuthResult.Failure -> Unit
        }
    }

    private fun onIncomingNotification(payload: JsonElement?) {
        val raw = payload?.toString() ?: return
        val notification = runCatching {
            AcinorevJson.instance.decodeFromString(NotificationDto.serializer(), raw)
        }.getOrNull()?.toDomain() ?: return
        unreadStore.onIncoming(notification.id, notification.isRead)
    }

    companion object {
        private const val UI_STATE_SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L
        private const val NotificationEventType = "notification"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                NavigationViewModel(
                    navigationRepository = application.container.navigationRepository,
                    messengerSession = application.container.messengerSession,
                    authRepository = application.container.authRepository,
                    notificationsRepository = application.container.notificationsRepository,
                    realtimeSocket = application.container.realtimeSocket,
                    unreadStore = application.container.notificationsUnreadStore,
                )
            }
        }
    }
}
