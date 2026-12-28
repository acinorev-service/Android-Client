package ru.fet1sov.akinorev.feature.messages.chat

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.AttachmentKind
import ru.fet1sov.akinorev.model.DmReaction
import ru.fet1sov.akinorev.model.Emoji
import ru.fet1sov.akinorev.model.LinkPreview
import ru.fet1sov.akinorev.model.MessageDelivery
import ru.fet1sov.akinorev.ui.components.EmojiRichText
import ru.fet1sov.akinorev.ui.components.MarkdownText
import ru.fet1sov.akinorev.ui.components.ProfileName
import ru.fet1sov.akinorev.ui.components.RemoteImage
import ru.fet1sov.akinorev.ui.components.UserAvatar
import ru.fet1sov.akinorev.ui.components.resolveMediaUrl
import ru.fet1sov.akinorev.ui.format.extractMentionedUsernames
import ru.fet1sov.akinorev.ui.format.formatClock
import ru.fet1sov.akinorev.ui.format.isSingleEmojiText
import ru.fet1sov.akinorev.ui.format.singleEmojiMarker
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ChatBubble(
    ui: ChatMessageUi,
    palette: NavigationPalette,
    selectionMode: Boolean,
    pickerEmojis: List<Emoji>,
    emojiUrls: Map<String, String>,
    mentionProfiles: Map<String, MentionProfileUi>,
    imageLoader: suspend (Int) -> ByteArray?,
    audioState: AudioPlaybackUi?,
    onPlayAudio: (ChatAttachmentUi) -> Unit,
    onSeekAudio: (ChatAttachmentUi, Float) -> Unit,
    onOpenVideo: (ChatAttachmentUi) -> Unit,
    onOpenFile: (ChatAttachmentUi) -> Unit,
    onTranscribe: (Int) -> Unit,
    isSubscribed: Boolean,
    transcribing: Boolean,
    onLongPress: () -> Unit,
    onTap: () -> Unit,
    onOpenImage: (ChatAttachmentUi) -> Unit,
    onQuoteJump: (String) -> Unit,
    onRetry: () -> Unit,
    onQuote: () -> Unit,
    onReact: (String) -> Unit,
    onOpenForwardedProfile: () -> Unit,
    onOpenLink: (String) -> Unit,
    onOpenProfile: (String) -> Unit,
    onJoinGame: (String, String, String) -> Unit,
    senderPlaying: String = "",
    presenceKnown: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var armed by remember { mutableFloatStateOf(0f) }
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    var bubbleBounds by remember { mutableStateOf(Rect.Zero) }
    val attachmentBounds = remember { mutableStateMapOf<Int, Rect>() }
    val poofScale by animateFloatAsState(
        targetValue = if (ui.poofing) 0.6f else 1f,
        animationSpec = tween(durationMillis = 400),
        label = "poof-scale",
    )
    val poofAlpha by animateFloatAsState(
        targetValue = if (ui.poofing) 0f else 1f,
        animationSpec = tween(durationMillis = 400),
        label = "poof-alpha",
    )
    val poofOffset by animateFloatAsState(
        targetValue = if (ui.poofing) -18f else 0f,
        animationSpec = tween(durationMillis = 400),
        label = "poof-offset",
    )

    val stickerMarker = remember(ui.text, ui.attachments.size, ui.forwarded, ui.quoteMessageId, ui.gameInvite, ui.serviceEvent, ui.linkPreview, ui.reactions.size) {
        if (ui.attachments.isNotEmpty() || ui.forwarded || ui.quoteMessageId.isNotBlank() ||
            ui.gameInvite != null || ui.serviceEvent != null || ui.linkPreview != null ||
            ui.reactions.isNotEmpty()
        ) {
            null
        } else {
            val text = ui.text.trim()
            val marker = singleEmojiMarker(text)
            when {
                marker.isNotBlank() -> if (emojiUrls[marker] != null) StickerContent.Marker(marker) else null
                isSingleEmojiText(text) -> StickerContent.Unicode(text)
                else -> null
            }
        }
    }

    val bubbleColor = if (ui.isOwn) palette.textPrimary else palette.subtleSurface
    val contentColor = if (ui.isOwn) palette.bar else palette.textPrimary
    val shape = if (ui.isOwn) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 6.dp, bottomEnd = 16.dp)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { rowBounds = it.boundsInRoot() }
            .pointerInput(
                ui.id,
                ui.attachments,
                selectionMode,
                ui.poofing,
            ) {
                if (ui.poofing) return@pointerInput
                detectTapGestures(
                    onTap = { tapOffset ->
                        val tapInRoot = rowBounds.topLeft + tapOffset
                        if (!bubbleBounds.contains(tapInRoot)) return@detectTapGestures
                        if (selectionMode) {
                            onTap()
                        } else {
                            val attachment = ui.attachments.firstOrNull { attachment ->
                                attachmentBounds[attachment.index]?.contains(tapInRoot) == true
                            }
                            when (attachment?.kind) {
                                AttachmentKind.Image -> onOpenImage(attachment)
                                AttachmentKind.Audio -> onPlayAudio(attachment)
                                AttachmentKind.Video -> onOpenVideo(attachment)
                                AttachmentKind.Document -> onOpenFile(attachment)
                                else -> onTap()
                            }
                        }
                    },
                    onLongPress = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPress()
                    },
                )
            },
        horizontalArrangement = if (ui.isOwn) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (ui.senderAvatarSlot) {
            val canOpenSender = ui.senderUsername.isNotBlank()
            if (ui.showSenderAvatar) {
                UserAvatar(
                    avatar = ui.senderAvatar,
                    userId = ui.senderId,
                    username = ui.senderUsername,
                    size = SenderAvatarSize,
                    shape = CircleShape,
                    showSubscriptionBadge = false,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = canOpenSender) { onOpenProfile(ui.senderUsername) },
                )
            } else {
                Spacer(modifier = Modifier.size(SenderAvatarSize))
            }
            Spacer(modifier = Modifier.width(SenderAvatarGap))
        }
        Column(
            modifier = Modifier.widthIn(max = if (stickerMarker != null) MaxStickerWidth else MaxBubbleWidth),
            horizontalAlignment = if (ui.isOwn) Alignment.End else Alignment.Start,
        ) {
            if (!ui.isOwn && selectionMode && ui.isSelected && ui.delivery == MessageDelivery.Sent) {
                ReactionCarousel(
                    emojis = pickerEmojis,
                    activeName = ui.myReactionName,
                    palette = palette,
                    onPick = onReact,
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (ui.isOwn) Arrangement.End else Arrangement.Start,
            ) {
                if (offset.value > 0f) {
                    SwipeReplyHint(
                        progress = (offset.value / SwipeTrigger).coerceIn(0f, 1f),
                        mirrored = false,
                        armed = offset.value >= SwipeTrigger,
                        palette = palette,
                    )
                }

                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = offset.value
                            translationY = poofOffset
                            scaleX = poofScale
                            scaleY = poofScale
                            alpha = poofAlpha
                        }
                        .then(
                            if (stickerMarker != null) {
                                Modifier
                            } else {
                                Modifier
                                    .clip(shape)
                                    .background(bubbleColor)
                            },
                        )
                        .then(
                            if (ui.isSelected) {
                                Modifier.border(2.dp, SelectionColor, if (stickerMarker != null) RoundedCornerShape(12.dp) else shape)
                            } else {
                                Modifier
                            },
                        )
                        .pointerInput(ui.id, selectionMode, ui.poofing) {
                            if (selectionMode || ui.poofing) return@pointerInput
                            var raw = 0f
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    raw = 0f
                                },
                                onDragEnd = {
                                    val triggered = abs(offset.value) >= SwipeTrigger
                                    scope.launch {
                                        offset.animateTo(0f, animationSpec = tween(durationMillis = SwipeReturnMillis))
                                    }
                                    armed = 0f
                                    raw = 0f
                                    if (triggered) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onQuote()
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        offset.animateTo(0f, animationSpec = tween(durationMillis = SwipeReturnMillis))
                                    }
                                    armed = 0f
                                    raw = 0f
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    raw = (raw + dragAmount).coerceIn(-SwipeRawLimit, SwipeRawLimit)
                                    val magnitude = abs(raw)
                                    val eased = if (magnitude <= SwipeTrigger) {
                                        magnitude
                                    } else {
                                        SwipeTrigger + (magnitude - SwipeTrigger) * SwipeResistance
                                    }
                                    val next = (if (raw < 0f) -1f else 1f) * eased.coerceAtMost(SwipeMax)
                                    scope.launch { offset.snapTo(next) }
                                    if (abs(next) >= SwipeTrigger && armed == 0f) {
                                        armed = 1f
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    } else if (abs(next) < SwipeTrigger && armed != 0f) {
                                        armed = 0f
                                    }
                                },
                            )
                        }
                        .onGloballyPositioned { bubbleBounds = it.boundsInRoot() }
                        .then(
                            if (stickerMarker != null) Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            else Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        ),
                ) {
                    if (stickerMarker != null) {
                        StickerMessage(
                            ui = ui,
                            marker = stickerMarker,
                            emojiUrls = emojiUrls,
                            contentColor = contentColor,
                            onRetry = onRetry,
                        )
                    } else {
                        if (ui.showSenderName && ui.senderUsername.isNotBlank()) {
                            val nameModifier = Modifier
                                .padding(bottom = 4.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onOpenProfile(ui.senderUsername) }
                            if (ui.senderSubscribed) {
                                ProfileName(
                                    username = ui.senderUsername,
                                    nameColor = ui.senderNameColor,
                                    nameAnimation = ui.senderNameAnimation,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = nameModifier,
                                )
                            } else {
                                Text(
                                    text = ui.senderUsername,
                                    color = contentColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = nameModifier,
                                )
                            }
                        }
                        if (ui.forwarded) {
                            ForwardedHeader(
                                ui = ui,
                                contentColor = contentColor,
                                onOpenProfile = onOpenForwardedProfile,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (ui.quoteMessageId.isNotBlank() || ui.quoteText.isNotBlank()) {
                            QuoteBlock(
                                ui = ui,
                                contentColor = contentColor,
                                emojiUrls = emojiUrls,
                                onClick = {
                                    if (ui.quoteMessageId.isNotBlank()) onQuoteJump(ui.quoteMessageId)
                                },
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (ui.text.isNotBlank() && ui.serviceEvent == null) {
                            val bodyStyle = TextStyle(
                                color = contentColor,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                            )
                            MarkdownText(
                                source = ui.text,
                                emojiUrls = emojiUrls,
                                style = bodyStyle,
                                mentionLinks = ui.mentionLinks,
                                specialMentions = ui.mentionLinks,
                                contactLinks = true,
                                emojiSize = 24.sp,
                                linkColor = if (ui.isOwn) Color(0xFF7DE86E) else Color(0xFF0EA800),
                                onOpenLink = onOpenLink,
                                onOpenProfile = onOpenProfile,
                            )
                            if (ui.mentionCards) {
                                val names = extractMentionedUsernames(ui.text, 3)
                                names.forEach { name ->
                                    val profile = mentionProfiles[name.lowercase()]
                                    if (profile != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        MentionCard(profile = profile, contentColor = contentColor) {
                                            onOpenProfile(profile.username)
                                        }
                                    }
                                }
                            }
                        }

                        ui.gameInvite?.let { invite ->
                            Spacer(modifier = Modifier.height(6.dp))
                            GameInviteCard(
                                invite = invite,
                                isOwn = ui.isOwn,
                                contentColor = contentColor,
                                senderPlaying = senderPlaying,
                                presenceKnown = presenceKnown,
                                onJoin = { onJoinGame(invite.gameId, invite.gameTitle, invite.room) },
                            )
                        }

                        ui.serviceEvent?.let { event ->
                            Spacer(modifier = Modifier.height(6.dp))
                            ServiceModerationCard(
                                event = event,
                                palette = palette,
                                onOpenGame = { onJoinGame(event.gameId, event.gameTitle, "") },
                            )
                        }

                        val preview = ui.linkPreview
                        if (preview != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            LinkPreviewCard(
                                preview = preview,
                                contentColor = contentColor,
                                onClick = { onOpenLink(preview.url) },
                            )
                        }

                        ui.images.forEach { image ->
                            Spacer(modifier = Modifier.height(4.dp))
                            ChatImageAttachment(
                                messageId = ui.id,
                                index = image.index,
                                loader = imageLoader,
                                onClick = { onOpenImage(image) },
                                onBoundsChanged = { attachmentBounds[image.index] = it },
                            )
                        }

                        ui.nonImages.forEach { attachment ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier.onGloballyPositioned { coordinates ->
                                    attachmentBounds[attachment.index] =
                                        coordinates.boundsInRoot()
                                },
                            ) {
                                ChatAttachmentCard(
                                    ui = ui,
                                    attachment = attachment,
                                    contentColor = contentColor,
                                    surfaceColor = if (ui.isOwn) Color.Black.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.05f),
                                    audioState = audioState,
                                    isSubscribed = isSubscribed,
                                    transcribing = transcribing,
                                    onPlayAudio = onPlayAudio,
                                    onSeekAudio = onSeekAudio,
                                    onOpenVideo = onOpenVideo,
                                    onOpenFile = onOpenFile,
                                    onTranscribe = onTranscribe,
                                )
                            }
                        }

                        if (ui.undecryptable) {
                            Text(
                                text = stringResource(R.string.messages_unable_decrypt),
                                color = contentColor,
                                fontSize = 14.sp,
                            )
                        }

                        if (ui.reactions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            ReactionsRow(
                                reactions = ui.reactions,
                                myReactionName = ui.myReactionName,
                                contentColor = contentColor,
                                onPick = onReact,
                            )
                        }

                        BubbleMeta(
                            ui = ui,
                            contentColor = contentColor,
                            onRetry = onRetry,
                            modifier = Modifier.align(Alignment.End),
                        )
                    }
                }

                if (offset.value < 0f) {
                    SwipeReplyHint(
                        progress = (-offset.value / SwipeTrigger).coerceIn(0f, 1f),
                        mirrored = true,
                        armed = -offset.value >= SwipeTrigger,
                        palette = palette,
                    )
                }
            }
        }
    }
}

