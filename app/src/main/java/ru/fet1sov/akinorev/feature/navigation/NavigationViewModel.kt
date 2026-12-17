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
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.messages.MessengerSession
import ru.fet1sov.akinorev.data.navigation.NavigationRepository
import ru.fet1sov.akinorev.model.MessagesDestination

class NavigationViewModel(
    navigationRepository: NavigationRepository,
    messengerSession: MessengerSession,
) : ViewModel() {
    init {
        messengerSession.start()
    }

    val uiState: StateFlow<NavigationUiState> = combine(
        navigationRepository.observeBadges(),
        messengerSession.conversations,
    ) { badges, conversations ->
        val unread = conversations.sumOf { it.unread }
        NavigationUiState(
            badges = if (unread > 0) badges + (MessagesDestination to unread) else badges,
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(UI_STATE_SUBSCRIPTION_TIMEOUT_MILLIS),
            initialValue = NavigationUiState(),
        )

    companion object {
        private const val UI_STATE_SUBSCRIPTION_TIMEOUT_MILLIS = 5_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                NavigationViewModel(
                    navigationRepository = application.container.navigationRepository,
                    messengerSession = application.container.messengerSession,
                )
            }
        }
    }
}
