package ru.fet1sov.akinorev.feature.home.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.feature.home.HomeUserUi
import ru.fet1sov.akinorev.feature.search.SearchUiState
import ru.fet1sov.akinorev.model.CommunityPost
import ru.fet1sov.akinorev.model.SuggestedUser
import ru.fet1sov.akinorev.model.SearchResult
import ru.fet1sov.akinorev.model.localizedPostText
import ru.fet1sov.akinorev.ui.components.EmojiRichText
import ru.fet1sov.akinorev.ui.components.MarkdownText
import ru.fet1sov.akinorev.ui.components.RemoteImage
import ru.fet1sov.akinorev.ui.components.SkeletonBlock
import ru.fet1sov.akinorev.ui.components.StyledName
import ru.fet1sov.akinorev.ui.components.UserAvatar
import ru.fet1sov.akinorev.ui.components.resolveMediaUrl
import ru.fet1sov.akinorev.ui.format.genreDisplayName
import ru.fet1sov.akinorev.ui.format.rememberCompactCount
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private val AccentGreen = Color(0xFF0EA800)
private val AccentGreenDark = Color(0xFF0C8F00)
private val AccentGreenLight = Color(0xFF47E047)
private val OnlineGreen = Color(0xFF16A34A)
private val AdYellow = Color(0xFFFACC15)
private val AdYellowDark = Color(0xFFB45309)
private val SecondaryLight = Color(0xFFB3B3B3)
private val SecondaryDark = Color(0xFF8F8F8F)
private val ImageMarkerRegex = Regex("\\[\\[img:\\d+]]")
private val MultiSpaceRegex = Regex("[ \\t]{2,}")
private val CompactItemWidth = 244.dp

