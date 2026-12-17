package ru.fet1sov.akinorev.feature.messages.chat

private val LinkPattern = Regex("https?://[^\\s<>\"'`«»]+", RegexOption.IGNORE_CASE)
private val TrailingJunk = Regex("[.,;:!?)\\]}>\"'»…]+$")
private val ImageMarker = Regex("\\[\\[img:\\d+]]")
private val MarkdownImage = Regex("!\\[[^\\]]*]\\([^)]*\\)")
private val FencedCode = Regex("```[\\s\\S]*?```")
private val InlineCode = Regex("`[^`]*`")

fun extractFirstLink(text: String): String {
    if (text.isBlank()) return ""
    val cleaned = text
        .replace(ImageMarker, " ")
        .replace(MarkdownImage, " ")
        .replace(FencedCode, " ")
        .replace(InlineCode, " ")
    val match = LinkPattern.find(cleaned) ?: return ""
    val url = match.value.replace(TrailingJunk, "")
    if (url.length > MaxLinkLength) return ""
    return url
}

private const val MaxLinkLength = 2048
