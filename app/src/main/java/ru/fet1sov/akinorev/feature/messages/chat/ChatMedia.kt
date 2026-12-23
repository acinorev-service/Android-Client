package ru.fet1sov.akinorev.feature.messages.chat

import android.content.Context
import android.media.MediaPlayer
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.components.MediaLightboxScaffold
import ru.fet1sov.akinorev.ui.components.rememberMediaDownload
import ru.fet1sov.akinorev.ui.components.saveMediaToDownloads
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import java.io.File
import java.util.Locale

internal val AudioPlaybackSpeeds = listOf(1f, 1.5f, 2f)

data class ChatAudioTrack(
    val messageId: String,
    val attachment: ChatAttachmentUi,
)

internal fun formatPlaybackSpeed(speed: Float): String {
    val label = if (speed == speed.toInt().toFloat()) {
        speed.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", speed)
    }
    return "${label}×"
}

internal fun nextPlaybackSpeed(current: Float): Float {
    val index = AudioPlaybackSpeeds.indexOf(current).let { if (it >= 0) it else 0 }
    return AudioPlaybackSpeeds[(index + 1) % AudioPlaybackSpeeds.size]
}

@Stable
class ChatAudioPlayer(private val context: Context) {
    var state by mutableStateOf<AudioPlaybackUi?>(null)
        private set

    var activeTrack by mutableStateOf<ChatAudioTrack?>(null)
        private set

