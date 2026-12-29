package ru.fet1sov.akinorev.feature.messages.chat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import ru.fet1sov.akinorev.ui.components.AvatarImage
import ru.fet1sov.akinorev.ui.components.RemoteImageLoader
import ru.fet1sov.akinorev.ui.components.resolveMediaUrl
import ru.fet1sov.akinorev.ui.format.EmojiMarkerRegex
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val EmojiMaxSize = 18.dp

private data class EmojiMark(
    val index: Int,
    val name: String,
)

private class DisplayText(
    val display: String,
    val marks: List<EmojiMark>,
    val rawSpans: List<IntRange>,
)

/**
 * Поле ввода с отображением смайликов картинками — аналог contenteditable в веб-клиенте.
 * Маркер смайлика хранится в тексте одним символом-заполнителем, место которого
 * в строке занимает загруженная картинка; реальный текст с маркерами собирается обратно.
 */
@Composable
internal fun EmojiInputField(
    text: String,
    emojiUrls: Map<String, String>,
    textStyle: TextStyle,
    containerColor: Color,
    cursorColor: Color,
    placeholderColor: Color,
    placeholder: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    borderColor: Color? = null,
    minHeight: Dp = 44.dp,
    maxHeight: Dp = 120.dp,
    horizontalPadding: Dp = 13.dp,
    verticalPadding: Dp = 11.dp,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    spellCheckEnabled: Boolean = true,
    spellCheckErrorColor: Color = Color(0xFFEF4444),
    focusRequester: FocusRequester = remember { FocusRequester() },
    onFieldTap: () -> Unit = {},
    onTextChange: (String) -> Unit,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val keyboard = LocalSoftwareKeyboardController.current
    val interactionSource = remember { MutableInteractionSource() }
    val currentOnFieldTap by rememberUpdatedState(onFieldTap)

    fun activateField() {
        if (!enabled) return
        currentOnFieldTap()
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }
    val emojiSpacing = remember(textStyle, density) {
        val reserve = with(density) { EmojiMaxSize.toPx() }
        val glyph = measurer.measure(
            text = EmojiPlaceholder,
            style = textStyle,
            softWrap = false,
        ).size.width
        with(density) { (reserve - glyph).coerceAtLeast(0f).toSp() }
    }

    val initial = remember { displayFromRaw(text, emojiUrls.keys) }
    var fieldValue by remember { mutableStateOf(withEmojiSpans(initial.display, initial.marks, emojiSpacing)) }
    var marks by remember { mutableStateOf(initial.marks) }
    var lastRaw by remember { mutableStateOf(text) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var layoutText by remember { mutableStateOf("") }
    val scroll = rememberScrollState()
    val context = LocalContext.current
    val spellCheckController = remember { SpellCheckController(context) }
    val locale = Locale.getDefault()
    var dismissedSpellKey by remember { mutableStateOf<String?>(null) }

    fun applyFieldValue(updated: TextFieldValue) {
        val edited = remapMarks(fieldValue.text, updated.text, marks)
        val raw = rawFromDisplay(updated.text, edited)
        val canonical = displayFromRaw(raw, emojiUrls.keys)
        if (canonical.display == updated.text) {
            fieldValue = withEmojiSpans(
                display = updated.text,
                marks = edited,
                letterSpacing = emojiSpacing,
                selection = updated.selection,
                composition = updated.composition,
            )
            marks = edited
        } else {
            val rawStart = rawIndexForDisplay(updated.text, edited, updated.selection.start)
            val rawEnd = rawIndexForDisplay(updated.text, edited, updated.selection.end)
            val start = displayIndexForRaw(rawStart, canonical.rawSpans)
            val end = displayIndexForRaw(rawEnd, canonical.rawSpans)
            fieldValue = withEmojiSpans(
                display = canonical.display,
                marks = canonical.marks,
                letterSpacing = emojiSpacing,
                selection = TextRange(start, end),
            )
            marks = canonical.marks
        }
        lastRaw = raw
        onTextChange(raw)
    }

    LaunchedEffect(text, emojiUrls) {
        if (text != lastRaw) {
            val rebuilt = displayFromRaw(text, emojiUrls.keys)
            fieldValue = withEmojiSpans(rebuilt.display, rebuilt.marks, emojiSpacing)
            marks = rebuilt.marks
            lastRaw = text
        } else {
            val canonical = displayFromRaw(text, emojiUrls.keys)
            if (canonical.display != fieldValue.text) {
                fieldValue = withEmojiSpans(canonical.display, canonical.marks, emojiSpacing)
                marks = canonical.marks
            }
        }
    }

    val displayText = fieldValue.text
    DisposableEffect(spellCheckController) {
        onDispose { spellCheckController.close() }
    }
    LaunchedEffect(displayText, spellCheckEnabled, enabled, locale) {
        spellCheckController.onTextChanged(displayText)
        if (spellCheckEnabled && enabled && displayText.isNotBlank()) {
            delay(SpellCheckDebounceMillis)
            spellCheckController.request(displayText, locale)
        } else {
            spellCheckController.clear()
        }
    }
    val spellErrors = if (spellCheckController.currentText == displayText) {
        spellCheckController.errors
    } else {
        emptyList()
    }
    val selection = fieldValue.selection
    val activeSpellError = remember(spellErrors, selection, displayText) {
        if (spellCheckEnabled && enabled && selection.collapsed) {
            spellErrors.firstOrNull { error ->
                error.suggestions.isNotEmpty() &&
                    selection.start >= error.start &&
                    selection.start < error.end
            }
        } else {
            null
        }
    }
    val activeSpellKey = activeSpellError?.let { "${displayText.length}:${it.start}:${it.end}" }
    LaunchedEffect(selection, displayText) {
        dismissedSpellKey = null
    }

    fun applySpellSuggestion(error: SpellCheckError, suggestion: String) {
        val current = fieldValue.text
        if (error.start < 0 || error.end > current.length || error.start >= error.end) return
        val updatedText = current.replaceRange(error.start, error.end, suggestion)
        val cursor = (error.start + suggestion.length).coerceIn(0, updatedText.length)
        dismissedSpellKey = null
        applyFieldValue(TextFieldValue(updatedText, TextRange(cursor)))
    }

    val names = remember(marks) { marks.map { it.name }.toSet() }
    val images by produceState<Map<String, ImageBitmap>>(emptyMap(), names, emojiUrls) {
        if (names.isEmpty() || emojiUrls.isEmpty()) {
            this.value = emptyMap()
            return@produceState
        }
        val loaded = mutableMapOf<String, ImageBitmap>()
        names.forEach { name ->
            val url = emojiUrls[name] ?: return@forEach
            val absolute = resolveMediaUrl(url)
            val image = RemoteImageLoader.cached(absolute) ?: RemoteImageLoader.load(absolute)
            image?.asStaticBitmap()?.let { loaded[name] = it }
        }
        this.value = loaded
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .then(
                if (borderColor != null) {
                    Modifier.border(1.dp, borderColor, shape)
                } else {
                    Modifier
                },
            )
            .heightIn(min = minHeight, max = maxHeight)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                activateField()
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    currentOnFieldTap()
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scroll),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            ) {
                if (fieldValue.text.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle.copy(color = placeholderColor),
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SpellCheckOverlay(
                    errors = spellErrors,
                    layout = layout,
                    layoutText = layoutText,
                    displayText = displayText,
                    color = spellCheckErrorColor,
                    modifier = Modifier.matchParentSize(),
                )
                BasicTextField(
                    value = fieldValue,
                    onValueChange = { updated -> applyFieldValue(updated) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    enabled = enabled,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(cursorColor),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    maxLines = Int.MAX_VALUE,
                    onTextLayout = { result ->
                        layout = result
                        layoutText = result.layoutInput.text.toString()
                    },
                )
                EmojiOverlay(
                    marks = marks,
                    images = images,
                    layout = layout,
                    layoutText = layoutText,
                    displayText = displayText,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
        val currentSpellError = activeSpellError
        if (currentSpellError != null && activeSpellKey != dismissedSpellKey) {
            DropdownMenu(
                expanded = true,
                onDismissRequest = { dismissedSpellKey = activeSpellKey },
            ) {
                currentSpellError.suggestions.forEach { suggestion ->
                    DropdownMenuItem(
                        text = { Text(text = suggestion, color = textStyle.color) },
                        onClick = {
                            dismissedSpellKey = activeSpellKey
                            applySpellSuggestion(currentSpellError, suggestion)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SpellCheckOverlay(
    errors: List<SpellCheckError>,
    layout: TextLayoutResult?,
    layoutText: String,
    displayText: String,
    color: Color,
    modifier: Modifier,
) {
    if (errors.isEmpty() || layout == null || layoutText != displayText) return
    Canvas(modifier = modifier) {
        val textLength = layout.layoutInput.text.length
        errors.forEach { error ->
            val start = error.start.coerceIn(0, textLength)
            val end = error.end.coerceIn(start, textLength)
            if (end <= start) return@forEach
            val startLine = layout.getLineForOffset(start)
            val endLine = layout.getLineForOffset(end - 1)
            for (line in startLine..endLine) {
                val lineStart = layout.getLineStart(line)
                val lineEnd = layout.getLineEnd(line, visibleEnd = false)
                val segmentStart = max(start, lineStart)
                val segmentEnd = min(end, lineEnd)
                if (segmentEnd <= segmentStart) continue
                val startBox = layout.getBoundingBox(segmentStart)
                val endBox = layout.getBoundingBox(segmentEnd - 1)
                val left = min(startBox.left, endBox.left)
                val right = max(startBox.right, endBox.right)
                if (right <= left) continue
                val baseline = layout.getLineBaseline(line)
                val lineBottom = layout.getLineBottom(line)
                val y = min(baseline + 2.5.dp.toPx(), lineBottom - 0.5.dp.toPx())
                drawSpellUnderline(left = left, right = right, y = y, color = color)
            }
        }
    }
}

private fun DrawScope.drawSpellUnderline(left: Float, right: Float, y: Float, color: Color) {
    val step = 2.dp.toPx().coerceAtLeast(1f)
    val amplitude = 1.1.dp.toPx()
    val path = Path()
    path.moveTo(left, y)
    var x = left
    var up = true
    while (x < right) {
        x = min(x + step, right)
        path.lineTo(x, if (up) y - amplitude else y + amplitude)
        up = !up
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = 1.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
    )
}

@Composable
private fun EmojiOverlay(
    marks: List<EmojiMark>,
    images: Map<String, ImageBitmap>,
    layout: TextLayoutResult?,
    layoutText: String,
    displayText: String,
    modifier: Modifier,
) {
    if (marks.isEmpty() || images.isEmpty() || layout == null) return
    if (layoutText != displayText) return

    Canvas(modifier = modifier) {
        val textLength = layout.layoutInput.text.length
        marks.forEach { mark ->
            if (mark.index >= textLength) return@forEach
            val image = images[mark.name] ?: return@forEach
            val rect = markerRect(layout, mark.index)
            if (rect.width <= 0f || rect.height <= 0f) return@forEach
            val inset = 1.dp.toPx()
            val side = min(rect.width, rect.height) - inset * 2f
            if (side <= 0f) return@forEach
            val left = rect.left + inset
            val top = rect.top + (rect.height - side) / 2f
            drawEmoji(image, left, top, side)
        }
    }
}

private fun markerRect(layout: TextLayoutResult, index: Int): Rect {
    val line = layout.getLineForOffset(index)
    val lineStart = layout.getLineStart(line)
    val lineEnd = layout.getLineEnd(line, visibleEnd = false)
    val startOffset = index.coerceIn(lineStart, max(lineStart, lineEnd - 1))
    val endOffset = (startOffset + 1).coerceAtMost(lineEnd)
    val start = layout.getCursorRect(startOffset)
    val end = layout.getCursorRect(endOffset)
    return Rect(
        left = min(start.left, end.left),
        top = layout.getLineTop(line),
        right = max(start.right, end.right),
        bottom = layout.getLineBottom(line),
    )
}

private fun AvatarImage.asStaticBitmap(): ImageBitmap? = when (this) {
    is AvatarImage.Still -> bitmap.asImageBitmap()

    is AvatarImage.Animated -> runCatching {
        val width = drawable.intrinsicWidth
        val height = drawable.intrinsicHeight
        if (width <= 0 || height <= 0) return null
        val target = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(target)
        synchronized(drawable) {
            drawable.setBounds(0, 0, width, height)
            drawable.draw(canvas)
        }
        target.asImageBitmap()
    }.getOrNull()
}

private fun DrawScope.drawEmoji(image: ImageBitmap, left: Float, top: Float, side: Float) {
    val size = side.roundToInt().coerceAtLeast(1)
    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(size, size),
        filterQuality = FilterQuality.Medium,
    )
}

private fun withEmojiSpans(
    display: String,
    marks: List<EmojiMark>,
    letterSpacing: TextUnit,
    selection: TextRange = TextRange(display.length),
    composition: TextRange? = null,
): TextFieldValue {
    if (marks.isEmpty()) return TextFieldValue(display, selection, composition)
    val builder = AnnotatedString.Builder(display)
    marks.forEach { mark ->
        if (mark.index < display.length) {
            builder.addStyle(
                SpanStyle(color = Color.Transparent, letterSpacing = letterSpacing),
                mark.index,
                mark.index + 1,
            )
        }
    }
    return TextFieldValue(builder.toAnnotatedString(), selection, composition)
}

private fun displayFromRaw(raw: String, known: Set<String>): DisplayText {
    if (raw.isEmpty()) return DisplayText(raw, emptyList(), emptyList())

    val builder = StringBuilder()
    val marks = mutableListOf<EmojiMark>()
    val spans = mutableListOf<IntRange>()
    var lastIndex = 0

    EmojiMarkerRegex.findAll(raw).forEach { match ->
        val name = match.groupValues[2].ifBlank { match.groupValues[3] }.lowercase()
        if (name.isEmpty() || name !in known) return@forEach
        val markerStart = match.range.first + match.groupValues[1].length
        val markerEnd = match.range.last + 1
        if (markerStart < lastIndex || markerEnd > raw.length) return@forEach

        builder.append(raw, lastIndex, markerStart)
        marks += EmojiMark(index = builder.length, name = name)
        spans += markerStart until markerEnd
        builder.append(EmojiPlaceholder)
        lastIndex = markerEnd
    }

    builder.append(raw, lastIndex, raw.length)
    return DisplayText(builder.toString(), marks, spans)
}

private fun rawFromDisplay(display: String, marks: List<EmojiMark>): String {
    if (marks.isEmpty()) return display

    val builder = StringBuilder()
    var markIndex = 0
    var index = 0
    while (index < display.length) {
        val mark = marks.getOrNull(markIndex)
        if (mark != null && mark.index == index) {
            builder.append(':').append(mark.name).append(':')
            markIndex++
        } else {
            builder.append(display[index])
        }
        index++
    }
    return builder.toString()
}

private fun rawIndexForDisplay(display: String, marks: List<EmojiMark>, displayIndex: Int): Int {
    var rawIndex = 0
    var markIndex = 0
    var index = 0
    while (index < displayIndex && index < display.length) {
        val mark = marks.getOrNull(markIndex)
        if (mark != null && mark.index == index) {
            rawIndex += mark.name.length + 2
            markIndex++
        } else {
            rawIndex++
        }
        index++
    }
    return rawIndex
}

private fun displayIndexForRaw(rawIndex: Int, spans: List<IntRange>): Int {
    var shift = 0
    spans.forEach { span ->
        when {
            rawIndex <= span.first -> return rawIndex - shift
            rawIndex > span.last -> shift += span.last - span.first
            else -> return span.first - shift
        }
    }
    return rawIndex - shift
}

private fun remapMarks(oldText: String, newText: String, marks: List<EmojiMark>): List<EmojiMark> {
    if (marks.isEmpty()) return marks

    val oldLength = oldText.length
    val newLength = newText.length
    var prefix = 0
    while (prefix < oldLength && prefix < newLength && oldText[prefix] == newText[prefix]) prefix++

    var suffix = 0
    while (
        suffix < oldLength - prefix &&
        suffix < newLength - prefix &&
        oldText[oldLength - 1 - suffix] == newText[newLength - 1 - suffix]
    ) {
        suffix++
    }

    val removedFrom = prefix
    val removedTo = oldLength - suffix
    val delta = newLength - oldLength

    return marks.mapNotNull { mark ->
        when {
            mark.index < removedFrom -> mark
            mark.index >= removedTo -> mark.copy(index = mark.index + delta)
            else -> null
        }
    }
}
