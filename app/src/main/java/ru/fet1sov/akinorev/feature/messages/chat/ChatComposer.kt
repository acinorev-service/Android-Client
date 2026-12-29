package ru.fet1sov.akinorev.feature.messages.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.AttachmentKind
import ru.fet1sov.akinorev.model.Emoji
import ru.fet1sov.akinorev.model.LinkPreview
import ru.fet1sov.akinorev.ui.components.EmojiRichText
import ru.fet1sov.akinorev.ui.components.LocalImage
import ru.fet1sov.akinorev.ui.components.RemoteImage
import ru.fet1sov.akinorev.ui.components.resolveMediaUrl
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun ChatComposer(
    state: ComposerUiState,
    palette: NavigationPalette,
    emojis: List<Emoji>,
    emojiUrls: Map<String, String>,
    isEmojiPickerOpen: Boolean,
    isWaitingAccept: Boolean,
    scheduleMode: Boolean = false,
    scheduledCount: Int = 0,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onRequestSchedule: () -> Unit,
    onViewScheduled: () -> Unit,
    onCancelEdit: () -> Unit,
    onCancelQuote: () -> Unit,
    onToggleEmojiPicker: () -> Unit,
    onCloseEmojiPicker: () -> Unit = onToggleEmojiPicker,
    onInsertEmoji: (String) -> Unit,
    onLoadMoreEmojis: () -> Unit,
    onAttachFiles: (List<String>) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onDisableLinkPreview: () -> Unit,
    onEnableLinkPreview: () -> Unit,
    onRecordingStarted: () -> Unit,
    onRecordingStopped: () -> Unit,
    onVoiceRecorded: (ByteArray, String, Long) -> Unit,
    onEditLast: (() -> Unit)? = null,
) {
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) onAttachFiles(uris.map { it.toString() })
        },
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.screen)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (state.isBlocked) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.subtleSurface)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppIcon(kind = AppIconKind.Block, tint = RejectTint, size = 18.dp)
                Text(
                    text = stringResource(
                        if (state.isBlockedByMe) R.string.messages_blocked_by_you else R.string.messages_blocked_by_peer,
                    ),
                    color = RejectTint,
                    fontSize = 14.sp,
                )
            }
            return@Column
        }

        if (isWaitingAccept) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.subtleSurface)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = stringResource(R.string.messages_waiting_accept),
                    color = palette.textMuted,
                    fontSize = 13.sp,
                )
            }
            return@Column
        }

        var shownQuote by remember { mutableStateOf<QuotePreview?>(null) }
        LaunchedEffect(state.quote) {
            if (state.quote != null) {
                shownQuote = QuotePreview(
                    author = state.quoteAuthor,
                    preview = state.quotePreview,
                    hasImage = state.quote.hasImage,
                )
            }
        }
        AnimatedVisibility(
            visible = state.quote != null,
            enter = fadeIn(tween(QuoteAnimationMillis)) +
                expandVertically(tween(QuoteAnimationMillis)) +
                slideInVertically(tween(QuoteAnimationMillis)) { -it / 3 },
            exit = fadeOut(tween(QuoteExitMillis)) + shrinkVertically(tween(QuoteExitMillis)),
        ) {
            shownQuote?.let { quote ->
                QuotePanel(
                    quote = quote,
                    palette = palette,
                    emojiUrls = emojiUrls,
                    onCancel = onCancelQuote,
                )
            }
        }

        if (state.editingMessageId != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.subtleSurface)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(kind = AppIconKind.Pencil, tint = palette.textPrimary, size = 14.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.messages_edit_placeholder),
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                AppIcon(
                    kind = AppIconKind.Cross,
                    tint = palette.textMuted,
                    size = 14.dp,
                    modifier = Modifier.clickable(onClick = onCancelEdit),
                )
            }
        }

        if (state.attachments.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.attachments.forEachIndexed { index, attachment ->
                    PendingAttachmentChip(
                        attachment = attachment,
                        index = index,
                        palette = palette,
                        onRemove = { onRemoveAttachment(attachment.id) },
                    )
                }
            }
        }

        val preview = state.linkPreview
        val hasLinkInText = state.text.contains("http://", ignoreCase = true) ||
            state.text.contains("https://", ignoreCase = true)
        if (preview != null) {
            ComposerLinkPreviewCard(
                preview = preview,
                palette = palette,
                onDisable = onDisableLinkPreview,
            )
        } else if (state.linkPreviewOff && hasLinkInText) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.subtleSurface)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.messages_link_preview_off),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                )
                Text(
                    text = stringResource(R.string.messages_link_preview_enable),
                    color = palette.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onEnableLinkPreview),
                )
            }
        }

        if (state.error != null) {
            Text(
                text = when (state.error) {
                    "file_too_large" -> stringResource(
                        R.string.messages_file_too_large,
                        stringResource(R.string.messages_max_file_size),
                    )

                    "send_failed" -> stringResource(R.string.messages_error_send_failed)
                    else -> stringResource(R.string.messages_error_generic)
                },
                color = RejectTint,
                fontSize = 12.sp,
            )
        }

        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        val density = LocalDensity.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val inputFocusRequester = remember { FocusRequester() }
        val currentEmojiPickerOpen by rememberUpdatedState(isEmojiPickerOpen)
        val dragLimitPx = with(density) { VoiceDragLimit.toPx() }
        val cancelThresholdPx = with(density) { VoiceCancelThreshold.toPx() }

        LaunchedEffect(isEmojiPickerOpen) {
            if (isEmojiPickerOpen) {
                runCatching { inputFocusRequester.requestFocus() }
                keyboardController?.hide()
                delay(EmojiKeyboardHideDelayMillis)
                if (currentEmojiPickerOpen) keyboardController?.hide()
            }
        }

        var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
        var voiceFile by remember { mutableStateOf<File?>(null) }
        var recording by remember { mutableStateOf(false) }
        var recordSeconds by remember { mutableFloatStateOf(0f) }
        var peaks by remember { mutableStateOf<List<Int>>(emptyList()) }
        var cancelReady by remember { mutableStateOf(false) }
        var dragX by remember { mutableFloatStateOf(0f) }
        var showHoldHint by remember { mutableStateOf(false) }
        var voiceError by remember { mutableStateOf<String?>(null) }
        var meterJob by remember { mutableStateOf<Job?>(null) }
        var recordStartedAt by remember { mutableLongStateOf(0L) }
        var sendMenuOpen by remember { mutableStateOf(false) }

        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (!granted) voiceError = "denied"
        }

        val currentOnVoiceRecorded by rememberUpdatedState(onVoiceRecorded)
        val currentOnRecordingStopped by rememberUpdatedState(onRecordingStopped)
        val currentOnScheduled by rememberUpdatedState(onRequestSchedule)
        val currentOnSend by rememberUpdatedState(onSend)
        val currentOnEditLast by rememberUpdatedState(onEditLast)

        fun finishRecording(cancel: Boolean) {
            if (!recording) return
            recording = false
            meterJob?.cancel()
            meterJob = null
            currentOnRecordingStopped()
            val active = recorder
            recorder = null
            if (active != null) {
                if (!cancel) runCatching { active.stop() }
                else runCatching { active.stop() }
                runCatching { active.release() }
            }
            val file = voiceFile
            voiceFile = null
            val duration = (System.currentTimeMillis() - recordStartedAt).coerceAtLeast(0L)
            if (!cancel && file != null && file.exists() && file.length() > 0) {
                val bytes = runCatching { file.readBytes() }.getOrNull()
                if (bytes != null && bytes.isNotEmpty()) {
                    currentOnVoiceRecorded(bytes, VoiceMimeType, duration)
                }
            }
            runCatching { file?.delete() }
            recording = false
            cancelReady = false
            dragX = 0f
            peaks = emptyList()
            recordSeconds = 0f
        }

        fun startRecording(): Boolean {
            if (recording) return false
            val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val active = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            val started = runCatching {
                active.setAudioSource(MediaRecorder.AudioSource.MIC)
                active.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                active.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                active.setAudioEncodingBitRate(96000)
                active.setAudioSamplingRate(44100)
                active.setOutputFile(file.absolutePath)
                active.prepare()
                active.start()
            }.isSuccess
            if (!started) {
                runCatching { active.release() }
                voiceError = "failed"
                return false
            }
            voiceError = null
            recorder = active
            voiceFile = file
            recording = true
            recordSeconds = 0f
            peaks = emptyList()
            cancelReady = false
            dragX = 0f
            recordStartedAt = System.currentTimeMillis()
            onRecordingStarted()
            meterJob = scope.launch {
                while (recording) {
                    val amplitude = runCatching { active.maxAmplitude }.getOrDefault(0)
                    val level = (sqrt(amplitude / 32767f) * 1.6f).coerceIn(0f, 1f)
                    peaks = (peaks + max(6, (level * 100).roundToInt())).takeLast(44)
                    recordSeconds = (System.currentTimeMillis() - recordStartedAt) / 1000f
                    if (recordSeconds >= MaxVoiceSeconds) {
                        finishRecording(false)
                        break
                    }
                    delay(VoiceSampleMillis)
                }
            }
            return true
        }

        DisposableEffect(Unit) {
            onDispose {
                meterJob?.cancel()
                if (recording) {
                    runCatching { recorder?.stop() }
                    currentOnRecordingStopped()
                }
                runCatching { recorder?.release() }
                runCatching { voiceFile?.delete() }
            }
        }

        val isEditing = state.editingMessageId != null
        val hasContent = state.text.isNotBlank() || state.attachments.isNotEmpty() || state.quote != null
        val canVoice = !isEditing && !hasContent && !state.isSending && !scheduleMode
        val primaryAction = when {
            isEditing -> PrimaryAction.Send
            canVoice -> PrimaryAction.Voice
            else -> PrimaryAction.Send
        }
        val primaryEnabled = when (primaryAction) {
            PrimaryAction.Voice -> !state.isSending
            PrimaryAction.Send -> if (isEditing) state.text.isNotBlank() && !state.isSending
            else if (scheduleMode) hasContent && !state.isSending
            else state.canSend && !state.isSending
        }
        val canEditLast = primaryAction == PrimaryAction.Voice &&
            !isEditing &&
            state.quote == null &&
            state.attachments.isEmpty() &&
            !scheduleMode &&
            currentOnEditLast != null
        val keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            autoCorrectEnabled = true,
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Send,
        )
        val keyboardActions = KeyboardActions(
            onSend = {
                if (primaryEnabled && primaryAction == PrimaryAction.Send) {
                    if (scheduleMode) currentOnScheduled() else currentOnSend()
                }
            },
        )
        val composerKeyModifier = Modifier.onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (event.key) {
                Key.Enter, Key.NumPadEnter -> {
                    if (event.isShiftPressed) {
                        false
                    } else {
                        if (primaryEnabled && primaryAction == PrimaryAction.Send) {
                            if (scheduleMode) currentOnScheduled() else currentOnSend()
                        }
                        true
                    }
                }

                Key.Escape -> when {
                    isEditing -> {
                        onCancelEdit()
                        true
                    }

                    state.quote != null -> {
                        onCancelQuote()
                        true
                    }

                    else -> false
                }

                Key.DirectionUp -> {
                    if (
                        !event.isShiftPressed &&
                        !event.isCtrlPressed &&
                        !event.isAltPressed &&
                        canEditLast
                    ) {
                        currentOnEditLast?.invoke()
                        true
                    } else {
                        false
                    }
                }

                else -> false
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!recording) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(ComposerButtonGap),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    EmojiToggleButton(
                        isEmojiPickerOpen = isEmojiPickerOpen,
                        palette = palette,
                        enabled = !state.isSending,
                        onClick = {
                            if (isEmojiPickerOpen) {
                                onCloseEmojiPicker()
                                runCatching { inputFocusRequester.requestFocus() }
                                keyboardController?.show()
                            } else {
                                onToggleEmojiPicker()
                            }
                        },
                    )
                    if (!isEditing) {
                        RoundIconButton(
                            kind = AppIconKind.Plus,
                            palette = palette,
                            enabled = !state.isSending,
                            onClick = { filePicker.launch(arrayOf("*/*")) },
                        )
                    }
                }
                Spacer(modifier = Modifier.width(ComposerButtonGap))
            }

            if (recording) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.subtleSurface)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RecordingDot(palette = palette)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (cancelReady) {
                                stringResource(R.string.messages_voice_cancel_hint)
                            } else {
                                stringResource(R.string.messages_voice_recording)
                            },
                            color = if (cancelReady) RejectTint else palette.textPrimary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = formatTimer(recordSeconds),
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    MiniWave(peaks = peaks, color = if (cancelReady) RejectTint else VoiceAccent)
                }
            } else {
                EmojiInputField(
                    text = state.text,
                    emojiUrls = emojiUrls,
                    textStyle = TextStyle(fontSize = 15.sp, color = palette.textPrimary),
                    containerColor = palette.subtleSurface,
                    cursorColor = palette.textPrimary,
                    placeholderColor = palette.textMuted,
                    placeholder = when {
                        isEditing -> stringResource(R.string.messages_edit_placeholder)
                        else -> stringResource(R.string.messages_placeholder)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .then(composerKeyModifier),
                    minHeight = if (isEditing) ComposerButtonSize else ComposerButtonSize * 2 + ComposerButtonGap,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    focusRequester = inputFocusRequester,
                    onFieldTap = {
                        if (isEmojiPickerOpen) onCloseEmojiPicker()
                    },
                    onTextChange = onTextChange,
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Box {
                val voiceScale by animateFloatAsState(
                    targetValue = if (recording) {
                        (0.88f + (peaks.lastOrNull() ?: 20) / 100f * 0.22f).coerceAtMost(1.1f)
                    } else {
                        1f
                    },
                    animationSpec = tween(durationMillis = 100),
                    label = "voice-scale",
                )
                val primaryModifier = if (primaryAction == PrimaryAction.Voice) {
                    Modifier
                        .size(40.dp)
                        .graphicsLayer {
                            scaleX = voiceScale
                            scaleY = voiceScale
                        }
                        .clip(CircleShape)
                        .background(if (recording) RejectTint else palette.textPrimary)
                        .pointerInput(primaryAction) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                val hasPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO,
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!hasPermission) {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    return@awaitEachGesture
                                }
                                var pressed = true
                                var started = false
                                val holdJob = scope.launch {
                                    delay(VoiceHoldMillis)
                                    if (pressed && !recording) {
                                        started = startRecording()
                                        if (started) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    }
                                }
                                val startX = down.position.x
                                while (pressed) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.pressed) {
                                        if (recording) {
                                            val dx = (change.position.x - startX).coerceAtMost(0f)
                                                .coerceAtLeast(-dragLimitPx)
                                            dragX = dx
                                            cancelReady = dx <= -cancelThresholdPx
                                        }
                                        change.consume()
                                    } else {
                                        pressed = false
                                        holdJob.cancel()
                                        change.consume()
                                        if (recording) {
                                            finishRecording(cancelReady)
                                        } else {
                                            showHoldHint = true
                                            scope.launch {
                                                delay(VoiceHintMillis)
                                                showHoldHint = false
                                            }
                                        }
                                    }
                                }
                                if (!pressed) holdJob.cancel()
                            }
                        }
                } else {
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.textPrimary)
                        .combinedClickable(
                            enabled = primaryEnabled,
                            onClick = {
                                if (scheduleMode) currentOnScheduled() else onSend()
                            },
                            onLongClick = if (scheduleMode) {
                                null
                            } else {
                                {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    sendMenuOpen = true
                                }
                            },
                        )
                }

                Box(modifier = primaryModifier, contentAlignment = Alignment.Center) {
                    when {
                        recording -> AppIcon(
                            kind = if (cancelReady) AppIconKind.Cross else AppIconKind.Microphone,
                            tint = Color.White,
                            size = 18.dp,
                        )

                        isEditing -> AppIcon(
                            kind = AppIconKind.Pencil,
                            tint = palette.bar.copy(alpha = if (primaryEnabled) 1f else 0.55f),
                            size = 18.dp,
                        )

                        primaryAction == PrimaryAction.Voice -> AppIcon(
                            kind = AppIconKind.Microphone,
                            tint = palette.bar.copy(alpha = if (primaryEnabled) 1f else 0.55f),
                            size = 18.dp,
                        )

                        else -> AppIcon(
                            kind = AppIconKind.Send,
                            tint = palette.bar.copy(alpha = if (primaryEnabled) 1f else 0.55f),
                            size = 18.dp,
                        )
                    }
                }

                DropdownMenu(
                    expanded = sendMenuOpen,
                    onDismissRequest = { sendMenuOpen = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.messages_scheduled_schedule)) },
                        onClick = {
                            sendMenuOpen = false
                            currentOnScheduled()
                        },
                    )
                    if (scheduledCount > 0) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.messages_scheduled_view)) },
                            onClick = {
                                sendMenuOpen = false
                                onViewScheduled()
                            },
                        )
                    }
                }
            }
        }

        if (showHoldHint) {
            Text(
                text = stringResource(R.string.messages_voice_hold_hint),
                color = palette.textMuted,
                fontSize = 11.sp,
            )
        }
        voiceError?.let { error ->
            Text(
                text = stringResource(
                    when (error) {
                        "denied" -> R.string.messages_voice_denied
                        "failed" -> R.string.messages_voice_failed
                        else -> R.string.messages_voice_failed
                    },
                ),
                color = RejectTint,
                fontSize = 11.sp,
            )
        }

        if (isEmojiPickerOpen) {
            EmojiPanel(
                emojis = emojis,
                palette = palette,
                onPick = onInsertEmoji,
                onLoadMore = onLoadMoreEmojis,
            )
        }
    }
}

