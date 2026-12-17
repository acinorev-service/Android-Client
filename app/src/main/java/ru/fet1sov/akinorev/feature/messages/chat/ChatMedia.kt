package ru.fet1sov.akinorev.feature.messages.chat

import android.content.Context
import android.media.MediaPlayer
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import java.io.File

@Stable
class ChatAudioPlayer(private val context: Context) {
    var state by mutableStateOf<AudioPlaybackUi?>(null)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: MediaPlayer? = null
    private var progressJob: Job? = null
    private var activeKey: String = ""
    private var activeDurationSeconds: Float = 0f

    fun toggle(
        messageId: String,
        attachment: ChatAttachmentUi,
        loader: suspend () -> ByteArray?,
    ) {
        val key = "$messageId:${attachment.index}"
        if (key == activeKey) {
            val currentPlayer = player ?: return
            val currentState = state ?: return
            if (currentState.isLoading) return
            if (currentState.isPlaying) {
                runCatching { currentPlayer.pause() }
                progressJob?.cancel()
                state = currentState.copy(isPlaying = false)
            } else {
                runCatching { currentPlayer.start() }
                state = currentState.copy(isPlaying = true)
                startProgress(messageId, attachment)
            }
            return
        }
        releasePlayer()
        activeKey = key
        val fallbackDuration = attachment.durationMs / 1000f
        state = AudioPlaybackUi(
            key = key,
            isPlaying = false,
            isLoading = true,
            progress = 0f,
            currentSeconds = 0f,
            durationSeconds = fallbackDuration,
        )
        scope.launch {
            val bytes = runCatching { withContext(Dispatchers.IO) { loader() } }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                if (activeKey == key) {
                    state = null
                    activeKey = ""
                }
                return@launch
            }
            val file = withContext(Dispatchers.IO) {
                val extension = when {
                    attachment.mime.contains("mp4") || attachment.mime.contains("m4a") -> "m4a"
                    attachment.mime.contains("ogg") || attachment.mime.contains("opus") -> "ogg"
                    attachment.mime.contains("webm") -> "webm"
                    attachment.mime.contains("wav") -> "wav"
                    attachment.mime.contains("mpeg") || attachment.mime.contains("mp3") -> "mp3"
                    else -> "bin"
                }
                File(context.cacheDir, "chat_audio_${key.hashCode()}.$extension").apply { writeBytes(bytes) }
            }
            if (activeKey != key) return@launch
            val mediaPlayer = MediaPlayer()
            try {
                mediaPlayer.setDataSource(file.absolutePath)
                mediaPlayer.prepare()
                mediaPlayer.setOnCompletionListener {
                    progressJob?.cancel()
                    state = state?.copy(isPlaying = false, progress = 0f, currentSeconds = 0f)
                    runCatching { seekTo(0) }
                }
                mediaPlayer.setOnErrorListener { _, _, _ ->
                    progressJob?.cancel()
                    state = state?.copy(isPlaying = false, isLoading = false)
                    true
                }
                mediaPlayer.start()
            } catch (_: Throwable) {
                runCatching { mediaPlayer.release() }
                if (activeKey == key) {
                    state = null
                    activeKey = ""
                }
                return@launch
            }
            player = mediaPlayer
            activeDurationSeconds = when {
                mediaPlayer.duration > 0 -> mediaPlayer.duration / 1000f
                fallbackDuration > 0f -> fallbackDuration
                else -> 1f
            }
            state = AudioPlaybackUi(
                key = key,
                isPlaying = true,
                isLoading = false,
                progress = 0f,
                currentSeconds = 0f,
                durationSeconds = activeDurationSeconds,
            )
            startProgress(messageId, attachment)
        }
    }

    fun seek(
        messageId: String,
        attachment: ChatAttachmentUi,
        fraction: Float,
    ) {
        val key = "$messageId:${attachment.index}"
        if (key != activeKey) {
            val currentPlayer = player ?: return
            val duration = currentPlayer.duration.coerceAtLeast(1)
            runCatching { currentPlayer.seekTo((duration * fraction.coerceIn(0f, 1f)).toInt()) }
            state = state?.copy(progress = fraction.coerceIn(0f, 1f))
            return
        }
        val currentPlayer = player ?: return
        val duration = activeDurationSeconds.coerceAtLeast(0.1f)
        val target = (duration * fraction.coerceIn(0f, 1f) * 1000f).toInt()
        runCatching { currentPlayer.seekTo(target) }
        state = state?.copy(
            progress = fraction.coerceIn(0f, 1f),
            currentSeconds = duration * fraction.coerceIn(0f, 1f),
        )
    }

    private fun startProgress(messageId: String, attachment: ChatAttachmentUi) {
        progressJob?.cancel()
        val key = "$messageId:${attachment.index}"
        progressJob = scope.launch {
            while (activeKey == key) {
                val currentPlayer = player ?: break
                val playing = runCatching { currentPlayer.isPlaying }.getOrDefault(false)
                val durationSeconds = when {
                    activeDurationSeconds > 0f -> activeDurationSeconds
                    currentPlayer.duration > 0 -> currentPlayer.duration / 1000f
                    else -> 1f
                }
                val positionMs = runCatching { currentPlayer.currentPosition }.getOrDefault(0)
                val currentSeconds = positionMs / 1000f
                state = state?.copy(
                    isPlaying = playing,
                    progress = (currentSeconds / durationSeconds).coerceIn(0f, 1f),
                    currentSeconds = currentSeconds,
                    durationSeconds = durationSeconds,
                )
                if (!playing) break
                delay(200)
            }
        }
    }

    private fun seekTo(positionMs: Int) {
        runCatching { player?.seekTo(positionMs) }
    }

    fun stop() {
        releasePlayer()
        state = null
        activeKey = ""
    }

    private fun releasePlayer() {
        progressJob?.cancel()
        progressJob = null
        val current = player
        player = null
        if (current != null) {
            runCatching { current.stop() }
            runCatching { current.release() }
        }
    }

    fun release() {
        stop()
        scope.cancel()
    }
}

