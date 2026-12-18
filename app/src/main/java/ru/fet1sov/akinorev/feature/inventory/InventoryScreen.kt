package ru.fet1sov.akinorev.feature.inventory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.InventoryRarity
import ru.fet1sov.akinorev.ui.components.RemoteImage
import ru.fet1sov.akinorev.ui.components.SkeletonBlock
import ru.fet1sov.akinorev.ui.components.UnauthorizedAccess
import ru.fet1sov.akinorev.ui.components.resolveMediaUrl
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.icons.BadgeIcon
import ru.fet1sov.akinorev.ui.navigation.NavigationBarContentPadding
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.navigation.navigationPalette

@Composable
fun InventoryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InventoryViewModel = viewModel(factory = InventoryViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = navigationPalette()

    LaunchedEffect(viewModel) { viewModel.refresh() }

    val pagerState = rememberPagerState(initialPage = uiState.activeTab.ordinal) {
        InventoryTab.entries.size
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .collect { page ->
                val tab = InventoryTab.entries.getOrNull(page) ?: return@collect
                if (tab != viewModel.uiState.value.activeTab) {
                    viewModel.selectTab(tab)
                }
            }
    }

    LaunchedEffect(uiState.activeTab) {
        val target = uiState.activeTab.ordinal
        if (pagerState.currentPage != target) {
            pagerState.animateScrollToPage(target)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = NavigationBarContentPadding),
    ) {
        InventoryHeader(palette = palette, onBack = onBack)

        when {
            uiState.isAuthPending -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                InventorySkeletonGrid(palette = palette)
            }

            !uiState.isAuthenticated -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                UnauthorizedAccess(
                    title = stringResource(R.string.acy_unauthorized_title),
                    description = stringResource(R.string.acy_unauthorized_description),
                    buttonLabel = stringResource(R.string.acy_unauthorized_login),
                    icon = AppIconKind.Inventory,
                    onAction = {},
                    hideButton = true,
                )
            }

            else -> {
                FeedbackBanner(uiState = uiState, palette = palette)
                SegmentTabs(
                    activeTab = uiState.activeTab,
                    palette = palette,
                    onSelect = viewModel::selectTab,
                )

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    pageSpacing = 0.dp,
                ) { page ->
                    PagerPage {
                        when (InventoryTab.entries.getOrNull(page)) {
                            InventoryTab.Equipped -> EquippedSlotsTab(uiState = uiState, palette = palette, viewModel = viewModel)
                            InventoryTab.Badges -> BadgesTab(uiState = uiState, palette = palette, viewModel = viewModel)
                            InventoryTab.Items -> ItemsTab(uiState = uiState, palette = palette)
                            null -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PagerPage(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        content()
    }
}

@Composable
private fun InventoryHeader(
    palette: NavigationPalette,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = palette.barBorder.copy(alpha = 0.35f),
            ) {
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        kind = AppIconKind.ArrowLeft,
                        tint = palette.textPrimary,
                        contentDescription = stringResource(R.string.acy_back),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = stringResource(R.string.acy_subtitle).uppercase(),
                color = palette.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 26.sp,
            )
        }
        Text(
            text = stringResource(R.string.acy_description),
            color = palette.textMuted,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        )
    }
}

