package ru.fet1sov.akinorev.feature.messages.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.delay
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.system.LocalUiAnimationsEnabled

@Composable
internal fun GroupContextMenu(
    expanded: Boolean,
    isOwner: Boolean,
    palette: NavigationPalette,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onInvite: () -> Unit,
    onLeave: () -> Unit,
    onDelete: () -> Unit,
) {
    val editLabel = stringResource(R.string.messages_group_edit)
    val inviteLabel = stringResource(R.string.messages_group_invite)
    val leaveLabel = stringResource(R.string.messages_group_leave)
    val deleteLabel = stringResource(R.string.messages_group_delete)
    val items = buildList {
        add(ContextMenuItem(AppIconKind.Pencil, editLabel, onClick = onEdit))
        add(ContextMenuItem(AppIconKind.GroupAdd, inviteLabel, onClick = onInvite))
        if (isOwner) {
            add(
                ContextMenuItem(
                    icon = AppIconKind.Trashbin,
                    label = deleteLabel,
                    destructive = true,
                    onClick = onDelete,
                ),
            )
        } else {
            add(
                ContextMenuItem(
                    icon = AppIconKind.Logout,
                    label = leaveLabel,
                    destructive = true,
                    onClick = onLeave,
                ),
            )
        }
    }
    ContextMenu(
        expanded = expanded,
        palette = palette,
        items = items,
        onDismiss = onDismiss,
        minWidth = GroupMenuMinWidth,
    )
}

@Composable
internal fun ScheduledMessageContextMenu(
    expanded: Boolean,
    palette: NavigationPalette,
    onDismiss: () -> Unit,
    onCancel: () -> Unit,
) {
    val cancelLabel = stringResource(R.string.messages_scheduled_cancel_send)
    ContextMenu(
        expanded = expanded,
        palette = palette,
        items = listOf(
            ContextMenuItem(
                icon = AppIconKind.Calendar,
                label = cancelLabel,
                destructive = true,
                onClick = onCancel,
            ),
        ),
        onDismiss = onDismiss,
        minWidth = ScheduledMenuMinWidth,
    )
}

