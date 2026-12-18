package ru.fet1sov.akinorev.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.feature.home.components.HomeAdCard
import ru.fet1sov.akinorev.feature.home.components.HomeFreshPostsSection
import ru.fet1sov.akinorev.feature.home.components.HomeHeroBanner
import ru.fet1sov.akinorev.feature.home.components.HomePeopleSection
import ru.fet1sov.akinorev.feature.home.components.HomeQuickSearch
import ru.fet1sov.akinorev.feature.search.SearchUiState
import ru.fet1sov.akinorev.feature.search.SearchViewModel
import ru.fet1sov.akinorev.model.SearchCategory
import ru.fet1sov.akinorev.model.SearchResult
import ru.fet1sov.akinorev.ui.components.rememberRefreshWithHaptic
import ru.fet1sov.akinorev.ui.components.EmojiRichText
import ru.fet1sov.akinorev.ui.components.LocalNameAnimationsEnabled
import ru.fet1sov.akinorev.ui.components.RemoteImage
import ru.fet1sov.akinorev.ui.components.SkeletonBlock
import ru.fet1sov.akinorev.ui.components.StyledName
import ru.fet1sov.akinorev.ui.components.UserAvatar
import ru.fet1sov.akinorev.ui.components.resolveMediaUrl
import ru.fet1sov.akinorev.ui.format.genreDisplayName
import ru.fet1sov.akinorev.ui.format.genreIconKind
import ru.fet1sov.akinorev.ui.format.genreLabelRes
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationBarContentPadding
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.border
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.res.pluralStringResource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.ui.system.LocalUiAnimationsEnabled
import androidx.compose.animation.core.animateFloat

