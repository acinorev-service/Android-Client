package ru.fet1sov.akinorev.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.ui.format.InlineNode
import ru.fet1sov.akinorev.ui.format.MarkdownBlock
import ru.fet1sov.akinorev.ui.format.MarkdownOptions
import ru.fet1sov.akinorev.ui.format.parseMarkdown

private const val EmojiPlaceholder = "\uFFFC"
private val AccentGreen = Color(0xFF0EA800)
private val EveryoneColor = Color(0xFFF59E0B)
private val HereColor = Color(0xFF06B6D4)
private val CodeBackground = Color(0xFF0F172A)
private val CodeForeground = Color(0xFFE2E8F0)
private val InlineCodeBackground = Color(0x2680A0C0)
private val KeywordColor = Color(0xFFC792EA)
private val StringColor = Color(0xFFC3E88D)
private val NumberColor = Color(0xFFF78C6C)
private val CommentColor = Color(0xFF7F848E)

@Composable
fun MarkdownText(
    source: String,
    emojiUrls: Map<String, String>,
    style: TextStyle,
    modifier: Modifier = Modifier,
    mentionLinks: Boolean = false,
    specialMentions: Boolean = false,
    contactLinks: Boolean = false,
    emojiSize: TextUnit = (style.fontSize.value * 1.6f).sp,
    linkColor: Color = AccentGreen,
    onOpenLink: ((String) -> Unit)? = null,
    onOpenProfile: ((String) -> Unit)? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Visible,
) {
    val blocks = remember(source, mentionLinks, specialMentions, contactLinks) {
        parseMarkdown(
            source = source,
            options = MarkdownOptions(
                mentionLinks = mentionLinks,
                specialMentions = specialMentions,
                contactLinks = contactLinks,
            ),
        )
    }
    val currentOnOpenLink = rememberUpdatedState(onOpenLink)
    val currentOnOpenProfile = rememberUpdatedState(onOpenProfile)
    val inlineBuilder = remember(
        emojiUrls,
        style,
        emojiSize,
        linkColor,
        currentOnOpenLink,
        currentOnOpenProfile,
    ) {
        InlineRenderer(
            emojiUrls = emojiUrls,
            style = style,
            emojiSize = emojiSize,
            linkColor = linkColor,
            onOpenLink = { url -> currentOnOpenLink.value?.invoke(url) },
            onOpenProfile = { name -> currentOnOpenProfile.value?.invoke(name) },
        )
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Paragraph -> {
                    val rendered = inlineBuilder.render(block.nodes)
                    Text(
                        text = rendered.annotated,
                        style = style,
                        maxLines = maxLines,
                        overflow = overflow,
                        inlineContent = rendered.inlineContent,
                    )
                }

                is MarkdownBlock.Heading -> {
                    val factor = when (block.level) {
                        1 -> 1.25f
                        2 -> 1.18f
                        3 -> 1.1f
                        else -> 1f
                    }
                    val headingStyle = style.copy(
                        fontSize = (style.fontSize.value * factor).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    val renderer = inlineBuilder.copy(style = headingStyle)
                    val rendered = renderer.render(block.nodes)
                    Text(
                        text = rendered.annotated,
                        style = headingStyle,
                        maxLines = maxLines,
                        overflow = overflow,
                        inlineContent = rendered.inlineContent,
                    )
                }

                is MarkdownBlock.ListItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = if (block.ordered) "${block.number}." else "•",
                            style = style,
                            modifier = Modifier.widthIn(min = 16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        val rendered = inlineBuilder.render(block.nodes)
                        Text(
                            text = rendered.annotated,
                            style = style,
                            modifier = Modifier.weight(1f),
                            maxLines = maxLines,
                            overflow = overflow,
                            inlineContent = rendered.inlineContent,
                        )
                    }
                }

                is MarkdownBlock.Quote -> {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(quoteHeight(block.lines.size, style))
                                .clip(RoundedCornerShape(2.dp))
                                .background(style.color.copy(alpha = 0.4f)),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            block.lines.forEach { line ->
                                val rendered = inlineBuilder.render(line)
                                Text(
                                    text = rendered.annotated,
                                    style = style.copy(color = style.color.copy(alpha = 0.85f)),
                                    inlineContent = rendered.inlineContent,
                                )
                            }
                        }
                    }
                }

                is MarkdownBlock.CodeBlock -> {
                    val codeStyle = style.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = (style.fontSize.value * 0.85f).sp,
                        color = CodeForeground,
                        lineHeight = (style.fontSize.value * 0.85f * 1.35f).sp,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CodeBackground)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = remember(block.code, block.language) {
                                highlightCode(block.code)
                            },
                            style = codeStyle,
                            softWrap = false,
                        )
                    }
                }

                MarkdownBlock.HorizontalRule -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(style.color.copy(alpha = 0.2f)),
                    )
                }
            }
        }
    }
}

private fun quoteHeight(lines: Int, style: TextStyle) =
    (style.fontSize.value * 1.35f * lines.coerceAtLeast(1) + 4f).dp

private data class RenderedInline(
    val annotated: AnnotatedString,
    val inlineContent: Map<String, InlineTextContent>,
)

