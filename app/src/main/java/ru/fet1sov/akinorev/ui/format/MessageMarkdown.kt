package ru.fet1sov.akinorev.ui.format

sealed interface InlineNode {
    data class Text(
        val text: String,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val code: Boolean = false,
        val link: String? = null,
        val mention: String? = null,
        val specialMention: String? = null,
    ) : InlineNode

    data class Emoji(val name: String) : InlineNode

    data class EmojiImage(val url: String) : InlineNode
}

sealed interface MarkdownBlock {
    data class Paragraph(val nodes: List<InlineNode>) : MarkdownBlock
    data class Heading(val level: Int, val nodes: List<InlineNode>) : MarkdownBlock
    data class ListItem(
        val ordered: Boolean,
        val number: Int,
        val nodes: List<InlineNode>,
    ) : MarkdownBlock

    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
    data class Quote(val lines: List<List<InlineNode>>) : MarkdownBlock
    data object HorizontalRule : MarkdownBlock
}

data class MarkdownOptions(
    val mentionLinks: Boolean = false,
    val specialMentions: Boolean = false,
    val contactLinks: Boolean = false,
)

private val HeadingRegex = Regex("^(#{1,6})\\s+(.*)$")
private val UnorderedRegex = Regex("^[-*+]\\s+(.*)$")
private val OrderedRegex = Regex("^(\\d+)[.)]\\s+(.*)$")
private val HrRegex = Regex("^(-{3,}|\\*{3,}|_{3,})$")
private val EmojiTokenRegex = Regex("^\\[\\[emoji:([^\\]]+?)]]")
private val MentionUrlRegex = Regex("^\\[\\[mention:([A-Za-z0-9]{3,24})]]")
private val SpecialMentionUrlRegex = Regex("^\\[\\[mention-(everyone|here)]]")
private val MarkdownLinkRegex = Regex("^\\[([^\\[\\]]+)]\\(([^)\\s]+)\\)")
private val AutolinkStartRegex = Regex("^(?:https?://|www\\.)[^\\s<>\"'`]+", RegexOption.IGNORE_CASE)
private val EmailAutolinkRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}")
private val PhoneAutolinkRegex = Regex("^(?:\\+7|7|8)[\\s.\\-]*\\(?\\d{3}\\)?[\\s.\\-]*\\d{3}[\\s.\\-]*\\d{2}[\\s.\\-]*\\d{2}(?![A-Za-z0-9])")
private val TrailingUrlJunk = Regex("[.,;:!?)\\]}>\"'»…]+$")
private val CatalogEmojiRegex = Regex("^:([a-zA-Z0-9_]{1,32}):")
private val SpecialAtRegex = Regex("^@(everyone|here)(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE)
private val MentionAtRegex = Regex("^@([A-Za-z0-9]{3,24})(?![A-Za-z0-9_])")
private val EmojiLineRegex = Regex("(^|[\\s>])(:)([a-zA-Z0-9_]{1,32})(:)(?=\$|[\\s<.,!?])")

fun parseMarkdown(source: String, options: MarkdownOptions = MarkdownOptions()): List<MarkdownBlock> {
    val lines = source.split(Regex("\r?\n"))
    val blocks = mutableListOf<MarkdownBlock>()
    val paragraph = mutableListOf<String>()
    var listType = ""
    var pendingCode: Pair<String, MutableList<String>>? = null
    var quoteLines: MutableList<List<InlineNode>>? = null

    fun flushParagraph() {
        if (paragraph.isEmpty()) return
        blocks += MarkdownBlock.Paragraph(parseInline(paragraph.joinToString(" "), options))
        paragraph.clear()
    }

    fun flushList() {
        listType = ""
    }

    fun flushQuote() {
        val current = quoteLines ?: return
        if (current.isNotEmpty()) blocks += MarkdownBlock.Quote(current.toList())
        quoteLines = null
    }

    fun closeContainers() {
        flushQuote()
        flushList()
    }

    for (rawLine in lines) {
        val trimmed = rawLine.trim()
        val code = pendingCode
        if (code != null) {
            if (trimmed.startsWith("```")) {
                blocks += MarkdownBlock.CodeBlock(code.first, code.second.joinToString("\n"))
                pendingCode = null
            } else {
                code.second += rawLine
            }
            continue
        }
        if (trimmed.startsWith("```")) {
            closeContainers()
            flushParagraph()
            pendingCode = trimmed.removePrefix("```").trim() to mutableListOf()
            continue
        }
        if (trimmed.isEmpty()) {
            flushParagraph()
            closeContainers()
            continue
        }
        if (HrRegex.matches(trimmed)) {
            flushParagraph()
            closeContainers()
            blocks += MarkdownBlock.HorizontalRule
            continue
        }
        val heading = HeadingRegex.matchEntire(trimmed)
        if (heading != null) {
            flushParagraph()
            closeContainers()
            blocks += MarkdownBlock.Heading(
                level = heading.groupValues[1].length,
                nodes = parseInline(heading.groupValues[2], options),
            )
            continue
        }
        if (trimmed.startsWith(">")) {
            flushParagraph()
            if (listType.isNotEmpty()) flushList()
            if (quoteLines == null) quoteLines = mutableListOf()
            val content = trimmed.replaceFirst(Regex("^>\\s?"), "")
            if (content.isNotEmpty()) {
                quoteLines?.add(parseInline(content, options))
            }
            continue
        }
        val unordered = UnorderedRegex.matchEntire(trimmed)
        if (unordered != null) {
            flushParagraph()
            flushQuote()
            if (listType != "ul") {
                flushList()
                listType = "ul"
            }
            blocks += MarkdownBlock.ListItem(
                ordered = false,
                number = 0,
                nodes = parseInline(unordered.groupValues[1], options),
            )
            continue
        }
        val ordered = OrderedRegex.matchEntire(trimmed)
        if (ordered != null) {
            flushParagraph()
            flushQuote()
            if (listType != "ol") {
                flushList()
                listType = "ol"
            }
            blocks += MarkdownBlock.ListItem(
                ordered = true,
                number = ordered.groupValues[1].toIntOrNull() ?: 1,
                nodes = parseInline(ordered.groupValues[2], options),
            )
            continue
        }
        closeContainers()
        paragraph += trimmed
    }
    flushParagraph()
    closeContainers()
    return blocks
}

fun parseInline(text: String, options: MarkdownOptions = MarkdownOptions()): List<InlineNode> {
    if (text.isEmpty()) return emptyList()
    val out = mutableListOf<InlineNode>()
    var index = 0
    val plain = StringBuilder()

    fun flushPlain() {
        if (plain.isNotEmpty()) {
            out += InlineNode.Text(plain.toString())
            plain.clear()
        }
    }

    while (index < text.length) {
        val ch = text[index]
        if (ch == '`') {
            val end = text.indexOf('`', index + 1)
            if (end > index + 1) {
                flushPlain()
                out += InlineNode.Text(text.substring(index + 1, end), code = true)
                index = end + 1
                continue
            }
        }
        if (ch == '*' && text.startsWith("***", index)) {
            val end = text.indexOf("***", index + 3)
            if (end > index + 3) {
                flushPlain()
                out += parseFormatting(text.substring(index + 3, end), options, bold = true, italic = true)
                index = end + 3
                continue
            }
        }
        if (ch == '*' && text.startsWith("**", index)) {
            val end = text.indexOf("**", index + 2)
            if (end > index + 2) {
                flushPlain()
                out += parseFormatting(text.substring(index + 2, end), options, bold = true, italic = false)
                index = end + 2
                continue
            }
        }
        if (ch == '*') {
            val end = text.indexOf('*', index + 1)
            if (end > index + 1) {
                flushPlain()
                out += parseFormatting(text.substring(index + 1, end), options, bold = false, italic = true)
                index = end + 1
                continue
            }
        }
        if (ch == '[') {
            val rest = text.substring(index)
            val emojiToken = EmojiTokenRegex.find(rest)
            if (emojiToken != null) {
                flushPlain()
                out += InlineNode.EmojiImage(emojiToken.groupValues[1])
                index += emojiToken.value.length
                continue
            }
            val mentionToken = MentionUrlRegex.find(rest)
            if (mentionToken != null) {
                flushPlain()
                val name = mentionToken.groupValues[1]
                out += InlineNode.Text(name, mention = if (options.mentionLinks) name else null)
                index += mentionToken.value.length
                continue
            }
            val specialToken = SpecialMentionUrlRegex.find(rest)
            if (specialToken != null) {
                flushPlain()
                val kind = specialToken.groupValues[1].lowercase()
                out += InlineNode.Text("@$kind", specialMention = if (options.mentionLinks) kind else null)
                index += specialToken.value.length
                continue
            }
            val link = MarkdownLinkRegex.find(rest)
            if (link != null) {
                flushPlain()
                val label = link.groupValues[1]
                val url = safeLinkUrl(link.groupValues[2])
                out += if (url.isNotBlank()) {
                    InlineNode.Text(label, link = url)
                } else {
                    InlineNode.Text(label)
                }
                index += link.value.length
                continue
            }
        }
        val isBoundary = index == 0 || text[index - 1].isWhitespace() || text[index - 1] == '('
        if (isBoundary && (text.startsWith("http://", index, true) || text.startsWith("https://", index, true) ||
                text.startsWith("www.", index, true))
        ) {
            val match = AutolinkStartRegex.find(text.substring(index))
            if (match != null) {
                var raw = match.value
                val trailing = TrailingUrlJunk.find(raw)?.value.orEmpty()
                if (trailing.isNotEmpty()) raw = raw.removeSuffix(trailing)
                if (raw.isNotEmpty() && raw.length <= 2048) {
                    flushPlain()
                    val url = if (raw.startsWith("www.", ignoreCase = true)) "https://$raw" else raw
                    out += InlineNode.Text(raw, link = url)
                    index += raw.length
                    continue
                }
            }
        }
        if (options.contactLinks && isContactBoundary(text, index)) {
            val rest = text.substring(index)
            if (ch.isLetterOrDigit()) {
                val email = EmailAutolinkRegex.find(rest)
                if (email != null && email.value.length <= 2048) {
                    flushPlain()
                    out += InlineNode.Text(email.value, link = "mailto:${email.value}")
                    index += email.value.length
                    continue
                }
            }
            if (ch == '+' || ch.isDigit()) {
                val phone = PhoneAutolinkRegex.find(rest)
                if (phone != null) {
                    val href = telHref(phone.value)
                    if (href.isNotBlank()) {
                        flushPlain()
                        out += InlineNode.Text(phone.value, link = href)
                        index += phone.value.length
                        continue
                    }
                }
            }
        }
        if (ch == ':') {
            val match = CatalogEmojiRegex.find(text.substring(index))
            if (match != null) {
                val afterIndex = index + match.value.length
                val before = if (index > 0) text[index - 1] else '\n'
                val after = if (afterIndex < text.length) text[afterIndex] else '\n'
                val boundaryBefore = before.isWhitespace() || before == '>'
                val boundaryAfter = after.isWhitespace() || after in ".,!?<"
                if (boundaryBefore && boundaryAfter) {
                    flushPlain()
                    out += InlineNode.Emoji(match.groupValues[1].lowercase())
                    index = afterIndex
                    continue
                }
            }
        }
        if (options.mentionLinks && ch == '@') {
            val rest = text.substring(index)
            val special = SpecialAtRegex.find(rest)
            if (special != null) {
                val before = if (index > 0) text[index - 1] else '\n'
                if (!before.isLetterOrDigit() && before != '_') {
                    flushPlain()
                    val kind = special.groupValues[1].lowercase()
                    out += InlineNode.Text(
                        text = "@$kind",
                        specialMention = if (options.specialMentions) kind else null,
                    )
                    index += special.value.length
                    continue
                }
            }
            val mention = MentionAtRegex.find(rest)
            if (mention != null) {
                val before = if (index > 0) text[index - 1] else '\n'
                if (!before.isLetterOrDigit() && before != '_') {
                    flushPlain()
                    val name = mention.groupValues[1]
                    out += InlineNode.Text(text = name, mention = name)
                    index += mention.value.length
                    continue
                }
            }
        }
        plain.append(ch)
        index++
    }
    flushPlain()
    return out
}

private fun parseFormatting(
    text: String,
    options: MarkdownOptions,
    bold: Boolean,
    italic: Boolean,
): List<InlineNode> {
    val nodes = parseInline(text, options).map { node ->
        if (node is InlineNode.Text) {
            node.copy(
                bold = node.bold || bold,
                italic = node.italic || italic,
            )
        } else {
            node
        }
    }
    return nodes
}

private fun safeLinkUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.startsWith("javascript:", ignoreCase = true) ||
        trimmed.startsWith("vbscript:", ignoreCase = true) ||
        trimmed.startsWith("data:", ignoreCase = true)
    ) {
        return ""
    }
    return trimmed
}

