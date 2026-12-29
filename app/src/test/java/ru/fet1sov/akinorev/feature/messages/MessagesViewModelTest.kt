package ru.fet1sov.akinorev.feature.messages

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import retrofit2.Response
import ru.fet1sov.akinorev.MainDispatcherRule
import ru.fet1sov.akinorev.data.remote.dto.ApiEnvelope
import ru.fet1sov.akinorev.data.remote.dto.PinnedChatsDto
import ru.fet1sov.akinorev.data.auth.SessionManager
import ru.fet1sov.akinorev.data.messages.DefaultMessagesRepository
import ru.fet1sov.akinorev.data.messages.PinnedChatsStore
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.search.SearchRepository
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.ConversationBlockState
import ru.fet1sov.akinorev.model.ConversationKind
import ru.fet1sov.akinorev.model.ConversationStatus
import ru.fet1sov.akinorev.model.DmAttachment
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.GroupMember
import ru.fet1sov.akinorev.model.MessageDelivery
import ru.fet1sov.akinorev.model.SearchPage
import ru.fet1sov.akinorev.testing.FakeAcinorevApi
import ru.fet1sov.akinorev.testing.FakeAuthRepository
import ru.fet1sov.akinorev.testing.FakeCommunityRepository
import ru.fet1sov.akinorev.testing.FakeEmojisRepository
import ru.fet1sov.akinorev.testing.FakeMessengerSession
import ru.fet1sov.akinorev.testing.FakeRealtimeSocket
import ru.fet1sov.akinorev.testing.InMemorySessionStorage
import ru.fet1sov.akinorev.testing.authorizedSession
import ru.fet1sov.akinorev.testing.authorizedUser

