package ru.fet1sov.akinorev.feature.developers

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ru.fet1sov.akinorev.MainDispatcherRule
import ru.fet1sov.akinorev.data.developer.DeveloperRepository
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.CatalogGame
import ru.fet1sov.akinorev.model.DeveloperGamesPage
import ru.fet1sov.akinorev.model.DeveloperProfile

@OptIn(ExperimentalCoroutinesApi::class)
class DeveloperProfileViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val repository = FakeDeveloperRepository()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    @Test
    fun load_exposesDeveloperAndGames() = runTest(mainDispatcher) {
        repository.profileResult = { AuthResult.Success(developer()) }
        repository.gamesResult = { _, _, _ ->
            AuthResult.Success(
                DeveloperGamesPage(
                    games = listOf(game("game-1"), game("game-2")),
                    total = 5,
                ),
            )
        }

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Akinorev Studio", state.developer?.name)
        assertEquals(2, state.games.size)
        assertEquals(5, state.gamesCount)
        assertTrue(state.hasMore)
        assertNull(state.loadError)
        assertFalse(state.isBanned)
    }

    @Test
    fun loadMore_appendsUniqueGamesAndUpdatesPageOffset() = runTest(mainDispatcher) {
        repository.profileResult = { AuthResult.Success(developer()) }
        var call = 0
        repository.gamesResult = { _, _, offset ->
            call += 1
            if (offset == 0) {
                AuthResult.Success(
                    DeveloperGamesPage(
                        games = listOf(game("game-1")),
                        total = 2,
                    ),
                )
            } else {
                AuthResult.Success(
                    DeveloperGamesPage(
                        games = listOf(game("game-1"), game("game-2")),
                        total = 2,
                    ),
                )
            }
        }

        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.games.size)
        assertTrue(viewModel.uiState.value.hasMore)

        viewModel.loadMore()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("game-1", "game-2"), state.games.map { it.id })
        assertEquals(2, state.total)
        assertFalse(state.hasMore)
        assertEquals(2, call)
        assertEquals(1, repository.gameOffsets[1])
    }

    @Test
    fun banned_setsBannedState() = runTest(mainDispatcher) {
        repository.profileResult = { AuthResult.Failure(AuthError.Server("developer_banned", 423)) }
        repository.gamesResult = { _, _, _ -> AuthResult.Success(DeveloperGamesPage(emptyList(), 0)) }

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isBanned)
        assertNull(state.loadError)
        assertFalse(state.isLoading)
    }

    @Test
    fun notFound_setsNotFoundError() = runTest(mainDispatcher) {
        repository.profileResult = { AuthResult.Failure(AuthError.Server("developer_not_found", 404)) }
        repository.gamesResult = { _, _, _ -> AuthResult.Success(DeveloperGamesPage(emptyList(), 0)) }

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(DeveloperProfileError.NotFound, state.loadError)
        assertFalse(state.isBanned)
    }

    @Test
    fun networkError_setsUnavailableErrorAndRetryReloads() = runTest(mainDispatcher) {
        repository.profileResult = { AuthResult.Failure(AuthError.Network) }
        repository.gamesResult = { _, _, _ -> AuthResult.Success(DeveloperGamesPage(emptyList(), 0)) }

        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(DeveloperProfileError.Unavailable, viewModel.uiState.value.loadError)

        repository.profileResult = { AuthResult.Success(developer()) }
        repository.gamesResult = { _, _, _ ->
            AuthResult.Success(
                DeveloperGamesPage(
                    games = listOf(game("game-1")),
                    total = 1,
                ),
            )
        }
        viewModel.retry()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.loadError)
        assertEquals(1, state.games.size)
        assertEquals(2, repository.profileRequests.size)
        assertEquals(2, repository.gameRequests.size)
    }

    @Test
    fun gamesFailure_setsUnavailableError() = runTest(mainDispatcher) {
        repository.profileResult = { AuthResult.Success(developer()) }
        repository.gamesResult = { _, _, _ -> AuthResult.Failure(AuthError.Server("server_error", 500)) }

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(DeveloperProfileError.Unavailable, state.loadError)
        assertNull(state.developer)
    }

    private fun viewModel() = DeveloperProfileViewModel("developer-1", repository)

    private fun developer() = DeveloperProfile(
        id = "developer-1",
        name = "Akinorev Studio",
        handle = "acinorev",
        avatarPath = "/f/dev.png",
        website = "https://akinorev.su",
        createdAtMillis = 1_750_000_000_000L,
    )

    private fun game(id: String) = CatalogGame(
        id = id,
        title = "Game $id",
        description = "",
        bannerPath = "/f/banner.png",
        iconPath = "/f/icon.png",
        genreSlug = "arcade",
        genreTitle = "Arcade",
        developerId = "developer-1",
        developerName = "Akinorev Studio",
        developerAvatarPath = "",
        authorUsername = "fet1sov",
        platformSlugs = listOf("mobile"),
        publishedAtMillis = 1_750_000_000_000L,
    )

    private class FakeDeveloperRepository : DeveloperRepository {
        var profileResult: suspend (String) -> AuthResult<DeveloperProfile> = {
            AuthResult.Failure(AuthError.Network)
        }
        var gamesResult: suspend (String, Int, Int) -> AuthResult<DeveloperGamesPage> = { _, _, _ ->
            AuthResult.Failure(AuthError.Network)
        }
        val profileRequests = mutableListOf<String>()
        val gameRequests = mutableListOf<Triple<String, Int, Int>>()
        val gameOffsets: List<Int>
            get() = gameRequests.map { it.third }

        override suspend fun fetchDeveloper(id: String): AuthResult<DeveloperProfile> {
            profileRequests += id
            return profileResult(id)
        }

        override suspend fun fetchDeveloperGames(
            id: String,
            limit: Int,
            offset: Int,
        ): AuthResult<DeveloperGamesPage> {
            gameRequests += Triple(id, limit, offset)
            return gamesResult(id, limit, offset)
        }
    }
}
