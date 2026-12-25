package ru.fet1sov.akinorev.feature.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.community.CommunityRepository
import ru.fet1sov.akinorev.data.community.ImageUploadResult
import ru.fet1sov.akinorev.data.community.MaxPostImages
import ru.fet1sov.akinorev.data.emojis.EmojisRepository
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.feature.profile.ComposerImageUi
import ru.fet1sov.akinorev.feature.profile.PostActionError
import ru.fet1sov.akinorev.feature.profile.RepostDialogUiState
import ru.fet1sov.akinorev.feature.profile.ReportDialogUiState
import ru.fet1sov.akinorev.feature.profile.toPostActionError
import ru.fet1sov.akinorev.model.CommunityPost
import ru.fet1sov.akinorev.model.PostImage
import ru.fet1sov.akinorev.model.collectEmojiNames
import ru.fet1sov.akinorev.model.postLocaleTag
import java.util.Locale
import java.util.UUID

data class PostDetailUiState(
    val post: CommunityPost? = null,
    val emojiUrls: Map<String, String> = emptyMap(),
    val isLoading: Boolean = true,
    val loadError: PostActionError? = null,
    val isPending: Boolean = false,
    val isReported: Boolean = false,
    val actionError: PostActionError? = null,
    val isAuthenticated: Boolean = false,
    val repost: RepostDialogUiState = RepostDialogUiState(),
    val report: ReportDialogUiState = ReportDialogUiState(),
)