private class InlineRenderer(
    val emojiUrls: Map<String, String>,
    val style: TextStyle,
    val emojiSize: TextUnit,
    val linkColor: Color,
    val onOpenLink: (String) -> Unit,
    val onOpenProfile: (String) -> Unit,
) {
    fun copy(style: TextStyle): InlineRenderer = InlineRenderer(
        emojiUrls = emojiUrls,
        style = style,
        emojiSize = emojiSize,
        linkColor = linkColor,
        onOpenLink = onOpenLink,
        onOpenProfile = onOpenProfile,
    )

    fun render(nodes: List<InlineNode>): RenderedInline {
        val inlineContent = LinkedHashMap<String, InlineTextContent>()
        val baseColor = style.color
        var emojiCounter = 0
        val annotated = buildAnnotatedString {
            nodes.forEach { node ->
                when (node) {
                    is InlineNode.Text -> {
                        val start = length
                        val content = node.text
                        append(content)
                        val end = length
                        if (end <= start) return@forEach
                        if (node.code) {
                            addStyle(
                                SpanStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = (style.fontSize.value * 0.9f).sp,
                                    background = InlineCodeBackground,
                                ),
                                start,
                                end,
                            )
                        }
                        if (node.bold) {
                            addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, end)
                        }
                        if (node.italic) {
                            addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, end)
                        }
                        val mention = node.mention
                        val special = node.specialMention
                        if (mention != null) {
                            addStyle(
                                SpanStyle(
                                    color = linkColor,
                                    fontWeight = FontWeight.Bold,
                                    background = linkColor.copy(alpha = 0.16f),
                                ),
                                start,
                                end,
                            )
                            addLink(
                                LinkAnnotation.Url(
                                    url = "akinorev://profile/$mention",
                                    styles = TextLinkStyles(style = SpanStyle(color = linkColor, fontWeight = FontWeight.Bold)),
                                    linkInteractionListener = LinkInteractionListener { onOpenProfile(mention) },
                                ),
                                start,
                                end,
                            )
                        } else if (special != null) {
                            val color = if (special == "everyone") EveryoneColor else HereColor
                            addStyle(
                                SpanStyle(
                                    color = color,
                                    fontWeight = FontWeight.Bold,
                                    background = color.copy(alpha = 0.18f),
                                ),
                                start,
                                end,
                            )
                        } else if (node.link != null) {
                            addStyle(
                                SpanStyle(
                                    color = linkColor,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = TextDecoration.None,
                                ),
                                start,
                                end,
                            )
                            val url = node.link
                            addLink(
                                LinkAnnotation.Url(
                                    url = url,
                                    styles = TextLinkStyles(
                                        style = SpanStyle(color = linkColor, fontWeight = FontWeight.SemiBold),
                                    ),
                                    linkInteractionListener = LinkInteractionListener { onOpenLink(url) },
                                ),
                                start,
                                end,
                            )
                        }
                    }

                    is InlineNode.Emoji -> {
                        val url = emojiUrls[node.name]
                        if (url.isNullOrBlank()) {
                            append(":${node.name}:")
                        } else {
                            val placeholder = "md_emoji_${emojiCounter++}"
                            inlineContent[placeholder] = InlineTextContent(
                                Placeholder(
                                    width = emojiSize,
                                    height = emojiSize,
                                    placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
                                ),
                            ) {
                                RemoteImage(
                                    url = resolveMediaUrl(url),
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    shape = RoundedCornerShape(0.dp),
                                )
                            }
                            appendInlineContent(placeholder, EmojiPlaceholder)
                        }
                    }

                    is InlineNode.EmojiImage -> {
                        val placeholder = "md_emoji_${emojiCounter++}"
                        inlineContent[placeholder] = InlineTextContent(
                            Placeholder(
                                width = emojiSize,
                                height = emojiSize,
                                placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
                            ),
                        ) {
                            RemoteImage(
                                url = resolveMediaUrl(node.url),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(0.dp),
                            )
                        }
                        appendInlineContent(placeholder, EmojiPlaceholder)
                    }
                }
            }
        }
        return RenderedInline(annotated = annotated, inlineContent = inlineContent)
    }
}

private val CodeTokenRegex = Regex(
    "(//[^\\n]*|/\\*[\\s\\S]*?\\*/|#[^\\n]*)|(\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|`(?:\\\\.|[^`\\\\])*`)",
)
private val CodeNumberRegex = Regex("\\b\\d+(?:\\.\\d+)?\\b")
private val CodeKeywords = setOf(
    "fun", "val", "var", "class", "interface", "object", "if", "else", "for", "while", "return",
    "when", "import", "package", "private", "public", "internal", "override", "suspend", "const",
    "function", "let", "const", "async", "await", "new", "try", "catch", "throw", "true", "false",
    "null", "nullptr", "def", "elif", "from", "as", "in", "is", "not", "and", "or", "pass", "with",
    "struct", "enum", "impl", "fn", "mut", "pub", "use", "match", "Some", "None", "Ok", "Err",
)

private fun highlightCode(code: String): AnnotatedString = buildAnnotatedString {
    append(code)
    val reserved = BooleanArray(code.length)
    CodeTokenRegex.findAll(code).forEach { match ->
        val group = when {
            match.groups[1] != null -> 1
            else -> 2
        }
        val range = match.groups[group]?.range ?: return@forEach
        val color = if (group == 1) CommentColor else StringColor
        addStyle(
            SpanStyle(
                color = color,
                fontStyle = if (group == 1) FontStyle.Italic else FontStyle.Normal,
            ),
            range.first,
            range.last + 1,
        )
        for (i in range) reserved[i] = true
    }
    CodeNumberRegex.findAll(code).forEach { match ->
        if (reserved[match.range.first]) return@forEach
        addStyle(SpanStyle(color = NumberColor), match.range.first, match.range.last + 1)
        for (i in match.range) reserved[i] = true
    }
    Regex("[A-Za-z_][A-Za-z0-9_]*").findAll(code).forEach { match ->
        if (reserved[match.range.first]) return@forEach
        if (match.value in CodeKeywords) {
            addStyle(
                SpanStyle(color = KeywordColor, fontWeight = FontWeight.SemiBold),
                match.range.first,
                match.range.last + 1,
            )
        }
    }
}
