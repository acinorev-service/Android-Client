package ru.fet1sov.akinorev.feature.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.CommunityPost
import ru.fet1sov.akinorev.model.localizedPostText
import ru.fet1sov.akinorev.ui.components.StyledName
import ru.fet1sov.akinorev.ui.components.UserAvatar
import ru.fet1sov.akinorev.ui.format.rememberScheduledAtLabel
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import java.util.Locale

@Composable
fun ScheduledPostCard(
    post: CommunityPost,
    emojiUrls: Map<String, String>,
    isPending: Boolean,
    onOpenProfile: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = navigationPalette()
    val author = post.author
    val language = Locale.getDefault().language
    val content = localizedPostText(post.content, language)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 4.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(palette.bar)
                .border(1.dp, ScheduledColor.copy(alpha = 0.4f), shape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            enabled = author.username.isNotBlank(),
                            onClick = { onOpenProfile(author.username) },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    UserAvatar(
                        avatar = author.avatarPath,
                        userId = author.id,
                        username = author.username,
                        size = 40.dp,
                        isSubscribed = author.isSubscribed,
                        showSubscriptionBadge = false,
                        shape = CircleShape,
                    )
                    if (author.username.isNotBlank()) {
                        StyledName(
                            text = author.username,
                            nameColor = if (author.isSubscribed) author.nameColor else "",
                            nameAnimation = if (author.isSubscribed) author.nameAnimation else "",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fallbackColor = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    ScheduledBadge()
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ManagePostButton(
                        icon = AppIconKind.Pencil,
                        tint = palette.textPrimary,
                        contentDescription = stringResource(R.string.community_posts_edit),
                        enabled = !isPending,
                        onClick = onEdit,
                    )
                    ManagePostButton(
                        icon = AppIconKind.Trashbin,
                        tint = palette.textMuted,
                        contentDescription = stringResource(R.string.community_posts_cancel_schedule),
                        enabled = !isPending,
                        onClick = onDelete,
                    )
                }
            }

            PostContent(
                source = content,
                images = post.images,
                emojiUrls = emojiUrls,
            )

            Row(
                modifier = Modifier.padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AppIcon(
                    kind = AppIconKind.Calendar,
                    tint = ScheduledColor,
                    contentDescription = null,
                    size = 14.dp,
                )
                Text(
                    text = rememberScheduledAtLabel(post.scheduledAtMillis),
                    color = ScheduledColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun ScheduledBadge() {
    Surface(
        shape = RoundedCornerShape(50),
        color = ScheduledColor.copy(alpha = 0.1f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppIcon(
                kind = AppIconKind.Calendar,
                tint = ScheduledColor,
                contentDescription = null,
                size = 12.dp,
            )
            Text(
                text = stringResource(R.string.community_posts_scheduled_label).uppercase(),
                color = ScheduledColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.4.sp,
            )
        }
    }
}

@Composable
private fun ManagePostButton(
    icon: AppIconKind,
    tint: Color,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.Transparent,
    ) {
        Box(
            modifier = Modifier.size(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = icon,
                tint = tint,
                contentDescription = contentDescription,
                size = 18.dp,
            )
        }
    }
}

private val ScheduledColor = Color(0xFFF97316)
