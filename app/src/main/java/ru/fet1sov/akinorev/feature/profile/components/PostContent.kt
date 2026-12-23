package ru.fet1sov.akinorev.feature.profile.components

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.feature.messages.chat.extractFirstLink
import ru.fet1sov.akinorev.model.LinkPreview
import ru.fet1sov.akinorev.model.PostContentPart
import ru.fet1sov.akinorev.model.PostImage
import ru.fet1sov.akinorev.model.splitPostContent
import ru.fet1sov.akinorev.ui.components.AvatarImage
import ru.fet1sov.akinorev.ui.components.MarkdownText
import ru.fet1sov.akinorev.ui.components.MediaLightboxScaffold
import ru.fet1sov.akinorev.ui.components.RemoteImage
import ru.fet1sov.akinorev.ui.components.RemoteImageLoader
import ru.fet1sov.akinorev.ui.components.ZoomableLightboxImage
import ru.fet1sov.akinorev.ui.components.rememberMediaDownload
import ru.fet1sov.akinorev.ui.components.resolveMediaUrl
import ru.fet1sov.akinorev.ui.components.saveMediaToDownloads
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.navigationPalette

@Composable
fun PostContent(
    source: String,
    images: List<PostImage>,
    emojiUrls: Map<String, String>,
    modifier: Modifier = Modifier,
    textSize: TextUnit = 15.sp,
    lineHeight: TextUnit = 23.sp,
    emojiSize: TextUnit = 17.sp,
    imageHeight: Dp = 260.dp,
    imageTileSize: Dp = 220.dp,
    linkPreview: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    onOpenProfile: ((String) -> Unit)? = null,
    onOpenLink: ((String) -> Unit)? = null,
) {
    val palette = navigationPalette()
    val uriHandler = LocalUriHandler.current
    val parts = remember(source, images) { splitPostContent(source, images) }
    val linkUrl = remember(source, linkPreview) {
        if (linkPreview) extractFirstLink(source) else ""
    }
    if (parts.isEmpty() && linkUrl.isBlank()) return

    val handleLink: (String) -> Unit = { url ->
        if (onOpenLink != null) {
            onOpenLink(url)
        } else {
            runCatching { uriHandler.openUri(url) }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        parts.forEach { part ->
            when (part) {
                is PostContentPart.Text -> MarkdownText(
                    source = part.value,
                    emojiUrls = emojiUrls,
                    style = TextStyle(
                        color = palette.textPrimary,
                        fontSize = textSize,
                        lineHeight = lineHeight,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    mentionLinks = true,
                    specialMentions = false,
                    emojiSize = emojiSize,
                    onOpenLink = handleLink,
                    onOpenProfile = onOpenProfile,
                    maxLines = maxLines,
                    overflow = overflow,
                )

                is PostContentPart.Images -> PostImageCarousel(
                    images = part.images,
                    imageHeight = imageHeight,
                    imageTileSize = imageTileSize,
                )

                is PostContentPart.Video -> PostVideoPlayer(
                    url = part.video.url,
                    height = imageHeight,
                )
            }
        }

        if (linkUrl.isNotBlank()) {
            PostLinkPreview(url = linkUrl, onOpen = handleLink)
        }
    }
}

@Composable
private fun PostImageCarousel(
    images: List<PostImage>,
    imageHeight: Dp,
    imageTileSize: Dp,
) {
    if (images.isEmpty()) return
    val palette = navigationPalette()
    var viewerIndex by remember { mutableStateOf<Int?>(null) }

    if (images.size == 1) {
        val image = images.first()
        RemoteImage(
            url = resolveMediaUrl(image.url),
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .height(imageHeight)
                .clickable { viewerIndex = 0 },
            shape = RoundedCornerShape(8.dp),
            contentScale = ContentScale.Fit,
        )
    } else {
        val pagerState = rememberPagerState { images.size }
        val scope = rememberCoroutineScope()
        val thumbnailSize = imageTileSize.coerceAtMost(54.dp)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth(),
                ) { page ->
                    val image = images[page]
                    RemoteImage(
                        url = resolveMediaUrl(image.url),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(imageHeight)
                            .clickable { viewerIndex = page },
                        shape = RoundedCornerShape(8.dp),
                        contentScale = ContentScale.Fit,
                    )
                }

                val current = pagerState.currentPage
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "${current + 1} / ${images.size}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (current > 0) {
                    CarouselArrow(
                        kind = AppIconKind.ArrowLeft,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(8.dp),
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(current - 1) }
                        },
                    )
                }
                if (current < images.size - 1) {
                    CarouselArrow(
                        kind = AppIconKind.ArrowRight,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(8.dp),
                        onClick = {
                            scope.launch { pagerState.animateScrollToPage(current + 1) }
                        },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                images.forEachIndexed { index, image ->
                    val selected = index == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .size(thumbnailSize)
                            .clip(RoundedCornerShape(6.dp))
                            .border(
                                width = 2.dp,
                                color = if (selected) palette.textPrimary else Color.Transparent,
                                shape = RoundedCornerShape(6.dp),
                            )
                            .alpha(if (selected) 1f else 0.6f)
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(index) }
                            },
                    ) {
                        RemoteImage(
                            url = resolveMediaUrl(image.url),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(4.dp),
                        )
                    }
                }
            }
        }
    }

    val index = viewerIndex
    if (index != null) {
        PostImageViewer(
            urls = images.map { it.url },
            initialIndex = index,
            onDismiss = { viewerIndex = null },
        )
    }
}

