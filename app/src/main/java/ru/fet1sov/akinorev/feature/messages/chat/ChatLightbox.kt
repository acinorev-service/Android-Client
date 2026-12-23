package ru.fet1sov.akinorev.feature.messages.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.components.AvatarImage
import ru.fet1sov.akinorev.ui.components.MediaLightboxScaffold
import ru.fet1sov.akinorev.ui.components.ZoomableLightboxImage
import ru.fet1sov.akinorev.ui.components.decodeLightboxImage
import ru.fet1sov.akinorev.ui.components.rememberMediaDownload
import ru.fet1sov.akinorev.ui.components.saveMediaToDownloads

private sealed interface LightboxImageState {
    data object Loading : LightboxImageState
    data object Failed : LightboxImageState
    data class Ready(val image: AvatarImage) : LightboxImageState
}

@Composable
fun ChatImageLightbox(
    images: List<ChatAttachmentUi>,
    initialIndex: Int,
    loader: suspend (Int) -> ByteArray?,
    onDismiss: () -> Unit,
) {
    if (images.isEmpty()) return
    val startPage = remember(images, initialIndex) {
        images.indexOfFirst { it.index == initialIndex }.let { if (it >= 0) it else 0 }
    }
    val pagerState = rememberPagerState(initialPage = startPage) { images.size }
    var controlsVisible by remember { mutableStateOf(true) }
    var zoomedPage by remember { mutableStateOf<Int?>(null) }
    val currentPage = pagerState.currentPage.coerceIn(images.indices)
    val current = images[currentPage]
    val context = LocalContext.current

    val download = rememberMediaDownload {
        val bytes = withContext(Dispatchers.IO) {
            runCatching { loader(current.index) }.getOrNull()
        }
        if (bytes == null || bytes.isEmpty()) {
            false
        } else {
            saveMediaToDownloads(
                context = context,
                bytes = bytes,
                fileName = current.name.ifBlank { "photo_${System.currentTimeMillis()}.jpg" },
                mimeType = current.mime.ifBlank { "image/jpeg" },
            )
        }
    }

    val title = if (images.size > 1) {
        stringResource(R.string.messages_lightbox_counter, currentPage + 1, images.size)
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
            val attachment = images[page]
            ChatImageLightboxPage(
                attachmentIndex = attachment.index,
                loader = { loader(attachment.index) },
                contentDescription = stringResource(R.string.messages_image_placeholder),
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

@Composable
private fun ChatImageLightboxPage(
    attachmentIndex: Int,
    loader: suspend () -> ByteArray?,
    contentDescription: String?,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
) {
    val state by produceState<LightboxImageState>(
        initialValue = LightboxImageState.Loading,
        attachmentIndex,
    ) {
        value = withContext(Dispatchers.IO) {
            val bytes = runCatching { loader() }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                LightboxImageState.Failed
            } else {
                val image = runCatching { decodeLightboxImage(bytes) }.getOrNull()
                if (image != null) LightboxImageState.Ready(image) else LightboxImageState.Failed
            }
        }
    }

    when (val current = state) {
        LightboxImageState.Loading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = Color.White,
                strokeWidth = 2.dp,
            )
        }

        LightboxImageState.Failed -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.messages_image_load_failed),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 14.sp,
            )
        }

        is LightboxImageState.Ready -> ZoomableLightboxImage(
            image = current.image,
            contentDescription = contentDescription,
            onTap = onTap,
            onZoomChanged = onZoomChanged,
        )
    }
}
