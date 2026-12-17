package ru.fet1sov.akinorev.feature.messages.chat

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

private data class CropRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    companion object {
        val Default = CropRect(0.05f, 0.05f, 0.95f, 0.95f)
    }
}

/**
 * Предпросмотр вложения перед отправкой с инструментами: поворот и обрезка.
 */
@Composable
internal fun AttachmentPreviewDialog(
    uri: String,
    palette: NavigationPalette,
    onDismiss: () -> Unit,
    onApply: (Uri) -> Unit,
) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var rotation by remember { mutableIntStateOf(0) }
    var crop by remember { mutableStateOf(CropRect.Default) }

    LaunchedEffect(uri) {
        bitmap = withContext(Dispatchers.IO) { decodeBitmap(context, uri) }
    }
    LaunchedEffect(rotation) {
        crop = CropRect.Default
    }

    val rotated = remember(bitmap, rotation) { bitmap?.rotated(rotation) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .systemBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.messages_attachment_cancel),
                        color = Color.White,
                        fontSize = 14.sp,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(
                    onClick = {
                        val source = rotated ?: return@TextButton
                        val cropped = source.cropped(crop) ?: return@TextButton
                        val file = context.saveToCache(cropped)
                        if (file != null) onApply(Uri.fromFile(file))
                    },
                ) {
                    Text(
                        text = stringResource(R.string.messages_attachment_apply),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                val source = rotated
                if (source != null) {
                    CropEditor(
                        bitmap = source,
                        crop = crop,
                        onChange = { crop = it },
                    )
                } else {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolButton(
                    kind = AppIconKind.Reply,
                    label = stringResource(R.string.messages_attachment_rotate),
                ) { rotation = (rotation + 90) % 360 }
                Spacer(modifier = Modifier.width(24.dp))
                ToolButton(
                    kind = AppIconKind.Cross,
                    label = stringResource(R.string.messages_attachment_reset),
                ) { crop = CropRect.Default }
            }
        }
    }
}

@Composable
private fun ToolButton(kind: AppIconKind, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(kind = kind, tint = Color.White, size = 18.dp)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = label, color = Color.White, fontSize = 11.sp)
    }
}

@Composable
private fun CropEditor(
    bitmap: Bitmap,
    crop: CropRect,
    onChange: (CropRect) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val imageRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
        val boxRatio = maxWidth.value / maxHeight.value
        val displayWidth: Dp
        val displayHeight: Dp
        if (imageRatio >= boxRatio) {
            displayWidth = maxWidth
            displayHeight = maxWidth / imageRatio
        } else {
            displayHeight = maxHeight
            displayWidth = maxHeight * imageRatio
        }

        Box(
            modifier = Modifier
                .size(displayWidth, displayHeight)
                .align(Alignment.Center),
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )

            val frameLeft = displayWidth * crop.left
            val frameTop = displayHeight * crop.top
            val frameWidth = displayWidth * crop.width
            val frameHeight = displayHeight * crop.height

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(frameTop)
                    .background(Color.Black.copy(alpha = 0.45f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(displayHeight - frameTop - frameHeight)
                    .offset(y = frameTop + frameHeight)
                    .background(Color.Black.copy(alpha = 0.45f)),
            )
            Box(
                modifier = Modifier
                    .width(frameLeft)
                    .height(frameHeight)
                    .offset(y = frameTop)
                    .background(Color.Black.copy(alpha = 0.45f)),
            )
            Box(
                modifier = Modifier
                    .width(displayWidth - frameLeft - frameWidth)
                    .height(frameHeight)
                    .offset(x = frameLeft + frameWidth, y = frameTop)
                    .background(Color.Black.copy(alpha = 0.45f)),
            )

            Box(
                modifier = Modifier
                    .offset(x = frameLeft, y = frameTop)
                    .size(frameWidth, frameHeight)
                    .border(2.dp, Color.White, RoundedCornerShape(2.dp)),
            )

            CropHandle(
                displayWidth = displayWidth,
                displayHeight = displayHeight,
                offsetX = frameLeft,
                offsetY = frameTop,
                horizontal = -1f,
                vertical = -1f,
                onChange = onChange,
                crop = crop,
            )
            CropHandle(
                displayWidth = displayWidth,
                displayHeight = displayHeight,
                offsetX = frameLeft + frameWidth,
                offsetY = frameTop,
                horizontal = 1f,
                vertical = -1f,
                onChange = onChange,
                crop = crop,
            )
            CropHandle(
                displayWidth = displayWidth,
                displayHeight = displayHeight,
                offsetX = frameLeft,
                offsetY = frameTop + frameHeight,
                horizontal = -1f,
                vertical = 1f,
                onChange = onChange,
                crop = crop,
            )
            CropHandle(
                displayWidth = displayWidth,
                displayHeight = displayHeight,
                offsetX = frameLeft + frameWidth,
                offsetY = frameTop + frameHeight,
                horizontal = 1f,
                vertical = 1f,
                onChange = onChange,
                crop = crop,
            )
        }
    }
}

