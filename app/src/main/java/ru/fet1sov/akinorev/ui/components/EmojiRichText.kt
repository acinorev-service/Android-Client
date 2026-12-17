package ru.fet1sov.akinorev.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.ui.format.EmojiMarkerRegex
import ru.fet1sov.akinorev.ui.format.findMessageLinks
import ru.fet1sov.akinorev.ui.format.isEmojiOnly
import kotlin.math.max
import kotlin.math.min

/**
 * Текст с маркерами смайликов (`:name:`) и кликабельными ссылками —
 * как useEmojiHtml и autolink из markdown-рендера веб-клиента.
 */
@Composable
fun EmojiRichText(
    text: String,
    emojiUrls: Map<String, String>,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    emojiSize: TextUnit = 13.sp,
    linkColor: Color? = null,
    onOpenLink: ((String) -> Unit)? = null,
) {
    val effectiveEmojiSize = if (isEmojiOnly(text)) emojiSize * EmojiOnlyScale else emojiSize
    val currentOnOpenLink = rememberUpdatedState(onOpenLink)
    val linkStyle = linkColor?.let {
        SpanStyle(color = it, textDecoration = TextDecoration.Underline)
    }
    val rendered = remember(text, emojiUrls, effectiveEmojiSize, linkStyle) {
        buildEmojiText(
            text = text,
            emojiUrls = emojiUrls,
            emojiSize = effectiveEmojiSize,
            linkStyle = linkStyle,
        ) { url -> currentOnOpenLink.value?.invoke(url) }
    }

    Text(
        text = rendered.text,
        modifier = modifier,
        style = style,
        maxLines = maxLines,
        overflow = overflow,
        inlineContent = rendered.inlineContent,
    )
}

private class EmojiRenderedText(
    val text: AnnotatedString,
    val inlineContent: Map<String, InlineTextContent>,
)

private class TextSegment(
    val rawStart: Int,
    val builtStart: Int,
    val length: Int,
)

private fun buildEmojiText(
    text: String,
    emojiUrls: Map<String, String>,
    emojiSize: TextUnit,
    linkStyle: SpanStyle?,
    onOpenLink: (String) -> Unit,
): EmojiRenderedText {
    val builder = AnnotatedString.Builder()
    val inlineContent = mutableMapOf<String, InlineTextContent>()
    val segments = mutableListOf<TextSegment>()
    var lastIndex = 0
    var counter = 0

    if (text.isNotBlank() && emojiUrls.isNotEmpty()) {
        EmojiMarkerRegex.findAll(text).forEach { match ->
            val name = match.groupValues[2].ifBlank { match.groupValues[3] }.lowercase()
            val url = emojiUrls[name] ?: return@forEach
            val markerStart = match.range.first + match.groupValues[1].length

            appendPlain(builder, text, lastIndex, markerStart, segments)

            val placeholder = "emoji_${counter++}"
            val absoluteUrl = resolveMediaUrl(url)
            inlineContent[placeholder] = InlineTextContent(
                Placeholder(
                    width = emojiSize,
                    height = emojiSize,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
                ),
            ) {
                RemoteImage(
                    url = absoluteUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(0.dp),
                )
            }
            builder.appendInlineContent(placeholder, EmojiPlaceholder)

            lastIndex = match.range.last + 1
        }
    }

    appendPlain(builder, text, lastIndex, text.length, segments)

    if (linkStyle != null) {
        addLinks(builder, text, segments, linkStyle, onOpenLink)
    }

    return EmojiRenderedText(builder.toAnnotatedString(), inlineContent)
}

private fun appendPlain(
    builder: AnnotatedString.Builder,
    text: String,
    from: Int,
    to: Int,
    segments: MutableList<TextSegment>,
) {
    if (to <= from) return
    val builtStart = builder.length
    builder.append(text.substring(from, to))
    segments += TextSegment(rawStart = from, builtStart = builtStart, length = to - from)
}

private fun addLinks(
    builder: AnnotatedString.Builder,
    text: String,
    segments: List<TextSegment>,
    linkStyle: SpanStyle,
    onOpenLink: (String) -> Unit,
) {
    findMessageLinks(text).forEach { link ->
        segments.forEach { segment ->
            val start = max(link.start, segment.rawStart)
            val end = min(link.end, segment.rawStart + segment.length)
            if (end <= start) return@forEach
            val url = link.url
            builder.addLink(
                LinkAnnotation.Url(
                    url = url,
                    styles = TextLinkStyles(style = linkStyle),
                    linkInteractionListener = LinkInteractionListener { onOpenLink(url) },
                ),
                start = segment.builtStart + (start - segment.rawStart),
                end = segment.builtStart + (end - segment.rawStart),
            )
        }
    }
}

private const val EmojiPlaceholder = "\uFFFC"
private const val EmojiOnlyScale = 2f
