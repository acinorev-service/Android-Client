package ru.fet1sov.akinorev.feature.messages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.GroupMember
import ru.fet1sov.akinorev.ui.components.GroupNoAvatar
import ru.fet1sov.akinorev.ui.components.UserAvatar

data class TypingUserUi(
    val userId: String,
    val username: String,
    val avatar: String,
    val isSubscribed: Boolean = false,
    val nameColor: String = "",
    val nameAnimation: String = "",
)

internal fun resolveGroupTypingUsers(
    userIds: List<String>,
    members: List<GroupMember>,
): List<TypingUserUi> {
    if (userIds.isEmpty()) return emptyList()
    val byId = members.associateBy { it.userId }
    return userIds.map { id ->
        val member = byId[id]
        TypingUserUi(
            userId = id,
            username = member?.username.orEmpty(),
            avatar = member?.avatar.orEmpty(),
            isSubscribed = member?.isSubscribed == true,
            nameColor = member?.nameColor.orEmpty(),
            nameAnimation = member?.nameAnimation.orEmpty(),
        )
    }
}

@Composable
internal fun groupTypingLabel(
    users: List<TypingUserUi>,
    count: Int,
): String {
    val visible = users.take(MaxGroupTypingUsers)
    return when {
        count <= 0 -> stringResource(R.string.messages_typing_many)
        count == 1 -> {
            val name = visible.firstOrNull()?.username.orEmpty()
            if (name.isNotBlank()) {
                stringResource(R.string.messages_typing_user, name)
            } else {
                stringResource(R.string.messages_typing_unknown)
            }
        }

        count == 2 && visible.size == 2 && visible.all { it.username.isNotBlank() } ->
            stringResource(R.string.messages_typing_two, visible[0].username, visible[1].username)

        else -> stringResource(R.string.messages_typing_many)
    }
}

@Composable
internal fun GroupTypingStatusAvatars(
    users: List<TypingUserUi>,
    count: Int,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val showAvatars = count in 1..MaxGroupTypingUsers && users.size == count
    if (!showAvatars) {
        GroupNoAvatar(size = size, modifier = modifier)
        return
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        users.forEach { user ->
            UserAvatar(
                avatar = user.avatar,
                userId = user.userId,
                username = user.username,
                size = size,
                isSubscribed = user.isSubscribed,
                showSubscriptionBadge = false,
                shape = CircleShape,
            )
        }
    }
}

internal const val MaxGroupTypingUsers = 2