@Composable
private fun CropHandle(
    displayWidth: Dp,
    displayHeight: Dp,
    offsetX: Dp,
    offsetY: Dp,
    horizontal: Float,
    vertical: Float,
    crop: CropRect,
    onChange: (CropRect) -> Unit,
) {
    val density = LocalDensity.current
    val widthPx = with(density) { displayWidth.toPx() }.coerceAtLeast(1f)
    val heightPx = with(density) { displayHeight.toPx() }.coerceAtLeast(1f)

    Box(
        modifier = Modifier
            .offset(x = offsetX - 12.dp, y = offsetY - 12.dp)
            .size(24.dp)
            .pointerInput(widthPx, heightPx, horizontal, vertical) {
                detectDragGestures { change, drag ->
                    change.consume()
                    val dx = drag.x / widthPx
                    val dy = drag.y / heightPx
                    val left = if (horizontal < 0) (crop.left + dx).coerceIn(0f, crop.right - MinCropSize) else crop.left
                    val right = if (horizontal > 0) (crop.right + dx).coerceIn(crop.left + MinCropSize, 1f) else crop.right
                    val top = if (vertical < 0) (crop.top + dy).coerceIn(0f, crop.bottom - MinCropSize) else crop.top
                    val bottom = if (vertical > 0) (crop.bottom + dy).coerceIn(crop.top + MinCropSize, 1f) else crop.bottom
                    onChange(CropRect(left, top, right, bottom))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

private fun decodeBitmap(context: android.content.Context, uri: String): Bitmap? = runCatching {
    val source = ImageDecoder.createSource(context.contentResolver, Uri.parse(uri))
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val maxDimension = maxOf(info.size.width, info.size.height)
        if (maxDimension > MaxPreviewDimension) {
            val scale = MaxPreviewDimension.toFloat() / maxDimension
            decoder.setTargetSize(
                (info.size.width * scale).roundToInt().coerceAtLeast(1),
                (info.size.height * scale).roundToInt().coerceAtLeast(1),
            )
        }
    }
}.getOrNull()

private fun Bitmap.rotated(degrees: Int): Bitmap {
    val normalized = ((degrees % 360) + 360) % 360
    if (normalized == 0) return this
    val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
    return runCatching {
        Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
    }.getOrDefault(this)
}

private fun Bitmap.cropped(crop: CropRect): Bitmap? {
    val x = (crop.left * width).roundToInt().coerceIn(0, width - 1)
    val y = (crop.top * height).roundToInt().coerceIn(0, height - 1)
    val w = (crop.width * width).roundToInt().coerceIn(1, width - x)
    val h = (crop.height * height).roundToInt().coerceIn(1, height - y)
    return runCatching { Bitmap.createBitmap(this, x, y, w, h) }.getOrNull()
}

private fun android.content.Context.saveToCache(bitmap: Bitmap): File? = runCatching {
    val file = File(cacheDir, "attachment-${System.currentTimeMillis()}.png")
    ByteArrayOutputStream().use { stream ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        file.writeBytes(stream.toByteArray())
    }
    file
}.getOrNull()

private const val MaxPreviewDimension = 1600
private const val MinCropSize = 0.12f
