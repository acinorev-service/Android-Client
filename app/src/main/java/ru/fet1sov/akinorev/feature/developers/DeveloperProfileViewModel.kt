package ru.fet1sov.akinorev.feature.developers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.developer.DeveloperGamesPageSize
import ru.fet1sov.akinorev.data.developer.DeveloperRepository
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult

class DeveloperProfileViewModel(
    private val developerId: String,
    private val developerRepository: DeveloperRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(DeveloperProfileUiState(developerId = developerId))
    val uiState: StateFlow<DeveloperProfileUiState> = mutableUiState.asStateFlow()

    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null

    init {
        load()
    }

    fun retry() {
        if (mutableUiState.value.isLoading) return
        load()
    }

    fun loadMore() {
        val state = mutableUiState.value
        if (!state.hasMore || state.developer == null) return

        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            mutableUiState.update { it.copy(isLoadingMore = true) }
            val offset = mutableUiState.value.games.size
            when (
                val result = developerRepository.fetchDeveloperGames(
                    id = developerId,
                    limit = DeveloperGamesPageSize,
                    offset = offset,
                )
            ) {
                is AuthResult.Success -> {
                    val page = result.value
                    mutableUiState.update { current ->
                        val known = current.games.mapTo(HashSet()) { it.id }
                        val fresh = page.games.filter { it.id !in known }
                        current.copy(
                            games = current.games + fresh,
                            total = maxOf(page.total, current.games.size + fresh.size),
                            isLoadingMore = false,
                        )
                    }
                }

                is AuthResult.Failure -> mutableUiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    private fun load() {
        loadJob?.cancel()
        loadMoreJob?.cancel()
        mutableUiState.value = DeveloperProfileUiState(
            developerId = developerId,
            isLoading = true,
        )

        loadJob = viewModelScope.launch {
            coroutineScope {
                val profileDeferred = async { developerRepository.fetchDeveloper(developerId) }
                val gamesDeferred = async {
                    developerRepository.fetchDeveloperGames(
                        id = developerId,
                        limit = DeveloperGamesPageSize,
                        offset = 0,
                    )
                }

                when (val profileResult = profileDeferred.await()) {
                    is AuthResult.Success -> {
                        when (val gamesResult = gamesDeferred.await()) {
                            is AuthResult.Success -> {
                                val page = gamesResult.value
                                mutableUiState.update {
                                    it.copy(
                                        isLoading = false,
                                        developer = profileResult.value,
                                        games = page.games,
                                        total = page.total,
                                        isBanned = false,
                                        loadError = null,
                                    )
                                }
                            }

                            is AuthResult.Failure -> {
                                val error = gamesResult.error
                                mutableUiState.update {
                                    it.copy(
                                        isLoading = false,
                                        loadError = error.toDeveloperProfileError(),
                                    )
                                }
                            }
                        }
                    }

                    is AuthResult.Failure -> {
                        gamesDeferred.cancel()
                        val error = profileResult.error
                        val banned = error.isDeveloperBanned()
                        mutableUiState.update {
                            it.copy(
                                isLoading = false,
                                isBanned = banned,
                                loadError = if (banned) {
                                    null
                                } else {
                                    error.toDeveloperProfileError()
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onCleared() {
        loadJob?.cancel()
        loadMoreJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun factory(developerId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application =
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                DeveloperProfileViewModel(
                    developerId = developerId,
                    developerRepository = application.container.developerRepository,
                )
            }
        }
    }
}

private fun AuthError.isDeveloperBanned(): Boolean =
    this is AuthError.Server && (status == 423 || code == DeveloperBannedCode)

private fun AuthError.toDeveloperProfileError(): DeveloperProfileError = when {
    this is AuthError.Server && (status == 404 || code == DeveloperNotFoundCode) ->
        DeveloperProfileError.NotFound

    else -> DeveloperProfileError.Unavailable
}

private const val DeveloperBannedCode = "developer_banned"
private const val DeveloperNotFoundCode = "developer_not_found"
