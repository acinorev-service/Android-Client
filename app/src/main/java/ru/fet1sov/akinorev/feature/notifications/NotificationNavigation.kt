package ru.fet1sov.akinorev.feature.notifications

import ru.fet1sov.akinorev.model.NotificationType

internal sealed interface NotificationTarget {
    data class Post(val postId: String, val commentId: String?) : NotificationTarget

    data class Profile(val username: String) : NotificationTarget

    data object None : NotificationTarget
}

internal fun NotificationUi.primaryTarget(): NotificationTarget {
    val post = postId?.takeIf { it.isNotBlank() }
    if (opensPost() && post != null) {
        return NotificationTarget.Post(post, commentId?.takeIf { it.isNotBlank() })
    }
    val username = actorUsername.takeIf { it.isNotBlank() }
    return if (username != null) NotificationTarget.Profile(username) else NotificationTarget.None
}

internal fun NotificationUi.opensPost(): Boolean = when (type) {
    NotificationType.Like,
    NotificationType.Comment,
    NotificationType.Reply,
    NotificationType.Mention -> true

    else -> false
}
