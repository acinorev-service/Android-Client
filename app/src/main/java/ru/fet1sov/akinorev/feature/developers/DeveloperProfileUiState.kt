package ru.fet1sov.akinorev.feature.developers

import ru.fet1sov.akinorev.model.CatalogGame
import ru.fet1sov.akinorev.model.DeveloperProfile

enum class DeveloperProfileError {
    NotFound,
    Unavailable,
}

data class DeveloperProfileUiState(
    val developerId: String,
    val isLoading: Boolean = true,
    val developer: DeveloperProfile? = null,
    val games: List<CatalogGame> = emptyList(),
    val total: Int = 0,
    val isBanned: Boolean = false,
    val loadError: DeveloperProfileError? = null,
    val isLoadingMore: Boolean = false,
) {
    val gamesCount: Int
        get() = total.takeIf { it > 0 } ?: games.size

    val hasMore: Boolean
        get() = developer != null && !isLoadingMore && games.size < total
}
