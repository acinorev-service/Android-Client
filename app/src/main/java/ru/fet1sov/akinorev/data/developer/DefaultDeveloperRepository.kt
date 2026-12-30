package ru.fet1sov.akinorev.data.developer

import ru.fet1sov.akinorev.data.catalog.toDomain
import ru.fet1sov.akinorev.data.library.parseOptionalTimestamp
import ru.fet1sov.akinorev.data.remote.AcinorevApi
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.CatalogGameDto
import ru.fet1sov.akinorev.data.remote.dto.DeveloperProfileDto
import ru.fet1sov.akinorev.model.DeveloperPage
import ru.fet1sov.akinorev.model.DeveloperProfile

class DefaultDeveloperRepository(
    private val api: AcinorevApi,
    private val client: ApiClient,
) : DeveloperRepository {
    override suspend fun fetchDeveloper(
        id: String,
        limit: Int,
        offset: Int,
    ): AuthResult<DeveloperPage> {
        if (id.isBlank()) {
            return AuthResult.Failure(AuthError.Server(DeveloperNotFoundCode, 404))
        }

        return when (val result = client.execute { api.getDeveloper(id, limit, offset) }) {
            is AuthResult.Success -> {
                val payload = result.value.developer
                val developer = payload?.toDomain()
                if (payload == null || developer == null) {
                    AuthResult.Failure(AuthError.Server(DeveloperNotFoundCode, 404))
                } else {
                    val games = payload.games.mapNotNull(CatalogGameDto::toDomain)
                    AuthResult.Success(
                        DeveloperPage(
                            developer = developer,
                            games = games,
                            total = payload.total.takeIf { it > 0 } ?: games.size,
                        ),
                    )
                }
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
