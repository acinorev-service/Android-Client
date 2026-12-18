package ru.fet1sov.akinorev.testing

import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.social.SuggestedUsersRepository
import ru.fet1sov.akinorev.model.SuggestedUser

class FakeSuggestedUsersRepository : SuggestedUsersRepository {
    var result: AuthResult<List<SuggestedUser>> = AuthResult.Success(emptyList())
    val requests: MutableList<Int> = mutableListOf()

    override suspend fun fetchSuggestions(limit: Int): AuthResult<List<SuggestedUser>> {
        requests += limit
        return result
    }
}

fun fakeSuggestedUser(
    id: String = "user-2",
    username: String = "other",
    avatarPath: String = "",
    isSubscribed: Boolean = false,
    nameColor: String = "",
    nameAnimation: String = "",
    followersCount: Int = 0,
    mutualFollowers: Int = 0,
    chatConnected: Boolean = false,
): SuggestedUser = SuggestedUser(
    id = id,
    username = username,
    avatarPath = avatarPath,
    bio = "",
    isSubscribed = isSubscribed,
    nameColor = nameColor,
    nameAnimation = nameAnimation,
    followersCount = followersCount,
    mutualFollowers = mutualFollowers,
    chatConnected = chatConnected,
)
