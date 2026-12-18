package ru.fet1sov.akinorev.data.social

import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.SuggestedUser

interface SuggestedUsersRepository {
    suspend fun fetchSuggestions(limit: Int): AuthResult<List<SuggestedUser>>
}