@Composable
fun rememberChatAudioPlayer(): ChatAudioPlayer {
    val context = LocalContext.current
    val player = remember { ChatAudioPlayer(context.applicationContext) }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    return player
}

@Composable
fun VideoAttachmentDialog(
    messageId: String,
    attachment: ChatAttachmentUi,
    loader: suspend () -> ByteArray?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var filePath by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(messageId, attachment.index) {
        val bytes = withContext(Dispatchers.IO) { loader() }
        if (bytes == null || bytes.isEmpty()) {
            failed = true
            return@LaunchedEffect
        }
        val extension = when {
            attachment.mime.contains("webm") -> "webm"
            attachment.mime.contains("quicktime") || attachment.mime.contains("mov") -> "mov"
            attachment.mime.contains("matroska") || attachment.mime.contains("mkv") -> "mkv"
            else -> "mp4"
        }
        filePath = withContext(Dispatchers.IO) {
            File(context.cacheDir, "chat_video_${messageId.hashCode()}_${attachment.index}.$extension")
                .apply { writeBytes(bytes) }
                .absolutePath
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .systemBarsPadding(),
        ) {
            when {
                failed -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White,
                )

                filePath == null -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White,
                )

                else -> AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
                            setVideoPath(filePath)
                            setOnPreparedListener { mp ->
                                mp.isLooping = false
                                start()
                            }
                        }
                    },
                    update = { view ->
                        val path = filePath
                        if (path != null && !view.isPlaying && view.duration <= 0) {
                            runCatching {
                                view.setVideoPath(path)
                                view.start()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(kind = AppIconKind.Cross, tint = Color.White, size = 16.dp)
            }
        }
    }
}
