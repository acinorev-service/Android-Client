package ru.fet1sov.akinorev.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.provider.MediaStore
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind

private const val MaxImageZoom = 4f
private const val DoubleTapZoom = 2.5f

@Composable
internal fun LightboxDialog(
    onDismissRequest: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        DisposableEffect(view) {
            val window = (view.parent as? DialogWindowProvider)?.window
            if (window != null) {
                window.setBackgroundDrawable(ColorDrawable(AndroidColor.BLACK))
                window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
                window.statusBarColor = AndroidColor.TRANSPARENT
                window.navigationBarColor = AndroidColor.BLACK
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
            onDispose { }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            content = content,
        )
    }
}

@Composable
internal fun MediaLightboxScaffold(
    onDismiss: () -> Unit,
    title: String?,
    controlsVisible: Boolean,
    onDownload: (() -> Unit)? = null,
    downloading: Boolean = false,
    zoomed: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val density = LocalDensity.current
    val dismissThreshold = with(density) { 120.dp.toPx() }
    val dismissDistance = with(density) { 700.dp.toPx() }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    LightboxDialog(onDismissRequest = onDismiss) {
        val dragProgress = (dragOffset / dismissDistance).coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = dragOffset
                        val scale = 1f - dragProgress * 0.18f
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - dragProgress * 0.35f
                    }
                    .pointerInput(zoomed) {
                        if (zoomed) return@pointerInput
                        detectVerticalDragGestures(
                            onDragStart = {
                                settleJob?.cancel()
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                dragOffset = (dragOffset + dragAmount).coerceAtLeast(0f)
                            },
                            onDragEnd = {
                                if (dragOffset >= dismissThreshold) {
                                    currentOnDismiss()
                                } else {
                                    settleJob?.cancel()
                                    settleJob = scope.launch {
                                        animate(
                                            initialValue = dragOffset,
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                stiffness = Spring.StiffnessMediumLow,
                                                dampingRatio = 0.85f,
                                            ),
                                        ) { value, _ ->
                                            dragOffset = value
                                        }
                                    }
                                }
                            },
                            onDragCancel = {
                                settleJob?.cancel()
                                settleJob = scope.launch {
                                    animate(
                                        initialValue = dragOffset,
                                        targetValue = 0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    ) { value, _ ->
                                        dragOffset = value
                                    }
                                }
                            },
                        )
                    },
            ) {
                content()
            }
            AnimatedVisibility(
                visible = controlsVisible && dragOffset < 1f,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                LightboxTopBar(
                    title = title,
                    downloading = downloading,
                    onBack = onDismiss,
                    onDownload = onDownload,
                )
            }
        }
    }
}

@Composable
internal fun LightboxTopBar(
    title: String?,
    downloading: Boolean,
    onBack: () -> Unit,
    onDownload: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.72f),
                        Color.Black.copy(alpha = 0.34f),
                        Color.Transparent,
                    ),
                ),
            )
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 8.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 56.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LightboxIconButton(
                kind = AppIconKind.ArrowLeft,
                contentDescription = stringResource(R.string.messages_back),
                onClick = onBack,
            )
            if (onDownload != null) {
                if (downloading) {
                    Box(
                        modifier = Modifier.size(44.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    }
                } else {
                    LightboxIconButton(
                        kind = AppIconKind.Download,
                        contentDescription = stringResource(R.string.messages_download),
                        onClick = onDownload,
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(44.dp))
            }
        }
    }
}

@Composable
internal fun LightboxIconButton(
    kind: AppIconKind,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.38f),
        modifier = modifier.size(44.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = kind,
                tint = Color.White,
                contentDescription = contentDescription,
                size = 22.dp,
            )
        }
    }
}

@Stable
internal class MediaDownloadHandle(
    val isSaving: Boolean,
    val onDownload: () -> Unit,
)

