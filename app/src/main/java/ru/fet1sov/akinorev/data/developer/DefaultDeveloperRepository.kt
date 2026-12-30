package ru.fet1sov.akinorev.data.developer

import ru.fet1sov.akinorev.data.catalog.toDomain
import ru.fet1sov.akinorev.data.library.parseOptionalTimestamp
import ru.fet1sov.akinorev.data.remote.AcinorevApi
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.CatalogGameDto
import ru.fet1sov.akinorev.data.remote.dto.DeveloperProfileDto
import ru.fet1sov.akinorev.model.CatalogGame
import ru.fet1sov.akinorev.model.DeveloperGamesPage
import ru.fet1sov.akinorev.model.DeveloperProfile
import ru.fet1sov.akinorev.model.PlatformMobile

class DefaultDeveloperRepository(
    private val api: AcinorevApi,
    private val client: ApiClient,
) : DeveloperRepository {
    override suspend fun fetchDeveloper(id: String): AuthResult<DeveloperProfile> {
        if (id.isBlank()) {
            return AuthResult.Failure(AuthError.Server(DeveloperNotFoundCode, 404))
        }

        return when (val result = client.execute { api.getDeveloper(id, limit = 1, offset = 0) }) {
            is AuthResult.Success -> {
                val payload = result.value.developer
                val developer = payload?.toDomain()
                if (payload == null || developer == null) {
                    AuthResult.Failure(AuthError.Server(DeveloperNotFoundCode, 404))
                } else {
                    AuthResult.Success(developer)
                }
            }

            is AuthResult.Failure -> result
        }
    }

    override suspend fun fetchDeveloperGames(
        id: String,
        limit: Int,
        offset: Int,
    ): AuthResult<DeveloperGamesPage> {
        if (id.isBlank()) {
            return AuthResult.Failure(AuthError.Server(DeveloperNotFoundCode, 404))
        }

        return when (
            val result = client.execute {
                api.getDeveloperGames(
                    developerId = id,
                    platform = PlatformMobile,
                    limit = limit,
                    offset = offset,
                )
            }
        ) {
            is AuthResult.Success -> {
                val games = result.value.games
                    .mapNotNull(CatalogGameDto::toDomain)
                    .filter(CatalogGame::supportsMobile)
                AuthResult.Success(
                    DeveloperGamesPage(
                        games = games,
                        total = result.value.total.takeIf { it > 0 } ?: games.size,
                    ),
                )
            }

            is AuthResult.Failure -> result
        }
    }

    private companion object {
        const val DeveloperNotFoundCode = "developer_not_found"
    }
}

private fun DeveloperProfileDto.toDomain(): DeveloperProfile? {
    val id = id.takeIf { it.isNotBlank() } ?: return null

    return DeveloperProfile(
        id = id,
        name = name,
        handle = handle,
        avatarPath = avatar.orEmpty(),
        website = website.orEmpty(),
        createdAtMillis = parseOptionalTimestamp(createdAt),
    )
}