@Composable
fun HomeQuickSearch(
    query: String,
    searchState: SearchUiState,
    palette: NavigationPalette,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
    onPlay: (String, String) -> Unit,
    onOpenUser: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_placeholder_full),
                        color = palette.textMuted,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    AppIcon(
                        kind = AppIconKind.Search,
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp),
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        Surface(
                            onClick = onCancel,
                            shape = CircleShape,
                            color = Color.Transparent,
                        ) {
                            Box(
                                modifier = Modifier.size(32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppIcon(
                                    kind = AppIconKind.Close,
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.sp),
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
                    unfocusedBorderColor = palette.barBorder.copy(alpha = 0.6f),
                    focusedContainerColor = palette.bar,
                    unfocusedContainerColor = palette.bar,
                    cursorColor = palette.textPrimary,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                ),
            )

            if (query.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.search_cancel),
                    color = Color(0xFFDC2626),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCancel)
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }

        if (query.isNotBlank() && (searchState.isSearching || searchState.hasResults)) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.bar,
                border = BorderStroke(1.dp, palette.barBorder),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val items = searchState.groups.flatMap { it.results }.take(QuickSearchResultLimit)
                if (searchState.isSearching && items.isEmpty()) {
                    Column {
                        repeat(QuickSearchResultLimit) { index ->
                            QuickSearchSkeletonRow(palette = palette, showTopBorder = index > 0)
                        }
                    }
                } else if (items.isEmpty()) {
                    Text(
                        text = stringResource(R.string.home_empty),
                        color = palette.textMuted,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                    )
                } else {
                    Column {
                        items.forEachIndexed { index, result ->
                            QuickSearchResultRow(
                                result = result,
                                emojiUrls = searchState.emojis,
                                palette = palette,
                                showTopBorder = index > 0,
                                onClick = {
                                    focusManager.clearFocus()
                                    keyboard?.hide()
                                    when (result) {
                                        is SearchResult.Game -> {
                                            onQueryChange("")
                                            onPlay(result.game.id, result.game.title)
                                        }

                                        is SearchResult.User -> {
                                            onQueryChange("")
                                            onOpenUser(result.username)
                                        }

                                        is SearchResult.Developer -> Unit
                                    }
                                },
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 0.5.dp,
                                    color = palette.barBorder.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp),
                                )
                                .clickable {
                                    focusManager.clearFocus()
                                    keyboard?.hide()
                                    onSubmit()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.search_show_more_results).uppercase(),
                                color = palette.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AppIcon(
                                kind = AppIconKind.ArrowDown,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSearchResultRow(
    result: SearchResult,
    emojiUrls: Map<String, String>,
    palette: NavigationPalette,
    showTopBorder: Boolean,
    onClick: () -> Unit,
) {
    val clickable = result !is SearchResult.Developer
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (showTopBorder) {
                    Modifier.border(
                        width = 0.5.dp,
                        color = palette.barBorder.copy(alpha = 0.4f),
                    )
                } else {
                    Modifier
                },
            )
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (result) {
            is SearchResult.Game -> {
                val path = result.game.iconPath.takeIf { it.isNotBlank() } ?: result.game.bannerPath
                QuickSearchThumbnail(palette = palette) {
                    if (path.isNotBlank()) {
                        RemoteImage(
                            url = resolveMediaUrl(path),
                            contentDescription = result.game.title,
                            modifier = Modifier.size(40.dp),
                            shape = RoundedCornerShape(8.dp),
                        )
                    } else {
                        AppIcon(
                            kind = AppIconKind.Games,
                            tint = palette.textMuted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.game.title,
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val genre = genreDisplayName(result.game.genreSlug, result.game.genreTitle)
                    if (genre.isNotBlank()) {
                        Text(
                            text = genre,
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            is SearchResult.User -> {
                UserAvatar(
                    avatar = result.avatarPath,
                    userId = result.id,
                    username = result.username,
                    size = 40.dp,
                    isSubscribed = result.isSubscribed,
                    showSubscriptionBadge = false,
                    shape = RoundedCornerShape(8.dp),
                    isService = result.isService,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    StyledName(
                        text = result.username,
                        nameColor = if (result.isSubscribed) result.nameColor else "",
                        nameAnimation = if (result.isSubscribed) result.nameAnimation else "",
                        fallbackColor = palette.textPrimary,
                        fontSize = 15.sp,
                    )
                    if (result.bio.isNotBlank()) {
                        EmojiRichText(
                            text = result.bio,
                            emojiUrls = emojiUrls,
                            style = TextStyle(color = palette.textMuted, fontSize = 12.sp),
                            maxLines = 1,
                        )
                    }
                }
            }

            is SearchResult.Developer -> {
                QuickSearchThumbnail(palette = palette) {
                    if (result.avatarPath.isNotBlank()) {
                        RemoteImage(
                            url = resolveMediaUrl(result.avatarPath),
                            contentDescription = result.name,
                            modifier = Modifier.size(40.dp),
                            shape = RoundedCornerShape(8.dp),
                        )
                    } else {
                        AppIcon(
                            kind = AppIconKind.Account,
                            tint = palette.textMuted,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.name,
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (result.handle.isNotBlank()) {
                        Text(
                            text = "@${result.handle}",
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSearchThumbnail(
    palette: NavigationPalette,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(palette.barBorder.copy(alpha = 0.25f)),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun QuickSearchSkeletonRow(
    palette: NavigationPalette,
    showTopBorder: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (showTopBorder) {
                    Modifier.border(
                        width = 0.5.dp,
                        color = palette.barBorder.copy(alpha = 0.4f),
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBlock(height = 40.dp, width = 40.dp, shape = RoundedCornerShape(8.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SkeletonBlock(height = 15.dp, width = 140.dp)
            SkeletonBlock(height = 11.dp, width = 90.dp)
        }
    }
}

@Composable
fun HomeHeroBanner(
    user: HomeUserUi?,
    onlineCount: Int,
    palette: NavigationPalette,
    onGamesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = palette.screen.luminance() < 0.5f
    val hour = remember {
        Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    }
    val greeting = stringResource(
        when {
            hour in 5..11 -> R.string.home_hero_greeting_morning
            hour in 12..17 -> R.string.home_hero_greeting_day
            hour in 18..22 -> R.string.home_hero_greeting_evening
            else -> R.string.home_hero_greeting_night
        },
    )
    val badgeColor = if (isDark) AccentGreenLight else AccentGreenDark

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 4.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = AccentGreen.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, AccentGreen.copy(alpha = 0.28f)),
        ) {
            Text(
                text = stringResource(
                    if (user != null) R.string.home_hero_auth_badge else R.string.home_hero_guest_badge,
                ).uppercase(),
                color = badgeColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.26.sp,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (user != null) {
            Column {
                Text(
                    text = "$greeting, ".uppercase(),
                    color = palette.textPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 30.sp,
                    letterSpacing = (-0.6).sp,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    UserAvatar(
                        avatar = user.avatarPath,
                        userId = user.id,
                        username = user.username,
                        size = 25.dp,
                        isSubscribed = user.isSubscribed,
                        showSubscriptionBadge = false,
                        shape = CircleShape,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StyledName(
                        text = user.username.uppercase(),
                        nameColor = if (user.isSubscribed) user.nameColor else "",
                        nameAnimation = if (user.isSubscribed) user.nameAnimation else "",
                        fallbackColor = palette.textPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = stringResource(R.string.home_hero_welcome_suffix),
                        color = palette.textPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 30.sp,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.home_hero_subtitle_auth),
            color = palette.textPrimary.copy(alpha = 0.72f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 20.sp,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(
                kind = AppIconKind.Globe,
                tint = palette.textPrimary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.seodata_current_users),
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.width(5.dp))
            OnlineDot()
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = remember(onlineCount) {
                    NumberFormat.getIntegerInstance(Locale.getDefault()).format(onlineCount)
                },
                color = OnlineGreen,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onGamesClick)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                kind = AppIconKind.Games,
                tint = AccentGreen,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = stringResource(R.string.home_hero_games_link).uppercase(),
                color = AccentGreen,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.66.sp,
            )
        }
    }
}

@Composable
private fun OnlineDot() {
    val transition = rememberInfiniteTransition(label = "online-dot")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "online-dot-pulse",
    )
    Box(
        modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(OnlineGreen.copy(alpha = pulse)),
    )
}

@Composable
fun HomeAdCard(
    palette: NavigationPalette,
    modifier: Modifier = Modifier,
) {
    val isDark = palette.screen.luminance() < 0.5f
    val titleColor = if (isDark) Color.White else Color(0xFF1A1A1A)
    val secondaryColor = if (isDark) Color(0xFFFACC15) else AdYellowDark

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark) Color(0xFF0F0F0F) else Color(0xFFFFFDF3))
            .border(
                width = 1.dp,
                color = if (isDark) AdYellow.copy(alpha = 0.14f) else AdYellow.copy(alpha = 0.35f),
                shape = RoundedCornerShape(16.dp),
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AdYellow.copy(alpha = if (isDark) 0.45f else 0.3f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.9f, size.height * 0.05f),
                        radius = size.width * 0.42f,
                    ),
                )
            },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.ad_title).uppercase(),
                color = titleColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 19.sp,
                letterSpacing = (-0.2).sp,
            )
            Text(
                text = stringResource(R.string.ad_accent).uppercase(),
                color = secondaryColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 19.sp,
                letterSpacing = (-0.2).sp,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.ad_subtitle),
                color = palette.textPrimary.copy(alpha = 0.55f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
fun HomeFreshPostsSection(
    posts: List<CommunityPost>,
    isLoading: Boolean,
    hasError: Boolean,
    emojiUrls: Map<String, String>,
    palette: NavigationPalette,
    onOpenCommunity: () -> Unit,
    onOpenUser: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = palette.screen.luminance() < 0.5f
    val secondary = if (isDark) SecondaryDark else SecondaryLight

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_posts_title),
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.18).sp,
                )
                Text(
                    text = stringResource(R.string.home_posts_subtitle),
                    color = secondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenCommunity)
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_posts_all).uppercase(),
                    color = AccentGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.66.sp,
                )
                Spacer(modifier = Modifier.width(5.dp))
                AppIcon(
                    kind = AppIconKind.ArrowRight,
                    tint = AccentGreen,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when {
            isLoading -> LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
            ) {
                items(3) {
                    HomePostCardSkeleton(palette = palette)
                }
            }

            hasError -> Text(
                text = stringResource(R.string.home_posts_error),
                color = secondary,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            )

            else -> LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
            ) {
                items(posts, key = { it.id }) { post ->
                    HomePostCard(
                        post = post,
                        emojiUrls = emojiUrls,
                        palette = palette,
                        onOpenUser = onOpenUser,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomePostCardSkeleton(
    palette: NavigationPalette,
) {
    Column(
        modifier = Modifier
            .width(CompactItemWidth)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, palette.barBorder.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SkeletonBlock(height = 22.dp, width = 22.dp, shape = CircleShape)
            Spacer(modifier = Modifier.width(7.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SkeletonBlock(height = 10.dp, width = 92.dp)
                SkeletonBlock(height = 8.dp, width = 54.dp)
            }
        }
        SkeletonBlock(height = 11.dp, modifier = Modifier.fillMaxWidth())
        SkeletonBlock(height = 11.dp, width = 180.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBlock(height = 9.dp, width = 32.dp)
            SkeletonBlock(height = 9.dp, width = 32.dp)
        }
    }
}

@Composable
private fun HomePostCard(
    post: CommunityPost,
    emojiUrls: Map<String, String>,
    palette: NavigationPalette,
    onOpenUser: (String) -> Unit,
) {
    val isDark = palette.screen.luminance() < 0.5f
    val secondary = if (isDark) SecondaryDark else SecondaryLight
    val borderColor = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.14f)
    val target = post.target
    val author = target.author
    val language = LocalConfiguration.current.locales[0].language
    val text = remember(target.content, language) {
        localizedPostText(target.content, language)
            .replace(ImageMarkerRegex, " ")
            .replace(MultiSpaceRegex, " ")
            .trim()
    }
    val likes = rememberCompactCount(target.likesCount)
    val comments = rememberCompactCount(target.commentsCount)

    Surface(
        onClick = { if (author.username.isNotBlank()) onOpenUser(author.username) },
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.width(CompactItemWidth),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UserAvatar(
                    avatar = author.avatarPath,
                    userId = author.id,
                    username = author.username,
                    size = 22.dp,
                    isSubscribed = author.isSubscribed,
                    showSubscriptionBadge = false,
                    shape = CircleShape,
                )
                Spacer(modifier = Modifier.width(7.dp))
                Column(modifier = Modifier.weight(1f)) {
                    StyledName(
                        text = author.username,
                        nameColor = if (author.isSubscribed) author.nameColor else "",
                        nameAnimation = if (author.isSubscribed) author.nameAnimation else "",
                        fallbackColor = palette.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = rememberRelativeTime(target.createdAtMillis, language),
                        color = secondary,
                        fontSize = 9.5.sp,
                    )
                }
            }

            if (text.isNotBlank()) {
                MarkdownText(
                    source = text,
                    emojiUrls = emojiUrls,
                    style = TextStyle(
                        color = palette.textPrimary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    emojiSize = 17.sp,
                )
            } else {
                Text(
                    text = stringResource(R.string.home_posts_media_only),
                    color = secondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Normal,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(
                        kind = AppIconKind.Heart,
                        tint = secondary,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = likes,
                        color = secondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(
                        kind = AppIconKind.Messages,
                        tint = secondary,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = comments,
                        color = secondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberRelativeTime(millis: Long?, languageTag: String): String {
    if (millis == null) return ""
    val date = remember(millis, languageTag) {
        runCatching {
            Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        }.getOrNull()
    } ?: return ""
    val diff = System.currentTimeMillis() - millis
    val minutes = maxOf(1, (diff / 60_000.0).roundToInt())
    return when {
        minutes < 60 -> stringResource(R.string.home_posts_minutes, minutes)
        else -> {
            val hours = (minutes / 60.0).roundToInt()
            if (hours < 24) {
                stringResource(R.string.home_posts_hours, hours)
            } else {
                val days = (hours / 24.0).roundToInt()
                if (days < 7) {
                    stringResource(R.string.home_posts_days, days)
                } else {
                    date.format(DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag(languageTag)))
                }
            }
        }
    }
}

@Composable
fun HomePeopleSection(
    users: List<SuggestedUser>,
    isLoading: Boolean,
    palette: NavigationPalette,
    onOpenUser: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = palette.screen.luminance() < 0.5f
    val secondary = if (isDark) SecondaryDark else SecondaryLight
    val borderColor = if (isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.14f)

    Column(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(
                text = stringResource(R.string.home_people_title),
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.18).sp,
            )
            Text(
                text = stringResource(R.string.home_people_subtitle),
                color = secondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (isLoading) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
            ) {
                items(3) { index ->
                    Row(
                        modifier = Modifier
                            .width(CompactItemWidth)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, palette.barBorder.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SkeletonBlock(height = 22.dp, width = 22.dp, shape = CircleShape)
                        Spacer(modifier = Modifier.width(7.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SkeletonBlock(height = 10.dp, width = 92.dp)
                            SkeletonBlock(height = 8.dp, width = 54.dp)
                        }
                    }
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
            ) {
                items(users, key = { it.id }) { user ->
                    SuggestedUserCard(
                        user = user,
                        palette = palette,
                        borderColor = borderColor,
                        secondary = secondary,
                        onClick = { onOpenUser(user.username) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestedUserCard(
    user: SuggestedUser,
    palette: NavigationPalette,
    borderColor: Color,
    secondary: Color,
    onClick: () -> Unit,
) {
    val relation = when {
        user.chatConnected -> stringResource(R.string.home_people_chat)
        user.mutualFollowers > 0 -> pluralStringResource(
            R.plurals.home_people_mutual,
            user.mutualFollowers,
            user.mutualFollowers,
        )

        else -> pluralStringResource(
            R.plurals.community_profile_followers,
            user.followersCount,
            user.followersCount,
        ).replaceFirstChar { it.uppercase() }
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.width(CompactItemWidth),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UserAvatar(
                avatar = user.avatarPath,
                userId = user.id,
                username = user.username,
                size = 22.dp,
                isSubscribed = user.isSubscribed,
                showSubscriptionBadge = false,
                shape = CircleShape,
            )
            Spacer(modifier = Modifier.width(7.dp))
            Column(modifier = Modifier.weight(1f)) {
                StyledName(
                    text = user.username,
                    nameColor = if (user.isSubscribed) user.nameColor else "",
                    nameAnimation = if (user.isSubscribed) user.nameAnimation else "",
                    fallbackColor = palette.textPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = relation,
                    color = secondary,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private const val QuickSearchResultLimit = 3