@Composable
private fun CarouselArrow(
    kind: AppIconKind,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.5f),
        modifier = modifier.size(34.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = kind,
                tint = Color.White,
                size = 18.dp,
            )
        }
    }
}

@Composable
private fun PostVideoPlayer(
    url: String,
    modifier: Modifier = Modifier,
    height: Dp = 260.dp,
) {
    val context = LocalContext.current
    val resolved = remember(url) { resolveMediaUrl(url) }
    var playRequested by remember(resolved) { mutableStateOf(false) }
    var isPlaying by remember(resolved) { mutableStateOf(false) }
    val view = remember(resolved) {
        VideoView(context).apply {
            val controller = MediaController(context)
            controller.setAnchorView(this)
            setMediaController(controller)
            setOnPreparedListener { media ->
                media.isLooping = false
                if (playRequested) {
                    runCatching { start() }
                    isPlaying = true
                }
            }
            setOnCompletionListener {
                playRequested = false
                isPlaying = false
            }
            setOnErrorListener { _, _, _ ->
                playRequested = false
                isPlaying = false
                true
            }
        }
    }
    LaunchedEffect(resolved) {
        runCatching { view.setVideoURI(Uri.parse(resolved)) }
    }
    DisposableEffect(view) {
        onDispose { runCatching { view.stopPlayback() } }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { view },
            modifier = Modifier.fillMaxSize(),
        )
        if (!isPlaying) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable {
                        playRequested = true
                        runCatching { view.start() }
                        isPlaying = true
                    },
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(
                            kind = AppIconKind.Play,
                            tint = Color.White,
                            size = 28.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PostLinkPreview(
    url: String,
    onOpen: (String) -> Unit,
) {
    val context = LocalContext.current
    val palette = navigationPalette()
    val repository = remember(context) {
        (context.applicationContext as? AcinorevApplication)?.container?.linkPreviewRepository
    }
    val preview by produceState<LinkPreview?>(initialValue = null, url, repository) {
        value = repository?.load(url)
    }
    val data = preview ?: return
    val shape = RoundedCornerShape(12.dp)
    val frame = Modifier
        .widthIn(max = 320.dp)
        .fillMaxWidth()
    val frameBorder = palette.barBorder.copy(alpha = 0.7f)
    val targetUrl = data.url.ifBlank { url }

    when {
        data.isVideo -> Box(
            modifier = frame
                .clip(shape)
                .border(1.dp, frameBorder, shape),
        ) {
            PostVideoPlayer(
                url = data.videoUrl,
                height = 200.dp,
            )
        }

        data.isImage -> {
            val cover = data.coverUrl
            if (cover.isNotBlank()) {
                Box(
                    modifier = frame
                        .clip(shape)
                        .border(1.dp, frameBorder, shape)
                        .clickable { onOpen(targetUrl) },
                ) {
                    RemoteImage(
                        url = resolveMediaUrl(cover),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        shape = shape,
                        contentScale = ContentScale.Fit,
                    )
                }
            } else {
                Text(
                    text = targetUrl,
                    color = palette.textPrimary.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = frame
                        .clip(shape)
                        .border(1.dp, frameBorder, shape)
                        .clickable { onOpen(targetUrl) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }

        else -> Column(
            modifier = frame
                .clip(shape)
                .border(1.dp, frameBorder, shape)
                .clickable { onOpen(targetUrl) },
        ) {
            val cover = data.coverUrl
            if (cover.isNotBlank()) {
                RemoteImage(
                    url = resolveMediaUrl(cover),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                    contentScale = ContentScale.Crop,
                )
            }
            if (data.hasText || data.siteLabel.isNotBlank()) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    if (data.siteLabel.isNotBlank()) {
                        Text(
                            text = data.siteLabel.uppercase(),
                            color = palette.textPrimary.copy(alpha = 0.6f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (data.title.isNotBlank()) {
                        Text(
                            text = data.title,
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (data.description.isNotBlank()) {
                        Text(
                            text = data.description,
                            color = palette.textPrimary.copy(alpha = 0.75f),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

private sealed interface PostLightboxImageState {
    data object Loading : PostLightboxImageState
    data object Failed : PostLightboxImageState
    data class Ready(val image: AvatarImage) : PostLightboxImageState
}

@Composable
private fun PostImageViewer(
    urls: List<String>,
    initialIndex: Int,
    onDismiss: () -> Unit,
) {
    if (urls.isEmpty()) return
    val start = initialIndex.coerceIn(0, urls.lastIndex)
    val pagerState = rememberPagerState(initialPage = start) { urls.size }
    val resolvedUrls = remember(urls) { urls.map { resolveMediaUrl(it) } }
    var controlsVisible by remember { mutableStateOf(true) }
    var zoomedPage by remember { mutableStateOf<Int?>(null) }
    val currentPage = pagerState.currentPage.coerceIn(resolvedUrls.indices)
    val currentUrl = resolvedUrls[currentPage]
    val context = LocalContext.current

    val download = rememberMediaDownload {
        val bytes = RemoteImageLoader.downloadBytes(currentUrl)
        if (bytes == null || bytes.isEmpty()) {
            false
        } else {
            val fileName = currentUrl
                .substringBefore('?')
                .substringAfterLast('/')
                .ifBlank { "photo_${System.currentTimeMillis()}.jpg" }
            saveMediaToDownloads(
                context = context,
                bytes = bytes,
                fileName = fileName,
                mimeType = "",
            )
        }
    }
    val title = if (resolvedUrls.size > 1) {
        stringResource(R.string.messages_lightbox_counter, currentPage + 1, resolvedUrls.size)
    } else {
        stringResource(R.string.messages_image_placeholder)
    }

    MediaLightboxScaffold(
        onDismiss = onDismiss,
        title = title,
        controlsVisible = controlsVisible,
        onDownload = download.onDownload,
        downloading = download.isSaving,
        zoomed = zoomedPage != null,
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = zoomedPage == null,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val url = resolvedUrls[page]
            val imageState by produceState<PostLightboxImageState>(
                initialValue = PostLightboxImageState.Loading,
                url,
            ) {
                val image = RemoteImageLoader.loadLightbox(url)
                value = if (image != null) {
                    PostLightboxImageState.Ready(image)
                } else {
                    PostLightboxImageState.Failed
                }
            }
            when (val state = imageState) {
                PostLightboxImageState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                }

                PostLightboxImageState.Failed -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.messages_image_load_failed),
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 14.sp,
                    )
                }

                is PostLightboxImageState.Ready -> ZoomableLightboxImage(
                    image = state.image,
                    contentDescription = null,
                    onTap = { controlsVisible = !controlsVisible },
                    onZoomChanged = { zoomed ->
                        if (zoomed) {
                            zoomedPage = page
                        } else if (zoomedPage == page) {
                            zoomedPage = null
                        }
                    },
                )
            }
        }
    }
}