    var playbackSpeed by mutableFloatStateOf(AudioPlaybackSpeeds.first())
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: MediaPlayer? = null
    private var progressJob: Job? = null
    private var loadJob: Job? = null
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
                applySpeed(currentPlayer)
                state = currentState.copy(isPlaying = true)
                startProgress(key)
            }
            return
        }
        play(messageId, attachment, loader)
    }

    fun play(
        messageId: String,
        attachment: ChatAttachmentUi,
        loader: suspend () -> ByteArray?,
    ) {
        val key = "$messageId:${attachment.index}"
        if (key == activeKey) {
            val currentPlayer = player
            val currentState = state
            if (currentPlayer != null && currentState != null && !currentState.isLoading && !currentState.isPlaying) {
                runCatching { currentPlayer.start() }
                applySpeed(currentPlayer)
                state = currentState.copy(isPlaying = true)
                startProgress(key)
            }
            return
        }
        releasePlayer()
        activeKey = key
        activeTrack = ChatAudioTrack(
            messageId = messageId,
            attachment = attachment,
        )
        val fallbackDuration = attachment.durationMs / 1000f
        state = AudioPlaybackUi(
            key = key,
            isPlaying = false,
            isLoading = true,
            progress = 0f,
            currentSeconds = 0f,
            durationSeconds = fallbackDuration,
            speed = playbackSpeed,
        )
        loadJob = scope.launch {
            val bytes = runCatching { withContext(Dispatchers.IO) { loader() } }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                if (activeKey == key) {
                    state = null
                    activeTrack = null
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
                    state = state?.copy(
                        isPlaying = false,
                        progress = 0f,
                        currentSeconds = 0f,
                    )
                    runCatching { seekTo(0) }
                }
                mediaPlayer.setOnErrorListener { _, _, _ ->
                    progressJob?.cancel()
                    state = state?.copy(isPlaying = false, isLoading = false)
                    true
                }
                mediaPlayer.start()
                applySpeed(mediaPlayer)
            } catch (_: Throwable) {
                runCatching { mediaPlayer.release() }
                if (activeKey == key) {
                    state = null
                    activeTrack = null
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
                speed = playbackSpeed,
            )
            startProgress(key)
        }
    }

    fun pause() {
        val currentPlayer = player ?: return
        runCatching { currentPlayer.pause() }
        progressJob?.cancel()
        state = state?.copy(isPlaying = false)
    }

    fun resume() {
        val currentPlayer = player ?: return
        val currentState = state ?: return
        if (currentState.isLoading) return
        runCatching { currentPlayer.start() }
        applySpeed(currentPlayer)
        state = currentState.copy(isPlaying = true)
        startProgress(currentState.key)
    }

    fun seekBy(seconds: Float) {
        val currentPlayer = player ?: return
        val durationMs = (activeDurationSeconds * 1000f).toInt().coerceAtLeast(1)
        val currentMs = runCatching { currentPlayer.currentPosition }.getOrDefault(0)
        val targetMs = (currentMs + seconds * 1000f).toInt().coerceIn(0, durationMs)
        runCatching { currentPlayer.seekTo(targetMs) }
        state = state?.copy(
            progress = if (durationMs > 0) targetMs.toFloat() / durationMs else 0f,
            currentSeconds = targetMs / 1000f,
        )
    }

    fun cycleSpeed() {
        setSpeed(nextPlaybackSpeed(playbackSpeed))
    }

    fun setSpeed(speed: Float) {
        val clamped = AudioPlaybackSpeeds.minByOrNull { kotlin.math.abs(it - speed) }
            ?: AudioPlaybackSpeeds.first()
        val wasPlaying = state?.isPlaying == true
        playbackSpeed = clamped
        player?.let { applySpeed(it, wasPlaying) }
        state = state?.copy(speed = clamped)
        if (wasPlaying) startProgress(activeKey)
    }

    fun seek(
        messageId: String,
        attachment: ChatAttachmentUi,
        fraction: Float,
    ) {
        val key = "$messageId:${attachment.index}"
        if (key != activeKey) return
        val currentPlayer = player ?: return
        val duration = activeDurationSeconds.coerceAtLeast(0.1f)
        val target = (duration * fraction.coerceIn(0f, 1f) * 1000f).toInt()
        runCatching { currentPlayer.seekTo(target) }
        state = state?.copy(
            progress = fraction.coerceIn(0f, 1f),
            currentSeconds = duration * fraction.coerceIn(0f, 1f),
        )
    }

    private fun applySpeed(mediaPlayer: MediaPlayer, shouldPlay: Boolean = true) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            runCatching {
                val position = runCatching { mediaPlayer.currentPosition }.getOrDefault(0)
                mediaPlayer.setPlaybackParams(
                    android.media.PlaybackParams().setSpeed(playbackSpeed),
                )
                if (position > 0) {
                    runCatching { mediaPlayer.seekTo(position) }
                }
                if (shouldPlay) {
                    runCatching { mediaPlayer.start() }
                } else {
                    runCatching { mediaPlayer.pause() }
                }
            }
        }
    }

    private fun startProgress(key: String) {
        progressJob?.cancel()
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
                    speed = playbackSpeed,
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
        loadJob?.cancel()
        loadJob = null
        releasePlayer()
        state = null
        activeTrack = null
        activeKey = ""
        activeDurationSeconds = 0f
    }

    private fun releasePlayer() {
        loadJob?.cancel()
        loadJob = null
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
fun VideoLightbox(
    messageId: String,
    attachment: ChatAttachmentUi,
    loader: suspend () -> ByteArray?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val extension = remember(attachment.mime) {
        when {
            attachment.mime.contains("webm") -> "webm"
            attachment.mime.contains("quicktime") || attachment.mime.contains("mov") -> "mov"
            attachment.mime.contains("matroska") || attachment.mime.contains("mkv") -> "mkv"
            else -> "mp4"
        }
    }
    var filePath by remember(messageId, attachment.index) { mutableStateOf<String?>(null) }
    var failed by remember(messageId, attachment.index) { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var prepared by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember(messageId, attachment.index) {
        mutableLongStateOf(attachment.durationMs.coerceAtLeast(0L))
    }
    var positionMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }

    val videoTitle = attachment.name.ifBlank {
        stringResource(R.string.messages_video_attachment)
    }
    val download = rememberMediaDownload {
        val bytes = withContext(Dispatchers.IO) {
            runCatching { loader() }.getOrNull()
        }
        if (bytes == null || bytes.isEmpty()) {
            false
        } else {
            saveMediaToDownloads(
                context = context,
                bytes = bytes,
                fileName = attachment.name.ifBlank {
                    "video_${System.currentTimeMillis()}.$extension"
                },
                mimeType = attachment.mime.ifBlank { "video/$extension" },
            )
        }
    }

    LaunchedEffect(messageId, attachment.index) {
        val bytes = withContext(Dispatchers.IO) {
            runCatching { loader() }.getOrNull()
        }
        if (bytes == null || bytes.isEmpty()) {
            failed = true
            return@LaunchedEffect
        }
        val path = withContext(Dispatchers.IO) {
            runCatching {
                File(context.cacheDir, "chat_video_${messageId.hashCode()}_${attachment.index}.$extension")
                    .apply { writeBytes(bytes) }
                    .absolutePath
            }.getOrNull()
        }
        if (path == null) {
            failed = true
        } else {
            filePath = path
        }
    }

    val videoView = remember(messageId, attachment.index) {
        VideoView(context).apply {
            setOnPreparedListener { media ->
                prepared = true
                durationMs = resolveVideoDurationMs(media.duration, attachment.durationMs)
                media.isLooping = false
                runCatching { start() }
                isPlaying = true
            }
            setOnCompletionListener {
                val finalDuration = resolveVideoDurationMs(duration, durationMs)
                if (finalDuration > 0L) durationMs = finalDuration
                positionMs = durationMs
                isPlaying = false
                controlsVisible = true
            }
            setOnErrorListener { _, _, _ ->
                failed = true
                prepared = false
                isPlaying = false
                true
            }
        }
    }

    DisposableEffect(videoView) {
        onDispose {
            runCatching { videoView.stopPlayback() }
        }
    }

    LaunchedEffect(videoView, filePath) {
        val path = filePath ?: return@LaunchedEffect
        runCatching {
            videoView.setVideoPath(path)
            videoView.requestFocus()
        }
    }

    LaunchedEffect(prepared, isPlaying) {
        while (prepared && isPlaying) {
            if (!isSeeking) {
                val current = runCatching { videoView.currentPosition }.getOrDefault(0)
                positionMs = current.toLong()
            }
            val duration = runCatching { videoView.duration }.getOrDefault(0)
            if (duration > 0) {
                durationMs = resolveVideoDurationMs(duration, durationMs)
            }
            val playing = runCatching { videoView.isPlaying }.getOrDefault(false)
            if (!playing) {
                isPlaying = false
                break
            }
            delay(250)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, prepared, isSeeking) {
        if (controlsVisible && isPlaying && prepared && !isSeeking) {
            delay(3000)
            if (isPlaying && !isSeeking) controlsVisible = false
        }
    }

    val togglePlayback: () -> Unit = {
        if (runCatching { videoView.isPlaying }.getOrDefault(false)) {
            runCatching { videoView.pause() }
            isPlaying = false
            controlsVisible = true
        } else if (prepared) {
            if (durationMs > 0 && positionMs >= durationMs - 100) {
                runCatching { videoView.seekTo(0) }
                positionMs = 0L
            }
            runCatching { videoView.start() }
            isPlaying = true
        }
    }

    MediaLightboxScaffold(
        onDismiss = onDismiss,
        title = videoTitle,
        controlsVisible = controlsVisible,
        onDownload = download.onDownload,
        downloading = download.isSaving,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            when {
                failed -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.messages_video_play_failed),
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 14.sp,
                    )
                }

                filePath == null -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )

                else -> AndroidView(
                    factory = { videoView },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (!failed && filePath != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { controlsVisible = !controlsVisible },
                )
            }

            if (prepared && (controlsVisible || !isPlaying)) {
                Surface(
                    onClick = togglePlayback,
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.5f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(64.dp),
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(
                            kind = if (isPlaying) AppIconKind.Pause else AppIconKind.Play,
                            tint = Color.White,
                            contentDescription = stringResource(
                                if (isPlaying) R.string.messages_pause_audio else R.string.messages_play_audio,
                            ),
                            size = 30.dp,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = controlsVisible && prepared,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.78f),
                                ),
                            ),
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            onClick = togglePlayback,
                            shape = CircleShape,
                            color = Color.Transparent,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppIcon(
                                    kind = if (isPlaying) AppIconKind.Pause else AppIconKind.Play,
                                    tint = Color.White,
                                    size = 20.dp,
                                )
                            }
                        }
                        Text(
                            text = formatVideoDuration(positionMs),
                            color = Color.White,
                            fontSize = 12.sp,
                        )
                        Slider(
                            value = positionMs.toFloat()
                                .coerceIn(0f, maxOf(durationMs, 1L).toFloat()),
                            onValueChange = { value ->
                                isSeeking = true
                                positionMs = value.toLong()
                            },
                            onValueChangeFinished = {
                                runCatching { videoView.seekTo(positionMs.toInt()) }
                                isSeeking = false
                                controlsVisible = true
                            },
                            valueRange = 0f..maxOf(durationMs, 1L).toFloat(),
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                            ),
                        )
                        Text(
                            text = formatVideoDuration(durationMs),
                            color = Color.White,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

internal fun resolveVideoDurationMs(playerDurationMs: Int, attachmentDurationMs: Long): Long {
    val player = playerDurationMs.toLong().takeIf { it > 0L }
    val fallback = attachmentDurationMs.takeIf { it > 0L }
    return player ?: fallback ?: 0L
}

internal fun formatVideoDuration(millis: Long): String {
    if (millis <= 0L) return "0:00"
    val totalSeconds = millis / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