@Composable
fun HomeScreen(
    onPlay: (String, String) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenCommunity: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
    searchViewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchState by searchViewModel.uiState.collectAsStateWithLifecycle()
    val palette = navigationPalette()

    LaunchedEffect(Unit) { viewModel.refresh() }

    val closeSearch = {
        searchViewModel.clear()
        viewModel.closeSearch()
    }
    val openFullSearch = {
        if (searchState.query.isNotBlank()) {
            searchViewModel.submit()
            viewModel.openSearch()
        }
    }
    val cancelQuickSearch = {
        searchViewModel.clear()
    }

    AnimatedContent(
        targetState = uiState.isSearchOpen,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            if (targetState) {
                (
                    slideInHorizontally(tween(SearchAnimationMillis)) { it / 4 } +
                        fadeIn(tween(SearchAnimationMillis))
                    ) togetherWith fadeOut(tween(SearchAnimationMillis / 2))
            } else {
                fadeIn(tween(SearchAnimationMillis)) togetherWith (
                    slideOutHorizontally(tween(SearchAnimationMillis)) { it / 4 } +
                        fadeOut(tween(SearchAnimationMillis))
                    )
            }
        },
        label = "home-search",
    ) { searchOpen ->
        if (searchOpen) {
            SearchPane(
                state = searchState,
                palette = palette,
                onQueryChange = searchViewModel::onQueryChange,
                onSubmit = searchViewModel::submit,
                onLoadMore = searchViewModel::loadMore,
                onRetry = searchViewModel::retry,
                onClose = closeSearch,
                onPlay = onPlay,
                onOpenUser = onOpenUser,
            )
        } else {
            CatalogPane(
                uiState = uiState,
                searchState = searchState,
                palette = palette,
                onQueryChange = searchViewModel::onQueryChange,
                onSubmitSearch = openFullSearch,
                onCancelSearch = cancelQuickSearch,
                onOpenCommunity = onOpenCommunity,
                onOpenUser = onOpenUser,
                onGenreClick = viewModel::toggleGenre,
                onRetry = viewModel::retry,
                onClearFilters = viewModel::clearFilters,
                onLoadMore = viewModel::loadMore,
                onRefresh = viewModel::refresh,
                onPlay = onPlay,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogPane(
    uiState: HomeUiState,
    searchState: SearchUiState,
    palette: NavigationPalette,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onCancelSearch: () -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenUser: (String) -> Unit,
    onGenreClick: (String) -> Unit,
    onRetry: () -> Unit,
    onClearFilters: () -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onPlay: (String, String) -> Unit,
) {
    val refreshWithHaptic = rememberRefreshWithHaptic(onRefresh)
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val catalogHeaderIndex = CatalogHeaderBaseIndex +
        (if (uiState.showFreshPosts) 1 else 0) +
        (if (uiState.showSuggestions) 1 else 0)

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = refreshWithHaptic,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = NavigationBarContentPadding),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
        item(key = SearchKey, span = { GridItemSpan(maxLineSpan) }) {
            HomeQuickSearch(
                query = searchState.query,
                searchState = searchState,
                palette = palette,
                onQueryChange = onQueryChange,
                onSubmit = onSubmitSearch,
                onCancel = onCancelSearch,
                onPlay = onPlay,
                onOpenUser = onOpenUser,
            )
        }

        item(key = HeroKey, span = { GridItemSpan(maxLineSpan) }) {
            HomeHeroBanner(
                user = uiState.currentUser,
                onlineCount = uiState.onlineCount,
                palette = palette,
                onGamesClick = {
                    scope.launch { gridState.animateScrollToItem(catalogHeaderIndex) }
                },
                modifier = Modifier.padding(top = 10.dp),
            )
        }

        item(key = AdKey, span = { GridItemSpan(maxLineSpan) }) {
            HomeAdCard(
                palette = palette,
                modifier = Modifier.padding(top = 10.dp),
            )
        }

        if (uiState.showFreshPosts) {
            item(key = FreshPostsKey, span = { GridItemSpan(maxLineSpan) }) {
                HomeFreshPostsSection(
                    posts = uiState.freshPosts,
                    isLoading = uiState.isFreshPostsLoading,
                    hasError = uiState.hasFreshPostsError,
                    emojiUrls = uiState.emojiUrls,
                    palette = palette,
                    onOpenCommunity = onOpenCommunity,
                    onOpenUser = onOpenUser,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        }

        if (uiState.showSuggestions) {
            item(key = SuggestionsKey, span = { GridItemSpan(maxLineSpan) }) {
                HomePeopleSection(
                    users = uiState.suggestedUsers,
                    isLoading = uiState.isSuggestionsLoading,
                    palette = palette,
                    onOpenUser = onOpenUser,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        }

        item(key = CatalogHeaderKey, span = { GridItemSpan(maxLineSpan) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, start = 4.dp, end = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_title),
                    color = palette.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.2).sp,
                )
                Text(
                    text = stringResource(R.string.home_catalog_subtitle),
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }

        item(key = GenresKey, span = { GridItemSpan(maxLineSpan) }) {
            GenreRow(
                genres = uiState.genres,
                selectedGenre = uiState.selectedGenre,
                palette = palette,
                onGenreClick = onGenreClick,
            )
        }

        when {
            uiState.isLoading -> items(SkeletonCards) {
                GameCardSkeleton(palette = palette)
            }

            uiState.isUnavailable -> item(key = ErrorKey, span = { GridItemSpan(maxLineSpan) }) {
                CatalogMessage(
                    title = stringResource(R.string.home_unavailable),
                    palette = palette,
                    action = stringResource(R.string.home_retry),
                    onAction = onRetry,
                )
            }

            uiState.isFilteredEmpty -> item(key = EmptyKey, span = { GridItemSpan(maxLineSpan) }) {
                CatalogMessage(
                    title = stringResource(R.string.home_empty),
                    hint = stringResource(R.string.home_empty_hint),
                    palette = palette,
                    action = stringResource(R.string.home_retry),
                    onAction = onClearFilters,
                )
            }

            else -> {
                items(uiState.games, key = { it.id }, contentType = { "game" }) { game ->
                    GameCard(
                        game = game,
                        palette = palette,
                        onPlay = { onPlay(game.id, game.title) },
                    )
                }

                if (uiState.hasMore || uiState.isLoadingMore) {
                    item(
                        key = "load-more-${uiState.games.size}",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        LoadMoreTrigger(
                            isLoading = uiState.isLoadingMore,
                            palette = palette,
                            onLoadMore = onLoadMore,
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SearchPane(
    state: SearchUiState,
    palette: NavigationPalette,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    onPlay: (String, String) -> Unit,
    onOpenUser: (String) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    BackHandler(onBack = onClose)

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 14.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchIconButton(
                icon = AppIconKind.ArrowLeft,
                palette = palette,
                onClick = onClose,
            )

            Spacer(modifier = Modifier.width(4.dp))

            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                placeholder = {
                    Text(
                        text = stringResource(R.string.home_search_placeholder),
                        color = palette.textMuted,
                        fontSize = 14.sp,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        focusManager.clearFocus()
                        keyboard?.hide()
                        onSubmit()
                    },
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.textMuted,
                    unfocusedBorderColor = palette.barBorder,
                    focusedContainerColor = palette.bar,
                    unfocusedContainerColor = palette.bar,
                    cursorColor = palette.textPrimary,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                ),
            )

            if (state.query.isNotEmpty()) {
                SearchIconButton(
                    icon = AppIconKind.Close,
                    palette = palette,
                    onClick = { onQueryChange("") },
                )
            }
        }

        when {
            state.isSearching && !state.hasResults -> SearchSkeleton(palette = palette)

            state.hasError -> CatalogMessage(
                title = stringResource(R.string.search_error),
                palette = palette,
                action = stringResource(R.string.home_retry),
                onAction = onRetry,
            )

            state.query.isBlank() -> CatalogMessage(
                title = stringResource(R.string.search_prompt),
                palette = palette,
                action = null,
                onAction = null,
            )

            state.isEmpty -> CatalogMessage(
                title = stringResource(R.string.home_empty),
                hint = stringResource(R.string.home_empty_hint),
                palette = palette,
                action = null,
                onAction = null,
            )

            else -> {
                val listState = rememberLazyListState()
                CompositionLocalProvider(
                    LocalNameAnimationsEnabled provides !listState.isScrollInProgress,
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = NavigationBarContentPadding),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                    state.groups.forEach { group ->
                        item(key = "header-${group.category.name}") {
                            Text(
                                text = stringResource(categoryTitleRes(group.category)).uppercase(),
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                            )
                        }

                        items(group.results, key = { result -> resultKey(result) }) { result ->
                            SearchResultRow(
                                result = result,
                                emojiUrls = state.emojis,
                                palette = palette,
                                onPlay = onPlay,
                                onOpenUser = onOpenUser,
                            )
                        }
                    }

                    if (state.hasMore) {
                        item(key = "load-more") {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                TextButton(
                                    onClick = {
                                        keyboard?.hide()
                                        onLoadMore()
                                    },
                                ) {
                                    if (state.isSearching) {
                                        CircularProgressIndicator(
                                            color = palette.textPrimary,
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Text(
                                            text = stringResource(R.string.search_show_more),
                                            color = palette.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadMoreTrigger(
    isLoading: Boolean,
    palette: NavigationPalette,
    onLoadMore: () -> Unit,
) {
    LaunchedEffect(Unit) { onLoadMore() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = palette.textPrimary,
                strokeWidth = 2.dp,
            )
        }
    }
}

@Composable
private fun SearchSkeleton(palette: NavigationPalette) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SkeletonBlock(height = 16.dp, width = 120.dp)
        repeat(SkeletonRows) {
            SkeletonBlock(height = 60.dp, shape = RoundedCornerShape(12.dp))
        }
    }
}

@Composable
private fun SearchResultRow(
    result: SearchResult,
    emojiUrls: Map<String, String>,
    palette: NavigationPalette,
    onPlay: (String, String) -> Unit,
    onOpenUser: (String) -> Unit,
) {
    when (result) {
        is SearchResult.Game -> SearchRowSurface(
            palette = palette,
            onClick = { onPlay(result.game.id, result.game.title) },
        ) {
            GameResultArtwork(game = result, palette = palette)
            SearchRowText(
                title = result.game.title,
                subtitle = genreDisplayName(result.game.genreSlug, result.game.genreTitle),
                palette = palette,
            )
            PlayBadge(palette = palette)
        }

        is SearchResult.User -> SearchRowSurface(
            palette = palette,
            onClick = { onOpenUser(result.username) },
        ) {
            UserAvatar(
                avatar = result.avatarPath,
                userId = result.id,
                username = result.username,
                size = 44.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                StyledName(
                    text = result.username,
                    nameColor = if (result.isSubscribed) result.nameColor else "",
                    nameAnimation = if (result.isSubscribed) result.nameAnimation else "",
                    fallbackColor = palette.textPrimary,
                    fontSize = 14.sp,
                )
                if (result.bio.isNotBlank()) {
                    EmojiRichText(
                        text = result.bio,
                        emojiUrls = emojiUrls,
                        style = TextStyle(color = palette.textMuted, fontSize = 11.sp),
                        maxLines = 1,
                    )
                }
            }
        }

        is SearchResult.Developer -> SearchRowSurface(palette = palette) {
            if (result.avatarPath.isNotBlank()) {
                RemoteImage(
                    url = resolveMediaUrl(result.avatarPath),
                    contentDescription = result.name,
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    placeholder = { DeveloperPlaceholder(palette = palette) },
                )
            } else {
                DeveloperPlaceholder(palette = palette)
            }
            SearchRowText(
                title = result.name,
                subtitle = result.handle.takeIf { it.isNotBlank() }?.let { "@$it" }.orEmpty(),
                palette = palette,
            )
        }
    }
}

@Composable
private fun SearchRowSurface(
    palette: NavigationPalette,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    val contentModifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = palette.bar,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(modifier = contentModifier, verticalAlignment = Alignment.CenterVertically) {
                content()
            }
        }
    } else {
        Surface(
            shape = shape,
            color = palette.bar,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(modifier = contentModifier, verticalAlignment = Alignment.CenterVertically) {
                content()
            }
        }
    }
}

@Composable
private fun GameResultArtwork(
    game: SearchResult.Game,
    palette: NavigationPalette,
) {
    val path = game.game.iconPath.takeIf { it.isNotBlank() } ?: game.game.bannerPath
    if (path.isBlank()) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.barBorder.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = AppIconKind.Games,
                tint = palette.textMuted,
                modifier = Modifier.size(22.dp),
            )
        }
        return
    }

    RemoteImage(
        url = resolveMediaUrl(path),
        contentDescription = game.game.title,
        modifier = Modifier.size(44.dp),
        shape = RoundedCornerShape(10.dp),
    )
}

@Composable
private fun DeveloperPlaceholder(palette: NavigationPalette) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.barBorder.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            kind = AppIconKind.Account,
            tint = palette.textMuted,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun RowScope.SearchRowText(
    title: String,
    subtitle: String,
    palette: NavigationPalette,
    prefix: String = "",
) {
    Spacer(modifier = Modifier.width(10.dp))
    Column(modifier = Modifier.weight(1f)) {
        Text(
            text = if (prefix.isEmpty()) title.uppercase() else "$prefix$title",
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                color = palette.textMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlayBadge(palette: NavigationPalette) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = palette.idleContent,
    ) {
        Text(
            text = stringResource(R.string.game_play),
            color = palette.bar,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun categoryTitleRes(category: SearchCategory): Int = when (category) {
    SearchCategory.Games -> R.string.search_categories_games
    SearchCategory.Developers -> R.string.search_categories_developers
    SearchCategory.Users -> R.string.search_categories_users
}

private fun resultKey(result: SearchResult): String = when (result) {
    is SearchResult.Game -> "game-${result.game.id}"
    is SearchResult.User -> "user-${result.id}"
    is SearchResult.Developer -> "developer-${result.id}"
}

@Composable
private fun SearchIconButton(
    icon: AppIconKind,
    palette: NavigationPalette,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
    ) {
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = icon,
                tint = palette.textPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun GenreRow(
    genres: List<String>,
    selectedGenre: String,
    palette: NavigationPalette,
    onGenreClick: (String) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        item(key = "all-genres") {
            GenreChip(
                label = stringResource(R.string.home_all_genres),
                icon = null,
                selected = selectedGenre.isEmpty(),
                palette = palette,
                onClick = { onGenreClick("") },
            )
        }

        items(genres, key = { it }) { slug ->
            GenreChip(
                label = genreLabelRes(slug)?.let { stringResource(it) }
                    ?: slug.replaceFirstChar { it.uppercase() },
                icon = genreIconKind(slug),
                selected = selectedGenre == slug,
                palette = palette,
                onClick = { onGenreClick(slug) },
            )
        }
    }
}

@Composable
private fun GenreChip(
    label: String,
    icon: AppIconKind?,
    selected: Boolean,
    palette: NavigationPalette,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) palette.idleContent else palette.bar,
        border = if (selected) null else BorderStroke(1.dp, palette.barBorder.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                AppIcon(
                    kind = icon,
                    tint = if (selected) palette.bar else palette.textMuted,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label.uppercase(),
                color = if (selected) palette.bar else palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun GameCard(
    game: GameCardUi,
    palette: NavigationPalette,
    onPlay: () -> Unit,
) {
    val density = LocalDensity.current
    val parallaxRange = with(density) { ParallaxRangeDp.toPx() }
    var targetX by remember { mutableFloatStateOf(0f) }
    var targetY by remember { mutableFloatStateOf(0f) }
    val shiftX by animateFloatAsState(
        targetValue = targetX,
        animationSpec = tween(durationMillis = ParallaxSmoothMillis),
        label = "bannerShiftX",
    )
    val shiftY by animateFloatAsState(
        targetValue = targetY,
        animationSpec = tween(durationMillis = ParallaxSmoothMillis),
        label = "bannerShiftY",
    )
    val release = rememberReleaseCountdown(game.releaseAtMillis)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(GameCardHeight)
            .clip(GameCardShape)
            .background(palette.activePill)
            .pointerInput(parallaxRange) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (!change.pressed) {
                            targetX = 0f
                            targetY = 0f
                            continue
                        }
                        val width = size.width.toFloat()
                        val height = size.height.toFloat()
                        if (width <= 0f || height <= 0f) continue
                        targetX = (0.5f - change.position.x / width) * parallaxRange
                        targetY = (0.5f - change.position.y / height) * parallaxRange
                    }
                }
            },
    ) {
        if (game.bannerPath.isBlank()) {
            GameBannerPlaceholder(palette = palette)
        } else {
            RemoteImage(
                url = resolveMediaUrl(game.bannerPath),
                contentDescription = game.title,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = shiftX
                        translationY = shiftY
                        scaleX = ParallaxScale
                        scaleY = ParallaxScale
                    },
                shape = RoundedCornerShape(0.dp),
                contentScale = ContentScale.Crop,
                placeholder = { GameBannerPlaceholder(palette = palette) },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to Color.Black.copy(alpha = 0.35f),
                        1f to Color.Black.copy(alpha = 0.85f),
                    ),
                ),
        )

        if (release.pending) {
            ReleaseBadge(
                label = stringResource(R.string.release_label),
                value = release.text,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp),
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = game.title.uppercase(),
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 19.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            val genreName = genreDisplayName(game.genreSlug, game.genreTitle)
            if (genreName.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(
                        kind = genreIconKind(game.genreSlug),
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = genreName.uppercase(),
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (release.pending) {
                WaitButton()
            } else {
                PlayButton(onPlay = onPlay)
            }
        }
    }
}

@Composable
private fun PlayButton(onPlay: () -> Unit) {
    val animationsEnabled = LocalUiAnimationsEnabled.current
    val shine = rememberInfiniteTransition(label = "game-button-shine")
    val progress by shine.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = ShineCycleMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "game-button-shine-progress",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(GamePlayColor)
            .clickable(onClick = onPlay),
        contentAlignment = Alignment.Center,
    ) {
        if (animationsEnabled) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val bandWidth = size.width * ShineBandWidth
                val travel = (progress / ShineTravelFraction).coerceIn(0f, 1f)
                val center = size.width * (ShineStart + (ShineEnd - ShineStart) * travel)
                val left = center - bandWidth / 2f
                val skew = size.height * ShineSkewFraction
                val path = Path().apply {
                    moveTo(left + skew, 0f)
                    lineTo(left + bandWidth + skew, 0f)
                    lineTo(left + bandWidth, size.height)
                    lineTo(left, size.height)
                    close()
                }
                drawPath(
                    path = path,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = ShineAlpha),
                            Color.Transparent,
                        ),
                        startX = left,
                        endX = left + bandWidth,
                    ),
                )
            }
        }

        Text(
            text = stringResource(R.string.game_play),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 5.dp),
        )
    }
}

@Composable
private fun WaitButton() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ReleaseWaitColor),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.release_wait),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 5.dp),
        )
    }
}