@OptIn(ExperimentalCoroutinesApi::class)
class MessagesViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val session = FakeMessengerSession()
    private val realtimeSocket = FakeRealtimeSocket()
    private val emojisRepository = FakeEmojisRepository()
    private val pinnedChatsStore = PinnedChatsStore()
    private val api = FakeAcinorevApi()
    private val client = ApiClient(api, SessionManager(InMemorySessionStorage()))
    private val repository = DefaultMessagesRepository(api, client)
    private val communityRepository = FakeCommunityRepository()
    private val authRepository = FakeAuthRepository(initial = authorizedSession(authorizedUser(id = "user-1")))

    private val searchRepository = object : SearchRepository {
        var calls = 0

        override suspend fun search(query: String, limit: Int): AuthResult<SearchPage> {
            calls += 1
            return AuthResult.Failure(AuthError.Unexpected)
        }
    }

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    private fun viewModel() = MessagesViewModel(
        authRepository = authRepository,
        session = session,
        realtimeSocket = realtimeSocket,
        emojisRepository = emojisRepository,
        pinnedChatsStore = pinnedChatsStore,
        repository = repository,
        searchRepository = searchRepository,
        communityRepository = communityRepository,
    )

    private fun conversation(
        id: String,
        peer: String = "alice",
        status: ConversationStatus = ConversationStatus.Active,
        kind: ConversationKind = ConversationKind.Dm,
        isNotes: Boolean = false,
        incoming: Boolean = false,
        unread: Int = 0,
        lastAt: Long? = 1_000L,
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
        lastAtMillis = lastAt,
        unread = unread,
        requesterId = "u-$peer",
        isIncoming = incoming,
        blockState = ConversationBlockState.None,
        kind = kind,
        isNotes = isNotes,
    )

    private fun message(
        id: String,
        conversationId: String,
        sender: String,
        text: String,
        attachments: List<DmAttachment> = emptyList(),
        at: Long = 1_000L,
    ) = DmMessage(
        id = id,
        conversationId = conversationId,
        senderId = sender,
        ciphertext = "",
        iv = "",
        createdAtMillis = at,
        readAtMillis = null,
        editedAtMillis = null,
        pinnedAtMillis = null,
        imageUrl = "",
        imageIv = "",
        imageMime = "",
        imageSize = 0,
        attachments = attachments,
        quote = null,
        noPreview = false,
        lowBattery = false,
        forwarded = false,
        forwardedFrom = "",
        forwardedAvatar = "",
        forwardedFromId = "",
        forwardedNameColor = "",
        forwardedNameAnimation = "",
        reactions = emptyList(),
        delivery = MessageDelivery.Sent,
        text = text,
    )

    private fun TestScope.collectEffects(viewModel: MessagesViewModel): MutableList<MessagesEffect> {
        val effects = mutableListOf<MessagesEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.effects.collect { effects += it }
        }
        return effects
    }

    @Test
    fun buildsChatsFiltersRequestsAndBuildsPreviews() = runTest(mainDispatcher) {
        session.conversations.value = listOf(
            conversation("c1", peer = "alice"),
            conversation("c2", peer = "bob", status = ConversationStatus.Pending, incoming = true),
            conversation("c3", peer = "g", kind = ConversationKind.Group),
            conversation("c4", peer = "me", isNotes = true),
        )
        session.messages.value = mapOf(
            "c1" to listOf(message("m1", "c1", "u-alice", "Привет")),
            "c3" to listOf(
                message(
                    id = "m3",
                    conversationId = "c3",
                    sender = "user-1",
                    text = "",
                    attachments = listOf(DmAttachment("https://cdn/a", "iv", "audio/mp4", 10, "")),
                ),
            ),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(session.started)
        assertFalse(state.isAuthPending)
        assertTrue(state.isAuthenticated)
        assertEquals(listOf("c1", "c3", "c4"), state.chats.map { it.id })
        assertEquals(1, state.requests.size)
        assertEquals(1, state.incomingRequests)
        assertEquals("Привет", state.chats.first { it.id == "c1" }.preview)
        assertFalse(state.chats.first { it.id == "c1" }.previewFromMe)
        assertEquals("voice", state.chats.first { it.id == "c3" }.preview)
        assertTrue(state.chats.first { it.id == "c3" }.previewFromMe)
        assertTrue(state.chats.first { it.id == "c4" }.isNotes)
    }

    @Test
    fun groupChatExposesResolvedTypingUsers() = runTest(mainDispatcher) {
        session.conversations.value = listOf(
            conversation("g1", peer = "g", kind = ConversationKind.Group),
        )
        session.groupMembers.value = mapOf(
            "g1" to listOf(
                GroupMember(
                    "u1",
                    "alice",
                    "https://cdn.example/a.png",
                    "owner",
                    true,
                    true,
                    "#ff0000",
                    "gradient",
                ),
            ),
        )
        session.groupTypingUsers.value = mapOf("g1" to listOf("u1"))

        val viewModel = viewModel()
        advanceUntilIdle()

        val chat = viewModel.uiState.value.chats.single { it.id == "g1" }
        assertTrue(chat.groupTyping)
        assertEquals(1, chat.typingUserCount)
        assertEquals("alice", chat.typingUsers.single().username)
        assertEquals("https://cdn.example/a.png", chat.typingUsers.single().avatar)
    }

    @Test
    fun initialLoadingWaitsForConversationsAndPinnedChats() = runTest(mainDispatcher) {
        session.conversations.value = listOf(
            conversation("c1", peer = "alice"),
            conversation("c2", peer = "bob"),
        )
        val conversationsGate = CompletableDeferred<Unit>()
        val pinnedGate = CompletableDeferred<Unit>()
        session.loadConversationsBlock = { conversationsGate.await() }
        api.onGetPinnedChats = {
            pinnedGate.await()
            Response.success(ApiEnvelope(data = PinnedChatsDto(pinned = listOf("c2"))))
        }

        val viewModel = viewModel()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isInitialLoading)

        pinnedGate.complete(Unit)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isInitialLoading)

        conversationsGate.complete(Unit)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isInitialLoading)
        assertEquals(listOf("c2", "c1"), state.chats.map { it.id })
        assertTrue(state.chats.first().isPinned)
    }

    @Test
    fun pinnedChatsAreOrderedFirst() = runTest(mainDispatcher) {
        session.conversations.value = listOf(
            conversation("c1", peer = "alice"),
            conversation("c2", peer = "bob"),
        )
        pinnedChatsStore.setAll(listOf("c2"))

        val viewModel = viewModel()
        advanceUntilIdle()

        val chats = viewModel.uiState.value.chats
        assertEquals(listOf("c2", "c1"), chats.map { it.id })
        assertTrue(chats.first().isPinned)
        assertFalse(chats.last().isPinned)
    }

    @Test
    fun togglePinMovesChatToFront() = runTest(mainDispatcher) {
        session.conversations.value = listOf(
            conversation("c1", peer = "alice"),
            conversation("c2", peer = "bob"),
        )
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.togglePin("c1")
        advanceUntilIdle()

        assertEquals("c1", viewModel.uiState.value.chats.first().id)
        assertTrue(pinnedChatsStore.isPinned("c1"))
    }

    @Test
    fun openNotesSuccessEmitsOpenConversation() = runTest(mainDispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        val effects = collectEffects(viewModel)
        session.notesResult = conversation("notes-1", peer = "", isNotes = true)

        viewModel.openNotes()
        advanceUntilIdle()

        assertEquals(listOf(MessagesEffect.OpenConversation("notes-1")), effects)
    }

    @Test
    fun openNotesFailureEmitsToast() = runTest(mainDispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        val effects = collectEffects(viewModel)

        viewModel.openNotes()
        advanceUntilIdle()

        assertEquals(listOf(MessagesEffect.Toast(MessagesToastKind.NotesFailed)), effects)
    }

    @Test
    fun submitRequestReportsMissingUser() = runTest(mainDispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.openRequestDialog()
        viewModel.updateRequestUsername("ghost")
        viewModel.submitRequest()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("user_not_found", state.requestError)
        assertFalse(state.isRequestSending)
        assertTrue(state.isRequestDialogOpen)
    }

    @Test
    fun submitRequestSendsGreetingAndOpensConversation() = runTest(mainDispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        val effects = collectEffects(viewModel)
        session.requestResult = conversation("c9", peer = "bob")

        viewModel.openRequestDialog()
        viewModel.updateRequestUsername("bob")
        viewModel.updateRequestGreeting("Привет!")
        viewModel.submitRequest()
        advanceUntilIdle()

        assertEquals("Привет!", session.lastSentText)
        assertFalse(viewModel.uiState.value.isRequestDialogOpen)
        assertEquals(listOf(MessagesEffect.OpenConversation("c9")), effects)
    }

    @Test
    fun greetIsLimitedTo500Chars() = runTest(mainDispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.openRequestDialog()
        viewModel.updateRequestGreeting("x".repeat(600))

        assertEquals(500, viewModel.uiState.value.requestGreeting.length)
    }

    @Test
    fun deleteConversationRemovesFromPinnedAndSession() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1", peer = "alice"))
        pinnedChatsStore.setAll(listOf("c1"))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.requestDeleteConversation("c1")
        assertTrue(viewModel.uiState.value.isDeleteDialogOpen)
        viewModel.confirmDeleteConversation()
        advanceUntilIdle()

        assertEquals(listOf("c1"), session.deletedConversations)
        assertFalse(pinnedChatsStore.isPinned("c1"))
        assertFalse(viewModel.uiState.value.isDeleteDialogOpen)
        assertNull(viewModel.uiState.value.deleteTargetId)
    }

    @Test
    fun acceptAndRejectRequestDelegateToSession() = runTest(mainDispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.selectPanel(MessagesPanel.Requests)
        viewModel.acceptRequest("p1")
        advanceUntilIdle()
        assertEquals(listOf("p1"), session.acceptedConversations)
        assertEquals(MessagesPanel.Chats, viewModel.uiState.value.panel)

        viewModel.rejectRequest("p2")
        advanceUntilIdle()
        assertEquals(listOf("p2"), session.deletedConversations)
    }

    @Test
    fun switchingPanelClearsSelection() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1", peer = "alice"))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.toggleConversationSelection("c1")
        assertEquals(setOf("c1"), viewModel.uiState.value.selectedConversationIds)

        viewModel.selectPanel(MessagesPanel.Requests)
        assertTrue(viewModel.uiState.value.selectedConversationIds.isEmpty())
    }

    @Test
    fun searchDebouncesAndClearsOnClose() = runTest(mainDispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.openSearch()
        viewModel.updateSearchQuery("al")
        advanceUntilIdle()
        assertEquals(1, searchRepository.calls)
        assertTrue(viewModel.uiState.value.isSearchOpen)

        viewModel.closeSearch()
        assertFalse(viewModel.uiState.value.isSearchOpen)
        assertEquals("", viewModel.uiState.value.searchQuery)
    }

    @Test
    fun groupCreateRequiresTitleAndAdvancesToStepTwo() = runTest(mainDispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.openGroupCreate()
        viewModel.groupNextStep()
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.groupCreate.step)

        viewModel.updateGroupTitle("Команда")
        viewModel.groupNextStep()
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.groupCreate.step)
    }

    @Test
    fun createGroupEmitsEffectsAndClosesDialog() = runTest(mainDispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        val effects = collectEffects(viewModel)
        session.createGroupResult = conversation("g1", peer = "g", kind = ConversationKind.Group)

        viewModel.openGroupCreate()
        viewModel.updateGroupTitle("Команда")
        viewModel.createGroup()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isGroupCreateOpen)
        assertEquals(listOf(emptyList<String>()), session.createGroupCalls)
        assertTrue(effects.contains(MessagesEffect.Toast(MessagesToastKind.GroupCreated)))
        assertTrue(effects.contains(MessagesEffect.OpenConversation("g1")))
    }

    @Test
    fun groupCreateFailureReportsError() = runTest(mainDispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()
        val effects = collectEffects(viewModel)
        session.createGroupResult = null
        session.createGroupError = "missing_keys"

        viewModel.openGroupCreate()
        viewModel.updateGroupTitle("Команда")
        viewModel.createGroup()
        advanceUntilIdle()

        assertEquals("key", viewModel.uiState.value.groupCreate.error)
        assertTrue(effects.contains(MessagesEffect.Toast(MessagesToastKind.GroupKeyMissing)))
    }
}
