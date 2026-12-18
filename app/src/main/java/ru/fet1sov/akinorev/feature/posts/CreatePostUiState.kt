package ru.fet1sov.akinorev.feature.posts

import androidx.compose.runtime.Immutable
import ru.fet1sov.akinorev.feature.profile.ComposerImageUi
import ru.fet1sov.akinorev.feature.profile.PostActionError
import ru.fet1sov.akinorev.model.CommunityPost

@Immutable
data class CreatePostUiState(
    val isOpen: Boolean = false,
    val content: Map<String, String> = mapOf("ru" to "", "en" to ""),
    val activeLocale: String = "ru",
    val images: List<ComposerImageUi> = emptyList(),
    val scheduledAtMillis: Long? = null,
    val isSchedulePickerOpen: Boolean = false,
    val isPublishing: Boolean = false,
    val error: PostActionError? = null,
) {
    val hasContent: Boolean
        get() = content.values.any { it.isNotBlank() }

    val canPublish: Boolean
        get() = !isPublishing && hasContent
}

sealed interface CreatePostEvent {
    data class Published(
        val post: CommunityPost,
        val scheduledAtMillis: Long?,
    ) : CreatePostEvent
}