@Composable
private fun ReleaseBadge(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label.uppercase(),
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.3.sp,
        )
        Text(
            text = value.uppercase(),
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
            lineHeight = 17.sp,
        )
    }
}

private data class ReleaseCountdown(val pending: Boolean, val text: String)

// Один тикер на карточку: точности в минуту хватает для отсчёта до релиза.
@Composable
private fun rememberReleaseCountdown(releaseAtMillis: Long?): ReleaseCountdown {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(releaseAtMillis) {
        while (releaseAtMillis != null) {
            delay(ReleaseTickMillis)
            now = System.currentTimeMillis()
        }
    }

    val leftMs = (releaseAtMillis ?: 0L) - now
    val pending = releaseAtMillis != null && leftMs > 0L
    val totalMinutes = if (pending) ((leftMs + 59_999L) / 60_000L).toInt() else 0
    val days = totalMinutes / 1440
    val text = when {
        !pending -> ""
        days >= 1 -> pluralStringResource(R.plurals.release_days, days, days)
        else -> stringResource(
            R.string.release_hours_minutes,
            (totalMinutes % 1440) / 60,
            totalMinutes % 60,
        )
    }
    return ReleaseCountdown(pending = pending, text = text)
}

@Composable
private fun GameBannerPlaceholder(palette: NavigationPalette) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.barBorder.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            kind = AppIconKind.Games,
            tint = palette.textMuted,
            modifier = Modifier.size(48.dp),
        )
    }
}