@Composable
private fun SegmentTabs(
    activeTab: InventoryTab,
    palette: NavigationPalette,
    onSelect: (InventoryTab) -> Unit,
) {
    val tabs = listOf(
        InventoryTab.Equipped to stringResource(R.string.acy_tabs_equipped),
        InventoryTab.Badges to stringResource(R.string.acy_tabs_badges),
        InventoryTab.Items to stringResource(R.string.acy_tabs_items),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .background(palette.barBorder.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tabs.forEach { (tab, label) ->
            val selected = activeTab == tab
            Surface(
                onClick = { onSelect(tab) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) palette.bar else Color.Transparent,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = label,
                    color = if (selected) palette.textPrimary else palette.textMuted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun FeedbackBanner(uiState: InventoryUiState, palette: NavigationPalette) {
    val feedback = uiState.feedbackMessage
    if (feedback == InventoryFeedback.None) return
    val isError = feedback in ErrorFeedbacks
    FeedbackPill(
        text = feedbackText(feedback),
        color = (if (isError) RedColor else GreenColor).copy(alpha = 0.12f),
        textColor = if (isError) RedColor else GreenColor,
    )
}

@Composable
private fun FeedbackPill(text: String, color: Color, textColor: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp)
            .background(color, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun feedbackText(feedback: InventoryFeedback): String {
    val res = when (feedback) {
        InventoryFeedback.Equipped -> R.string.acy_actions_equip
        InventoryFeedback.Unequipped -> R.string.acy_actions_unequip
        InventoryFeedback.Reordered -> R.string.acy_actions_reorder
        InventoryFeedback.NoFreeSlots -> R.string.acy_errors_no_free_slots
        InventoryFeedback.NotEquippable -> R.string.acy_errors_not_equippable
        InventoryFeedback.RateLimited -> R.string.acy_errors_rate_limited
        InventoryFeedback.BadRequest -> R.string.acy_errors_unknown
        InventoryFeedback.Unauthorized -> R.string.acy_errors_unauthorized
        InventoryFeedback.NetworkError -> R.string.acy_errors_network_error
        InventoryFeedback.ServerError -> R.string.acy_errors_server_error
        InventoryFeedback.Unknown -> R.string.acy_errors_unknown
        InventoryFeedback.None -> R.string.acy_errors_unknown
    }
    return stringResource(res)
}

@Composable
private fun EquippedSlotsTab(
    uiState: InventoryUiState,
    palette: NavigationPalette,
    viewModel: InventoryViewModel,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 6.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.acy_slots_title),
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${uiState.equippedCount}/${InventoryViewModel.MaxSlots}",
                color = palette.textMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            text = stringResource(R.string.acy_slots_subtitle_mobile),
            color = palette.textMuted,
            fontSize = 12.sp,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            uiState.slots.forEach { slotInfo ->
                key(slotInfo.slot) {
                    EquippedSlot(
                        slot = slotInfo.slot,
                        badge = slotInfo.badge,
                        isBusy = slotInfo.badge?.let { it.id == uiState.busyId } == true,
                        canMoveLeft = slotInfo.badge != null &&
                            uiState.equippedOrdered.firstOrNull()?.id == slotInfo.badge.id,
                        canMoveRight = slotInfo.badge != null &&
                            uiState.equippedOrdered.lastOrNull()?.id == slotInfo.badge.id,
                        palette = palette,
                        onMoveLeft = slotInfo.badge?.let { { viewModel.moveEquipped(it, -1) } },
                        onMoveRight = slotInfo.badge?.let { { viewModel.moveEquipped(it, 1) } },
                        onUnequip = slotInfo.badge?.let { { viewModel.unequip(it) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun EquippedSlot(
    slot: Int,
    badge: InventoryUiItem?,
    isBusy: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    palette: NavigationPalette,
    onMoveLeft: (() -> Unit)?,
    onMoveRight: (() -> Unit)?,
    onUnequip: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .height(132.dp)
            .border(2.dp, palette.barBorder, RoundedCornerShape(16.dp))
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (badge != null) {
            BadgeCircle(item = badge, size = 48.dp, palette = palette)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = nameOf(badge),
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SlotActionButton(
                    icon = AppIconKind.ArrowLeft,
                    enabled = canMoveLeft && !isBusy,
                    palette = palette,
                    contentDescription = stringResource(R.string.acy_slots_move_left),
                    onClick = onMoveLeft,
                )
                SlotActionButton(
                    icon = AppIconKind.ArrowRight,
                    enabled = canMoveRight && !isBusy,
                    palette = palette,
                    contentDescription = stringResource(R.string.acy_slots_move_right),
                    onClick = onMoveRight,
                )
                SlotActionButton(
                    icon = AppIconKind.Cross,
                    enabled = !isBusy,
                    palette = palette,
                    danger = true,
                    contentDescription = stringResource(R.string.acy_unequipped),
                    onClick = onUnequip,
                )
            }
        } else {
            AppIcon(
                kind = AppIconKind.Plus,
                tint = palette.textMuted.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.acy_empty),
                color = palette.textMuted,
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun SlotActionButton(
    icon: AppIconKind,
    enabled: Boolean,
    palette: NavigationPalette,
    contentDescription: String,
    danger: Boolean = false,
    onClick: (() -> Unit)?,
) {
    val tint = if (danger) RedColor else palette.textPrimary
    val borderColor = if (danger) RedColor.copy(alpha = 0.5f) else palette.barBorder.copy(alpha = 0.7f)
    Surface(
        onClick = { onClick?.invoke() },
        enabled = enabled && onClick != null,
        shape = RoundedCornerShape(8.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(modifier = Modifier.size(26.dp), contentAlignment = Alignment.Center) {
            AppIcon(
                kind = icon,
                tint = if (enabled) tint else tint.copy(alpha = 0.25f),
                modifier = Modifier.size(if (danger) 12.dp else 14.dp),
                contentDescription = contentDescription,
            )
        }
    }
}

@Composable
private fun BadgesTab(
    uiState: InventoryUiState,
    palette: NavigationPalette,
    viewModel: InventoryViewModel,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionHeader(
            title = stringResource(R.string.acy_tabs_badges).uppercase(),
            isVisible = !uiState.isLoading && uiState.badges.isNotEmpty(),
            count = uiState.badges.size,
            palette = palette,
        )
        when {
            uiState.isLoading -> InventoryCardGrid(loading = true, palette = palette, onEquip = null, onUnequip = null)
            uiState.badges.isEmpty() -> EmptyBox(text = stringResource(R.string.acy_empty), palette = palette)
            else -> InventoryCardGrid(
                items = uiState.badges,
                isBusyId = uiState.busyId,
                palette = palette,
                onEquip = viewModel::equipBadgeNext,
                onUnequip = viewModel::unequip,
            )
        }
    }
}

@Composable
private fun ItemsTab(uiState: InventoryUiState, palette: NavigationPalette) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionHeader(
            title = stringResource(R.string.acy_tabs_items).uppercase(),
            isVisible = !uiState.isLoading && uiState.regularItems.isNotEmpty(),
            count = uiState.regularItems.size,
            palette = palette,
        )
        when {
            uiState.isLoading -> InventoryCardGrid(loading = true, palette = palette, onEquip = null, onUnequip = null)
            uiState.regularItems.isEmpty() -> EmptyBox(text = stringResource(R.string.acy_empty), palette = palette)
            else -> InventoryCardGrid(
                items = uiState.regularItems,
                isBusyId = null,
                palette = palette,
                onEquip = null,
                onUnequip = null,
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, isVisible: Boolean, count: Int, palette: NavigationPalette) {
    if (!isVisible) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "$count",
            color = palette.textMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun InventoryCardGrid(
    items: List<InventoryUiItem> = emptyList(),
    isBusyId: String? = null,
    loading: Boolean = false,
    palette: NavigationPalette,
    onEquip: ((InventoryUiItem) -> Unit)?,
    onUnequip: ((InventoryUiItem) -> Unit)?,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (loading) {
            repeat(4) { index ->
                if (index % 2 == 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        InventoryCardSkeleton(modifier = Modifier.weight(1f), palette = palette)
                        InventoryCardSkeleton(modifier = Modifier.weight(1f), palette = palette)
                    }
                }
            }
        } else {
            items.chunked(2).forEach { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    rowItems.forEach { item ->
                        InventoryCard(
                            item = item,
                            isBusy = isBusyId == item.id,
                            showEquipButton = onEquip != null && onUnequip != null,
                            palette = palette,
                            onEquip = onEquip?.let { { it(item) } },
                            onUnequip = onUnequip?.let { { it(item) } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryCardSkeleton(
    modifier: Modifier = Modifier,
    palette: NavigationPalette,
) {
    Column(
        modifier = modifier
            .border(2.dp, palette.barBorder.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SkeletonBlock(height = 48.dp, width = 48.dp, shape = CircleShape)
        SkeletonBlock(height = 12.dp, width = 70.dp)
        SkeletonBlock(height = 10.dp, width = 40.dp)
        SkeletonBlock(height = 26.dp, shape = RoundedCornerShape(10.dp))
    }
}

@Composable
private fun EmptyBox(text: String, palette: NavigationPalette) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, palette.barBorder, RoundedCornerShape(16.dp))
            .padding(vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = palette.textMuted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun InventoryCard(
    item: InventoryUiItem,
    isBusy: Boolean,
    showEquipButton: Boolean,
    palette: NavigationPalette,
    onEquip: (() -> Unit)?,
    onUnequip: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .border(2.dp, rarityColor(item.item?.rarity), RoundedCornerShape(16.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BadgeCircle(item = item, size = 40.dp, palette = palette)
        Spacer(modifier = Modifier.height(6.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = nameOf(item),
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = rarityName(item.item?.rarity).uppercase(),
                color = palette.textMuted,
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
            )
            if (item.isEquipped) {
                Text(
                    text = stringResource(R.string.acy_equipped) + " #${item.equippedOrder}",
                    color = GreenColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        if (showEquipButton) {
            if (item.isEquipped) {
                CardActionButton(
                    text = stringResource(R.string.acy_unequipped),
                    borderless = true,
                    isBusy = isBusy,
                    palette = palette,
                    onClick = onUnequip,
                )
            } else {
                CardActionButton(
                    text = stringResource(R.string.acy_equip),
                    borderless = false,
                    isBusy = isBusy,
                    palette = palette,
                    onClick = onEquip,
                )
            }
        }
    }
}

@Composable
private fun CardActionButton(
    text: String,
    borderless: Boolean,
    isBusy: Boolean,
    palette: NavigationPalette,
    onClick: (() -> Unit)?,
) {
    Surface(
        onClick = { onClick?.invoke() },
        enabled = !isBusy && onClick != null,
        shape = RoundedCornerShape(10.dp),
        color = if (borderless) Color.Transparent else palette.idleContent,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = palette.accent,
                )
            } else {
                Text(
                    text = text,
                    color = if (borderless) palette.textMuted else palette.bar,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun BadgeCircle(
    item: InventoryUiItem,
    size: Dp,
    palette: NavigationPalette,
) {
    Box(
        modifier = Modifier
            .size(size)
            .border(2.dp, rarityColor(item.item?.rarity), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val icon = item.item?.icon.orEmpty()
        if (isRemoteIcon(icon)) {
            RemoteImage(
                url = resolveMediaUrl(icon),
                contentDescription = nameOf(item),
                modifier = Modifier.size(size * 0.75f),
                shape = CircleShape,
            )
        } else {
            BadgeIcon(
                slug = icon.ifBlank { "badge-common" },
                modifier = Modifier.size(size * 0.75f),
            )
        }
    }
}

@Composable
private fun InventorySkeletonGrid(palette: NavigationPalette) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(4) { index ->
            if (index % 2 == 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InventoryCardSkeleton(modifier = Modifier.weight(1f), palette = palette)
                    InventoryCardSkeleton(modifier = Modifier.weight(1f), palette = palette)
                }
            }
        }
    }
}

private fun isRemoteIcon(icon: String): Boolean =
    icon.isNotBlank() && (icon.startsWith("http://") || icon.startsWith("https://") || icon.startsWith("/"))

@Composable
private fun nameOf(item: InventoryUiItem): String {
    val name = item.item?.name.orEmpty()
    return when (name.lowercase()) {
        "common" -> stringResource(R.string.acy_items_common)
        "good" -> stringResource(R.string.acy_items_good)
        "incredible" -> stringResource(R.string.acy_items_incredible)
        "legendary" -> stringResource(R.string.acy_items_legendary)
        "unreal" -> stringResource(R.string.acy_items_unreal)
        "token" -> stringResource(R.string.acy_items_token)
        else -> name
    }
}

@Composable
private fun rarityName(rarity: InventoryRarity?): String {
    val r = rarity ?: InventoryRarity.Common
    return stringResource(r.titleRes)
}

private fun rarityColor(rarity: InventoryRarity?): Color = when (rarity) {
    InventoryRarity.Common -> Color(0xFFB3B3B3)
    InventoryRarity.Good -> Color(0xFF22C55E)
    InventoryRarity.Incredible -> Color(0xFF3B82F6)
    InventoryRarity.Legendary -> Color(0xFFEAB308)
    InventoryRarity.Unreal -> Color(0xFFA855F7)
    InventoryRarity.Unknown -> Color(0xFFB3B3B3)
    null -> Color(0xFFB3B3B3)
}

private val ErrorFeedbacks = setOf(
    InventoryFeedback.NoFreeSlots,
    InventoryFeedback.NotEquippable,
    InventoryFeedback.RateLimited,
    InventoryFeedback.BadRequest,
    InventoryFeedback.Unauthorized,
    InventoryFeedback.NetworkError,
    InventoryFeedback.ServerError,
    InventoryFeedback.Unknown,
)

private val GreenColor = Color(0xFF16A34A)
private val RedColor = Color(0xFFE5484D)