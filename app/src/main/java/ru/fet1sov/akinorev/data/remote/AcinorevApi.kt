package ru.fet1sov.akinorev.data.remote

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import ru.fet1sov.akinorev.data.remote.dto.ApiEnvelope
import ru.fet1sov.akinorev.data.remote.dto.AppUpdateDto
import ru.fet1sov.akinorev.data.remote.dto.AuthPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.ConversationDraftDto
import ru.fet1sov.akinorev.data.remote.dto.ConversationListDto
import ru.fet1sov.akinorev.data.remote.dto.ConversationPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.CreateGroupRequest
import ru.fet1sov.akinorev.data.remote.dto.DraftRequest
import ru.fet1sov.akinorev.data.remote.dto.GroupPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.InviteGroupMembersRequest
import ru.fet1sov.akinorev.data.remote.dto.MemberCandidatesDto
import ru.fet1sov.akinorev.data.remote.dto.MemberKeysDto
import ru.fet1sov.akinorev.data.remote.dto.ScheduleMessageRequest
import ru.fet1sov.akinorev.data.remote.dto.ScheduledMessagesDto
import ru.fet1sov.akinorev.data.remote.dto.TranscriptsPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.UpdateGroupRequest
import ru.fet1sov.akinorev.data.remote.dto.DraftListDto
import ru.fet1sov.akinorev.data.remote.dto.EditMessageRequest
import ru.fet1sov.akinorev.data.remote.dto.MessageHistoryDto
import ru.fet1sov.akinorev.data.remote.dto.MessagePayloadDto
import ru.fet1sov.akinorev.data.remote.dto.MessagePinDto
import ru.fet1sov.akinorev.data.remote.dto.MessageReactionRequest
import ru.fet1sov.akinorev.data.remote.dto.MessageReactionsDto
import ru.fet1sov.akinorev.data.remote.dto.PinnedChatsDto
import ru.fet1sov.akinorev.data.remote.dto.RequestConversationRequest
import ru.fet1sov.akinorev.data.remote.dto.SavePinnedChatsRequest
import ru.fet1sov.akinorev.data.remote.dto.CatalogGamePayloadDto
import ru.fet1sov.akinorev.data.remote.dto.CreatedPaymentDto
import ru.fet1sov.akinorev.data.remote.dto.PaymentStatusDto
import ru.fet1sov.akinorev.data.remote.dto.TopUpRequest
import ru.fet1sov.akinorev.data.remote.dto.CatalogGamesPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.CatalogGenresPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.DeveloperPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.BlockPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.CommentLikePayloadDto
import ru.fet1sov.akinorev.data.remote.dto.CreateCommentRequest
import ru.fet1sov.akinorev.data.remote.dto.CreatePostRequest
import ru.fet1sov.akinorev.data.remote.dto.FollowPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.GamePlayersPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.GameSavesPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.GameSavesUpdatePayloadDto
import ru.fet1sov.akinorev.data.remote.dto.GameSavesUpdateRequest
import ru.fet1sov.akinorev.data.remote.dto.GameSessionPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.WalletPaymentPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.WalletPaymentRequest
import ru.fet1sov.akinorev.data.remote.dto.DepositKeyRequest
import ru.fet1sov.akinorev.data.remote.dto.EmojiDeletedDto
import ru.fet1sov.akinorev.data.remote.dto.EmojiListDto
import ru.fet1sov.akinorev.data.remote.dto.EmojiPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.EmojiRegisterRequest
import ru.fet1sov.akinorev.data.remote.dto.EmojiUpdateRequest
import ru.fet1sov.akinorev.data.remote.dto.EquipBadgeRequest
import ru.fet1sov.akinorev.data.remote.dto.EquipPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.InventoryPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.PostCommentPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.PostCommentsPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.PostLikePayloadDto
import ru.fet1sov.akinorev.data.remote.dto.PostPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.PostRepostPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.PostViewPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.PostsPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.ProfileRelationDto
import ru.fet1sov.akinorev.data.remote.dto.ReportPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.ReportPostRequest
import ru.fet1sov.akinorev.data.remote.dto.RepostRequest
import ru.fet1sov.akinorev.data.remote.dto.UpdateCommentRequest
import ru.fet1sov.akinorev.data.remote.dto.UpdatePostRequest
import ru.fet1sov.akinorev.data.remote.dto.KeyCustodyDto
import ru.fet1sov.akinorev.data.remote.dto.LibraryGamesPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.LinkPreviewDto
import ru.fet1sov.akinorev.data.remote.dto.LocaleDto
import ru.fet1sov.akinorev.data.remote.dto.LoginRequest
import ru.fet1sov.akinorev.data.remote.dto.MarkNotificationsReadDto
import ru.fet1sov.akinorev.data.remote.dto.MarkNotificationsReadRequest
import ru.fet1sov.akinorev.data.remote.dto.NotificationListDto
import ru.fet1sov.akinorev.data.remote.dto.NotificationPreferencesPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.PlayStatePayloadDto
import ru.fet1sov.akinorev.data.remote.dto.ProfilePayloadDto
import ru.fet1sov.akinorev.data.remote.dto.PublicUserPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.QrInspectRequest
import ru.fet1sov.akinorev.data.remote.dto.QrLinkPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.QrLoginRequest
import ru.fet1sov.akinorev.data.remote.dto.QrSessionDto
import ru.fet1sov.akinorev.data.remote.dto.PushConfigDto
import ru.fet1sov.akinorev.data.remote.dto.PushDeviceResponse
import ru.fet1sov.akinorev.data.remote.dto.RefreshRequest
import ru.fet1sov.akinorev.data.remote.dto.RegisterPushDeviceRequest
import ru.fet1sov.akinorev.data.remote.dto.RegisterRequest
import ru.fet1sov.akinorev.data.remote.dto.ReorderBadgesRequest
import ru.fet1sov.akinorev.data.remote.dto.SearchPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.TokenPairDto
import ru.fet1sov.akinorev.data.remote.dto.UnregisterPushDeviceRequest
import ru.fet1sov.akinorev.data.remote.dto.UpdateLocaleRequest
import ru.fet1sov.akinorev.data.remote.dto.UpdateNotificationPreferencesRequest
import ru.fet1sov.akinorev.data.remote.dto.UpdateProfileRequest
import ru.fet1sov.akinorev.data.remote.dto.UserSuggestionsPayloadDto

