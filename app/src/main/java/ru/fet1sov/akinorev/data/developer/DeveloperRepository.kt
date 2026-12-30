package ru.fet1sov.akinorev.data.developer

import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.DeveloperPage

interface DeveloperRepository {
    suspend fun fetchDeveloper(
        id: String,
        limit: Int = DeveloperGamesPageSize,
        offset: Int = 0,
    ): AuthResult<DeveloperPage>
}

const val DeveloperGamesPageSize = 24
