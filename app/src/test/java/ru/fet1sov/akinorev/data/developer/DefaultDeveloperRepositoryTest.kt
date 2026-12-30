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
    fun fetchDeveloper_mapsProfileAndGames() = runTest {
        api.onGetDeveloper = { _, _, _ ->
            ApiFixtures.success(ApiFixtures.developerPayload(total = 5))
        }

        val result = repository.fetchDeveloper("developer-1", limit = 24, offset = 0)

        assertTrue(result is AuthResult.Success)
        val page = (result as AuthResult.Success).value
        assertEquals("developer-1", page.developer.id)
        assertEquals("Akinorev Studio", page.developer.name)
        assertEquals("acinorev", page.developer.handle)
        assertEquals("http://localhost:8090/f/dev.png", page.developer.avatarPath)
        assertEquals("https://akinorev.su", page.developer.website)
        assertNotNull(page.developer.createdAtMillis)
        assertEquals(5, page.total)
        assertEquals("Neon Runner", page.games.single().title)
    }

    @Test
    fun fetchDeveloper_requestsPageParameters() = runTest {
        var capturedId = ""
        var capturedLimit = 0
        var capturedOffset = 0
        api.onGetDeveloper = { id, limit, offset ->
            capturedId = id
            capturedLimit = limit
            capturedOffset = offset
            ApiFixtures.success(ApiFixtures.developerPayload())
        }

        repository.fetchDeveloper("developer-42", limit = 12, offset = 24)

        assertEquals("developer-42", capturedId)
        assertEquals(12, capturedLimit)
        assertEquals(24, capturedOffset)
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
}
