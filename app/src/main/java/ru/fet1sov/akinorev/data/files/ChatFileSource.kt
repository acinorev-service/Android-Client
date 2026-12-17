package ru.fet1sov.akinorev.data.files

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.fet1sov.akinorev.model.AttachmentKind
import ru.fet1sov.akinorev.model.attachmentKind
import java.io.ByteArrayOutputStream
import java.io.InputStream

data class ChatPickedFile(
    val name: String,
    val mime: String,
    val bytes: ByteArray,
    val durationMs: Long = 0,
)

sealed interface ChatFileResult {
    data class Ready(val file: ChatPickedFile) : ChatFileResult

    data class TooLarge(val limitBytes: Long) : ChatFileResult

    data object Unsupported : ChatFileResult

    data object Unreadable : ChatFileResult
}

interface ChatFileSource {
    suspend fun read(uri: String): ChatFileResult
}

class ContentResolverChatFileSource(
    context: Context,
    private val maxImageBytes: Long = ChatMaxImageBytes,
) : ChatFileSource {
    private val appContext = context.applicationContext
    private val resolver: ContentResolver = appContext.contentResolver

    override suspend fun read(uri: String): ChatFileResult = withContext(Dispatchers.IO) {
        if (uri.isBlank()) return@withContext ChatFileResult.Unreadable
        val parsed = runCatching { uri.toUri() }.getOrNull() ?: return@withContext ChatFileResult.Unreadable
        val declaredMime = runCatching { resolver.getType(parsed) }.getOrNull().orEmpty().lowercase()
        val displayName = queryDisplayName(parsed) ?: parsed.lastPathSegment.orEmpty()
        val mime = resolveMime(declaredMime, displayName) ?: return@withContext ChatFileResult.Unsupported
        val kind = attachmentKind(mime)
        val limit = limitFor(kind, maxImageBytes)
        val bytes = runCatching {
            resolver.openInputStream(parsed)?.use { it.readBytesCapped(limit) }
        }.getOrNull()
        if (bytes == null) {
            val size = querySize(parsed)
            return@withContext if (size != null && size > limit) {
                ChatFileResult.TooLarge(limit)
            } else {
                ChatFileResult.Unreadable
            }
        }
        if (bytes.isEmpty()) return@withContext ChatFileResult.Unreadable
        val name = displayName.ifBlank {
            val ext = extensionForMime(mime)
            if (kind == AttachmentKind.Image) "image.$ext" else if (ext.isBlank()) "file" else "file.$ext"
        }
        val duration = if (kind == AttachmentKind.Audio || kind == AttachmentKind.Video) {
            probeDuration(parsed)
        } else {
            0L
        }
        ChatFileResult.Ready(
            ChatPickedFile(
                name = name.take(160),
                mime = mime,
                bytes = bytes,
                durationMs = duration,
            ),
        )
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index < 0) null else cursor.getString(index)
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun querySize(uri: Uri): Long? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index < 0 || cursor.isNull(index)) null else cursor.getLong(index)
        }
    }.getOrNull()

    private fun probeDuration(uri: Uri): Long = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(appContext, uri)
            val raw = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            raw?.toLongOrNull()?.coerceAtLeast(0) ?: 0L
        } finally {
            retriever.release()
        }
    }.getOrDefault(0L)

    private companion object {
        fun limitFor(kind: AttachmentKind, ChatMaxImageBytes: Long): Long = when (kind) {
            AttachmentKind.Image -> minOf(ChatMaxImageBytes, ChatMaxImageBytes)
            AttachmentKind.Audio -> ChatMaxAudioBytes
            AttachmentKind.Video -> ChatMaxVideoBytes
            AttachmentKind.Document -> ChatMaxDocumentBytes
        }

        fun resolveMime(declared: String, name: String): String? {
            if (declared == "image/jpeg" || declared == "image/png" ||
                declared == "image/webp" || declared == "image/gif"
            ) {
                return declared
            }
            if (declared.startsWith("image/")) return null
            val extension = name.substringAfterLast('.', "").lowercase()
            val byExt = ExtMime[extension]
            if (declared.isNotBlank() && declared != "application/octet-stream" &&
                (declared.startsWith("audio/") || declared.startsWith("video/") || byExt != null)
            ) {
                return declared
            }
            return byExt
        }

        fun extensionForMime(mime: String): String = ExtMime.entries.firstOrNull { it.value == mime }?.key.orEmpty()

        val ExtMime = mapOf(
            "jpg" to "image/jpeg",
            "jpeg" to "image/jpeg",
            "png" to "image/png",
            "webp" to "image/webp",
            "gif" to "image/gif",
            "mp3" to "audio/mpeg",
            "wav" to "audio/wav",
            "ogg" to "audio/ogg",
            "oga" to "audio/ogg",
            "opus" to "audio/opus",
            "m4a" to "audio/mp4",
            "aac" to "audio/aac",
            "flac" to "audio/flac",
            "weba" to "audio/webm",
            "mp4" to "video/mp4",
            "webm" to "video/webm",
            "mov" to "video/quicktime",
            "m4v" to "video/x-m4v",
            "ogv" to "video/ogg",
            "mkv" to "video/x-matroska",
            "pdf" to "application/pdf",
            "txt" to "text/plain",
            "md" to "text/markdown",
            "csv" to "text/csv",
            "rtf" to "application/rtf",
            "doc" to "application/msword",
            "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "odt" to "application/vnd.oasis.opendocument.text",
            "xls" to "application/vnd.ms-excel",
            "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "ods" to "application/vnd.oasis.opendocument.spreadsheet",
            "ppt" to "application/vnd.ms-powerpoint",
            "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "odp" to "application/vnd.oasis.opendocument.presentation",
            "epub" to "application/epub+zip",
            "fb2" to "application/x-fictionbook+xml",
            "json" to "application/json",
            "log" to "text/plain",
            "yaml" to "application/x-yaml",
            "yml" to "application/x-yaml",
            "toml" to "application/toml",
            "ini" to "text/plain",
        )
    }
}

private fun InputStream.readBytesCapped(maxBytes: Long): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(BufferSize)
    var total = 0L
    while (true) {
        val read = read(buffer)
        if (read <= 0) break
        total += read
        if (total > maxBytes) return null
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

const val ChatMaxImageBytes = 5 * 1024 * 1024L
const val ChatMaxAudioBytes = 25 * 1024 * 1024L
const val ChatMaxVideoBytes = 80 * 1024 * 1024L
const val ChatMaxDocumentBytes = 25 * 1024 * 1024L
const val ChatMaxAttachments = 8
private const val BufferSize = 16 * 1024