private enum class PrimaryAction {
    Voice,
    Send,
}

@Composable
private fun PendingAttachmentChip(
    attachment: PendingAttachmentUi,
    index: Int,
    palette: NavigationPalette,
    onRemove: () -> Unit,
) {
    Box(modifier = Modifier.size(width = 110.dp, height = 72.dp)) {
        when (attachment.kind) {
            AttachmentKind.Image -> {
                LocalImage(
                    uri = attachment.uri,
                    contentDescription = attachment.name,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop,
                )
            }

            else -> {
                Row(
                    modifier = Modifier
                        .size(width = 110.dp, height = 72.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.subtleSurface)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppIcon(
                        kind = when (attachment.kind) {
                            AttachmentKind.Audio -> AppIconKind.Music
                            AttachmentKind.Video -> AppIconKind.Play
                            else -> AppIconKind.File
                        },
                        tint = palette.textPrimary,
                        size = 20.dp,
                    )
                    Text(
                        text = attachment.name,
                        color = palette.textPrimary,
                        fontSize = 10.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(20.dp)
                .clip(CircleShape)
                .background(palette.textPrimary)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(kind = AppIconKind.Cross, tint = palette.bar, size = 11.dp)
        }
        if (attachment.kind == AttachmentKind.Image) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .clip(RoundedCornerShape(topEnd = 8.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                Text(
                    text = (index + 1).toString(),
                    color = Color.White,
                    fontSize = 10.sp,
                )
            }
        }
    }
}

@Composable
private fun ComposerLinkPreviewCard(
    preview: LinkPreview,
    palette: NavigationPalette,
    onDisable: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.subtleSurface)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val cover = preview.coverUrl
        if (cover.isNotBlank()) {
            RemoteImage(
                url = resolveMediaUrl(cover),
                contentDescription = null,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp)),
                shape = RoundedCornerShape(8.dp),
                contentScale = ContentScale.Crop,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            if (preview.siteLabel.isNotBlank()) {
                Text(
                    text = preview.siteLabel.uppercase(),
                    color = palette.textMuted,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = preview.title.ifBlank { preview.url },
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AppIcon(
            kind = AppIconKind.Cross,
            tint = palette.textMuted,
            size = 14.dp,
            modifier = Modifier.clickable(onClick = onDisable),
        )
    }
}

@Composable
private fun RecordingDot(palette: NavigationPalette) {
    val transition = rememberInfiniteTransition(label = "recording-dot")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 700), RepeatMode.Reverse),
        label = "recording-dot-alpha",
    )
    Box(
        modifier = Modifier
            .size(9.dp)
            .clip(CircleShape)
            .background(RejectTint.copy(alpha = alpha)),
    )
}

