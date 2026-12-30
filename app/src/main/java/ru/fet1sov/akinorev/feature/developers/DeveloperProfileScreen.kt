package ru.fet1sov.akinorev.feature.developers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.feature.profile.components.ProfileMessageState
import ru.fet1sov.akinorev.model.CatalogGame
import ru.fet1sov.akinorev.model.DeveloperProfile
import ru.fet1sov.akinorev.ui.components.CatalogGameCard
import ru.fet1sov.akinorev.ui.components.CatalogGameCardSkeleton
import ru.fet1sov.akinorev.ui.components.ExternalLinkDialog
import ru.fet1sov.akinorev.ui.components.RemoteImage
import ru.fet1sov.akinorev.ui.components.SkeletonBlock
import ru.fet1sov.akinorev.ui.components.UnauthorizedAccess
import ru.fet1sov.akinorev.ui.components.externalLinkDomain
import ru.fet1sov.akinorev.ui.components.openExternalLinkUrl
import ru.fet1sov.akinorev.ui.components.resolveMediaUrl
import ru.fet1sov.akinorev.ui.format.formatMemberSince
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationBarContentPadding
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import java.util.Locale

@Composable
fun DeveloperProfileScreen(
    developerId: String,
    onBack: () -> Unit,
    onPlay: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DeveloperProfileViewModel = viewModel(
        key = "developer-$developerId",
        factory = DeveloperProfileViewModel.factory(developerId),
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = navigationPalette()
    val context = LocalContext.current
    var pendingWebsite by remember { mutableStateOf<String?>(null) }
    val developer = uiState.developer

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screen),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DeveloperTopBar(palette = palette, onBack = onBack)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when {
                    uiState.isBanned -> UnauthorizedAccess(
                        title = stringResource(R.string.developer_banned_title),
                        description = stringResource(R.string.developer_banned_body),
                        buttonLabel = "",
                        onAction = {},
                        danger = true,
                        hideButton = true,
                        modifier = Modifier.fillMaxSize(),
                    )

                    uiState.isLoading -> DeveloperProfileSkeleton(palette = palette)

                    developer == null -> DeveloperErrorState(
                        error = uiState.loadError,
                        onRetry = viewModel::retry,
                    )

                    else -> DeveloperProfileContent(
                        developer = developer,
                        games = uiState.games,
                        gamesCount = uiState.gamesCount,
                        hasMore = uiState.hasMore,
                        isLoadingMore = uiState.isLoadingMore,
                        palette = palette,
                        onPlay = onPlay,
                        onOpenWebsite = { pendingWebsite = it },
                        onLoadMore = viewModel::loadMore,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        pendingWebsite?.let { url ->
            ExternalLinkDialog(
                url = url,
                palette = palette,
                onConfirm = {
                    openExternalLinkUrl(context, url)
                    pendingWebsite = null
                },
                onDismiss = { pendingWebsite = null },
            )
        }
    }
}

@Composable
private fun DeveloperTopBar(
    palette: NavigationPalette,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = Color.Transparent,
        ) {
            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    kind = AppIconKind.ArrowLeft,
                    tint = palette.textPrimary,
                    contentDescription = stringResource(R.string.messages_back),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun DeveloperProfileSkeleton(
    palette: NavigationPalette,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = NavigationBarContentPadding,
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            SkeletonBlock(
                height = 200.dp,
                shape = RoundedCornerShape(20.dp),
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                SkeletonBlock(height = 24.dp, width = 120.dp)
                SkeletonBlock(height = 16.dp, width = 90.dp)
            }
        }
        items(SkeletonGamesCount) {
            CatalogGameCardSkeleton(palette = palette)
        }
    }
}