private fun isContactBoundary(text: String, index: Int): Boolean {
    if (index == 0) return true
    val before = text[index - 1]
    val asciiAlnum = before in 'A'..'Z' || before in 'a'..'z' || before in '0'..'9'
    return !asciiAlnum && before != '.' && before != '_' && before != '%' && before != '+' && before != '-'
}

private fun telHref(raw: String): String {
    var digits = raw.filter { it.isDigit() }
    if (digits.length == 11 && (digits.startsWith("7") || digits.startsWith("8"))) {
        digits = "7" + digits.substring(1)
    }
    if (digits.length !in 7..15) return ""
    val hasPlus = raw.trimStart().startsWith("+") || (digits.length == 11 && digits.startsWith("7"))
    val prefix = if (hasPlus) "+" else ""
    return "tel:$prefix$digits"
}

fun findEmojiNamesInMarkdown(source: String): Set<String> {
    val names = LinkedHashSet<String>()
    EmojiLineRegex.findAll(source).forEach { match ->
        names += match.groupValues[3].lowercase()
    }
    parseMarkdown(source, MarkdownOptions(mentionLinks = true)).forEach { block ->
        val nodes = when (block) {
            is MarkdownBlock.Paragraph -> block.nodes
            is MarkdownBlock.Heading -> block.nodes
            is MarkdownBlock.ListItem -> block.nodes
            is MarkdownBlock.Quote -> block.lines.flatten()
            else -> emptyList()
        }
        nodes.forEach { node ->
            if (node is InlineNode.Emoji) names += node.name
        }
    }
    return names
}
