package ru.fet1sov.akinorev.feature.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.community.CommunityRepository
import ru.fet1sov.akinorev.data.community.ImageUploadResult
import ru.fet1sov.akinorev.data.emojis.EmojisRepository
import ru.fet1sov.akinorev.data.messages.MessagesRepository
import ru.fet1sov.akinorev.data.messages.MessengerSession
import ru.fet1sov.akinorev.data.messages.PinnedChatsStore
import ru.fet1sov.akinorev.data.realtime.RealtimeSocket
import ru.fet1sov.akinorev.data.realtime.parsePresenceEvent
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.search.SearchRepository
import ru.fet1sov.akinorev.model.AttachmentKind
import ru.fet1sov.akinorev.model.Conversation
import ru.fet1sov.akinorev.model.ConversationBlockState
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.SearchCategory
import ru.fet1sov.akinorev.model.SearchResult
import ru.fet1sov.akinorev.model.attachmentKind
import ru.fet1sov.akinorev.ui.format.findEmojiNames
import ru.fet1sov.akinorev.ui.format.stripGameInviteMarkers
import ru.fet1sov.akinorev.ui.format.stripImageMarkers

class MessagesViewModel(
    private val authRepository: AuthRepository,
    private val session: MessengerSession,
    private val realtimeSocket: RealtimeSocket,
    private val emojisRepository: EmojisRepository,
    private val pinnedChatsStore: PinnedChatsStore,
    private val repository: MessagesRepository,
    private val searchRepository: SearchRepository,
    private val communityRepository: CommunityRepository,
    private val json: Json = Json { ignoreUnknownKeys = true },
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(MessagesUiState())
    val uiState: StateFlow<MessagesUiState> = mutableUiState.asStateFlow()

    private val mutableEffects = MutableSharedFlow<MessagesEffect>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val effects: SharedFlow<MessagesEffect> = mutableEffects.asSharedFlow()

    private val presenceByUsername = MutableStateFlow<Map<String, PeerPresence>>(emptyMap())
    private val emojiUrlsState = MutableStateFlow<Map<String, String>>(emptyMap())
    private val emojiRequests = mutableSetOf<String>()
    private val emojiJobs = mutableSetOf<Job>()
    private var watchedUsernames: Set<String> = emptySet()
    private var sessionStarted = false
    private var initialLoadJob: Job? = null
    private var requestedUsername: String = ""
    private var userSearchJob: Job? = null
    private var userSearchSeq = 0
    private var suggestionJob: Job? = null
    private var suggestionSeq = 0
    private var membersJob: Job? = null
    private var membersOffset = 0
    private var membersRequest = 0

    init {
        viewModelScope.launch {
            pinnedChatsStore.ids.collect { rebuild() }
        }
        viewModelScope.launch {
            authRepository.session.collect { state ->
                val authorized = state is SessionState.Authorized
                mutableUiState.update {
                    it.copy(
                        isAuthPending = state is SessionState.Loading,
                        isAuthenticated = authorized,
                    )
                }
                when {
                    authorized && !sessionStarted -> {
                        sessionStarted = true
                        session.start()
                        refresh()
                    }

                    state is SessionState.Guest -> {
                        initialLoadJob?.cancel()
                        initialLoadJob = null
                        sessionStarted = false
                        session.stop()
                        mutableUiState.value = MessagesUiState(isAuthPending = false)
                    }
                }
            }
        }

        viewModelScope.launch { authRepository.restoreSession() }

        viewModelScope.launch {
            realtimeSocket.events.collect { event ->
                if (event.type == PresenceEventType) {
                    val payload = event.payload as? JsonObject ?: return@collect
                    val presence = parsePresenceEvent(payload) ?: return@collect
                    presenceByUsername.update { current ->
                        val previous = current[presence.username]
                        current + (
                            presence.username to PeerPresence(
                                online = presence.online,
                                away = presence.online && presence.away,
                                device = presence.device.ifBlank { previous?.device.orEmpty() },
                                lastSeenMillis = presence.lastSeenMillis ?: previous?.lastSeenMillis,
                                lastSeenDevice = presence.lastSeenDevice.ifBlank {
                                    previous?.lastSeenDevice.orEmpty()
                                },
                            )
                            )
                    }
                    rebuild()
                }
            }
        }

        viewModelScope.launch {
            session.conversations.collect {
                watchPresence()
                rebuild()
            }
        }
        viewModelScope.launch {
            realtimeSocket.isConnected.collect { connected ->
                if (connected) {
                    watchedUsernames = emptySet()
                    watchPresence()
                }
            }
        }
        viewModelScope.launch { session.messages.collect { rebuild() } }
        viewModelScope.launch { session.drafts.collect { rebuild() } }
        viewModelScope.launch { session.typing.collect { rebuild() } }
        viewModelScope.launch { session.recording.collect { rebuild() } }
        viewModelScope.launch { session.groupTypingUsers.collect { rebuild() } }
        viewModelScope.launch { session.groupRecordingUsers.collect { rebuild() } }
        viewModelScope.launch { session.groupMembers.collect { rebuild() } }
        viewModelScope.launch { emojiUrlsState.collect { rebuild() } }
        viewModelScope.launch {
            session.isLoadingList.collect { loading ->
                mutableUiState.update { it.copy(isLoading = loading) }
            }
        }
        viewModelScope.launch {
            session.lastError.collect { code ->
                if (code != null) {
                    mutableUiState.update { it.copy(error = code) }
                    session.clearError()
                }
            }
        }
    }

    fun refresh() {
        if (authRepository.session.value !is SessionState.Authorized) return
        if (initialLoadJob == null) {
            mutableUiState.update { it.copy(isInitialLoading = true) }
            initialLoadJob = viewModelScope.launch {
                try {
                    loadInitialData()
                } finally {
                    initialLoadJob = null
                    mutableUiState.update { it.copy(isInitialLoading = false) }
                }
            }
        }
    }

    private suspend fun loadInitialData() {
        coroutineScope {
            launch { session.loadConversations() }
            launch {
                when (val result = repository.fetchPinnedChats()) {
                    is AuthResult.Success -> pinnedChatsStore.setAll(result.value)
                    is AuthResult.Failure -> Unit
                }
            }
        }
        rebuild()
        var batch = 0
        while (batch < EmojiInitialBatches) {
            resolveEmojiUrls(currentEmojiTexts())
            val jobs = emojiJobs.toList()
            if (jobs.isEmpty()) break
            jobs.joinAll()
            batch++
        }
        rebuild()
    }

    fun selectPanel(panel: MessagesPanel) {
        mutableUiState.update {
            it.copy(panel = panel, selectedConversationIds = emptySet())
        }
    }

    fun openSearch() {
        mutableUiState.update { it.copy(isSearchOpen = true) }
    }

    fun closeSearch() {
        userSearchJob?.cancel()
        userSearchSeq++
        mutableUiState.update {
            it.copy(
                isSearchOpen = false,
                searchQuery = "",
                userSearchResults = emptyList(),
                usersSearchLoading = false,
                usersSearchExpanded = false,
            )
        }
    }

    fun toggleSearch() {
        if (mutableUiState.value.isSearchOpen) closeSearch() else openSearch()
    }

    fun updateSearchQuery(value: String) {
        mutableUiState.update {
            it.copy(
                searchQuery = value,
                usersSearchExpanded = false,
                userSearchResults = emptyList(),
                usersSearchLoading = false,
            )
        }
        scheduleUserSearch(value)
    }

    fun clearSearch() {
        updateSearchQuery("")
    }

    fun showMoreUsers() {
        if (mutableUiState.value.usersSearchExpanded) return
        mutableUiState.update { it.copy(usersSearchExpanded = true) }
        runUserSearch(mutableUiState.value.searchQuery)
    }

    private fun scheduleUserSearch(rawQuery: String) {
        userSearchJob?.cancel()
        val seq = ++userSearchSeq
        val query = rawQuery.trim()
        if (query.isEmpty() || mutableUiState.value.panel != MessagesPanel.Chats) {
            mutableUiState.update { it.copy(userSearchResults = emptyList(), usersSearchLoading = false) }
            return
        }
        userSearchJob = viewModelScope.launch {
            delay(SearchDebounceMillis)
            if (seq != userSearchSeq) return@launch
            performUserSearch(query, seq)
        }
    }

    private fun runUserSearch(rawQuery: String) {
        userSearchJob?.cancel()
        val seq = ++userSearchSeq
        val query = rawQuery.trim()
        if (query.isEmpty() || mutableUiState.value.panel != MessagesPanel.Chats) {
            mutableUiState.update { it.copy(userSearchResults = emptyList(), usersSearchLoading = false) }
            return
        }
        userSearchJob = viewModelScope.launch { performUserSearch(query, seq) }
    }

    private suspend fun performUserSearch(query: String, seq: Int) {
        mutableUiState.update { it.copy(usersSearchLoading = true) }
        val limit = if (mutableUiState.value.usersSearchExpanded) ExpandedUserFetch else CollapsedUserFetch
        when (val result = searchRepository.search(query, limit)) {
            is AuthResult.Success -> {
                if (seq != userSearchSeq) return
                val known = knownConversationUsernames()
                val users = extractUsers(result.value).filterNot { known.contains(it.username.lowercase()) }
                mutableUiState.update { it.copy(userSearchResults = users, usersSearchLoading = false) }
            }

            is AuthResult.Failure -> {
                if (seq != userSearchSeq) return
                mutableUiState.update { it.copy(userSearchResults = emptyList(), usersSearchLoading = false) }
            }
        }
    }

    private fun extractUsers(page: ru.fet1sov.akinorev.model.SearchPage): List<UserSearchResultUi> {
        val group = page.groups.firstOrNull { it.category == SearchCategory.Users } ?: return emptyList()
        return group.results.filterIsInstance<SearchResult.User>().map { user ->
            UserSearchResultUi(
                id = user.id,
                username = user.username,
                avatar = user.avatarPath,
                bio = user.bio,
                isService = user.isService,
                isSubscribed = user.isSubscribed,
                nameColor = user.nameColor,
                nameAnimation = user.nameAnimation,
            )
        }
    }

    private fun knownConversationUsernames(): Set<String> {
        val names = HashSet<String>()
        val me = (authRepository.session.value as? SessionState.Authorized)?.user?.username
        if (!me.isNullOrBlank()) names += me.lowercase()
        session.conversations.value.forEach { conversation ->
            if (conversation.peerUsername.isNotBlank()) names += conversation.peerUsername.lowercase()
        }
        return names
    }

    fun openUserFromSearch(user: UserSearchResultUi) {
        if (user.username.isBlank()) return
        requestedUsername = user.username
        mutableUiState.update {
            it.copy(
                isRequestDialogOpen = true,
                requestUsername = user.username,
                requestProfile = user,
                requestGreeting = "",
                requestError = null,
                requestSuggestions = emptyList(),
                requestSuggestionsLoading = false,
            )
        }
    }

    fun openRequestDialog() {
        requestedUsername = ""
        mutableUiState.update {
            it.copy(
                isRequestDialogOpen = true,
                requestUsername = "",
                requestProfile = null,
                requestGreeting = "",
                requestError = null,
                requestSuggestions = emptyList(),
                requestSuggestionsLoading = false,
            )
        }
    }

    fun closeRequestDialog() {
        suggestionJob?.cancel()
        suggestionSeq++
        mutableUiState.update {
            it.copy(
                isRequestDialogOpen = false,
                requestError = null,
                requestProfile = null,
                requestSuggestions = emptyList(),
                requestSuggestionsLoading = false,
            )
        }
    }

    fun updateRequestUsername(value: String) {
        requestedUsername = value
        mutableUiState.update {
            it.copy(requestUsername = value, requestError = null, requestSuggestionsLoading = true)
        }
        scheduleSuggestions(value)
    }

    private fun scheduleSuggestions(raw: String) {
        suggestionJob?.cancel()
        val seq = ++suggestionSeq
        val query = raw.trim()
        if (query.isEmpty()) {
            mutableUiState.update {
                it.copy(requestSuggestions = emptyList(), requestSuggestionsLoading = false)
            }
            return
        }
        suggestionJob = viewModelScope.launch {
            delay(SearchDebounceMillis)
            if (seq != suggestionSeq) return@launch
            val result = searchRepository.search(query, SuggestionLimit)
            if (seq != suggestionSeq) return@launch
            when (result) {
                is AuthResult.Success -> {
                    val me = (authRepository.session.value as? SessionState.Authorized)?.user?.username
                        .orEmpty().lowercase()
                    val users = extractUsers(result.value)
                        .filterNot { it.username.lowercase() == me }
                        .take(SuggestionLimit)
                    mutableUiState.update {
                        it.copy(requestSuggestions = users, requestSuggestionsLoading = false)
                    }
                }

                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(requestSuggestions = emptyList(), requestSuggestionsLoading = false)
                }
            }
        }
    }

    fun pickRequestSuggestion(user: UserSearchResultUi) {
        requestedUsername = user.username
        mutableUiState.update {
            it.copy(
                requestUsername = user.username,
                requestSuggestions = emptyList(),
                requestSuggestionsLoading = false,
                requestError = null,
            )
        }
    }

    fun updateRequestGreeting(value: String) {
        mutableUiState.update { it.copy(requestGreeting = value.take(500)) }
    }

    fun submitRequest() {
        val username = requestedUsername.trim()
        if (username.isEmpty()) return
        if (mutableUiState.value.isRequestSending) return
        val greeting = mutableUiState.value.requestGreeting.trim()
        mutableUiState.update { it.copy(isRequestSending = true, requestError = null) }
        viewModelScope.launch {
            val conversation = session.requestConversation(username)
            if (conversation == null) {
                mutableUiState.update { it.copy(isRequestSending = false, requestError = "user_not_found") }
                return@launch
            }
            if (greeting.isNotBlank()) {
                session.sendMessage(conversation.id, greeting)
            }
            mutableUiState.update {
                it.copy(
                    isRequestSending = false,
                    isRequestDialogOpen = false,
                    requestUsername = "",
                    requestProfile = null,
                    requestGreeting = "",
                    panel = MessagesPanel.Chats,
                    searchQuery = "",
                    isSearchOpen = false,
                    userSearchResults = emptyList(),
                )
            }
            mutableEffects.tryEmit(MessagesEffect.OpenConversation(conversation.id))
        }
    }

    fun openNotes() {
        viewModelScope.launch {
            val conversation = session.ensureNotesConversation()
            if (conversation == null) {
                mutableEffects.tryEmit(MessagesEffect.Toast(MessagesToastKind.NotesFailed))
            } else {
                mutableEffects.tryEmit(MessagesEffect.OpenConversation(conversation.id))
            }
        }
    }

    fun toggleConversationSelection(conversationId: String) {
        mutableUiState.update { state ->
            val next = state.selectedConversationIds.toMutableSet()
            if (!next.add(conversationId)) next.remove(conversationId)
            state.copy(selectedConversationIds = next)
        }
    }

    fun clearConversationSelection() {
        mutableUiState.update { it.copy(selectedConversationIds = emptySet()) }
    }

    fun togglePinSelected() {
        val selected = mutableUiState.value.selectedConversationIds
        if (selected.isEmpty()) return
        val pinned = pinnedChatsStore.ids.value.toSet()
        val allPinned = selected.all { it in pinned }
        if (allPinned) {
            selected.forEach { pinnedChatsStore.unpin(it) }
        } else {
            selected.reversed().forEach { pinnedChatsStore.pin(it) }
        }
        persistPinned()
        clearConversationSelection()
    }

    fun requestDeleteSelected() {
        val ids = mutableUiState.value.selectedConversationIds.toList()
        if (ids.isEmpty()) return
        clearConversationSelection()
        mutableUiState.update {
            it.copy(isDeleteDialogOpen = true, deleteTargetId = null, deleteTargetIds = ids)
        }
    }

    fun acceptRequest(conversationId: String) {
        viewModelScope.launch {
            session.acceptConversation(conversationId)
            mutableUiState.update { it.copy(panel = MessagesPanel.Chats) }
        }
    }

    fun rejectRequest(conversationId: String) {
        viewModelScope.launch { session.deleteConversation(conversationId) }
    }

    fun togglePin(conversationId: String) {
        pinnedChatsStore.toggle(conversationId)
        persistPinned()
    }

    fun setPinnedOrder(ids: List<String>) {
        pinnedChatsStore.setOrder(ids)
        persistPinned()
    }

    private fun persistPinned() {
        val ids = pinnedChatsStore.ids.value
        viewModelScope.launch { repository.savePinnedChats(ids) }
    }

    fun requestDeleteConversation(conversationId: String) {
        mutableUiState.update {
            it.copy(
                isDeleteDialogOpen = true,
                deleteTargetId = conversationId,
                deleteTargetIds = listOf(conversationId),
            )
        }
    }

    fun dismissDeleteConversation() {
        mutableUiState.update {
            it.copy(isDeleteDialogOpen = false, deleteTargetId = null, deleteTargetIds = emptyList())
        }
    }

    fun confirmDeleteConversation() {
        val ids = mutableUiState.value.deleteTargetIds
        if (ids.isEmpty()) return
        mutableUiState.update {
            it.copy(isDeleteDialogOpen = false, deleteTargetId = null, deleteTargetIds = emptyList())
        }
        viewModelScope.launch {
            ids.forEach { id ->
                session.deleteConversation(id)
                pinnedChatsStore.unpin(id)
            }
        }
    }

    fun consumeError() {
        mutableUiState.update { it.copy(error = null) }
    }

    fun openGroupCreate() {
        mutableUiState.update {
            it.copy(isGroupCreateOpen = true, groupCreate = GroupCreateUi())
        }
    }

    fun closeGroupCreate() {
        membersJob?.cancel()
        membersRequest++
        mutableUiState.update {
            it.copy(isGroupCreateOpen = false, groupCreate = GroupCreateUi())
        }
    }

    fun updateGroupTitle(value: String) {
        updateGroupCreate { it.copy(title = value.take(100), error = null) }
    }

    fun updateGroupDescription(value: String) {
        updateGroupCreate { it.copy(description = value.take(1000), error = null) }
    }

    fun setGroupAvatarUri(uri: String?) {
        if (uri.isNullOrBlank()) return
        updateGroupCreate { it.copy(avatarUri = uri, avatarUploading = true, error = null) }
        viewModelScope.launch {
            when (val upload = communityRepository.uploadImage(uri)) {
                is ImageUploadResult.Success -> updateGroupCreate {
                    it.copy(avatarUrl = upload.image.url, avatarUploading = false)
                }

                else -> updateGroupCreate {
                    it.copy(avatarUri = null, avatarUploading = false, error = "avatar")
                }
            }
        }
    }

    fun groupNextStep() {
        val state = mutableUiState.value.groupCreate
        if (state.title.trim().isEmpty() || state.avatarUploading) return
        updateGroupCreate { it.copy(step = 2) }
        if (state.candidates.isEmpty()) loadGroupCandidates(reset = true)
    }

    fun groupPrevStep() {
        updateGroupCreate { it.copy(step = 1) }
    }

    fun updateGroupSearch(query: String) {
        updateGroupCreate { it.copy(search = query) }
        membersJob?.cancel()
        membersJob = viewModelScope.launch {
            delay(SearchDebounceMillis)
            loadGroupCandidates(reset = true)
        }
    }

    fun loadMoreGroupCandidates() {
        loadGroupCandidates(reset = false)
    }

    private fun loadGroupCandidates(reset: Boolean) {
        val state = mutableUiState.value.groupCreate
        if (state.loading && !reset) return
        if (reset) {
            membersOffset = 0
            membersRequest++
            updateGroupCreate { it.copy(candidates = emptyList(), hasMore = true, loading = true) }
        }
        if (!state.hasMore && !reset) return
        val token = if (reset) membersRequest else membersRequest
        updateGroupCreate { it.copy(loading = true) }
        viewModelScope.launch {
            val result = repository.fetchMemberCandidates(
                query = mutableUiState.value.groupCreate.search.trim(),
                limit = MemberCandidatesPageSize,
                offset = membersOffset,
                conversationId = null,
            )
            if (token != membersRequest && reset) return@launch
            when (result) {
                is AuthResult.Success -> {
                    val myId = session.currentUserId.orEmpty()
                    val current = mutableUiState.value.groupCreate.candidates
                    val existing = current.map { it.id }.toSet()
                    val fresh = result.value.users
                        .filter { it.id != myId && it.id !in existing }
                        .map {
                            GroupCandidateUi(
                                id = it.id,
                                username = it.username,
                                avatar = it.avatar,
                                bio = it.bio,
                                canAdd = it.canAdd,
                            )
                        }
                    membersOffset += MemberCandidatesPageSize
                    updateGroupCreate {
                        it.copy(
                            candidates = current + fresh,
                            hasMore = result.value.hasMore,
                            loading = false,
                        )
                    }
                }

                is AuthResult.Failure -> updateGroupCreate {
                    it.copy(hasMore = false, loading = false)
                }
            }
        }
    }

    fun toggleGroupCandidate(userId: String) {
        updateGroupCreate { state ->
            if (state.candidates.firstOrNull { it.id == userId }?.canAdd != true) return@updateGroupCreate state
            val next = state.selectedIds.toMutableSet()
            if (!next.add(userId)) next.remove(userId)
            state.copy(selectedIds = next)
        }
    }

    fun createGroup() {
        val state = mutableUiState.value.groupCreate
        if (state.busy || state.title.trim().isEmpty()) return
        updateGroupCreate { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val conversation = session.createGroup(
                title = state.title,
                description = state.description,
                avatar = state.avatarUrl,
                memberIds = state.selectedIds.toList(),
            )
            if (conversation == null) {
                val code = session.lastError.value.orEmpty()
                val kind = if (code.contains("key")) "key" else "create"
                updateGroupCreate { it.copy(busy = false, error = kind) }
                mutableEffects.tryEmit(
                    MessagesEffect.Toast(
                        if (kind == "key") MessagesToastKind.GroupKeyMissing else MessagesToastKind.GroupCreateFailed,
                    ),
                )
            } else {
                membersJob?.cancel()
                mutableUiState.update {
                    it.copy(isGroupCreateOpen = false, groupCreate = GroupCreateUi())
                }
                mutableEffects.tryEmit(MessagesEffect.Toast(MessagesToastKind.GroupCreated))
                mutableEffects.tryEmit(MessagesEffect.OpenConversation(conversation.id))
            }
        }
    }

    private fun updateGroupCreate(transform: (GroupCreateUi) -> GroupCreateUi) {
        mutableUiState.update { state ->
            state.copy(groupCreate = transform(state.groupCreate))
        }
    }

    private fun watchPresence() {
        val usernames = session.conversations.value
            .filterNot { it.isGroup || it.isNotes || it.peerIsService }
            .map { it.peerUsername }
            .filter { it.isNotBlank() }
            .toSet()
        if (usernames.isEmpty() || usernames == watchedUsernames) return
        watchedUsernames = usernames
        val frame = buildJsonObject {
            put("type", "watch_presence")
            put(
                "usernames",
                JsonArray(usernames.map { kotlinx.serialization.json.JsonPrimitive(it) }),
            )
        }
        realtimeSocket.send(frame.toString())
    }

    private fun rebuild() {
        val conversations = session.conversations.value
        val messages = session.messages.value
        val typing = session.typing.value
        val recording = session.recording.value
        val groupTyping = session.groupTypingUsers.value
        val groupRecording = session.groupRecordingUsers.value
        val drafts = session.drafts.value
        val presence = presenceByUsername.value
        val myId = session.currentUserId.orEmpty()

        val previews = conversations.associate { conversation ->
            val last = messages[conversation.id]?.lastOrNull()
            conversation.id to buildPreview(conversation, last, myId)
        }
        resolveEmojiUrls(currentEmojiTexts())

        val chats = conversations
            .filterNot { it.isPending }
            .map { conversation ->
                val preview = previews[conversation.id]
                val groupTypingIds = groupTyping[conversation.id].orEmpty()
                val typingMembers = session.groupMembers.value[conversation.id]
                    ?: conversation.members
                toChatUi(
                    conversation = conversation,
                    presence = presence[conversation.peerUsername],
                    preview = preview?.text.orEmpty(),
                    previewFromMe = preview?.fromMe == true,
                    typing = typing[conversation.id] == true,
                    recording = recording[conversation.id] == true,
                    groupTyping = groupTypingIds.isNotEmpty(),
                    groupRecording = groupRecording[conversation.id].orEmpty().isNotEmpty(),
                    draft = drafts[conversation.id].orEmpty(),
                    typingUsers = resolveGroupTypingUsers(groupTypingIds, typingMembers),
                    typingUserCount = groupTypingIds.size,
                )
            }
        val requests = conversations
            .filter { it.isPending }
            .map { conversation ->
                RequestListUi(
                    id = conversation.id,
                    peerUsername = conversation.peerUsername,
                    peerAvatar = conversation.peerAvatar,
                    peerUserId = conversation.peerUserId,
                    isIncoming = conversation.isIncoming,
                    isSubscribed = conversation.peerIsSubscribed,
                    nameColor = conversation.peerNameColor,
                    nameAnimation = conversation.peerNameAnimation,
                    isService = conversation.peerIsService,
                )
            }

        val pinnedOrder = pinnedChatsStore.ids.value
        val byId = chats.associateBy { it.id }
        val pinnedChats = pinnedOrder.mapNotNull { byId[it] }
        val pinnedSet = pinnedChats.map { it.id }.toSet()
        val orderedChats = (pinnedChats + chats.filterNot { it.id in pinnedSet })
            .map { chat -> chat.copy(isPinned = chat.id in pinnedSet) }

        mutableUiState.update { state ->
            state.copy(
                chats = orderedChats,
                requests = requests,
                incomingRequests = requests.count { it.isIncoming },
            )
        }
    }

    private fun currentEmojiTexts(): List<String> {
        val conversations = session.conversations.value
        val messages = session.messages.value
        val drafts = session.drafts.value
        val myId = session.currentUserId.orEmpty()
        return buildList {
            conversations.forEach { conversation ->
                val last = messages[conversation.id]?.lastOrNull()
                add(buildPreview(conversation, last, myId).text)
            }
            drafts.values.forEach { add(it) }
        }
    }

    private data class Preview(val text: String, val fromMe: Boolean)

    private fun buildPreview(conversation: Conversation, lastMessage: DmMessage?, myId: String): Preview {
        if (lastMessage == null) return Preview("", false)
        val fromMe = lastMessage.senderId == myId && !conversation.isNotes
        val raw = stripGameInviteMarkers(stripImageMarkers(lastMessage.text))
        if (raw.isNotBlank()) return Preview(raw, fromMe)
        val attachment = lastMessage.allAttachments.firstOrNull()
            ?: return Preview("", false)
        val kind = attachmentKind(attachment.mime)
        val fallback = when (kind) {
            AttachmentKind.Image -> "image"
            AttachmentKind.Audio -> if (attachment.name.isBlank()) "voice" else attachment.name
            AttachmentKind.Video -> if (attachment.name.isBlank()) "video" else attachment.name
            AttachmentKind.Document -> attachment.name.ifBlank { "file" }
        }
        return Preview(fallback, fromMe)
    }

    private fun toChatUi(
        conversation: Conversation,
        presence: PeerPresence?,
        preview: String,
        previewFromMe: Boolean,
        typing: Boolean,
        recording: Boolean,
        groupTyping: Boolean,
        groupRecording: Boolean,
        draft: String,
        typingUsers: List<TypingUserUi>,
        typingUserCount: Int,
    ): ChatListUi {
        val online = presence?.online ?: false
        return ChatListUi(
            id = conversation.id,
            peerUsername = conversation.peerUsername,
            peerAvatar = conversation.peerAvatar,
            peerUserId = conversation.peerUserId,
            online = online,
            away = online && (presence?.away == true),
            device = presence?.device.orEmpty(),
            lastSeenMillis = presence?.lastSeenMillis ?: conversation.peerLastSeenMillis,
            lastSeenDevice = presence?.lastSeenDevice?.ifBlank { conversation.peerLastSeenDevice }
                ?: conversation.peerLastSeenDevice,
            typing = typing,
            recording = recording,
            groupTyping = groupTyping,
            groupRecording = groupRecording,
            isBlocked = conversation.isBlocked,
            blockedByPeer = conversation.blockState == ConversationBlockState.BlockedMe,
            unread = conversation.unread,
            lastAtMillis = conversation.lastAtMillis,
            preview = preview,
            previewFromMe = previewFromMe,
            hasImagePreview = preview == "image",
            draft = draft,
            isSubscribed = conversation.peerIsSubscribed,
            nameColor = conversation.peerNameColor,
            nameAnimation = conversation.peerNameAnimation,
            emojiUrls = emojiUrlsState.value,
            isGroup = conversation.isGroup,
            title = conversation.title,
            groupAvatar = conversation.avatar,
            onlineCount = conversation.onlineCount,
            isNotes = conversation.isNotes,
            isService = conversation.peerIsService,
            typingUsers = if (conversation.isGroup) typingUsers.take(MaxGroupTypingUsers) else emptyList(),
            typingUserCount = if (conversation.isGroup) typingUserCount else 0,
        )
    }

    private fun resolveEmojiUrls(texts: List<String>) {
        val names = buildSet {
            texts.forEach { text -> addAll(findEmojiNames(text)) }
        }
        val missing = (names - emojiUrlsState.value.keys - emojiRequests).take(EmojiLookupLimit)
        if (missing.isEmpty()) return
        emojiRequests += missing
        val job = viewModelScope.launch {
            val resolved = runCatching { emojisRepository.resolveUrls(missing) }.getOrElse { emptyMap() }
            emojiRequests -= missing
            if (resolved.isNotEmpty()) {
                emojiUrlsState.value = emojiUrlsState.value + resolved
            }
        }
        emojiJobs += job
        job.invokeOnCompletion { emojiJobs -= job }
    }

    private data class PeerPresence(
        val online: Boolean,
        val away: Boolean,
        val device: String,
        val lastSeenMillis: Long?,
        val lastSeenDevice: String,
    )

    companion object {
        private const val PresenceEventType = "presence"
        private const val SearchDebounceMillis = 250L
        private const val CollapsedUserFetch = 4
        private const val ExpandedUserFetch = 12
        private const val SuggestionLimit = 3
        private const val MemberCandidatesPageSize = 20

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as AcinorevApplication
                MessagesViewModel(
                    authRepository = application.container.authRepository,
                    session = application.container.messengerSession,
                    realtimeSocket = application.container.realtimeSocket,
                    emojisRepository = application.container.emojisRepository,
                    pinnedChatsStore = application.container.pinnedChatsStore,
                    repository = application.container.messagesRepository,
                    searchRepository = application.container.searchRepository,
                    communityRepository = application.container.communityRepository,
                )
            }
        }
    }
}

private val ImageMarkerPattern = Regex("\\[\\[img:\\d+]]")

        private const val EmojiLookupLimit = 24
        private const val EmojiInitialBatches = 3

internal fun stripImageMarkers(text: String): String =
    text.replace(ImageMarkerPattern, "").trim()
