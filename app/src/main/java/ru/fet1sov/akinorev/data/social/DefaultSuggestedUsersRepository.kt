package ru.fet1sov.akinorev.data.social

import ru.fet1sov.akinorev.data.remote.AcinorevApi
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.SuggestedUserDto
import ru.fet1sov.akinorev.model.SuggestedUser

class DefaultSuggestedUsersRepository(
    private val api: AcinorevApi,
    private val client: ApiClient,
) : SuggestedUsersRepository {
    override suspend fun fetchSuggestions(limit: Int): AuthResult<List<SuggestedUser>> =
        when (val result = client.execute { api.getSuggestedUsers(limit) }) {
            is AuthResult.Success -> AuthResult.Success(
                result.value.users.mapNotNull(SuggestedUserDto::toDomain),
            )

            is AuthResult.Failure -> result
        }
}

internal fun SuggestedUserDto.toDomain(): SuggestedUser? {
    val id = id.takeIf { it.isNotBlank() } ?: return null
    val username = username.takeIf { it.isNotBlank() } ?: return null

    return SuggestedUser(
        id = id,
        username = username,
        avatarPath = avatar.orEmpty(),
        bio = bio,
        isSubscribed = isSubscribed,
        nameColor = nameColor.orEmpty(),
        nameAnimation = nameAnimation.orEmpty(),
        followersCount = followersCount.coerceAtLeast(0),
        mutualFollowers = mutualFollowers.coerceAtLeast(0),
        chatConnected = chatConnected,
    )
}
