package ru.fet1sov.akinorev.feature.posts

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ru.fet1sov.akinorev.MainDispatcherRule
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.feature.profile.PostActionError
import ru.fet1sov.akinorev.testing.FakeAuthRepository
import ru.fet1sov.akinorev.testing.FakeCommunityRepository
import ru.fet1sov.akinorev.testing.authorizedSession
import ru.fet1sov.akinorev.testing.authorizedUser
import ru.fet1sov.akinorev.testing.fakeCommunityPost

@OptIn(ExperimentalCoroutinesApi::class)
class CreatePostViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val community = FakeCommunityRepository()
    private val auth = FakeAuthRepository(authorizedSession(authorizedUser()))
    private val nowMillis = 1_800_000_000_000L

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    private fun viewModel() = CreatePostViewModel(
        communityRepository = community,
        authRepository = auth,
        languageTagProvider = { "ru" },
        nowMillisProvider = { nowMillis },
    )

    @Test
    fun publish_createsImmediatePostWithLocalizedContent() = runTest(mainDispatcher) {
        val created = fakeCommunityPost()
        community.createPostResult = AuthResult.Success(created)
        val viewModel = viewModel()
        val events = mutableListOf<CreatePostEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events += it }
        }

        viewModel.open()
        viewModel.onTextChange("ru", "Привет")
        viewModel.onTextChange("en", "Hello")
        viewModel.publish()
        advanceUntilIdle()

        assertEquals(1, community.createPostCalls)
        assertEquals(mapOf("ru" to "Привет", "en" to "Hello"), community.lastCreatePostContent)
        assertNull(community.lastCreatePostScheduledAt)
        assertFalse(viewModel.uiState.value.isOpen)
        assertEquals(created, (events.single() as CreatePostEvent.Published).post)
        assertNull((events.single() as CreatePostEvent.Published).scheduledAtMillis)
    }

    @Test
    fun publish_passesScheduledAtWhenScheduled() = runTest(mainDispatcher) {
        community.createPostResult = AuthResult.Success(fakeCommunityPost())
        val scheduledAt = nowMillis + 3_600_000L
        val viewModel = viewModel()

        viewModel.open()
        viewModel.onTextChange("ru", "Запланированный пост")
        viewModel.openSchedulePicker()
        assertTrue(viewModel.uiState.value.isSchedulePickerOpen)
        viewModel.applySchedule(scheduledAt)
        viewModel.publish()
        advanceUntilIdle()

        assertEquals("2027-01-15T09:00:00Z", community.lastCreatePostScheduledAt)
        assertEquals(1, community.createPostCalls)
    }

    @Test
    fun applySchedule_rejectsPastDate() = runTest(mainDispatcher) {
        val viewModel = viewModel()
        viewModel.open()
        viewModel.onTextChange("ru", "Пост")

        viewModel.applySchedule(nowMillis - 10_000L)

        val state = viewModel.uiState.value
        assertNull(state.scheduledAtMillis)
        assertEquals(PostActionError.InvalidSchedule, state.error)
        assertEquals(0, community.createPostCalls)
    }

    @Test
    fun publish_requiresContent() = runTest(mainDispatcher) {
        val viewModel = viewModel()
        viewModel.open()

        viewModel.publish()
        advanceUntilIdle()

        assertEquals(PostActionError.BadRequest, viewModel.uiState.value.error)
        assertEquals(0, community.createPostCalls)
    }

    @Test
    fun publish_mapsScheduledBadRequestToInvalidSchedule() = runTest(mainDispatcher) {
        community.createPostResult = AuthResult.Failure(AuthError.Server("bad_request", 400))
        val viewModel = viewModel()
        viewModel.open()
        viewModel.onTextChange("ru", "Пост")
        viewModel.applySchedule(nowMillis + 3_600_000L)

        viewModel.publish()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isPublishing)
        assertEquals(PostActionError.InvalidSchedule, state.error)
        assertTrue(state.isOpen)
    }
}
