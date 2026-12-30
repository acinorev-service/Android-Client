package ru.fet1sov.akinorev.data.developer

import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.DeveloperGamesPage
import ru.fet1sov.akinorev.model.DeveloperProfile

interface DeveloperRepository {
    suspend fun fetchDeveloper(id: String): AuthResult<DeveloperProfile>

    suspend fun fetchDeveloperGames(
        id: String,
        limit: Int = DeveloperGamesPageSize,
        offset: Int = 0,
    ): AuthResult<DeveloperGamesPage>
}

const val DeveloperGamesPageSize = 24