@Composable
internal fun rememberMediaDownload(save: suspend () -> Boolean): MediaDownloadHandle {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    val saveState = rememberUpdatedState(save)
    val onDownload: () -> Unit = {
        if (!saving) {
            saving = true
            scope.launch {
                val saved = runCatching { saveState.value() }.getOrDefault(false)
                saving = false
                Toast.makeText(
                    context.applicationContext,
                    context.getString(
                        if (saved) R.string.messages_saved else R.string.messages_download_failed,
                    ),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }
    return MediaDownloadHandle(isSaving = saving, onDownload = onDownload)
}

@Composable
internal fun ZoomableLightboxImage(
    image: AvatarImage,
    contentDescription: String?,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var scale by remember(image) { mutableFloatStateOf(1f) }
    var offset by remember(image) { mutableStateOf(Offset.Zero) }
    var containerSize by remember(image) { mutableStateOf(IntSize.Zero) }
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val zoomed = scale > 1.01f

    LaunchedEffect(zoomed) {
        currentOnZoomChanged(zoomed)
    }
    DisposableEffect(Unit) {
        onDispose { currentOnZoomChanged(false) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(image, containerSize) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var active = true
                    while (active) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        when {
                            pressed.size >= 2 -> {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = false)
                                val newScale = (scale * zoomChange).coerceIn(1f, MaxImageZoom)
                                if (newScale > 1.01f) {
                                    val center = Offset(
                                        containerSize.width / 2f,
                                        containerSize.height / 2f,
                                    )
                                    val relativeCentroid = centroid - center
                                    val ratio = if (scale > 0f) newScale / scale else 1f
                                    val adjusted = (offset - relativeCentroid) * ratio +
                                        relativeCentroid + panChange
                                    scale = newScale
                                    offset = clampOffset(adjusted, newScale, containerSize, image)
                                } else {
                                    scale = 1f
                                    offset = Offset.Zero
                                }
                                event.changes.forEach { it.consume() }
                            }

                            pressed.size == 1 && scale > 1.01f -> {
                                val change = pressed.first()
                                val delta = change.positionChange()
                                if (delta != Offset.Zero) {
                                    offset = clampOffset(offset + delta, scale, containerSize, image)
                                    change.consume()
                                }
                            }
                        }
                        active = event.changes.any { it.pressed }
                    }
                }
            }
            .pointerInput(image, containerSize) {
                detectTapGestures(
                    onTap = { currentOnTap() },
                    onDoubleTap = { position ->
                        if (scale > 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            val newScale = DoubleTapZoom
                            val center = Offset(
                                containerSize.width / 2f,
                                containerSize.height / 2f,
                            )
                            val relative = position - center
                            scale = newScale
                            offset = clampOffset(
                                -relative * (newScale - 1f),
                                newScale,
                                containerSize,
                                image,
                            )
                        }
                    },
                )
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
        contentAlignment = Alignment.Center,
    ) {
        when (image) {
            is AvatarImage.Still -> Image(
                bitmap = image.bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )

            is AvatarImage.Animated -> DrawableImage(
                drawable = image.drawable,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun clampOffset(
    value: Offset,
    scale: Float,
    containerSize: IntSize,
    image: AvatarImage,
): Offset {
    if (scale <= 1.01f || containerSize.width <= 0 || containerSize.height <= 0) {
        return Offset.Zero
    }
    val imageWidth: Float
    val imageHeight: Float
    when (image) {
        is AvatarImage.Still -> {
            imageWidth = image.bitmap.width.toFloat()
            imageHeight = image.bitmap.height.toFloat()
        }

        is AvatarImage.Animated -> {
            imageWidth = image.drawable.intrinsicWidth.toFloat()
            imageHeight = image.drawable.intrinsicHeight.toFloat()
        }
    }
    if (imageWidth <= 0f || imageHeight <= 0f) return Offset.Zero

    val containerWidth = containerSize.width.toFloat()
    val containerHeight = containerSize.height.toFloat()
    val imageRatio = imageWidth / imageHeight
    val containerRatio = containerWidth / containerHeight
    val fittedWidth: Float
    val fittedHeight: Float
    if (imageRatio > containerRatio) {
        fittedWidth = containerWidth
        fittedHeight = containerWidth / imageRatio
    } else {
        fittedWidth = containerHeight * imageRatio
        fittedHeight = containerHeight
    }
    val maxX = ((fittedWidth * scale - containerWidth) / 2f).coerceAtLeast(0f)
    val maxY = ((fittedHeight * scale - containerHeight) / 2f).coerceAtLeast(0f)
    return Offset(
        value.x.coerceIn(-maxX, maxX),
        value.y.coerceIn(-maxY, maxY),
    )
}

internal suspend fun saveMediaToDownloads(
    context: Context,
    bytes: ByteArray,
    fileName: String,
    mimeType: String,
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        val normalizedMime = mimeType.ifBlank { mimeTypeFromFileName(fileName) }
        val displayName = ensureExtension(
            fileName.ifBlank { "file_${System.currentTimeMillis()}" },
            normalizedMime,
        )
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, displayName)
            put(MediaStore.Downloads.MIME_TYPE, normalizedMime)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create download entry")
        try {
            val stream = resolver.openOutputStream(uri)
                ?: error("Could not open output stream")
            stream.use { it.write(bytes) }
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) },
                null,
                null,
            )
            true
        } catch (error: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
    }.getOrDefault(false)
}

internal fun extensionForMime(mimeType: String): String = when (mimeType.lowercase()) {
    "image/jpeg", "image/jpg" -> "jpg"
    "image/png" -> "png"
    "image/gif" -> "gif"
    "image/webp" -> "webp"
    "image/heic", "image/heif" -> "heic"
    "video/mp4" -> "mp4"
    "video/webm" -> "webm"
    "video/quicktime" -> "mov"
    "video/x-matroska" -> "mkv"
    else -> "bin"
}

private fun ensureExtension(name: String, mimeType: String): String {
    val trimmed = name.trim().ifBlank { "file" }
    if (trimmed.substringAfterLast('.', "").isNotBlank()) return trimmed
    val extension = extensionForMime(mimeType)
    return if (extension.isNotBlank()) "$trimmed.$extension" else trimmed
}

private fun mimeTypeFromFileName(name: String): String = when (
    name.substringAfterLast('.', "").lowercase()
) {
    "jpg", "jpeg" -> "image/jpeg"
    "png" -> "image/png"
    "gif" -> "image/gif"
    "webp" -> "image/webp"
    "heic" -> "image/heic"
    "mp4" -> "video/mp4"
    "webm" -> "video/webm"
    "mov" -> "video/quicktime"
    "mkv" -> "video/x-matroska"
    else -> "application/octet-stream"
}