private sealed interface StickerContent {
    data class Marker(val name: String) : StickerContent
    data class Unicode(val text: String) : StickerContent
}

@Composable
private fun StickerMessage(
    ui: ChatMessageUi,
    marker: StickerContent,
    emojiUrls: Map<String, String>,
    contentColor: Color,
    onRetry: () -> Unit,
) {
    Column(horizontalAlignment = if (ui.isOwn) Alignment.End else Alignment.Start) {
        when (marker) {
            is StickerContent.Marker -> {
                val url = emojiUrls[marker.name].orEmpty()
                RemoteImage(
                    url = resolveMediaUrl(url),
                    contentDescription = null,
                    modifier = Modifier.size(75.dp),
                    shape = RoundedCornerShape(0.dp),
                    contentScale = ContentScale.Fit,
                )
            }

            is StickerContent.Unicode -> {
                Box(modifier = Modifier.size(75.dp), contentAlignment = Alignment.Center) {
                    Text(text = marker.text, fontSize = 64.sp, lineHeight = 64.sp)
                }
            }
        }
        if (ui.edited) {
            Text(
                text = stringResource(R.string.messages_edited),
                color = contentColor.copy(alpha = 0.6f),
                fontSize = 9.sp,
            )
        }
        Row(
            modifier = Modifier.padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (ui.pinned) {
                AppIcon(kind = AppIconKind.Pin, tint = contentColor, size = 10.dp)
            }
            Text(
                text = if (ui.scheduled) formatScheduled(ui.createdAtMillis) else formatClock(ui.createdAtMillis),
                color = contentColor,
                fontSize = 9.sp,
            )
            if (ui.isOwn) {
                when {
                    ui.delivery == MessageDelivery.Pending -> CircularProgressIndicator(
                        modifier = Modifier.size(10.dp),
                        strokeWidth = 1.5.dp,
                        color = contentColor,
                    )

                    ui.delivery == MessageDelivery.Failed -> Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFEF4444))
                            .clickable(onClick = onRetry)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text("!", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }

                    else -> AppIcon(
                        kind = AppIconKind.Eye,
                        tint = if (ui.readAtMillis != null) ReadColor else contentColor.copy(alpha = 0.5f),
                        size = 11.dp,
                    )
                }
            }
            if (ui.lowBattery) {
                AppIcon(kind = AppIconKind.Battery, tint = contentColor.copy(alpha = 0.8f), size = 11.dp)
            }
        }
    }
}

