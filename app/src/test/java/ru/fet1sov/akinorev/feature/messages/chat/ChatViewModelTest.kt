package ru.fet1sov.akinorev.feature.messages.chat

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
import ru.fet1sov.akinorev.MainDispatcherRule
import ru.fet1sov.akinorev.data.auth.SessionManager
import ru.fet1sov.akinorev.data.catalog.DefaultCatalogRepository
import ru.fet1sov.akinorev.data.files.ChatFileResult
import ru.fet1sov.akinorev.data.files.ChatFileSource
import ru.fet1sov.akinorev.data.files.ChatPickedFile
import ru.fet1sov.akinorev.data.links.LinkPreviewRepository
import ru.fet1sov.akinorev.data.messages.DefaultMessagesRepository
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.model.AttachmentKind
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.ConversationBlockState
import ru.fet1sov.akinorev.model.ConversationKind
import ru.fet1sov.akinorev.model.ConversationStatus
import ru.fet1sov.akinorev.model.DmAttachment
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.DmServiceEvent
import ru.fet1sov.akinorev.model.GroupMember
import ru.fet1sov.akinorev.model.LinkPreview
import ru.fet1sov.akinorev.model.MessageDelivery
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
class ChatViewModelTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val session = FakeMessengerSession()
    private val realtimeSocket = FakeRealtimeSocket()
    private val emojisRepository = FakeEmojisRepository()
    private val api = FakeAcinorevApi()
    private val client = ApiClient(api, SessionManager(InMemorySessionStorage()))
    private val catalogRepository = DefaultCatalogRepository(api, client)
    private val messagesRepository = DefaultMessagesRepository(api, client)
    private val communityRepository = FakeCommunityRepository()
    private val authRepository = FakeAuthRepository(initial = authorizedSession(authorizedUser(id = "user-1")))

    private val fileResults = mutableMapOf<String, ChatFileResult>()
    private val fileSource = object : ChatFileSource {
        override suspend fun read(uri: String): ChatFileResult = fileResults[uri] ?: ChatFileResult.Unreadable
    }

    private var previewToReturn: LinkPreview? = null
    private var previewLoads = 0
    private val linkPreviews = object : LinkPreviewRepository {
        override suspend fun load(url: String): LinkPreview? {
            previewLoads += 1
            return previewToReturn
        }
    }

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    private fun viewModel(conversationId: String = "c1") = ChatViewModel(
        conversationId = conversationId,
        session = session,
        realtimeSocket = realtimeSocket,
        chatFileSource = fileSource,
        emojisRepository = emojisRepository,
        linkPreviewRepository = linkPreviews,
        catalogRepository = catalogRepository,
        authRepository = authRepository,
        messagesRepository = messagesRepository,
        communityRepository = communityRepository,
    )

    private fun conversation(
        id: String,
        peer: String = "alice",
        kind: ConversationKind = ConversationKind.Dm,
        isNotes: Boolean = false,
        isService: Boolean = false,
        status: ConversationStatus = ConversationStatus.Active,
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
        requesterId = "u-$peer",
        isIncoming = false,
        blockState = ConversationBlockState.None,
        kind = kind,
        isNotes = isNotes,
        peerIsService = isService,
    )

    private fun message(
        id: String,
        sender: String,
        text: String,
        conversationId: String = "c1",
        attachments: List<DmAttachment> = emptyList(),
        delivery: MessageDelivery = MessageDelivery.Sent,
        pinned: Boolean = false,
        at: Long = 1_000L,
        serviceEvent: DmServiceEvent? = null,
    ) = DmMessage(
        id = id,
        conversationId = conversationId,
        senderId = sender,
        ciphertext = "",
        iv = "",
        createdAtMillis = at,
        readAtMillis = null,
        editedAtMillis = null,
        pinnedAtMillis = if (pinned) at else null,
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
        delivery = delivery,
        text = text,
        serviceEvent = serviceEvent,
    )

    private fun TestScope.collectEffects(viewModel: ChatViewModel): MutableList<ChatEffect> {
        val effects = mutableListOf<ChatEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.effects.collect { effects += it }
        }
        return effects
    }

    @Test
    fun showsModerationEventOnlyForSupportedServiceMessages() = runTest(mainDispatcher) {
        val event = DmServiceEvent(
            kind = "version_rejected",
            gameId = "g1",
            gameTitle = "My Game",
            versionName = "1.2",
            comment = "Fix",
        )
        val unsupported = DmServiceEvent(kind = "something_else", gameTitle = "Other")
        session.conversations.value = listOf(conversation("c1", peer = "veronica", isService = true))
        session.messages.value = mapOf(
            "c1" to listOf(
                message("m1", sender = "u-veronica", text = "Текст", serviceEvent = event),
                message("m2", sender = "user-1", text = "Своё", serviceEvent = event, at = 1_001L),
                message("m3", sender = "u-veronica", text = "Другое", serviceEvent = unsupported, at = 1_002L),
            ),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        val bubbles = viewModel.uiState.value.feed.filterIsInstance<ChatFeedItem.Bubble>()
        assertEquals(event, bubbles.first { it.message.id == "m1" }.message.serviceEvent)
        assertFalse(bubbles.first { it.message.id == "m1" }.message.undecryptable)
        assertNull(bubbles.first { it.message.id == "m2" }.message.serviceEvent)
        assertNull(bubbles.first { it.message.id == "m3" }.message.serviceEvent)
    }

    @Test
    fun hidesModerationEventForRegularConversation() = runTest(mainDispatcher) {
        val event = DmServiceEvent(kind = "game_approved", gameId = "g1", gameTitle = "My Game")
        session.conversations.value = listOf(conversation("c1", peer = "veronica"))
        session.messages.value = mapOf(
            "c1" to listOf(message("m1", sender = "u-veronica", text = "Текст", serviceEvent = event)),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        val bubble = viewModel.uiState.value.feed.filterIsInstance<ChatFeedItem.Bubble>().single()
        assertNull(bubble.message.serviceEvent)
    }

    @Test
    fun buildsFeedWithDateHeadersAndOwnFlags() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1", peer = "alice"))
        session.messages.value = mapOf(
            "c1" to listOf(
                message("m1", sender = "user-1", text = "Привет"),
                message("m2", sender = "u-alice", text = "Ответ", at = 1_060_000),
            ),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoadingHistory)
        assertEquals("c1", state.header?.conversationId)
        assertEquals(1, state.feed.count { it is ChatFeedItem.DateHeader })
        val bubbles = state.feed.filterIsInstance<ChatFeedItem.Bubble>()
        assertEquals(listOf("m1", "m2"), bubbles.map { it.message.id })
        assertTrue(bubbles[0].message.isOwn)
        assertFalse(bubbles[1].message.isOwn)
        assertEquals("alice", bubbles[1].message.senderUsername)
        assertEquals("Привет", bubbles[0].message.text)
    }

    @Test
    fun groupsSenderNameAndAvatarForConsecutiveMessagesInGroup() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1", kind = ConversationKind.Group))
        session.groupMembers.value = mapOf(
            "c1" to listOf(
                GroupMember(
                    userId = "u-bob",
                    username = "bob",
                    avatar = "https://cdn.example/avatar.png",
                    role = "member",
                    isOwner = false,
                    isSubscribed = true,
                    nameColor = "#ff0000",
                    nameAnimation = "gradient",
                ),
            ),
        )
        session.messages.value = mapOf(
            "c1" to listOf(
                message("m1", sender = "u-bob", text = "раз"),
                message("m2", sender = "u-bob", text = "два", at = 1_001L),
                message("m3", sender = "user-1", text = "три", at = 1_002L),
                message("m4", sender = "u-bob", text = "четыре", at = 1_003L),
            ),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        val bubbles = viewModel.uiState.value.feed
            .filterIsInstance<ChatFeedItem.Bubble>()
            .associate { it.message.id to it.message }

        val first = bubbles.getValue("m1")
        assertTrue(first.showSenderName)
        assertFalse(first.showSenderAvatar)
        assertTrue(first.senderAvatarSlot)
        assertEquals("bob", first.senderUsername)
        assertEquals("https://cdn.example/avatar.png", first.senderAvatar)
        assertEquals("#ff0000", first.senderNameColor)
        assertEquals("gradient", first.senderNameAnimation)
        assertTrue(first.senderSubscribed)

        assertFalse(bubbles.getValue("m2").showSenderName)
        assertTrue(bubbles.getValue("m2").showSenderAvatar)
        assertTrue(bubbles.getValue("m2").senderAvatarSlot)

        val own = bubbles.getValue("m3")
        assertTrue(own.isOwn)
        assertFalse(own.senderAvatarSlot)

        val nextSeries = bubbles.getValue("m4")
        assertTrue(nextSeries.showSenderName)
        assertTrue(nextSeries.showSenderAvatar)
    }

    @Test
    fun groupTypingHeaderResolvesUpToTwoUsersAndCount() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("g1", kind = ConversationKind.Group))
        session.groupMembers.value = mapOf(
            "g1" to listOf(
                GroupMember("u1", "alice", "https://cdn.example/a.png", "owner", true, true, "#ff0000", "gradient"),
                GroupMember("u2", "bob", "https://cdn.example/b.png", "member", false, false, "", ""),
                GroupMember("u3", "carol", "https://cdn.example/c.png", "member", false, false, "", ""),
            ),
        )
        session.groupTypingUsers.value = mapOf("g1" to listOf("u1", "u2", "u3"))

        val viewModel = viewModel(conversationId = "g1")
        advanceUntilIdle()

        val header = viewModel.uiState.value.header
        assertTrue(header?.typing == true)
        assertEquals(3, header?.typingUserCount)
        assertEquals(listOf("alice", "bob"), header?.typingUsers?.map { it.username })
        assertEquals("https://cdn.example/a.png", header?.typingUsers?.first()?.avatar)
    }

    @Test
    fun restoresDraftFromSession() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        session.drafts.value = mapOf("c1" to "черновик")

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals("черновик", viewModel.uiState.value.composer.text)
        assertTrue(viewModel.uiState.value.composer.canSend)
    }

    @Test
    fun onDraftChangeEnablesSendAndSavesDraft() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onDraftChange("Привет")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.composer.canSend)
        assertTrue(session.savedDrafts.contains("c1" to "Привет"))
    }

    @Test
    fun sendClearsComposerAndSavesEmptyDraft() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onDraftChange("Привет")
        viewModel.send()
        advanceUntilIdle()

        assertEquals("Привет", session.lastSentText)
        assertEquals("", viewModel.uiState.value.composer.text)
        assertFalse(viewModel.uiState.value.composer.canSend)
        assertTrue(session.savedDrafts.contains("c1" to ""))
    }

    @Test
    fun emptySendDoesNothing() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.send()
        advanceUntilIdle()

        assertNull(session.lastSentText)
    }

    @Test
    fun startEditThenSendSendsEdit() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        session.messages.value = mapOf(
            "c1" to listOf(message("m1", sender = "user-1", text = "old")),
        )
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.startEdit("m1")
        assertEquals("m1", viewModel.uiState.value.composer.editingMessageId)
        assertEquals("old", viewModel.uiState.value.composer.text)
        viewModel.onDraftChange("new")
        viewModel.send()
        advanceUntilIdle()

        assertEquals("new", session.lastSentText)
        assertNull(viewModel.uiState.value.composer.editingMessageId)
        assertEquals("", viewModel.uiState.value.composer.text)
    }

    @Test
    fun startQuoteBuildsQuoteDraft() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1", peer = "alice"))
        session.messages.value = mapOf("c1" to listOf(message("m2", sender = "u-alice", text = "Цитирую")))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.startQuote("m2", "")

        val composer = viewModel.uiState.value.composer
        assertEquals("m2", composer.quote?.messageId)
        assertEquals("alice", composer.quoteAuthor)
        assertEquals("Цитирую", composer.quotePreview)
        assertNull(composer.editingMessageId)
    }

    @Test
    fun selectionAllowsPinAndDelegates() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        session.messages.value = mapOf("c1" to listOf(message("m1", sender = "user-1", text = "гифт")))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.toggleSelect("m1")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.selectionMode)
        assertTrue(viewModel.uiState.value.canPinSelected)

        viewModel.togglePinSelected()
        advanceUntilIdle()
        assertEquals(listOf("c1" to "m1"), session.pinCalls)
        assertTrue(viewModel.uiState.value.selectedIds.isEmpty())
    }

    @Test
    fun togglePinSelectedUsesUnpinForAlreadyPinned() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        session.messages.value = mapOf("c1" to listOf(message("m1", sender = "user-1", text = "гифт", pinned = true)))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.toggleSelect("m1")
        viewModel.togglePinSelected()
        advanceUntilIdle()

        assertEquals(listOf("c1" to "m1"), session.unpinCalls)
    }

    @Test
    fun reactDelegatesToSession() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        session.messages.value = mapOf("c1" to listOf(message("m1", sender = "user-1", text = "гифт")))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.react("m1", "pepe")
        advanceUntilIdle()

        assertEquals(listOf(Triple("c1", "m1", "pepe")), session.reactionCalls)
    }

    @Test
    fun deleteMessageDeletesAfterPoof() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        session.messages.value = mapOf("c1" to listOf(message("m1", sender = "user-1", text = "прочь")))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.deleteMessage("m1")
        advanceUntilIdle()

        assertEquals(listOf("c1" to "m1"), session.deletedMessages)
    }

    @Test
    fun forwardMessagesToTarget() = runTest(mainDispatcher) {
        session.conversations.value = listOf(
            conversation("c1", peer = "alice"),
            conversation("c2", peer = "bob"),
        )
        session.messages.value = mapOf(
            "c1" to listOf(message("m1", sender = "user-1", text = "Вперёд")),
        )
        val viewModel = viewModel()
        advanceUntilIdle()
        val effects = collectEffects(viewModel)

        viewModel.forwardMessage("m1")
        assertTrue(viewModel.uiState.value.isForwardOpen)
        assertEquals(1, viewModel.uiState.value.forwardCount)
        assertEquals(listOf("c2"), viewModel.uiState.value.forwardTargets.map { it.id })

        viewModel.forwardTo("c2")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isForwardOpen)
        assertEquals("Вперёд", session.lastSentText)
        assertTrue(effects.contains(ChatEffect.Toast(ChatToastKind.Forwarded)))
    }

    @Test
    fun scheduleSetsComposerAndOpensScheduledView() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        val viewModel = viewModel()
        advanceUntilIdle()
        val effects = collectEffects(viewModel)
        val at = 1_760_000_000_000L

        viewModel.onDraftChange("позже")
        viewModel.schedule(at)
        advanceUntilIdle()

        assertEquals(at, session.lastScheduledAt)
        assertEquals("", viewModel.uiState.value.composer.text)
        assertTrue(effects.contains(ChatEffect.Toast(ChatToastKind.Scheduled)))

        viewModel.openScheduledView()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isScheduledViewOpen)
        viewModel.closeScheduledView()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isScheduledViewOpen)
    }

    @Test
    fun attachFilesAddsPendingAttachmentAndEmitsTooLarge() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        val viewModel = viewModel()
        advanceUntilIdle()
        val effects = collectEffects(viewModel)

        fileResults["uri-img"] = ChatFileResult.Ready(
            ChatPickedFile("a.png", "image/png", byteArrayOf(1, 2, 3)),
        )
        fileResults["uri-big"] = ChatFileResult.TooLarge(5 * 1024 * 1024)

        viewModel.attachFiles(listOf("uri-img", "uri-big"))
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.composer.attachments.size)
        assertEquals(AttachmentKind.Image, viewModel.uiState.value.composer.attachments[0].kind)
        assertTrue(effects.contains(ChatEffect.Toast(ChatToastKind.FileTooLarge)))

        viewModel.removePendingAttachment(viewModel.uiState.value.composer.attachments[0].id)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.composer.attachments.isEmpty())
    }

    @Test
    fun voiceRecordingStartsStopsAndSends() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.notifyRecordingStarted()
        viewModel.sendVoice(byteArrayOf(0, 1, 2, 3), "audio/mp4", 1200)
        advanceUntilIdle()

        val voice = session.lastSentImages.single()
        assertEquals(1200, voice.durationMs)
        assertEquals("audio/mp4", voice.mime)
        assertEquals(4, voice.bytes.size)
        assertTrue(voice.name.isBlank())
    }

    @Test
    fun transcribeVoiceDelegatesAndClearsLoading() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.transcribeVoice("m1", 0)
        advanceUntilIdle()

        assertEquals(listOf(Triple("c1", "m1", 0)), session.transcribeCalls)
        assertTrue(viewModel.uiState.value.transcribing.isEmpty())
    }

    @Test
    fun linkPreviewIsResolvedAfterDebounce() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        val viewModel = viewModel()
        advanceUntilIdle()
        previewToReturn = LinkPreview(
            url = "https://example.com/page",
            type = "link",
            title = "Заголовок",
            description = "Описание",
            siteName = "example.com",
            image = "",
        )

        viewModel.onDraftChange("https://example.com/page ссылка")
        advanceUntilIdle()

        assertEquals(1, previewLoads)
        assertEquals("Заголовок", viewModel.uiState.value.composer.linkPreview?.title)

        viewModel.disableLinkPreview()
        assertNull(viewModel.uiState.value.composer.linkPreview)
        viewModel.enableLinkPreview()
        advanceUntilIdle()
        assertEquals(2, previewLoads)
    }

    @Test
    fun confirmDeleteConversationEmitsClose() = runTest(mainDispatcher) {
        session.conversations.value = listOf(conversation("c1"))
        val viewModel = viewModel()
        advanceUntilIdle()
        val effects = collectEffects(viewModel)

        viewModel.requestDeleteConversation()
        viewModel.confirmDeleteConversation()
        advanceUntilIdle()

        assertEquals(listOf("c1"), session.deletedConversations)
        assertTrue(effects.contains(ChatEffect.Close))
    }
}