@Composable
private fun GameCardSkeleton(palette: NavigationPalette) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(GameCardHeight)
            .clip(GameCardShape)
            .background(palette.activePill),
    ) {
        SkeletonBlock(
            height = GameCardHeight,
            modifier = Modifier.fillMaxSize(),
            shape = GameCardShape,
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SkeletonBlock(height = 17.dp, width = 120.dp)
            SkeletonBlock(height = 12.dp, width = 70.dp)
            SkeletonBlock(height = 28.dp, shape = RoundedCornerShape(8.dp))
        }
    }
}

@Composable
private fun CatalogMessage(
    title: String,
    palette: NavigationPalette,
    action: String?,
    onAction: (() -> Unit)?,
    hint: String? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AppIcon(
            kind = AppIconKind.CloudOff,
            tint = palette.textMuted,
            modifier = Modifier.size(40.dp),
        )
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (hint != null) {
            Text(
                text = hint,
                color = palette.textMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null && onAction != null) {
            Surface(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                color = palette.idleContent,
            ) {
                Text(
                    text = action,
                    color = palette.bar,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                )
            }
        }
    }
}

private const val SkeletonCards = 6
private const val SkeletonRows = 4
private const val SearchAnimationMillis = 260
private const val SearchKey = "home-search"
private const val HeroKey = "home-hero"
private const val AdKey = "home-ad"
private const val FreshPostsKey = "home-fresh-posts"
private const val SuggestionsKey = "home-suggestions"
private const val CatalogHeaderKey = "home-catalog-header"
private const val CatalogHeaderBaseIndex = 3
private const val GenresKey = "home-genres"
private const val ErrorKey = "home-error"
private const val EmptyKey = "home-empty"

private const val ShineCycleMillis = 3000
private const val ShineTravelFraction = 0.3f
private const val ShineBandWidth = 0.4f
private const val ShineStart = -0.5f
private const val ShineEnd = 1.3f
private const val ShineSkewFraction = 0.35f
private const val ShineAlpha = 0.35f

private val GameCardHeight = 260.dp
private val GameCardShape = RoundedCornerShape(15.dp)
private val GamePlayColor = Color(0xFF0EA800)
private val ReleaseWaitColor = Color(0xFFF0A800)
private const val ReleaseTickMillis = 30_000L
private val ParallaxRangeDp = 18.dp
private const val ParallaxScale = 1.22f
private const val ParallaxSmoothMillis = 200