@Composable
private fun MentionCard(
    profile: MentionProfileUi,
    contentColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(contentColor.copy(alpha = 0.12f))
            .border(1.dp, contentColor.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        UserAvatar(
            avatar = profile.avatar,
            userId = profile.id,
            username = profile.username,
            size = 28.dp,
            shape = CircleShape,
            isService = profile.isService,
        )
        Column(modifier = Modifier.widthIn(max = 170.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (profile.isSubscribed) {
                    ProfileName(
                        username = profile.username,
                        nameColor = profile.nameColor,
                        nameAnimation = profile.nameAnimation,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    Text(
                        text = profile.username,
                        color = contentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (profile.isService) {
                    AppIcon(kind = AppIconKind.Wrench, tint = contentColor.copy(alpha = 0.8f), size = 12.dp)
                }
            }
            val bio = ru.fet1sov.akinorev.ui.format.truncateBio(profile.bio)
            if (bio.isNotBlank()) {
                Text(
                    text = bio,
                    color = contentColor.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ChatAttachmentCard(
    ui: ChatMessageUi,
    attachment: ChatAttachmentUi,
    contentColor: Color,
    surfaceColor: Color,
    audioState: AudioPlaybackUi?,
    isSubscribed: Boolean,
    transcribing: Boolean,
    onPlayAudio: (ChatAttachmentUi) -> Unit,
    onSeekAudio: (ChatAttachmentUi, Float) -> Unit,
    onOpenVideo: (ChatAttachmentUi) -> Unit,
    onOpenFile: (ChatAttachmentUi) -> Unit,
    onTranscribe: (Int) -> Unit,
) {
    val key = "${ui.id}:${attachment.index}"
    val active = audioState?.takeIf { it.key == key }
    val isCurrent = active != null
    val progress = active?.progress ?: 0f
    val currentSeconds = active?.currentSeconds ?: 0f
    val durationSeconds = active?.durationSeconds ?: (attachment.durationMs / 1000f)
    val displayName = if (attachment.isVoice) {
        stringResource(R.string.messages_voice_file_name)
    } else {
        attachmentFileName(attachment.name, attachment.mime)
    }
    when (attachment.kind) {
        AttachmentKind.Audio -> {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(surfaceColor)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (!attachment.isVoice) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(AccentGreen)
                                .clickable { onPlayAudio(attachment) },
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(kind = AppIconKind.Music, tint = Color.White, size = 20.dp)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(3.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    active?.isLoading == true -> CircularProgressIndicator(
                                        modifier = Modifier.size(10.dp),
                                        strokeWidth = 2.dp,
                                        color = AccentGreen,
                                    )

                                    active?.isPlaying == true -> AppIcon(
                                        kind = AppIconKind.Pause,
                                        tint = AccentGreen,
                                        size = 10.dp,
                                    )

                                    else -> AppIcon(kind = AppIconKind.Play, tint = AccentGreen, size = 10.dp)
                                }
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        if (!attachment.isVoice) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                Text(
                                    text = displayName,
                                    color = contentColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (attachment.size > 0) {
                                    Text(
                                        text = formatFileSize(attachment.size),
                                        color = contentColor.copy(alpha = 0.6f),
                                        fontSize = 9.sp,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (attachment.isVoice) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(AccentGreen)
                                        .clickable { onPlayAudio(attachment) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    when {
                                        active?.isLoading == true -> CircularProgressIndicator(
                                            modifier = Modifier.size(11.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White,
                                        )

                                        active?.isPlaying == true -> AppIcon(
                                            kind = AppIconKind.Pause,
                                            tint = Color.White,
                                            size = 10.dp,
                                        )

                                        else -> AppIcon(kind = AppIconKind.Play, tint = Color.White, size = 11.dp)
                                    }
                                }
                            }
                            WaveSeekBar(
                                attachment = attachment,
                                progress = progress,
                                contentColor = contentColor,
                                onSeek = { fraction -> onSeekAudio(attachment, fraction) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 1.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formatSeconds(currentSeconds),
                                color = contentColor.copy(alpha = 0.6f),
                                fontSize = 9.sp,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (durationSeconds > 0f) formatSeconds(durationSeconds) else "--:--",
                                    color = contentColor.copy(alpha = 0.6f),
                                    fontSize = 9.sp,
                                )
                                if (attachment.isVoice && isSubscribed) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color.Black.copy(alpha = 0.12f))
                                            .clickable(enabled = !transcribing) { onTranscribe(attachment.index) }
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Text(
                                            text = if (transcribing) "…" else "Aa",
                                            color = contentColor,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                        if (attachment.transcript.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color.Black.copy(alpha = 0.06f))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = attachment.transcript,
                                    color = contentColor,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                )
                            }
                        }
                    }
                }
            }
        }

        AttachmentKind.Video -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(surfaceColor)
                    .clickable { onOpenVideo(attachment) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AccentGreen.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(kind = AppIconKind.Play, tint = AccentGreen, size = 20.dp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        color = contentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOf(
                            formatFileSize(attachment.size),
                            stringResource(R.string.messages_video_attachment),
                            if (attachment.durationMs > 0L) {
                                formatVideoDuration(attachment.durationMs)
                            } else {
                                ""
                            },
                        )
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        color = contentColor.copy(alpha = 0.6f),
                        fontSize = 10.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(AccentGreen),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(kind = AppIconKind.Play, tint = Color.White, size = 11.dp)
                }
            }
        }

        else -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(surfaceColor)
                    .clickable { onOpenFile(attachment) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppIcon(kind = AppIconKind.File, tint = contentColor.copy(alpha = 0.8f), size = 22.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        color = contentColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = formatFileSize(attachment.size),
                        color = contentColor.copy(alpha = 0.6f),
                        fontSize = 10.sp,
                    )
                }
                AppIcon(kind = AppIconKind.ArrowDown, tint = contentColor.copy(alpha = 0.7f), size = 14.dp)
            }
        }
    }
}

@Composable
private fun WaveSeekBar(
    attachment: ChatAttachmentUi,
    progress: Float,
    contentColor: Color,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val heights = remember(attachment.url, attachment.name, attachment.index) {
        val source = "${attachment.url}|${attachment.name}|${attachment.index}"
        var seed = 2166136261u
        source.forEach { ch ->
            seed = seed xor ch.code.toUInt()
            seed *= 16777619u
        }
        var value = seed
        List(WaveBars) {
            value = value * 1664525u + 1013904223u
            val height = 18 + (value % 78u).toInt()
            height
        }
    }
    Box(
        modifier = modifier
            .height(28.dp)
            .pointerInput(attachment.index) {
                detectTapGestures { position ->
                    val width = size.width.coerceAtLeast(1)
                    onSeek((position.x / width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(attachment.index) {
                detectDragGestures(
                    onDragStart = { position ->
                        val width = size.width.coerceAtLeast(1)
                        onSeek((position.x / width).coerceIn(0f, 1f))
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val width = size.width.coerceAtLeast(1)
                        onSeek((change.position.x / width).coerceIn(0f, 1f))
                    },
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(28.dp)) {
            val count = heights.size
            val gap = 2.dp.toPx()
            val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2.dp.toPx())
            heights.forEachIndexed { index, heightPercent ->
                val x = index * (barWidth + gap)
                val barHeight = size.height * (heightPercent / 100f)
                val top = size.height - barHeight
                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
                drawRoundRect(
                    color = contentColor.copy(alpha = 0.22f),
                    topLeft = Offset(x, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = corner,
                )
                val start = index.toFloat() / count
                val end = (index + 1f) / count
                if (progress >= end) {
                    drawRoundRect(
                        color = AccentGreen,
                        topLeft = Offset(x, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner,
                    )
                } else if (progress > start) {
                    val fraction = ((progress - start) / (end - start)).coerceIn(0f, 1f)
                    val fillHeight = barHeight * fraction
                    drawRoundRect(
                        color = AccentGreen,
                        topLeft = Offset(x, size.height - fillHeight),
                        size = Size(barWidth, fillHeight),
                        cornerRadius = corner,
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkPreviewCard(
    preview: LinkPreview,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val cover = preview.coverUrl
    Column(
        modifier = Modifier
            .clip(PreviewShape)
            .background(contentColor.copy(alpha = 0.12f))
            .clickable(onClick = onClick),
    ) {
        if (cover.isNotBlank()) {
            RemoteImage(
                url = resolveMediaUrl(cover),
                contentDescription = preview.title.ifBlank { null },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (preview.isImage) PreviewImageHeight else PreviewLinkImageHeight),
                shape = PreviewShape,
                contentScale = ContentScale.Crop,
            )
        }
        if (preview.hasText || preview.siteLabel.isNotBlank()) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                if (preview.siteLabel.isNotBlank()) {
                    Text(
                        text = preview.siteLabel.uppercase(),
                        color = contentColor.copy(alpha = 0.6f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (preview.title.isNotBlank()) {
                    Text(
                        text = preview.title,
                        color = contentColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                }
                if (preview.description.isNotBlank()) {
                    Text(
                        text = preview.description,
                        color = contentColor.copy(alpha = 0.75f),
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ForwardedHeader(
    ui: ChatMessageUi,
    contentColor: Color,
    onOpenProfile: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clickable(onClick = onOpenProfile),
    ) {
        UserAvatar(
            avatar = ui.forwardedAvatar,
            userId = ui.forwardedFromId,
            username = ui.forwardedFrom,
            size = 18.dp,
            shape = CircleShape,
        )
        Spacer(modifier = Modifier.width(6.dp))
        if (ui.forwardedFrom.isNotBlank()) {
            Text(
                text = stringResource(R.string.messages_forwarded_prefix),
                color = contentColor.copy(alpha = 0.7f),
                fontSize = 11.sp,
            )
            Spacer(modifier = Modifier.width(4.dp))
            if (ui.forwardedNameColor.isNotBlank() || ui.forwardedNameAnimation.isNotBlank()) {
                ProfileName(
                    username = ui.forwardedFrom,
                    nameColor = ui.forwardedNameColor,
                    nameAnimation = ui.forwardedNameAnimation,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Text(
                    text = ui.forwardedFrom,
                    color = contentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Text(
                text = stringResource(R.string.messages_forwarded),
                color = contentColor.copy(alpha = 0.8f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun QuoteBlock(
    ui: ChatMessageUi,
    contentColor: Color,
    emojiUrls: Map<String, String>,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(contentColor.copy(alpha = 0.1f))
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(quoteHeight(ui))
                .background(AccentGreen),
        )
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
            val author = if (ui.quoteIsOwn) stringResource(R.string.messages_you) else ui.quoteAuthor
            if (author.isNotBlank()) {
                Text(
                    text = author,
                    color = contentColor.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val body = ui.quoteText.ifBlank {
                if (ui.quoteHasImage) stringResource(R.string.messages_image_placeholder) else ""
            }
            if (body.isNotBlank()) {
                MarkdownText(
                    source = body,
                    emojiUrls = emojiUrls,
                    style = TextStyle(
                        color = contentColor.copy(alpha = 0.8f),
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                    ),
                    emojiSize = 15.sp,
                    linkColor = contentColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun quoteHeight(ui: ChatMessageUi): androidx.compose.ui.unit.Dp {
    val lines = (ui.quoteText.length / 34 + 1).coerceIn(1, 3)
    return (17 * lines + if (ui.quoteAuthor.isNotBlank() || ui.quoteIsOwn) 18 else 4).dp
}

@Composable
private fun BubbleMeta(
    ui: ChatMessageUi,
    contentColor: Color,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(top = 3.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ui.edited) {
            Text(
                text = stringResource(R.string.messages_edited),
                color = contentColor.copy(alpha = 0.6f),
                fontSize = 9.sp,
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        if (ui.pinned) {
            AppIcon(
                kind = AppIconKind.Pin,
                tint = contentColor.copy(alpha = 0.7f),
                size = 10.dp,
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = if (ui.scheduled) formatScheduled(ui.createdAtMillis) else formatClock(ui.createdAtMillis),
            color = contentColor.copy(alpha = 0.7f),
            fontSize = 9.sp,
        )
        if (ui.isOwn) {
            Spacer(modifier = Modifier.width(5.dp))
            when {
                ui.delivery == MessageDelivery.Pending -> CircularProgressIndicator(
                    modifier = Modifier.size(9.dp),
                    strokeWidth = 1.5.dp,
                    color = contentColor.copy(alpha = 0.7f),
                )

                ui.delivery == MessageDelivery.Failed -> Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(text = "!", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }

                else -> AppIcon(
                    kind = AppIconKind.Eye,
                    tint = if (ui.readAtMillis != null) ReadColor else contentColor.copy(alpha = 0.5f),
                    size = 11.dp,
                )
            }
        }
        if (ui.lowBattery) {
            Spacer(modifier = Modifier.width(4.dp))
            AppIcon(
                kind = AppIconKind.Battery,
                tint = contentColor.copy(alpha = 0.7f),
                size = 11.dp,
            )
        }
    }
}

@Composable
private fun ReactionsRow(
    reactions: List<DmReaction>,
    myReactionName: String,
    contentColor: Color,
    onPick: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        reactions.forEach { reaction ->
            val mine = reaction.name == myReactionName
            val bump = remember { Animatable(1f) }
            var previousCount by remember { mutableStateOf(reaction.count) }
            LaunchedEffect(reaction.count) {
                if (reaction.count > previousCount) {
                    bump.animateTo(1.22f, tween(durationMillis = 120))
                    bump.animateTo(1f, tween(durationMillis = 220))
                }
                previousCount = reaction.count
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = bump.value
                        scaleY = bump.value
                    }
                    .clip(RoundedCornerShape(50))
                    .background(if (mine) AccentGreen.copy(alpha = 0.16f) else contentColor.copy(alpha = 0.1f))
                    .border(
                        width = 1.dp,
                        color = if (mine) AccentGreen else contentColor.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(50),
                    )
                    .clickable { onPick(reaction.name) }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                RemoteImage(
                    url = resolveMediaUrl(reaction.url),
                    contentDescription = reaction.name,
                    modifier = Modifier.size(16.dp),
                    shape = RoundedCornerShape(2.dp),
                    contentScale = ContentScale.Fit,
                )
                if (reaction.count > 1) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = reaction.count.toString(),
                        color = contentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

private fun attachmentFileName(name: String, mime: String): String {
    val clean = name.replace(Regex("[\\u0000-\\u001f\\u007f]"), "")
        .split('/', '\\')
        .lastOrNull()
        ?.trim()
        .orEmpty()
    if (clean.isNotBlank()) return clean.take(160)
    val ext = when (mime.lowercase()) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "application/pdf" -> "pdf"
        else -> mime.substringAfterLast('/', "")
    }
    return if (ext.isBlank()) "file" else "file.$ext"
}

private fun formatFileSize(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "${(bytes + 512) / 1024} KB"
    else -> "$bytes B"
}

private fun formatSeconds(seconds: Float): String {
    if (!seconds.isFinite() || seconds < 0f) return "0:00"
    val total = seconds.toInt()
    val minutes = total / 60
    val rest = total % 60
    return "$minutes:${rest.toString().padStart(2, '0')}"
}

private fun formatScheduled(millis: Long): String =
    DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm")
        .format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

@Composable
private fun SwipeReplyHint(
    progress: Float,
    mirrored: Boolean,
    armed: Boolean,
    palette: NavigationPalette,
) {
    val scale = 0.6f + progress * 0.4f
    AppIcon(
        kind = AppIconKind.Reply,
        tint = if (armed) SelectionColor else palette.textMuted,
        size = 18.dp,
        modifier = Modifier
            .padding(horizontal = 8.dp)
            .graphicsLayer {
                alpha = progress
                scaleX = if (mirrored) -scale else scale
                scaleY = scale
            },
    )
}

@Composable
private fun ReactionCarousel(
    emojis: List<Emoji>,
    activeName: String,
    palette: NavigationPalette,
    onPick: (String) -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val appearAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = AppearAlphaMillis),
        label = "reaction-appear-alpha",
    )
    val appearScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.92f,
        animationSpec = tween(durationMillis = AppearScaleMillis),
        label = "reaction-appear-scale",
    )
    val activePulse by rememberInfiniteTransition(label = "reaction-active").animateFloat(
        initialValue = ActiveLowAlpha,
        targetValue = ActiveHighAlpha,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = ActivePulseMillis),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "reaction-active-alpha",
    )

    Row(
        modifier = Modifier
            .graphicsLayer {
                alpha = appearAlpha
                scaleX = appearScale
                scaleY = appearScale
                translationY = (1f - appearScale) * 24f
            }
            .widthIn(max = PickerMaxWidth)
            .clip(RoundedCornerShape(50))
            .background(palette.subtleSurface)
            .border(1.dp, palette.barBorder, RoundedCornerShape(50))
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (emojis.isEmpty()) {
            repeat(PickerSkeletonCount) {
                Box(
                    modifier = Modifier
                        .padding(2.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(palette.barBorder.copy(alpha = activePulse)),
                )
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                items(emojis.take(40), key = { it.id }) { emoji ->
                    val selected = emoji.name == activeName
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) SelectionColor.copy(alpha = 0.2f + activePulse * 0.3f) else Color.Transparent,
                            )
                            .clickable { onPick(emoji.name) },
                        contentAlignment = Alignment.Center,
                    ) {
                        RemoteImage(
                            url = resolveMediaUrl(emoji.url),
                            contentDescription = emoji.name,
                            modifier = Modifier.size(20.dp),
                            shape = RoundedCornerShape(2.dp),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatImageAttachment(
    messageId: String,
    index: Int,
    loader: suspend (Int) -> ByteArray?,
    onClick: () -> Unit,
    onBoundsChanged: (Rect) -> Unit,
) {
    val bytes by produceState<ByteArray?>(initialValue = null, messageId, index) {
        value = loader(index)
    }
    val bitmap = remember(bytes) {
        bytes?.let { data ->
            runCatching {
                BitmapFactory.decodeByteArray(data, 0, data.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    if (bitmap != null) {
        val ratio = remember(bitmap) {
            (bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)).coerceIn(0.55f, 2.4f)
        }
        val width = 220.dp
        val height = (width / ratio).coerceIn(120.dp, 260.dp)
        Image(
            bitmap = bitmap,
            contentDescription = stringResource(R.string.messages_image_placeholder),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(width)
                .height(height)
                .onGloballyPositioned { onBoundsChanged(it.boundsInRoot()) }
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick),
        )
    } else {
        Box(
            modifier = Modifier
                .size(width = 200.dp, height = 160.dp)
                .onGloballyPositioned { onBoundsChanged(it.boundsInRoot()) }
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = Color.White.copy(alpha = 0.7f),
            )
        }
    }
}

data class AudioPlaybackUi(
    val key: String,
    val isPlaying: Boolean,
    val isLoading: Boolean,
    val progress: Float,
    val currentSeconds: Float,
    val durationSeconds: Float,
    val speed: Float = 1f,
)

internal val SelectionColor = Color(0xFF0EA800)
internal val AccentGreen = Color(0xFF0EA800)
private val ReadColor = Color(0xFF38BDF8)
private val PreviewShape = RoundedCornerShape(10.dp)
private val PreviewImageHeight = 200.dp
private val PreviewLinkImageHeight = 140.dp
private val MaxBubbleWidth = 320.dp
private val MaxStickerWidth = 240.dp
private val SenderAvatarSize = 28.dp
private val SenderAvatarGap = 8.dp
private const val WaveBars = 32
private const val SwipeTrigger = 52f
private const val SwipeMax = 64f
private const val SwipeRawLimit = 110f
private const val SwipeResistance = 0.35f
private const val SwipeReturnMillis = 200
private val PickerMaxWidth = 232.dp
private const val PickerSkeletonCount = 6
private const val AppearAlphaMillis = 180
private const val AppearScaleMillis = 200
private const val ActivePulseMillis = 1600
private const val ActiveLowAlpha = 0.12f
private const val ActiveHighAlpha = 0.34f