interface AcinorevApi {
    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): Response<ApiEnvelope<AuthPayloadDto>>

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): Response<ApiEnvelope<AuthPayloadDto>>

    @POST("auth/qr/inspect")
    suspend fun inspectQrLogin(@Body body: QrInspectRequest): Response<ApiEnvelope<QrSessionDto>>

    @POST("auth/qr/approve")
    suspend fun approveQrLogin(@Body body: QrLoginRequest): Response<ApiEnvelope<QrSessionDto>>

    @POST("auth/qr/reject")
    suspend fun rejectQrLogin(@Body body: QrLoginRequest): Response<ApiEnvelope<QrSessionDto>>

    @POST("auth/qr/link")
    suspend fun linkQrLogin(@Body body: QrLoginRequest): Response<ApiEnvelope<QrLinkPayloadDto>>

    @POST("auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): Response<ApiEnvelope<TokenPairDto>>

    @GET("auth/keys")
    suspend fun getKeyCustody(): Response<ApiEnvelope<KeyCustodyDto>>

    @POST("auth/keys")
    suspend fun depositKeyCustody(@Body body: DepositKeyRequest): Response<ApiEnvelope<KeyCustodyDto>>

    @GET("user/profile")
    suspend fun getProfile(): Response<ApiEnvelope<ProfilePayloadDto>>

    @GET("user/{username}")
    suspend fun getUser(
        @Path("username") username: String,
    ): Response<ApiEnvelope<PublicUserPayloadDto>>

    @GET("user/suggestions")
    suspend fun getSuggestedUsers(
        @Query("limit") limit: Int,
    ): Response<ApiEnvelope<UserSuggestionsPayloadDto>>

    @GET("user/{username}/posts")
    suspend fun getPosts(
        @Path("username") username: String,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
    ): Response<ApiEnvelope<PostsPayloadDto>>

    @GET("posts/{id}")
    suspend fun getPost(
        @Path("id") id: String,
    ): Response<ApiEnvelope<PostPayloadDto>>

    @GET("community/posts")
    suspend fun getCommunityFeed(
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
        @Query("sort") sort: String,
        @Query("filter") filter: String? = null,
    ): Response<ApiEnvelope<PostsPayloadDto>>

    @POST("user/{username}/posts")
    suspend fun createPost(
        @Path("username") username: String,
        @Body body: CreatePostRequest,
    ): Response<ApiEnvelope<PostPayloadDto>>

    @PUT("user/{username}/posts/{id}")
    suspend fun updatePost(
        @Path("username") username: String,
        @Path("id") id: String,
        @Body body: UpdatePostRequest,
    ): Response<ApiEnvelope<PostPayloadDto>>

    @DELETE("user/{username}/posts/{id}")
    suspend fun deletePost(
        @Path("username") username: String,
        @Path("id") id: String,
    ): Response<Unit>

    @POST("user/{username}/posts/{id}/pin")
    suspend fun pinPost(
        @Path("username") username: String,
        @Path("id") id: String,
    ): Response<ApiEnvelope<PostPayloadDto>>

    @DELETE("user/{username}/posts/{id}/pin")
    suspend fun unpinPost(
        @Path("username") username: String,
        @Path("id") id: String,
    ): Response<ApiEnvelope<PostPayloadDto>>

    @POST("user/{username}/posts/{id}/like")
    suspend fun likePost(
        @Path("username") username: String,
        @Path("id") id: String,
    ): Response<ApiEnvelope<PostLikePayloadDto>>

    @DELETE("user/{username}/posts/{id}/like")
    suspend fun unlikePost(
        @Path("username") username: String,
        @Path("id") id: String,
    ): Response<ApiEnvelope<PostLikePayloadDto>>

    @POST("user/{username}/posts/{id}/repost")
    suspend fun repostPost(
        @Path("username") username: String,
        @Path("id") id: String,
        @Body body: RepostRequest,
    ): Response<ApiEnvelope<PostRepostPayloadDto>>

    @DELETE("user/{username}/posts/{id}/repost")
    suspend fun unrepostPost(
        @Path("username") username: String,
        @Path("id") id: String,
    ): Response<ApiEnvelope<PostRepostPayloadDto>>

    @POST("user/{username}/posts/{id}/view")
    suspend fun viewPost(
        @Path("username") username: String,
        @Path("id") id: String,
    ): Response<ApiEnvelope<PostViewPayloadDto>>

    @POST("user/{username}/posts/{id}/report")
    suspend fun reportPost(
        @Path("username") username: String,
        @Path("id") id: String,
        @Body body: ReportPostRequest,
    ): Response<ApiEnvelope<ReportPayloadDto>>

    @GET("user/{username}/posts/{id}/comments")
    suspend fun getPostComments(
        @Path("username") username: String,
        @Path("id") id: String,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
    ): Response<ApiEnvelope<PostCommentsPayloadDto>>

    @POST("user/{username}/posts/{id}/comments")
    suspend fun createPostComment(
        @Path("username") username: String,
        @Path("id") id: String,
        @Body body: CreateCommentRequest,
    ): Response<ApiEnvelope<PostCommentPayloadDto>>

    @PUT("user/{username}/posts/{id}/comments/{commentId}")
    suspend fun updatePostComment(
        @Path("username") username: String,
        @Path("id") id: String,
        @Path("commentId") commentId: String,
        @Body body: UpdateCommentRequest,
    ): Response<ApiEnvelope<PostCommentPayloadDto>>

    @DELETE("user/{username}/posts/{id}/comments/{commentId}")
    suspend fun deletePostComment(
        @Path("username") username: String,
        @Path("id") id: String,
        @Path("commentId") commentId: String,
    ): Response<Unit>

    @POST("user/{username}/posts/{id}/comments/{commentId}/like")
    suspend fun likePostComment(
        @Path("username") username: String,
        @Path("id") id: String,
        @Path("commentId") commentId: String,
    ): Response<ApiEnvelope<CommentLikePayloadDto>>

    @DELETE("user/{username}/posts/{id}/comments/{commentId}/like")
    suspend fun unlikePostComment(
        @Path("username") username: String,
        @Path("id") id: String,
        @Path("commentId") commentId: String,
    ): Response<ApiEnvelope<CommentLikePayloadDto>>

    @GET("user/{username}/relation")
    suspend fun getRelation(
        @Path("username") username: String,
    ): Response<ApiEnvelope<ProfileRelationDto>>

    @POST("user/{username}/follow")
    suspend fun followUser(
        @Path("username") username: String,
    ): Response<ApiEnvelope<FollowPayloadDto>>

    @DELETE("user/{username}/follow")
    suspend fun unfollowUser(
        @Path("username") username: String,
    ): Response<ApiEnvelope<FollowPayloadDto>>

    @POST("user/{username}/block")
    suspend fun blockUser(
        @Path("username") username: String,
    ): Response<ApiEnvelope<BlockPayloadDto>>

    @DELETE("user/{username}/block")
    suspend fun unblockUser(
        @Path("username") username: String,
    ): Response<ApiEnvelope<BlockPayloadDto>>

    @PATCH("user/profile")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): Response<ApiEnvelope<ProfilePayloadDto>>

    @PUT("user/locale")
    suspend fun updateLocale(@Body body: UpdateLocaleRequest): Response<ApiEnvelope<LocaleDto>>

    @GET("notifications")
    suspend fun getNotifications(
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
    ): Response<ApiEnvelope<NotificationListDto>>

    @POST("notifications/read")
    suspend fun markNotificationsRead(
        @Body body: MarkNotificationsReadRequest,
    ): Response<ApiEnvelope<MarkNotificationsReadDto>>

    @GET("push/android-config")
    suspend fun getPushConfig(): Response<ApiEnvelope<PushConfigDto>>

    @POST("push/devices")
    suspend fun registerPushDevice(
        @Body body: RegisterPushDeviceRequest,
    ): Response<ApiEnvelope<PushDeviceResponse>>

    @DELETE("push/devices")
    suspend fun unregisterPushDevice(
        @Body body: UnregisterPushDeviceRequest,
    ): Response<ApiEnvelope<PushDeviceResponse>>

    @GET("library/games")
    suspend fun getLibraryGames(): Response<ApiEnvelope<LibraryGamesPayloadDto>>

    @GET("games")
    suspend fun getGames(
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
        @Query("q") query: String? = null,
        @Query("genre") genre: String? = null,
        @Query("platform") platform: String? = null,
    ): Response<ApiEnvelope<CatalogGamesPayloadDto>>

    @GET("games/{id}")
    suspend fun getGame(
        @Path("id") id: String,
    ): Response<ApiEnvelope<CatalogGamePayloadDto>>

    @GET("genres")
    suspend fun getGenres(): Response<ApiEnvelope<CatalogGenresPayloadDto>>

    @GET("developers/{id}")
    suspend fun getDeveloper(
        @Path("id") id: String,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
    ): Response<ApiEnvelope<DeveloperPayloadDto>>

    @GET("games")
    suspend fun getDeveloperGames(
        @Query("developer_id") developerId: String,
        @Query("platform") platform: String,
        @Query("limit") limit: Int,
        @Query("offset") offset: Int,
    ): Response<ApiEnvelope<CatalogGamesPayloadDto>>

    @GET("search")
    suspend fun search(
        @Query("q") query: String,
        @Query("limit") limit: Int,
    ): Response<ApiEnvelope<SearchPayloadDto>>

    @GET("play/{id}/players")
    suspend fun getGamePlayers(
        @Path("id") id: String,
    ): Response<ApiEnvelope<GamePlayersPayloadDto>>

    @POST("play/{id}/start")
    suspend fun startPlay(
        @Path("id") id: String,
    ): Response<ApiEnvelope<PlayStatePayloadDto>>

    @POST("play/{id}/end")
    suspend fun endPlay(
        @Path("id") id: String,
    ): Response<ApiEnvelope<PlayStatePayloadDto>>

    @POST("play/{id}/heartbeat")
    suspend fun heartbeatPlay(
        @Path("id") id: String,
    ): Response<ApiEnvelope<PlayStatePayloadDto>>

    @GET("notifications/preferences")
    suspend fun getNotificationPreferences(): Response<ApiEnvelope<NotificationPreferencesPayloadDto>>

    @PUT("notifications/preferences")
    suspend fun updateNotificationPreferences(
        @Body body: UpdateNotificationPreferencesRequest,
    ): Response<ApiEnvelope<NotificationPreferencesPayloadDto>>

    @GET("emojis")
    suspend fun getEmojis(
        @Query("page") page: Int,
        @Query("limit") limit: Int,
    ): Response<ApiEnvelope<EmojiListDto>>

    @GET("emojis/name/{name}")
    suspend fun getEmojiByName(
        @Path("name") name: String,
    ): Response<ApiEnvelope<EmojiPayloadDto>>

    @POST("emojis")
    suspend fun createEmoji(
        @Body body: EmojiRegisterRequest,
    ): Response<ApiEnvelope<EmojiPayloadDto>>

    @PATCH("emojis/{id}")
    suspend fun updateEmoji(
        @Path("id") id: String,
        @Body body: EmojiUpdateRequest,
    ): Response<ApiEnvelope<EmojiPayloadDto>>

    @DELETE("emojis/{id}")
    suspend fun deleteEmoji(
        @Path("id") id: String,
    ): Response<ApiEnvelope<EmojiDeletedDto>>

    @GET("messages")
    suspend fun getConversations(): Response<ApiEnvelope<ConversationListDto>>

    @GET("messages/pinned")
    suspend fun getPinnedChats(): Response<ApiEnvelope<PinnedChatsDto>>

    @PUT("messages/pinned")
    suspend fun savePinnedChats(
        @Body body: SavePinnedChatsRequest,
    ): Response<ApiEnvelope<PinnedChatsDto>>

    @GET("link/preview")
    suspend fun getLinkPreview(
        @Query("url") url: String,
    ): Response<ApiEnvelope<LinkPreviewDto?>>

    @GET("messages/{id}")
    suspend fun getMessages(
        @Path("id") id: String,
        @Query("limit") limit: Int,
        @Query("before") before: String? = null,
    ): Response<ApiEnvelope<MessageHistoryDto>>

    @POST("messages/request")
    suspend fun requestConversation(
        @Body body: RequestConversationRequest,
    ): Response<ApiEnvelope<ConversationPayloadDto>>

    @POST("messages/{id}/accept")
    suspend fun acceptConversation(
        @Path("id") id: String,
    ): Response<ApiEnvelope<ConversationPayloadDto>>

    @DELETE("messages/{id}")
    suspend fun deleteConversation(
        @Path("id") id: String,
    ): Response<ApiEnvelope<ConversationPayloadDto>>

    @PUT("messages/{id}/{msgId}")
    suspend fun editMessage(
        @Path("id") id: String,
        @Path("msgId") msgId: String,
        @Body body: EditMessageRequest,
    ): Response<ApiEnvelope<MessagePayloadDto>>

    @DELETE("messages/{id}/{msgId}")
    suspend fun deleteMessage(
        @Path("id") id: String,
        @Path("msgId") msgId: String,
    ): Response<ApiEnvelope<MessagePayloadDto>>

    @PUT("messages/{id}/{msgId}/pin")
    suspend fun pinMessage(
        @Path("id") id: String,
        @Path("msgId") msgId: String,
    ): Response<ApiEnvelope<MessagePinDto>>

    @DELETE("messages/{id}/{msgId}/pin")
    suspend fun unpinMessage(
        @Path("id") id: String,
        @Path("msgId") msgId: String,
    ): Response<ApiEnvelope<MessagePinDto>>

    @PUT("messages/{id}/{msgId}/reaction")
    suspend fun addReaction(
        @Path("id") id: String,
        @Path("msgId") msgId: String,
        @Body body: MessageReactionRequest,
    ): Response<ApiEnvelope<MessageReactionsDto>>

    @DELETE("messages/{id}/{msgId}/reaction")
    suspend fun removeReaction(
        @Path("id") id: String,
        @Path("msgId") msgId: String,
    ): Response<ApiEnvelope<MessageReactionsDto>>

    @GET("messages/drafts")
    suspend fun getDrafts(): Response<ApiEnvelope<DraftListDto>>

    @PUT("messages/drafts/{id}")
    suspend fun saveDraft(
        @Path("id") id: String,
        @Body body: DraftRequest,
    ): Response<ApiEnvelope<ConversationDraftDto>>

    @POST("messages/notes")
    suspend fun ensureNotesConversation(): Response<ApiEnvelope<ConversationPayloadDto>>

    @GET("messages/member-candidates")
    suspend fun getMemberCandidates(
        @Query("q") query: String = "",
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0,
        @Query("conversation_id") conversationId: String? = null,
    ): Response<ApiEnvelope<MemberCandidatesDto>>

    @GET("messages/member-keys")
    suspend fun getMemberKeys(
        @Query("ids") ids: String,
    ): Response<ApiEnvelope<MemberKeysDto>>

    @POST("messages/groups")
    suspend fun createGroup(
        @Body body: CreateGroupRequest,
    ): Response<ApiEnvelope<GroupPayloadDto>>

    @GET("messages/{id}/group")
    suspend fun getGroup(
        @Path("id") id: String,
    ): Response<ApiEnvelope<GroupPayloadDto>>

    @PUT("messages/{id}/group")
    suspend fun updateGroup(
        @Path("id") id: String,
        @Body body: UpdateGroupRequest,
    ): Response<ApiEnvelope<GroupPayloadDto>>

    @POST("messages/{id}/members")
    suspend fun inviteGroupMembers(
        @Path("id") id: String,
        @Body body: InviteGroupMembersRequest,
    ): Response<ApiEnvelope<GroupPayloadDto>>

    @DELETE("messages/{id}/members/{userId}")
    suspend fun removeGroupMember(
        @Path("id") id: String,
        @Path("userId") userId: String,
    ): Response<ApiEnvelope<GroupPayloadDto>>

    @POST("messages/{id}/leave")
    suspend fun leaveGroup(
        @Path("id") id: String,
    ): Response<Unit>

    @GET("messages/{id}/scheduled")
    suspend fun getScheduledMessages(
        @Path("id") id: String,
    ): Response<ApiEnvelope<ScheduledMessagesDto>>

    @POST("messages/{id}/scheduled")
    suspend fun scheduleMessage(
        @Path("id") id: String,
        @Body body: ScheduleMessageRequest,
    ): Response<ApiEnvelope<MessagePayloadDto>>

    @DELETE("messages/{id}/scheduled/{msgId}")
    suspend fun cancelScheduledMessage(
        @Path("id") id: String,
        @Path("msgId") msgId: String,
    ): Response<Unit>

    @Multipart
    @POST("messages/{id}/{msgId}/transcribe")
    suspend fun transcribeVoiceMessage(
        @Path("id") id: String,
        @Path("msgId") msgId: String,
        @Part("index") index: okhttp3.RequestBody,
        @Part file: MultipartBody.Part,
    ): Response<ApiEnvelope<TranscriptsPayloadDto>>

    @GET("inventory")
    suspend fun getInventory(): Response<ApiEnvelope<InventoryPayloadDto>>

    @POST("inventory/{userItemId}/equip")
    suspend fun equipBadge(
        @Path("userItemId") userItemId: String,
        @Body body: EquipBadgeRequest,
    ): Response<ApiEnvelope<EquipPayloadDto>>

    @DELETE("inventory/{userItemId}/unequip")
    suspend fun unequipBadge(
        @Path("userItemId") userItemId: String,
    ): Response<ApiEnvelope<EquipPayloadDto>>

    @PUT("inventory/reorder")
    suspend fun reorderBadges(
        @Body body: ReorderBadgesRequest,
    ): Response<Unit>

    @POST("payments/crystal")
    suspend fun createCrystalPayment(): Response<ApiEnvelope<CreatedPaymentDto>>

    @POST("payments/topup")
    suspend fun createTopUpPayment(
        @Body body: TopUpRequest,
    ): Response<ApiEnvelope<CreatedPaymentDto>>

    @GET("payments/{id}")
    suspend fun getPayment(
        @Path("id") id: String,
    ): Response<ApiEnvelope<PaymentStatusDto>>

    @POST("payments/wallet")
    suspend fun payWithWallet(
        @Body body: WalletPaymentRequest,
    ): Response<ApiEnvelope<WalletPaymentPayloadDto>>

    @GET("games/{id}/saves")
    suspend fun getGameSaves(
        @Path("id") id: String,
    ): Response<ApiEnvelope<GameSavesPayloadDto>>

    @PUT("games/{id}/saves")
    suspend fun putGameSaves(
        @Path("id") id: String,
        @Body body: GameSavesUpdateRequest,
    ): Response<ApiEnvelope<GameSavesUpdatePayloadDto>>

    @GET("play/{id}/session")
    suspend fun getGamePlaySession(
        @Path("id") id: String,
    ): Response<ApiEnvelope<GameSessionPayloadDto>>

    @GET("app/update")
    suspend fun checkAppUpdate(
        @Query("platform") platform: String,
        @Query("version_code") versionCode: Int,
    ): Response<ApiEnvelope<AppUpdateDto>>
}