@Composable
private fun MiniWave(peaks: List<Int>, color: Color) {
    Row(
        modifier = Modifier.widthIn(max = 64.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val bars = if (peaks.isEmpty()) List(8) { 20 } else peaks.takeLast(8)
        bars.forEach { peak ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .size(width = 3.dp, height = (4 + peak * 16 / 100).dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.8f)),
            )
        }
    }
}

private fun formatTimer(seconds: Float): String {
    val total = seconds.toInt().coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}

@Composable
private fun QuotePanel(
    quote: QuotePreview,
    palette: NavigationPalette,
    emojiUrls: Map<String, String>,
    onCancel: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.subtleSurface)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val author = quote.author.ifBlank { stringResource(R.string.messages_you) }
            Text(
                text = author,
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            EmojiRichText(
                text = quote.preview.ifBlank {
                    if (quote.hasImage) stringResource(R.string.messages_image_placeholder) else ""
                },
                emojiUrls = emojiUrls,
                style = TextStyle(
                    color = palette.textPrimary.copy(alpha = 0.8f),
                    fontSize = 13.sp,
                ),
                maxLines = 1,
                emojiSize = 15.sp,
            )
        }
        AppIcon(
            kind = AppIconKind.Cross,
            tint = palette.textPrimary,
            size = 14.dp,
            modifier = Modifier.clickable(onClick = onCancel),
        )
    }
}

