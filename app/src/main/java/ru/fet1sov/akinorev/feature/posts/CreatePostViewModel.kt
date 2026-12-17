package ru.fet1sov.akinorev.feature.posts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.community.CommunityRepository
import ru.fet1sov.akinorev.data.community.ImageUploadResult
import ru.fet1sov.akinorev.data.community.MaxPostImages
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.feature.profile.ComposerImageUi
import ru.fet1sov.akinorev.feature.profile.PostActionError
import ru.fet1sov.akinorev.feature.profile.toPostActionError
import ru.fet1sov.akinorev.model.PostImage
import ru.fet1sov.akinorev.model.PostLocales
import ru.fet1sov.akinorev.model.appendImageMarkers
import ru.fet1sov.akinorev.model.filledPostContent
import ru.fet1sov.akinorev.model.isValidScheduledPostTime
import ru.fet1sov.akinorev.model.postLocaleTag
import ru.fet1sov.akinorev.model.rebuildImageMarkers
import ru.fet1sov.akinorev.model.scheduledPostTimeIso
import java.util.Locale
import java.util.UUID

class CreatePostViewModel(
    private val communityRepository: CommunityRepository,
    private val authRepository: AuthRepository,
    private val languageTagProvider: () -> String = { Locale.getDefault().language },
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(
        CreatePostUiState(activeLocale = postLocaleTag(languageTagProvider())),
    )
    val uiState: StateFlow<CreatePostUiState> = mutableUiState.asStateFlow()

    private val mutableEvents = MutableSharedFlow<CreatePostEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<CreatePostEvent> = mutableEvents.asSharedFlow()

    fun open() {
        if (mutableUiState.value.isPublishing) return
        mutableUiState.value = CreatePostUiState(
            isOpen = true,
            content = emptyContent(),
            activeLocale = postLocaleTag(languageTagProvider()),
        )
    }

    fun dismiss() {
        if (mutableUiState.value.isPublishing) return
        mutableUiState.value = CreatePostUiState(activeLocale = postLocaleTag(languageTagProvider()))
    }

    fun onTextChange(locale: String, text: String) {
        if (locale !in PostLocales) return
        mutableUiState.update { state ->
            state.copy(
                content = state.content + (locale to text.take(PostMaxLength)),
                error = null,
            )
        }
    }

    fun onLocaleChange(locale: String) {
        if (locale !in PostLocales) return
        mutableUiState.update { it.copy(activeLocale = locale) }
    }

    fun onImagesPicked(uris: List<String>) {
        if (uris.isEmpty()) return
        mutableUiState.update { state ->
            val remaining = MaxPostImages - state.images.size
            if (remaining <= 0) return@update state

            val accepted = uris.take(remaining)
            val firstIndex = state.images.size
            val images = state.images + accepted.map { uri ->
                ComposerImageUi(id = UUID.randomUUID().toString(), uri = uri)
            }
            val active = state.activeLocale
            val content = state.content + (
                active to appendImageMarkers(
                    state.content[active].orEmpty(),
                    firstIndex = firstIndex,
                    count = accepted.size,
                )
                )
            state.copy(images = images, content = content, error = null)
        }
    }

    fun removeImage(id: String) {
        mutableUiState.update { state ->
            val images = state.images.filterNot { it.id == id }
            if (images.size == state.images.size) return@update state
            state.copy(
                images = images,
                content = rebuildImageMarkers(state.content, images.size),
                error = null,
            )
        }
    }

    fun appendEmoji(name: String) {
        val state = mutableUiState.value
        if (!state.isOpen || state.isPublishing) return
        val marker = ":$name:"
        val active = state.activeLocale
        val current = state.content[active].orEmpty()
        val separator = if (current.isEmpty() || current.last().isWhitespace()) "" else " "
        if (current.length + separator.length + marker.length > PostMaxLength) return
        mutableUiState.update {
            it.copy(
                content = it.content + (active to current + separator + marker),
                error = null,
            )
        }
    }

    fun openSchedulePicker() {
        val state = mutableUiState.value
        if (!state.isOpen || !state.hasContent || state.isPublishing) return
        mutableUiState.update { it.copy(isSchedulePickerOpen = true, error = null) }
    }

    fun closeSchedulePicker() {
        mutableUiState.update { it.copy(isSchedulePickerOpen = false) }
    }

    fun applySchedule(millis: Long) {
        if (!isValidScheduledPostTime(millis, nowMillisProvider())) {
            mutableUiState.update {
                it.copy(
                    isSchedulePickerOpen = false,
                    error = PostActionError.InvalidSchedule,
                )
            }
            return
        }
        mutableUiState.update {
            it.copy(
                scheduledAtMillis = millis,
                isSchedulePickerOpen = false,
                error = null,
            )
        }
    }

    fun clearSchedule() {
        mutableUiState.update {
            it.copy(
                scheduledAtMillis = null,
                isSchedulePickerOpen = false,
                error = null,
            )
        }
    }

    fun publish() {
        val state = mutableUiState.value
        if (state.isPublishing) return

        val content = filledPostContent(state.content)
        if (content.isEmpty()) {
            mutableUiState.update { it.copy(error = PostActionError.BadRequest) }
            return
        }

        val username = (authRepository.session.value as? SessionState.Authorized)?.user?.username
        if (username.isNullOrBlank()) {
            mutableUiState.update { it.copy(error = PostActionError.Unauthorized) }
            return
        }

        val scheduledAtMillis = state.scheduledAtMillis
        val scheduledIso = scheduledAtMillis?.let(::scheduledPostTimeIso)
        mutableUiState.update { it.copy(isPublishing = true, error = null) }

        viewModelScope.launch {
            when (val upload = uploadImages(state.images)) {
                is ImageUploadFailure -> mutableUiState.update {
                    it.copy(isPublishing = false, error = upload.error)
                }

                is ImageUploadSuccess -> when (
                    val result = communityRepository.createPost(
                        username = username,
                        content = content,
                        images = upload.images,
                        scheduledAt = scheduledIso,
                    )
                ) {
                    is AuthResult.Success -> {
                        val post = result.value
                        mutableUiState.value = CreatePostUiState(
                            activeLocale = postLocaleTag(languageTagProvider()),
                        )
                        mutableEvents.emit(CreatePostEvent.Published(post = post, scheduledAtMillis = scheduledAtMillis))
                    }

                    is AuthResult.Failure -> mutableUiState.update {
                        it.copy(
                            isPublishing = false,
                            error = result.error.toCreatePostError(scheduled = scheduledAtMillis != null),
                        )
                    }
                }
            }
        }
    }

    fun clearError() {
        mutableUiState.update { it.copy(error = null) }
    }

    private suspend fun uploadImages(images: List<ComposerImageUi>): ImageUpload {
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

                ImageUploadResult.Unsupported -> return ImageUploadFailure(PostActionError.ImageUnsupported)
                ImageUploadResult.TooLarge -> return ImageUploadFailure(PostActionError.ImageTooLarge)
                ImageUploadResult.Unreadable -> return ImageUploadFailure(PostActionError.ImageUnreadable)
                is ImageUploadResult.Failure -> return ImageUploadFailure(result.error.toPostActionError())
            }
        }
        return ImageUploadSuccess(uploaded)
    }

    companion object {
        private const val PostMaxLength = 4000

        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as AcinorevApplication
                CreatePostViewModel(
                    communityRepository = application.container.communityRepository,
                    authRepository = application.container.authRepository,
                )
            }
        }
    }
}

private fun AuthError.toCreatePostError(scheduled: Boolean): PostActionError {
    if (scheduled && this is AuthError.Server && status == 400) {
        return PostActionError.InvalidSchedule
    }
    return toPostActionError()
}

private fun emptyContent(): Map<String, String> = PostLocales.associateWith { "" }

private sealed interface ImageUpload

private data class ImageUploadSuccess(val images: List<PostImage>) : ImageUpload

private data class ImageUploadFailure(val error: PostActionError) : ImageUpload