@Composable
internal fun ContextMenu(
    expanded: Boolean,
    palette: NavigationPalette,
    items: List<ContextMenuItem>,
    onDismiss: () -> Unit,
    minWidth: Dp = GroupMenuMinWidth,
    maxWidth: Dp = ContextMenuMaxWidth,
) {
    val animationsEnabled = LocalUiAnimationsEnabled.current
    val density = LocalDensity.current
    val marginPx = with(density) { MenuScreenMargin.roundToPx() }
    val gapPx = with(density) { MenuAnchorGap.roundToPx() }
    val positionProvider = remember(density, marginPx, gapPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val maxX = (windowSize.width - popupContentSize.width - marginPx)
                    .coerceAtLeast(marginPx)
                val maxY = (windowSize.height - popupContentSize.height - marginPx)
                    .coerceAtLeast(marginPx)
                return IntOffset(
                    x = (anchorBounds.right - popupContentSize.width).coerceIn(marginPx, maxX),
                    y = (anchorBounds.bottom + gapPx).coerceIn(marginPx, maxY),
                )
            }
        }
    }

    val visibility = remember { MutableTransitionState(false) }
    var rendered by remember { mutableStateOf(expanded) }
    LaunchedEffect(expanded) {
        if (expanded) {
            rendered = true
            visibility.targetState = true
        } else {
            visibility.targetState = false
        }
    }
    LaunchedEffect(visibility.isIdle, visibility.currentState, expanded) {
        if (!expanded && visibility.isIdle && !visibility.currentState) {
            rendered = false
        }
    }
    if (!rendered) return

    val isDark = palette.screen.luminance() < 0.5f
    val containerColor = if (isDark) palette.screen else palette.bar
    val borderColor = palette.barBorder
    val textColor = palette.textPrimary
    val normalPressedColor = borderColor.copy(alpha = 0.50f)
    val shape = RoundedCornerShape(12.dp)
    val enter = if (animationsEnabled) {
        fadeIn(
            animationSpec = tween(durationMillis = MenuFadeInMillis, easing = MenuEnterEasing),
        ) + scaleIn(
            initialScale = 0.94f,
            transformOrigin = TransformOrigin(0f, 0f),
            animationSpec = tween(durationMillis = MenuEnterMillis, easing = MenuEnterEasing),
        ) + slideInVertically(
            initialOffsetY = { -gapPx },
            animationSpec = tween(durationMillis = MenuEnterMillis, easing = MenuEnterEasing),
        )
    } else {
        EnterTransition.None
    }
    val exit = if (animationsEnabled) {
        fadeOut(
            animationSpec = tween(durationMillis = MenuExitMillis, easing = MenuExitEasing),
        ) + scaleOut(
            targetScale = 0.97f,
            transformOrigin = TransformOrigin(0f, 0f),
            animationSpec = tween(durationMillis = MenuExitMillis, easing = MenuExitEasing),
        )
    } else {
        ExitTransition.None
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            visibleState = visibility,
            enter = enter,
            exit = exit,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = minWidth, max = maxWidth)
                    .width(IntrinsicSize.Max)
                    .shadow(elevation = MenuShadowElevation, shape = shape, clip = false)
                    .clip(shape)
                    .background(containerColor)
                    .border(1.dp, borderColor, shape)
                    .padding(vertical = 4.dp),
            ) {
                items.forEachIndexed { index, item ->
                    ContextMenuItemRow(
                        item = item,
                        index = index,
                        animationsEnabled = animationsEnabled,
                        textColor = if (item.destructive) MenuDangerColor else textColor,
                        normalPressedColor = normalPressedColor,
                        onDismiss = onDismiss,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContextMenuItemRow(
    item: ContextMenuItem,
    index: Int,
    animationsEnabled: Boolean,
    textColor: Color,
    normalPressedColor: Color,
    onDismiss: () -> Unit,
) {
    var appeared by remember { mutableStateOf(!animationsEnabled) }
    LaunchedEffect(Unit) {
        if (!appeared) {
            delay(index * MenuItemStaggerMillis)
            appeared = true
        }
    }
    val alpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = MenuItemEnterMillis, easing = MenuEnterEasing),
        label = "context-menu-item-alpha",
    )
    val offsetX by animateFloatAsState(
        targetValue = if (appeared) 0f else -6f,
        animationSpec = tween(durationMillis = MenuItemEnterMillis, easing = MenuEnterEasing),
        label = "context-menu-item-offset",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressedColor = if (item.destructive) {
        MenuDangerColor.copy(alpha = 0.10f)
    } else {
        normalPressedColor
    }

    Row(
        modifier = Modifier
            .graphicsLayer {
                this.alpha = alpha
                translationX = offsetX.dp.toPx()
            }
            .fillMaxWidth()
            .background(if (pressed) pressedColor else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    onDismiss()
                    item.onClick()
                },
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppIcon(
            kind = item.icon,
            tint = textColor,
            size = 16.dp,
        )
        Text(
            text = item.label,
            color = textColor,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal data class ContextMenuItem(
    val icon: AppIconKind,
    val label: String,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

private val MenuDangerColor = Color(0xFFEF4444)
private val MenuEnterEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val MenuExitEasing = CubicBezierEasing(0.42f, 0f, 1f, 1f)
private val GroupMenuMinWidth = 200.dp
private val ScheduledMenuMinWidth = 160.dp
private val ContextMenuMaxWidth = 280.dp
private val MenuShadowElevation = 16.dp
private val MenuScreenMargin = 8.dp
private val MenuAnchorGap = 6.dp
private const val MenuFadeInMillis = 160
private const val MenuEnterMillis = 180
private const val MenuExitMillis = 120
private const val MenuItemEnterMillis = 200
private const val MenuItemStaggerMillis = 30L