@Composable
private fun DeveloperErrorState(
    error: DeveloperProfileError?,
    onRetry: () -> Unit,
) {
    when (error) {
        DeveloperProfileError.Unavailable -> ProfileMessageState(
            title = stringResource(R.string.developer_load_error),
            action = stringResource(R.string.developer_retry),
            onAction = onRetry,
            icon = AppIconKind.CloudOff,
        )

        DeveloperProfileError.NotFound,
        null,
        -> ProfileMessageState(
            title = stringResource(R.string.developer_not_found),
            body = stringResource(R.string.developer_not_found_description),
            icon = AppIconKind.Account,
        )
    }
}

@Composable
private fun DeveloperProfileContent(
    developer: DeveloperProfile,
    games: List<CatalogGame>,
    gamesCount: Int,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    palette: NavigationPalette,
    onPlay: (String, String) -> Unit,
    onOpenWebsite: (String) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val websiteHref = remember(developer.website) { developerWebsiteHref(developer.website) }
    val websiteLabel = remember(developer.website, websiteHref) {
        developerWebsiteLabel(developer.website, websiteHref)
    }
    val memberSince = remember(developer.createdAtMillis) {
        formatMemberSince(developer.createdAtMillis, Locale.getDefault())
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = NavigationBarContentPadding,
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(
            key = HeaderKey,
            span = { GridItemSpan(maxLineSpan) },
        ) {
            DeveloperHeader(
                developer = developer,
                gamesCount = gamesCount,
                memberSince = memberSince,
                websiteHref = websiteHref,
                websiteLabel = websiteLabel,
                palette = palette,
                onOpenWebsite = { onOpenWebsite(websiteHref) },
            )
        }

        item(
            key = GamesTitleKey,
            span = { GridItemSpan(maxLineSpan) },
        ) {
            DeveloperGamesHeader(
                gamesCount = gamesCount,
                palette = palette,
            )
        }

        if (games.isEmpty()) {
            item(
                key = EmptyKey,
                span = { GridItemSpan(maxLineSpan) },
            ) {
                Text(
                    text = stringResource(R.string.developer_no_games),
                    color = palette.textMuted,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp, horizontal = 12.dp),
                )
            }
        } else {
            items(
                items = games,
                key = { it.id },
                contentType = { "game" },
            ) { game ->
                CatalogGameCard(
                    title = game.title,
                    bannerPath = game.bannerPath,
                    genreSlug = game.genreSlug,
                    genreTitle = game.genreTitle,
                    releaseAtMillis = game.releaseAtMillis,
                    onPlay = { onPlay(game.id, game.title) },
                    palette = palette,
                )
            }
        }

        if (hasMore) {
            item(
                key = LoadMoreKey,
                span = { GridItemSpan(maxLineSpan) },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        onClick = onLoadMore,
                        enabled = !isLoadingMore,
                        shape = RoundedCornerShape(10.dp),
                        color = palette.idleContent,
                    ) {
                        Text(
                            text = stringResource(
                                if (isLoadingMore) {
                                    R.string.developer_loading_more
                                } else {
                                    R.string.developer_load_more
                                },
                            ),
                            color = palette.bar,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 11.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeveloperHeader(
    developer: DeveloperProfile,
    gamesCount: Int,
    memberSince: String,
    websiteHref: String,
    websiteLabel: String,
    palette: NavigationPalette,
    onOpenWebsite: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.bar)
            .drawBehind {
                drawCircle(
                    color = palette.accent.copy(alpha = 0.10f),
                    radius = 160.dp.toPx(),
                    center = Offset(size.width - 60.dp.toPx(), 20.dp.toPx()),
                )
            },
    ) {
        val wide = maxWidth >= WideLayoutBreakpoint
        val avatarSize = if (wide) WideAvatarSize else CompactAvatarSize
        val contentPadding = if (wide) 32.dp else 20.dp

        if (wide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DeveloperAvatar(
                    developer = developer,
                    size = avatarSize,
                    palette = palette,
                )
                Spacer(modifier = Modifier.width(24.dp))
                DeveloperIdentity(
                    developer = developer,
                    gamesCount = gamesCount,
                    memberSince = memberSince,
                    websiteHref = websiteHref,
                    websiteLabel = websiteLabel,
                    palette = palette,
                    onOpenWebsite = onOpenWebsite,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                DeveloperAvatar(
                    developer = developer,
                    size = avatarSize,
                    palette = palette,
                )
                DeveloperIdentity(
                    developer = developer,
                    gamesCount = gamesCount,
                    memberSince = memberSince,
                    websiteHref = websiteHref,
                    websiteLabel = websiteLabel,
                    palette = palette,
                    onOpenWebsite = onOpenWebsite,
                )
            }
        }
    }
}

@Composable
private fun DeveloperAvatar(
    developer: DeveloperProfile,
    size: Dp,
    palette: NavigationPalette,
) {
    val url = remember(developer.avatarPath) { resolveMediaUrl(developer.avatarPath) }
    if (url.isBlank()) {
        DeveloperAvatarPlaceholder(size = size, palette = palette)
    } else {
        RemoteImage(
            url = url,
            contentDescription = developer.name,
            modifier = Modifier.size(size),
            shape = RoundedCornerShape(24.dp),
            placeholder = { DeveloperAvatarPlaceholder(size = size, palette = palette) },
        )
    }
}

@Composable
private fun DeveloperAvatarPlaceholder(
    size: Dp,
    palette: NavigationPalette,
) {
    val iconSize = size * PlaceholderIconFraction
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(24.dp))
            .background(palette.subtleSurface),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            kind = AppIconKind.Account,
            tint = palette.accent,
            modifier = Modifier.size(iconSize),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeveloperIdentity(
    developer: DeveloperProfile,
    gamesCount: Int,
    memberSince: String,
    websiteHref: String,
    websiteLabel: String,
    palette: NavigationPalette,
    onOpenWebsite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = developer.name.uppercase(),
                color = palette.textPrimary,
                fontSize = 30.sp,
                lineHeight = 33.sp,
                fontWeight = FontWeight.Black,
            )
            if (developer.handle.isNotBlank()) {
                Text(
                    text = "@${developer.handle}",
                    color = palette.textMuted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppIcon(
                    kind = AppIconKind.Games,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.developer_games_count, gamesCount),
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (memberSince.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppIcon(
                        kind = AppIconKind.Calendar,
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.developer_on_platform_since, memberSince),
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                    )
                }
            }
        }

        if (websiteHref.isNotBlank()) {
            Surface(
                onClick = onOpenWebsite,
                shape = RoundedCornerShape(10.dp),
                color = palette.idleContent,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppIcon(
                        kind = AppIconKind.Globe,
                        tint = palette.bar,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = websiteLabel,
                        color = palette.bar,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun DeveloperGamesHeader(
    gamesCount: Int,
    palette: NavigationPalette,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = stringResource(R.string.developer_games).uppercase(),
            color = palette.textPrimary,
            fontSize = 24.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.Black,
        )
        if (gamesCount > 0) {
            Text(
                text = stringResource(R.string.developer_games_count, gamesCount),
                color = palette.textMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private fun developerWebsiteHref(raw: String): String {
    val value = raw.trim()
    if (value.isBlank()) return ""
    val hasScheme = value.startsWith("http://", ignoreCase = true) ||
        value.startsWith("https://", ignoreCase = true)
    return if (hasScheme) value else "https://$value"
}

private fun developerWebsiteLabel(raw: String, href: String): String {
    if (href.isBlank()) return ""
    return externalLinkDomain(href).ifBlank { raw.trim() }
}

private const val HeaderKey = "developer-header"
private const val GamesTitleKey = "developer-games-title"
private const val EmptyKey = "developer-empty"
private const val LoadMoreKey = "developer-load-more"
private const val SkeletonGamesCount = 4
private const val PlaceholderIconFraction = 0.42f
private val WideLayoutBreakpoint = 600.dp
private val WideAvatarSize = 128.dp
private val CompactAvatarSize = 112.dp