class PostDetailViewModel(
    private val postId: String,
    private val communityRepository: CommunityRepository,
    private val authRepository: AuthRepository,
    private val emojisRepository: EmojisRepository,
    private val languageTagProvider: () -> String = { Locale.getDefault().language },
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(PostDetailUiState())
    val uiState: StateFlow<PostDetailUiState> = mutableUiState.asStateFlow()

    private var loadJob: Job? = null
    private var emojiJob: Job? = null
    private var viewed = false

    init {
        observeSession()
        load()
    }

    fun retry() {
        if (mutableUiState.value.isLoading) return
        load()
    }

    fun dismissActionError() {
        mutableUiState.update { it.copy(actionError = null) }
    }

    fun toggleLike() {
        val state = mutableUiState.value
        if (!state.isAuthenticated) {
            mutableUiState.update { it.copy(actionError = PostActionError.Unauthorized) }
            return
        }
        if (state.isPending) return
        val item = state.post ?: return
        val target = item.target
        if (target.author.username.isBlank()) return

        val nextLiked = !target.likedByMe
        mutableUiState.update { it.copy(isPending = true) }
        updatePostTarget {
            it.copy(
                likedByMe = nextLiked,
                likesCount = (it.likesCount + if (nextLiked) 1 else -1).coerceAtLeast(0),
            )
        }

        viewModelScope.launch {
            when (val result = communityRepository.setLiked(target.author.username, target.id, nextLiked)) {
                is AuthResult.Success -> updatePostTarget {
                    it.copy(likedByMe = result.value.likedByMe, likesCount = result.value.likesCount)
                }

                is AuthResult.Failure -> {
                    updatePostTarget {
                        it.copy(likedByMe = target.likedByMe, likesCount = target.likesCount)
                    }
                    mutableUiState.update { it.copy(actionError = result.error.toPostActionError()) }
                }
            }
            mutableUiState.update { it.copy(isPending = false) }
        }
    }

    fun toggleRepost() {
        val state = mutableUiState.value
        if (!state.isAuthenticated) {
            mutableUiState.update { it.copy(actionError = PostActionError.Unauthorized) }
            return
        }
        val item = state.post ?: return
        val target = item.target
        if (target.author.username.isBlank()) return

        if (!target.repostedByMe) {
            mutableUiState.update { it.copy(repost = RepostDialogUiState(post = item)) }
            return
        }
        if (state.isPending) return

        mutableUiState.update { it.copy(isPending = true) }
        updatePostTarget {
            it.copy(repostedByMe = false, repostsCount = (it.repostsCount - 1).coerceAtLeast(0))
        }
        viewModelScope.launch {
            when (val result = communityRepository.setReposted(
                username = target.author.username,
                postId = target.id,
                reposted = false,
                content = emptyMap(),
                images = emptyList(),
            )) {
                is AuthResult.Success -> updatePostTarget {
                    it.copy(
                        repostedByMe = result.value.repostedByMe,
                        repostsCount = result.value.repostsCount,
                    )
                }

                is AuthResult.Failure -> {
                    updatePostTarget {
                        it.copy(repostedByMe = target.repostedByMe, repostsCount = target.repostsCount)
                    }
                    mutableUiState.update { it.copy(actionError = result.error.toPostActionError()) }
                }
            }
            mutableUiState.update { it.copy(isPending = false) }
        }
    }

    fun dismissRepost() {
        if (mutableUiState.value.repost.isSubmitting) return
        mutableUiState.update { it.copy(repost = RepostDialogUiState()) }
    }

    fun confirmRepost(caption: String, imageUris: List<String>) {
        val state = mutableUiState.value
        val post = state.repost.post ?: return
        if (state.repost.isSubmitting) return
        val target = post.target
        if (target.author.username.isBlank()) return

        val images = imageUris.take(MaxPostImages).map { uri ->
            ComposerImageUi(id = UUID.randomUUID().toString(), uri = uri)
        }
        mutableUiState.update { it.copy(repost = it.repost.copy(isSubmitting = true, error = null)) }
        viewModelScope.launch {
            when (val upload = uploadImages(images)) {
                is DetailImageUploadFailure -> mutableUiState.update {
                    it.copy(repost = it.repost.copy(isSubmitting = false, error = upload.error))
                }

                is DetailImageUploadSuccess -> {
                    val content = caption.trim().takeIf { it.isNotBlank() }
                        ?.let { mapOf(postLocaleTag(languageTagProvider()) to it) }
                        .orEmpty()
                    when (val result = communityRepository.setReposted(
                        username = target.author.username,
                        postId = target.id,
                        reposted = true,
                        content = content,
                        images = upload.images,
                    )) {
                        is AuthResult.Success -> {
                            updatePostTarget {
                                it.copy(
                                    repostedByMe = result.value.repostedByMe,
                                    repostsCount = result.value.repostsCount,
                                )
                            }
                            mutableUiState.update { it.copy(repost = RepostDialogUiState()) }
                        }

                        is AuthResult.Failure -> mutableUiState.update {
                            it.copy(
                                repost = it.repost.copy(
                                    isSubmitting = false,
                                    error = result.error.toPostActionError(),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    fun openReport() {
        val state = mutableUiState.value
        if (!state.isAuthenticated) {
            mutableUiState.update { it.copy(actionError = PostActionError.Unauthorized) }
            return
        }
        val post = state.post ?: return
        mutableUiState.update { it.copy(report = ReportDialogUiState(post = post)) }
    }

    fun dismissReport() {
        if (mutableUiState.value.report.isSubmitting) return
        mutableUiState.update { it.copy(report = ReportDialogUiState()) }
    }

    fun onReportReasonChange(reason: String) {
        mutableUiState.update { it.copy(report = it.report.copy(reason = reason, error = null)) }
    }

    fun onReportCommentChange(comment: String) {
        mutableUiState.update {
            it.copy(report = it.report.copy(comment = comment.take(ReportCommentMaxLength), error = null))
        }
    }

    fun submitReport() {
        val state = mutableUiState.value
        val post = state.report.post ?: return
        if (!state.report.canSubmit) return
        val target = post.target
        if (target.author.username.isBlank()) return

        mutableUiState.update { it.copy(report = it.report.copy(isSubmitting = true, error = null)) }
        viewModelScope.launch {
            when (val result = communityRepository.reportPost(
                username = target.author.username,
                postId = target.id,
                reason = state.report.reason,
                comment = state.report.comment.trim(),
            )) {
                is AuthResult.Success -> mutableUiState.update {
                    it.copy(
                        report = ReportDialogUiState(),
                        isReported = true,
                    )
                }

                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(
                        report = it.report.copy(
                            isSubmitting = false,
                            error = result.error.toPostActionError(),
                        ),
                    )
                }
            }
        }
    }

    fun onCommentsCountChanged(count: Int) {
        updatePostTarget { it.copy(commentsCount = count.coerceAtLeast(0)) }
    }

    private fun observeSession() {
        viewModelScope.launch {
            authRepository.session.collect { session ->
                mutableUiState.update { it.copy(isAuthenticated = session is SessionState.Authorized) }
            }
        }
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            mutableUiState.update { it.copy(isLoading = it.post == null, loadError = null) }
            when (val result = communityRepository.fetchPost(postId)) {
                is AuthResult.Success -> {
                    mutableUiState.update {
                        it.copy(
                            post = result.value,
                            isLoading = false,
                            loadError = null,
                        )
                    }
                    registerView(result.value)
                    resolveEmojiUrls()
                }

                is AuthResult.Failure -> mutableUiState.update {
                    it.copy(
                        isLoading = false,
                        loadError = result.error.toPostActionError(),
                    )
                }
            }
        }
    }

    private fun registerView(post: CommunityPost) {
        if (viewed) return
        val target = post.target
        if (target.id.isBlank() || target.author.username.isBlank()) return
        viewed = true
        viewModelScope.launch {
            communityRepository.registerView(target.author.username, target.id)
        }
    }

    private fun updatePostTarget(transform: (CommunityPost) -> CommunityPost) {
        mutableUiState.update { state ->
            state.copy(post = state.post?.mapTarget(transform))
        }
    }

    private fun resolveEmojiUrls() {
        val state = mutableUiState.value
        val post = state.post ?: return
        val names = buildList {
            post.content.values.forEach { addAll(collectEmojiNames(it)) }
            post.repostContent.values.forEach { addAll(collectEmojiNames(it)) }
            post.commentsPreview.forEach { addAll(collectEmojiNames(it.content)) }
        }.filter { it !in state.emojiUrls }.distinct()
        if (names.isEmpty()) return

        emojiJob?.cancel()
        emojiJob = viewModelScope.launch {
            val resolved = emojisRepository.resolveUrls(names)
            if (resolved.isNotEmpty()) {
                mutableUiState.update { it.copy(emojiUrls = it.emojiUrls + resolved) }
            }
        }
    }

    private suspend fun uploadImages(images: List<ComposerImageUi>): DetailImageUpload {
        val uploaded = mutableListOf<PostImage>()
        images.forEach { image ->
            val existing = image.asPostImage()
            if (existing != null) {
                uploaded += existing
                return@forEach
            }
            val uri = image.uri ?: return@forEach
            when (val result = communityRepository.uploadImage(uri)) {
                is ImageUploadResult.Success -> uploaded += PostImage(
                    url = result.image.url,
                    mime = result.image.mime,
                    size = result.image.size,
                )

                ImageUploadResult.Unsupported -> return DetailImageUploadFailure(PostActionError.ImageUnsupported)
                ImageUploadResult.TooLarge -> return DetailImageUploadFailure(PostActionError.ImageTooLarge)
                ImageUploadResult.Unreadable -> return DetailImageUploadFailure(PostActionError.ImageUnreadable)
                is ImageUploadResult.Failure -> return DetailImageUploadFailure(result.error.toPostActionError())
            }
        }
        return DetailImageUploadSuccess(uploaded)
    }

    companion object {
        private const val ReportCommentMaxLength = 500

        fun factory(postId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                PostDetailViewModel(
                    postId = postId,
                    communityRepository = application.container.communityRepository,
                    authRepository = application.container.authRepository,
                    emojisRepository = application.container.emojisRepository,
                )
            }
        }
    }
}

private sealed interface DetailImageUpload

private data class DetailImageUploadSuccess(val images: List<PostImage>) : DetailImageUpload

private data class DetailImageUploadFailure(val error: PostActionError) : DetailImageUpload
