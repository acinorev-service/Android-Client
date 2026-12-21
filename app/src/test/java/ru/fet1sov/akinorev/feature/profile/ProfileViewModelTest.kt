package ru.fet1sov.akinorev.feature.profile

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ru.fet1sov.akinorev.MainDispatcherRule
import ru.fet1sov.akinorev.data.community.PostsPageSize
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.ConversationBlockState
import ru.fet1sov.akinorev.model.ConversationKind
import ru.fet1sov.akinorev.model.ConversationStatus
import ru.fet1sov.akinorev.model.FollowResult
import ru.fet1sov.akinorev.model.PostLikeResult
import ru.fet1sov.akinorev.model.PostsPage
import ru.fet1sov.akinorev.model.ProfileRelation
import ru.fet1sov.akinorev.testing.FakeAuthRepository
import ru.fet1sov.akinorev.testing.FakeCommunityRepository
import ru.fet1sov.akinorev.testing.FakeEmojisRepository
import ru.fet1sov.akinorev.testing.FakeMessengerSession
import ru.fet1sov.akinorev.testing.FakeRealtimeSocket
import ru.fet1sov.akinorev.testing.authorizedSession
import ru.fet1sov.akinorev.testing.authorizedUser
import ru.fet1sov.akinorev.testing.fakeCommunityPost
import ru.fet1sov.akinorev.testing.fakeCommunityProfile

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val community = FakeCommunityRepository()
    private val auth = FakeAuthRepository(authorizedSession(authorizedUser()))
    private val emojis = FakeEmojisRepository()
    private val realtime = FakeRealtimeSocket()
    private val messenger = FakeMessengerSession()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    private fun viewModel(username: String = "fet1sov") = ProfileViewModel(
        initialUsername = username,
        communityRepository = community,
        authRepository = auth,
        emojisRepository = emojis,
        realtimeSocket = realtime,
        messengerSession = messenger,
        languageTagProvider = { "ru" },
    )

    private fun conversation(
        id: String = "chat-1",
        peer: String = "other",
        status: ConversationStatus = ConversationStatus.Pending,
        incoming: Boolean = false,
    ) = Conversation(
        id = id,
        peerUserId = "u-$peer",
        peerUsername = peer,
        peerAvatar = "",
        peerDhPubKey = "",
        peerLastSeenMillis = null,
        peerLastSeenDevice = "",
        peerIsSubscribed = false,
        peerNameColor = "",
        peerNameAnimation = "",
        status = status,
        lastAtMillis = 1_000L,
        unread = 0,
        requesterId = "u-1",
        isIncoming = incoming,
        blockState = ConversationBlockState.None,
        kind = ConversationKind.Dm,
    )

    @Test
    fun load_populatesSelfProfileAndPosts() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(fakeCommunityProfile(followersCount = 3))
        community.postsResults[0] = AuthResult.Success(
            PostsPage(posts = listOf(fakeCommunityPost()), hasMore = false),
        )
        community.viewResult = AuthResult.Success(1)

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("fet1sov", state.profile?.username)
        assertEquals(1, state.posts.size)
        assertTrue(state.isSelf)
        assertEquals(3, state.profile?.followersCount)
        assertFalse(state.isLoading)
        assertFalse(state.isPostsLoading)
        assertEquals(0, community.relationRequests)
    }

    @Test
    fun load_bannedProfileShowsBannedState() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Failure(AuthError.Server("user_banned", 423))

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isBanned)
        assertEquals(ProfileLoadError.Banned, state.loadError)
        assertFalse(state.isLoading)
    }

    @Test
    fun follow_updatesRelationAndFollowers() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(
            fakeCommunityProfile(id = "user-2", username = "other", followersCount = 2),
        )
        community.relationResult = AuthResult.Success(
            ProfileRelation(isSelf = false, isFollowing = false, isBlocked = false, blockedMe = false),
        )
        community.followingResult = AuthResult.Success(FollowResult(isFollowing = true, followersCount = 7))

        val viewModel = viewModel("other")
        advanceUntilIdle()

        viewModel.toggleFollow()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.relation?.isFollowing == true)
        assertEquals(7, state.profile?.followersCount)
        assertEquals(1, community.followingRequests)
    }

    @Test
    fun loadMore_requestsTenPostChunks() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(
            fakeCommunityProfile(id = "user-2", username = "other"),
        )
        community.postsResults[0] = AuthResult.Success(
            PostsPage(
                posts = (0 until 10).map { index -> fakeCommunityPost(id = "post-$index") },
                hasMore = true,
            ),
        )
        community.postsResults[10] = AuthResult.Success(
            PostsPage(
                posts = (10 until 20).map { index -> fakeCommunityPost(id = "post-$index") },
                hasMore = false,
            ),
        )

        val viewModel = viewModel("other")
        advanceUntilIdle()

        assertEquals(10, viewModel.uiState.value.posts.size)

        viewModel.loadMorePosts()
        advanceUntilIdle()

        assertEquals(20, viewModel.uiState.value.posts.size)
        assertEquals(listOf(PostsPageSize to 0, PostsPageSize to 10), community.postsRequests)
    }

    @Test
    fun loadMore_appendsNextPage() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(
            fakeCommunityProfile(id = "user-2", username = "other"),
        )
        community.postsResults[0] = AuthResult.Success(
            PostsPage(posts = listOf(fakeCommunityPost(id = "post-1")), hasMore = true),
        )
        community.postsResults[1] = AuthResult.Success(
            PostsPage(posts = listOf(fakeCommunityPost(id = "post-2")), hasMore = false),
        )

        val viewModel = viewModel("other")
        advanceUntilIdle()

        viewModel.loadMorePosts()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("post-1", "post-2"), state.posts.map { it.id })
        assertFalse(state.hasMorePosts)
        assertTrue(community.postsRequests.contains(PostsPageSize to 1))
    }

    @Test
    fun toggleLike_updatesTargetCounts() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(
            fakeCommunityProfile(id = "user-2", username = "other"),
        )
        community.postsResults[0] = AuthResult.Success(
            PostsPage(posts = listOf(fakeCommunityPost(likesCount = 1)), hasMore = false),
        )
        community.likeResult = AuthResult.Success(
            PostLikeResult(postId = "post-1", likesCount = 2, likedByMe = true),
        )

        val viewModel = viewModel("other")
        advanceUntilIdle()

        viewModel.togglePostLike("post-1")
        advanceUntilIdle()

        val target = viewModel.uiState.value.posts.first().target
        assertEquals(2, target.likesCount)
        assertTrue(target.likedByMe)
        assertEquals(true, community.lastLike)
    }

    @Test
    fun saveProfile_rejectsShortUsername() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(fakeCommunityProfile())

        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.startEditingProfile()
        viewModel.onEditUsernameChange("ab")
        viewModel.saveProfile()
        advanceUntilIdle()

        assertEquals(ProfileEditError.UsernameTooShort, viewModel.uiState.value.editing.error)
        assertEquals(0, auth.updateProfileCalls)
    }

    @Test
    fun saveProfile_updatesBioAndRefreshesProfile() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(fakeCommunityProfile(bio = "hello"))

        val viewModel = viewModel()
        advanceUntilIdle()

        community.profileResult = AuthResult.Success(fakeCommunityProfile(bio = "new bio"))

        viewModel.startEditingProfile()
        viewModel.onEditBioChange("new bio")
        viewModel.saveProfile()
        advanceUntilIdle()

        assertEquals(1, auth.updateProfileCalls)
        assertEquals("new bio", auth.lastUpdateBio)
        assertEquals("new bio", viewModel.uiState.value.profile?.bio)
        assertFalse(viewModel.uiState.value.editing.isActive)
    }

    @Test
    fun saveProfile_sendsNormalizedLinks() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(fakeCommunityProfile(links = emptyList()))

        val viewModel = viewModel()
        advanceUntilIdle()

        community.profileResult = AuthResult.Success(
            fakeCommunityProfile(links = listOf("https://example.com", "https://github.com/fet1sov")),
        )

        viewModel.startEditingProfile()
        viewModel.onEditLinkChange(0, "example.com")
        viewModel.addEditLink()
        viewModel.onEditLinkChange(1, "https://github.com/fet1sov")
        viewModel.saveProfile()
        advanceUntilIdle()

        assertEquals(1, auth.updateProfileCalls)
        assertEquals(
            listOf("https://example.com", "https://github.com/fet1sov"),
            auth.lastUpdateLinks,
        )
        assertEquals(
            listOf("https://example.com", "https://github.com/fet1sov"),
            viewModel.uiState.value.profile?.links,
        )
    }

    @Test
    fun saveProfile_rejectsInvalidLink() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(fakeCommunityProfile())

        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.startEditingProfile()
        viewModel.onEditLinkChange(0, "not a link")
        viewModel.saveProfile()
        advanceUntilIdle()

        assertEquals(ProfileEditError.InvalidLink, viewModel.uiState.value.editing.error)
        assertEquals(0, auth.updateProfileCalls)
    }

    @Test
    fun removeEditLink_keepsSingleEmptyField() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(
            fakeCommunityProfile(links = listOf("https://example.com", "https://github.com/fet1sov")),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.startEditingProfile()
        assertEquals(2, viewModel.uiState.value.editing.links.size)

        viewModel.removeEditLink(0)
        assertEquals(listOf("https://github.com/fet1sov"), viewModel.uiState.value.editing.links)

        viewModel.removeEditLink(0)
        assertEquals(listOf(""), viewModel.uiState.value.editing.links)
    }

    @Test
    fun load_sortsScheduledPostsByPublicationDate() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(fakeCommunityProfile())
        community.postsResults[0] = AuthResult.Success(
            PostsPage(
                posts = listOf(fakeCommunityPost()),
                hasMore = false,
                scheduledPosts = listOf(
                    fakeCommunityPost(id = "late", scheduledAtMillis = 2_000_000L),
                    fakeCommunityPost(id = "soon", scheduledAtMillis = 1_000_000L),
                ),
            ),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf("soon", "late"), viewModel.uiState.value.scheduledPosts.map { it.id })
    }

    @Test
    fun deleteScheduledPost_removesItFromQueue() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(fakeCommunityProfile())
        community.postsResults[0] = AuthResult.Success(
            PostsPage(
                posts = listOf(fakeCommunityPost(id = "published")),
                hasMore = false,
                scheduledPosts = listOf(fakeCommunityPost(id = "scheduled", scheduledAtMillis = 1_000_000L)),
            ),
        )
        community.deletePostResult = AuthResult.Success(Unit)

        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.askDeletePost("scheduled")
        viewModel.confirmDeletePost()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.scheduledPosts.isEmpty())
        assertEquals(listOf("published"), state.posts.map { it.id })
    }

    @Test
    fun savePostEdit_updatesScheduledPostInQueue() = runTest(mainDispatcher) {
        val scheduled = fakeCommunityPost(id = "scheduled", scheduledAtMillis = 5_000_000L)
        community.profileResult = AuthResult.Success(fakeCommunityProfile())
        community.postsResults[0] = AuthResult.Success(
            PostsPage(posts = emptyList(), hasMore = false, scheduledPosts = listOf(scheduled)),
        )
        community.updatePostResult = AuthResult.Success(
            scheduled.copy(content = mapOf("ru" to "Новый текст")),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.openPostEditor("scheduled")
        viewModel.onEditorTextChange("ru", "Новый текст")
        viewModel.savePostEdit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.postEditor.isOpen)
        assertEquals("Новый текст", state.scheduledPosts.single().content["ru"])
        assertTrue(state.scheduledPosts.single().scheduledAtMillis != null)
    }

    @Test
    fun createdScheduledPostEvent_addsToOwnerQueue() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(fakeCommunityProfile())
        community.postsResults[0] = AuthResult.Success(
            PostsPage(posts = emptyList(), hasMore = false),
        )
        val viewModel = viewModel()
        advanceUntilIdle()

        val scheduled = fakeCommunityPost(
            id = "scheduled-new",
            scheduledAtMillis = 2_000_000_000_000L,
        )
        community.emitCreatedPost(scheduled)
        advanceUntilIdle()

        assertEquals(listOf("scheduled-new"), viewModel.uiState.value.scheduledPosts.map { it.id })
    }

    @Test
    fun createdPublishedPostEvent_prependsToOwnerPosts() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(fakeCommunityProfile())
        community.postsResults[0] = AuthResult.Success(
            PostsPage(
                posts = listOf(fakeCommunityPost(id = "old-post", createdAtMillis = 1_760_000_000_000L)),
                hasMore = false,
            ),
        )
        val viewModel = viewModel()
        advanceUntilIdle()

        community.emitCreatedPost(
            fakeCommunityPost(id = "new-post", createdAtMillis = 1_770_000_000_000L),
        )
        advanceUntilIdle()

        assertEquals(listOf("new-post", "old-post"), viewModel.uiState.value.posts.map { it.id })
    }

    @Test
    fun openPostEditor_selectsFilledLocaleWhenUiLocaleEmpty() = runTest(mainDispatcher) {
        val post = fakeCommunityPost(id = "post-en").copy(content = mapOf("en" to "Hello"))
        community.profileResult = AuthResult.Success(fakeCommunityProfile())
        community.postsResults[0] = AuthResult.Success(
            PostsPage(posts = listOf(post), hasMore = false),
        )
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.openPostEditor(post.id)

        val editor = viewModel.uiState.value.postEditor
        assertEquals("en", editor.activeLocale)
        assertEquals("Hello", editor.content["en"])
    }

    @Test
    fun appendEditorEmoji_addsMarkerToActiveLocale() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(fakeCommunityProfile())
        community.postsResults[0] = AuthResult.Success(
            PostsPage(posts = listOf(fakeCommunityPost(id = "post-1")), hasMore = false),
        )
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.openPostEditor("post-1")
        viewModel.appendEditorEmoji("pepe")

        assertEquals("Текст поста :pepe:", viewModel.uiState.value.postEditor.content["ru"])
    }

    @Test
    fun toggleBlock_clearsPostsAndPresence() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(
            fakeCommunityProfile(id = "user-2", username = "other"),
        )
        community.postsResults[0] = AuthResult.Success(
            PostsPage(posts = listOf(fakeCommunityPost()), hasMore = false),
        )
        community.relationResult = AuthResult.Success(
            ProfileRelation(isSelf = false, isFollowing = false, isBlocked = false, blockedMe = false),
        )
        community.blockedResult = AuthResult.Success(true)

        val viewModel = viewModel("other")
        advanceUntilIdle()

        viewModel.toggleBlock()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isBlocked)
        assertTrue(state.posts.isEmpty())
        assertFalse(state.isOnline)
    }

    @Test
    fun chatRequest_submitsGreetingAndShowsWaitingState() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(
            fakeCommunityProfile(id = "user-2", username = "other"),
        )
        community.relationResult = AuthResult.Success(
            ProfileRelation(isSelf = false, isFollowing = false, isBlocked = false, blockedMe = false),
        )
        messenger.requestResult = conversation(id = "chat-1")

        val viewModel = viewModel("other")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.canRequestChat)
        viewModel.onChatRequestButton()
        assertTrue(viewModel.uiState.value.chatRequest.isOpen)

        viewModel.onGreetingChange("Привет")
        viewModel.submitChatRequest()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Привет", messenger.lastSentText)
        assertFalse(state.chatRequest.isOpen)
        assertEquals("chat-1" to "pending", state.chatConversation)
        assertTrue(state.isChatRequestWaiting)
        assertTrue(state.canRequestChat)
    }

    @Test
    fun chatRequest_incomingRequestOpensConversationAction() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(
            fakeCommunityProfile(id = "user-2", username = "other"),
        )
        community.relationResult = AuthResult.Success(
            ProfileRelation(isSelf = false, isFollowing = false, isBlocked = false, blockedMe = false),
        )
        messenger.conversations.value = listOf(
            conversation(id = "chat-2", status = ConversationStatus.Pending, incoming = true),
        )

        val viewModel = viewModel("other")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isChatRequestIncoming)
        assertTrue(state.canRequestChat)

        viewModel.onChatRequestButton()
        assertEquals(ChatRequestAction.OpenIncoming, viewModel.uiState.value.chatAction)
        viewModel.onChatActionHandled()
        assertEquals(ChatRequestAction.None, viewModel.uiState.value.chatAction)
    }

    @Test
    fun chatRequest_activeChatHidesRequestButton() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(
            fakeCommunityProfile(id = "user-2", username = "other"),
        )
        community.relationResult = AuthResult.Success(
            ProfileRelation(isSelf = false, isFollowing = false, isBlocked = false, blockedMe = false),
        )
        messenger.conversations.value = listOf(
            conversation(id = "chat-3", status = ConversationStatus.Active),
        )

        val viewModel = viewModel("other")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.hasActiveChat)
        assertFalse(state.canRequestChat)
    }

    @Test
    fun chatRequest_errorKeepsDialogOpen() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(
            fakeCommunityProfile(id = "user-2", username = "other"),
        )
        community.relationResult = AuthResult.Success(
            ProfileRelation(isSelf = false, isFollowing = false, isBlocked = false, blockedMe = false),
        )
        messenger.requestResult = null
        messenger.lastError.value = "rate_limited"

        val viewModel = viewModel("other")
        advanceUntilIdle()
        viewModel.onChatRequestButton()
        viewModel.submitChatRequest()
        advanceUntilIdle()

        val request = viewModel.uiState.value.chatRequest
        assertTrue(request.isOpen)
        assertFalse(request.isSending)
        assertEquals(ChatRequestError.RateLimited, request.error)
    }

    @Test
    fun chatRequest_greetingFailureShowsActionError() = runTest(mainDispatcher) {
        community.profileResult = AuthResult.Success(
            fakeCommunityProfile(id = "user-2", username = "other"),
        )
        community.relationResult = AuthResult.Success(
            ProfileRelation(isSelf = false, isFollowing = false, isBlocked = false, blockedMe = false),
        )
        messenger.requestResult = conversation(id = "chat-4")
        messenger.sendResult = false

        val viewModel = viewModel("other")
        advanceUntilIdle()
        viewModel.onChatRequestButton()
        viewModel.onGreetingChange("Привет")
        viewModel.submitChatRequest()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.chatRequest.isOpen)
        assertEquals(ProfileActionError.ChatMessageFailed, state.actionError)
        assertEquals("chat-4" to "pending", state.chatConversation)
    }
}
