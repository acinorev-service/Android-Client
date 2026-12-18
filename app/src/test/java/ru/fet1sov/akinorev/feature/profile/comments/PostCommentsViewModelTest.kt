package ru.fet1sov.akinorev.feature.profile.comments

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ru.fet1sov.akinorev.MainDispatcherRule
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.community.ImageUploadResult
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.feature.profile.ComposerImageUi
import ru.fet1sov.akinorev.feature.profile.PostActionError
import ru.fet1sov.akinorev.model.CommunityImage
import ru.fet1sov.akinorev.model.PostComment
import ru.fet1sov.akinorev.model.PostCommentsPage
import ru.fet1sov.akinorev.testing.FakeAuthRepository
import ru.fet1sov.akinorev.testing.FakeCommunityRepository
import ru.fet1sov.akinorev.testing.FakeEmojisRepository
import ru.fet1sov.akinorev.testing.authorizedSession
import ru.fet1sov.akinorev.testing.authorizedUser
import ru.fet1sov.akinorev.testing.fakePostAuthor

@OptIn(ExperimentalCoroutinesApi::class)
class PostCommentsViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val community = FakeCommunityRepository()
    private val auth = FakeAuthRepository(authorizedSession(authorizedUser()))
    private val emojis = FakeEmojisRepository()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    private fun viewModel() = PostCommentsViewModel(
        username = "fet1sov",
        postId = "post-1",
        communityRepository = community,
        authRepository = auth,
        emojisRepository = emojis,
    )

    @Test
    fun submit_uploadsAttachedImageAndSendsParentId() = runTest(mainDispatcher) {
        community.commentsResult = AuthResult.Success(PostCommentsPage(emptyList(), 0, 0, false))
        community.createCommentResult = AuthResult.Success(fakePostComment("comment-new"))
        community.imageUploadResult = ImageUploadResult.Success(
            CommunityImage(url = "https://cdn.example/f/uploaded.jpg", mime = "image/jpeg", size = 12),
        )
        val viewModel = viewModel()
        val events = mutableListOf<PostCommentsEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.events.collect { events += it }
        }
        advanceUntilIdle()

        viewModel.submit(
            content = "  Ответ  ",
            parentId = "comment-parent",
            images = listOf(ComposerImageUi(id = "img-1", uri = "content://photo")),
        )
        advanceUntilIdle()

        assertEquals(1, community.createCommentCalls)
        assertEquals("Ответ", community.lastCreateCommentContent)
        assertEquals("comment-parent", community.lastCreateCommentParentId)
        assertEquals(1, community.lastCreateCommentImages.size)
        assertEquals("https://cdn.example/f/uploaded.jpg", community.lastCreateCommentImages.single().url)
        assertEquals(PostCommentsEvent.Submitted("comment-parent"), events.single())
    }

    @Test
    fun updateComment_keepsExistingImageUrlAndUploadsNewImage() = runTest(mainDispatcher) {
        val existing = fakePostComment("comment-1")
        community.commentsResult = AuthResult.Success(PostCommentsPage(listOf(existing), 1, 1, false))
        community.updateCommentResult = AuthResult.Success(existing.copy(content = "Новый текст"))
        community.imageUploadResult = ImageUploadResult.Success(
            CommunityImage(url = "https://cdn.example/f/new.jpg", mime = "image/jpeg", size = 15),
        )
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.updateComment(
            commentId = "comment-1",
            content = "Новый текст",
            images = listOf(
                ComposerImageUi(
                    id = "existing-0",
                    url = "https://cdn.example/f/existing.jpg",
                    mime = "image/jpeg",
                ),
                ComposerImageUi(id = "new-1", uri = "content://new"),
            ),
        )
        advanceUntilIdle()

        assertEquals(1, community.updateCommentCalls)
        assertEquals("Новый текст", community.lastUpdateCommentContent)
        assertEquals(2, community.lastUpdateCommentImages.size)
        assertEquals("https://cdn.example/f/existing.jpg", community.lastUpdateCommentImages[0].url)
        assertEquals("https://cdn.example/f/new.jpg", community.lastUpdateCommentImages[1].url)
        assertEquals("Новый текст", viewModel.uiState.value.comments.single().content)
    }

    @Test
    fun submit_mapsImageUploadFailure() = runTest(mainDispatcher) {
        community.commentsResult = AuthResult.Success(PostCommentsPage(emptyList(), 0, 0, false))
        community.imageUploadResult = ImageUploadResult.TooLarge
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.submit(
            content = "Комментарий",
            images = listOf(ComposerImageUi(id = "img-1", uri = "content://photo")),
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isSubmitting)
        assertEquals(PostActionError.ImageTooLarge, state.submitError)
        assertEquals(0, community.createCommentCalls)
    }

    @Test
    fun submit_withoutAuthReportsUnauthorized() = runTest(mainDispatcher) {
        community.commentsResult = AuthResult.Success(PostCommentsPage(emptyList(), 0, 0, false))
        val viewModel = PostCommentsViewModel(
            username = "fet1sov",
            postId = "post-1",
            communityRepository = community,
            authRepository = FakeAuthRepository(SessionState.Guest),
            emojisRepository = emojis,
        )
        advanceUntilIdle()

        viewModel.submit("Комментарий")
        advanceUntilIdle()

        assertEquals(PostActionError.Unauthorized, viewModel.uiState.value.submitError)
        assertEquals(0, community.createCommentCalls)
    }
}

private fun fakePostComment(
    id: String = "comment-1",
    content: String = "Комментарий",
): PostComment = PostComment(
    id = id,
    postId = "post-1",
    parentId = null,
    depth = 0,
    content = content,
    author = fakePostAuthor(),
    canDelete = true,
    canEdit = true,
    isEdited = false,
    likesCount = 0,
    likedByMe = false,
    createdAtMillis = 1_760_000_000_000,
    updatedAtMillis = null,
    children = emptyList(),
)