@Composable
private fun EmojiPanel(
    emojis: List<Emoji>,
    palette: NavigationPalette,
    onPick: (String) -> Unit,
    onLoadMore: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.subtleSurface)
            .border(1.dp, palette.barBorder.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .padding(6.dp),
    ) {
        if (emojis.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = palette.textPrimary,
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 40.dp),
                modifier = Modifier.heightIn(max = 196.dp),
            ) {
                items(emojis, key = { it.id }) { emoji ->
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onPick(emoji.name) },
                        contentAlignment = Alignment.Center,
                    ) {
                        RemoteImage(
                            url = resolveMediaUrl(emoji.url),
                            contentDescription = emoji.name,
                            modifier = Modifier.size(28.dp),
                            shape = RoundedCornerShape(4.dp),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
                item {
                    LaunchedEffect(emojis.size) { onLoadMore() }
                    Box(modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = palette.textMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmojiToggleButton(
    isEmojiPickerOpen: Boolean,
    palette: NavigationPalette,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(ComposerButtonSize)
            .clip(CircleShape)
            .background(palette.subtleSurface)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = isEmojiPickerOpen,
            transitionSpec = {
                (
                    fadeIn(tween(EmojiToggleEnterMillis)) +
                        scaleIn(tween(EmojiToggleEnterMillis), initialScale = 0.6f)
                    ).togetherWith(
                        fadeOut(tween(EmojiToggleExitMillis)) +
                            scaleOut(tween(EmojiToggleExitMillis), targetScale = 0.6f),
                    )
            },
            label = "composer-emoji-toggle",
        ) { pickerOpen ->
            AppIcon(
                kind = if (pickerOpen) AppIconKind.Keyboard else AppIconKind.Emojis,
                tint = if (enabled) palette.textPrimary else palette.textMuted.copy(alpha = 0.5f),
                size = 18.dp,
            )
        }
    }
}

@Composable
private fun RoundIconButton(
    kind: AppIconKind,
    palette: NavigationPalette,
    enabled: Boolean,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
            Box(
        modifier = Modifier
            .size(ComposerButtonSize)
            .clip(CircleShape)
            .background(if (filled) palette.textPrimary else palette.subtleSurface)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            kind = kind,
            tint = when {
                filled -> palette.bar.copy(alpha = if (enabled) 1f else 0.55f)
                !enabled -> palette.textMuted.copy(alpha = 0.5f)
                else -> palette.textPrimary
            },
            size = 18.dp,
        )
    }
}

private data class QuotePreview(
    val author: String,
    val preview: String,
    val hasImage: Boolean,
)

private val ComposerButtonSize = 36.dp
private val ComposerButtonGap = 4.dp
private val RejectTint = Color(0xFFEF4444)
private val VoiceAccent = Color(0xFF0EA800)
private const val QuoteAnimationMillis = 220
private const val QuoteExitMillis = 160
private const val EmojiToggleEnterMillis = 220
private const val EmojiToggleExitMillis = 140
private const val EmojiKeyboardHideDelayMillis = 60L
private const val VoiceMimeType = "audio/mp4"
private const val VoiceHoldMillis = 280L
private const val VoiceHintMillis = 1600L
private const val VoiceSampleMillis = 90L
private const val MaxVoiceSeconds = 300f
private val VoiceDragLimit = 96.dp
private val VoiceCancelThreshold = 70.dp
