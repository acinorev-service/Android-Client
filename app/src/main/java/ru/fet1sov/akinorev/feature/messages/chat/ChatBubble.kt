package ru.fet1sov.akinorev.feature.messages.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.DmReaction
import ru.fet1sov.akinorev.model.Emoji
import ru.fet1sov.akinorev.model.MessageDelivery
import ru.fet1sov.akinorev.ui.components.EmojiRichText
import ru.fet1sov.akinorev.ui.components.RemoteImage
import ru.fet1sov.akinorev.ui.components.UserAvatar
import ru.fet1sov.akinorev.ui.components.resolveMediaUrl
import ru.fet1sov.akinorev.ui.format.formatClock
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import kotlin.math.abs
import kotlin.math.min

@Composable
fun ChatBubble(
    ui: ChatMessageUi,
    palette: NavigationPalette,
    selectionMode: Boolean,
    pickerEmojis: List<Emoji>,
    emojiUrls: Map<String, String>,
    imageLoader: suspend (Int) -> ByteArray?,
    onLongPress: () -> Unit,
    onTap: () -> Unit,
    onClickImage: (Int) -> Unit,
    onQuoteJump: (String) -> Unit,
    onRetry: () -> Unit,
    onQuote: () -> Unit,
    onReact: (String) -> Unit,
    onOpenForwardedProfile: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var armed by remember { mutableFloatStateOf(0f) }

    val bubbleColor = if (ui.isOwn) palette.textPrimary else palette.activePill
    val contentColor = if (ui.isOwn) palette.bar else palette.textPrimary
    val shape = if (ui.isOwn) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 6.dp, bottomEnd = 16.dp)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (ui.isOwn) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            modifier = Modifier.widthIn(max = MaxBubbleWidth),
            horizontalAlignment = if (ui.isOwn) Alignment.End else Alignment.Start,
        ) {
            if (!ui.isOwn && selectionMode && ui.isSelected && ui.delivery == MessageDelivery.Sent) {
                ReactionPicker(
                    emojis = pickerEmojis,
                    activeName = ui.myReactionName,
                    onPick = onReact,
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (ui.isOwn) Arrangement.End else Arrangement.Start,
            ) {
                if (ui.isOwn && offset.value > SwipeIconThreshold) {
                    AppIcon(
                        kind = AppIconKind.Reply,
                        tint = palette.textMuted,
                        size = 18.dp,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }

                Column(
                    modifier = Modifier
                        .graphicsLayer { translationX = offset.value }
                        .clip(shape)
                        .background(bubbleColor)
                        .then(
                            if (ui.isSelected) {
                                Modifier.border(2.dp, SelectionColor, shape)
                            } else {
                                Modifier
                            },
                        )
                        .pointerInput(ui.id, selectionMode) {
                            if (selectionMode) return@pointerInput
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    val triggered = abs(offset.value) >= SwipeTrigger
                                    scope.launch { offset.animateTo(0f) }
                                    armed = 0f
                                    if (triggered) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onQuote()
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { offset.animateTo(0f) }
                                    armed = 0f
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    val next = (offset.value + dragAmount).coerceIn(-SwipeMax, SwipeMax)
                                    scope.launch { offset.snapTo(next) }
                                    if (abs(next) >= SwipeTrigger && armed == 0f) {
                                        armed = 1f
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                            )
                        }
                        .combinedClickable(
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongPress()
                            },
                            onClick = onTap,
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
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

                    if (ui.text.isNotBlank()) {
                        EmojiRichText(
                            text = ui.text,
                            emojiUrls = emojiUrls,
                            style = TextStyle(
                                color = contentColor,
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                            ),
                            maxLines = Int.MAX_VALUE,
                            overflow = TextOverflow.Clip,
                            emojiSize = 18.sp,
                        )
                    }

                    ui.imageUrls.forEachIndexed { index, _ ->
                        Spacer(modifier = Modifier.height(4.dp))
                        ChatAttachment(
                            messageId = ui.id,
                            index = index,
                            loader = imageLoader,
                            onClick = { onClickImage(index) },
                        )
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
                    )
                }

                if (!ui.isOwn && offset.value < -SwipeIconThreshold) {
                    AppIcon(
                        kind = AppIconKind.Reply,
                        tint = palette.textMuted,
                        size = 18.dp,
                        modifier = Modifier.padding(start = 8.dp),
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
            Text(
                text = ui.forwardedFrom,
                color = contentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(contentColor.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        if (ui.quoteAuthor.isNotBlank()) {
            Text(
                text = ui.quoteAuthor,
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
            EmojiRichText(
                text = body,
                emojiUrls = emojiUrls,
                style = TextStyle(
                    color = contentColor.copy(alpha = 0.8f),
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                ),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                emojiSize = 15.sp,
            )
        }
    }
}

@Composable
private fun BubbleMeta(
    ui: ChatMessageUi,
    contentColor: Color,
    onRetry: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 3.dp),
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
            text = formatClock(ui.createdAtMillis),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (mine) SelectionColor.copy(alpha = 0.22f) else contentColor.copy(alpha = 0.12f),
                    )
                    .clickable { onPick(reaction.name) }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                RemoteImage(
                    url = resolveMediaUrl(reaction.url),
                    contentDescription = reaction.name,
                    modifier = Modifier.size(14.dp),
                    shape = RoundedCornerShape(3.dp),
                    contentScale = ContentScale.Fit,
                )
                if (reaction.count > 1) {
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = reaction.count.toString(),
                        color = contentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReactionPicker(
    emojis: List<Emoji>,
    activeName: String,
    onPick: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        emojis.take(PickerSize).forEach { emoji ->
            val selected = emoji.name == activeName
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) SelectionColor.copy(alpha = 0.25f) else Color.Transparent)
                    .clickable { onPick(emoji.name) }
                    .padding(4.dp),
            ) {
                RemoteImage(
                    url = resolveMediaUrl(emoji.url),
                    contentDescription = emoji.name,
                    modifier = Modifier.size(22.dp),
                    shape = RoundedCornerShape(4.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
}

@Composable
private fun ChatAttachment(
    messageId: String,
    index: Int,
    loader: suspend (Int) -> ByteArray?,
    onClick: () -> Unit,
) {
    val bytes by produceState<ByteArray?>(initialValue = null, messageId, index) {
        value = loader(index)
    }
    val bitmap = remember(bytes) {
        bytes?.let { data ->
            runCatching {
                android.graphics.BitmapFactory.decodeByteArray(data, 0, data.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = stringResource(R.string.messages_image_placeholder),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .widthIn(max = 240.dp)
                .height(200.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick),
        )
    } else {
        Box(
            modifier = Modifier
                .size(width = 200.dp, height = 160.dp)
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

internal val SelectionColor = Color(0xFF0EA800)
private val ReadColor = Color(0xFF38BDF8)
private val MaxBubbleWidth = 320.dp
private const val SwipeTrigger = 52f
private const val SwipeMax = 64f
private const val SwipeIconThreshold = 8f
private const val PickerSize = 7
