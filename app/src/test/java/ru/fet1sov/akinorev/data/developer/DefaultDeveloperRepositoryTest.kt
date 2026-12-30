package ru.fet1sov.akinorev.data.developer

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.fet1sov.akinorev.data.auth.SessionManager
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.DeveloperPayloadDto
import ru.fet1sov.akinorev.testing.ApiFixtures
import ru.fet1sov.akinorev.testing.FakeAcinorevApi
import ru.fet1sov.akinorev.testing.InMemorySessionStorage

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultDeveloperRepositoryTest {
    private val api = FakeAcinorevApi()
    private val repository = DefaultDeveloperRepository(
        api = api,
        client = ApiClient(api, SessionManager(InMemorySessionStorage())),
    )

    @Test
    fun fetchDeveloper_mapsProfile() = runTest {
        var capturedId = ""
        var capturedLimit = 0
        var capturedOffset = -1
        api.onGetDeveloper = { id, limit, offset ->
            capturedId = id
            capturedLimit = limit
            capturedOffset = offset
            ApiFixtures.success(ApiFixtures.developerPayload(total = 5))
        }

        val result = repository.fetchDeveloper("developer-1")

        assertTrue(result is AuthResult.Success)
        val developer = (result as AuthResult.Success).value
        assertEquals("developer-1", developer.id)
        assertEquals("Akinorev Studio", developer.name)
        assertEquals("acinorev", developer.handle)
        assertEquals("http://localhost:8090/f/dev.png", developer.avatarPath)
        assertEquals("https://akinorev.su", developer.website)
        assertNotNull(developer.createdAtMillis)
        assertEquals("developer-1", capturedId)
        assertEquals(1, capturedLimit)
        assertEquals(0, capturedOffset)
    }

    @Test
    fun fetchDeveloper_missingPayload_isNotFound() = runTest {
        api.onGetDeveloper = { _, _, _ ->
            ApiFixtures.success(DeveloperPayloadDto(developer = null))
        }

        val result = repository.fetchDeveloper("developer-1")

        assertTrue(result is AuthResult.Failure)
        val error = (result as AuthResult.Failure).error
        assertTrue(error is AuthError.Server)
        assertEquals(404, (error as AuthError.Server).status)
        assertEquals("developer_not_found", error.code)
    }

    @Test
    fun fetchDeveloper_banned_isPropagated() = runTest {
        api.onGetDeveloper = { _, _, _ -> ApiFixtures.error(423, "developer_banned") }

        val result = repository.fetchDeveloper("developer-1")

        assertTrue(result is AuthResult.Failure)
        val error = (result as AuthResult.Failure).error
        assertTrue(error is AuthError.Server)
        assertEquals(423, (error as AuthError.Server).status)
        assertEquals("developer_banned", error.code)
    }

    @Test
    fun fetchDeveloper_networkError_isPropagated() = runTest {
        api.onGetDeveloper = { _, _, _ -> throw java.io.IOException("offline") }

        val result = repository.fetchDeveloper("developer-1")

        assertTrue(result is AuthResult.Failure)
        assertEquals(AuthError.Network, (result as AuthResult.Failure).error)
    }

    @Test
    fun fetchDeveloperGames_requestsMobilePlatformAndFiltersGames() = runTest {
        var capturedId = ""
        var capturedPlatform = ""
        var capturedLimit = 0
        var capturedOffset = -1
        api.onGetDeveloperGames = { id, platform, limit, offset ->
            capturedId = id
            capturedPlatform = platform
            capturedLimit = limit
            capturedOffset = offset
            ApiFixtures.success(
                ApiFixtures.catalogPayload(
                    games = listOf(
                        ApiFixtures.catalogGame(id = "mobile-game", platforms = listOf("mobile")),
                        ApiFixtures.catalogGame(id = "pc-game", platforms = listOf("pc")),
                    ),
                    total = 3,
                ),
            )
        }

        val result = repository.fetchDeveloperGames(
            id = "developer-42",
            limit = 12,
            offset = 24,
        )

        assertTrue(result is AuthResult.Success)
        val page = (result as AuthResult.Success).value
        assertEquals("developer-42", capturedId)
        assertEquals("mobile", capturedPlatform)
        assertEquals(12, capturedLimit)
        assertEquals(24, capturedOffset)
        assertEquals(listOf("mobile-game"), page.games.map { it.id })
        assertEquals(3, page.total)
    }

    @Test
    fun fetchDeveloperGames_failureIsPropagated() = runTest {
        api.onGetDeveloperGames = { _, _, _, _ -> ApiFixtures.error(500, "server_error") }

        val result = repository.fetchDeveloperGames("developer-1")

        assertTrue(result is AuthResult.Failure)
    }
}
