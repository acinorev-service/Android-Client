package ru.fet1sov.akinorev.ui.format

/**
 * Ссылки в тексте сообщения — аналог autolink из utils/markdown.ts веб-клиента.
 * Голые адреса `https://…` и `www.…` превращаются в кликабельные, хвостовая
 * пунктуация в адрес не входит.
 */
data class MessageLink(
    val start: Int,
    val end: Int,
    val url: String,
)

private val UrlPattern = Regex("(https?://|www\\.)[^\\s<>\"'`«»]+", RegexOption.IGNORE_CASE)
private val TrailingJunk = Regex("[.,;:!?)\\]}>\"'»…]+$")
private val ImageMarker = Regex("\\[\\[img:\\d+]]")
private val InlineCode = Regex("`[^`]*`")
private val FencedCode = Regex("```[\\s\\S]*?```")
private const val MaxLinkLength = 2048

fun findMessageLinks(text: String): List<MessageLink> {
    if (text.isEmpty()) return emptyList()

    val hidden = mutableListOf<IntRange>()
    FencedCode.findAll(text).forEach { hidden += it.range }
    InlineCode.findAll(text).forEach { hidden += it.range }
    ImageMarker.findAll(text).forEach { hidden += it.range }

    val links = mutableListOf<MessageLink>()
    UrlPattern.findAll(text).forEach { match ->
        if (hidden.any { match.range.first >= it.first && match.range.first <= it.last }) return@forEach
        val raw = match.value.replace(TrailingJunk, "")
        if (raw.isEmpty()) return@forEach
        val url = if (raw.startsWith("www.", ignoreCase = true)) "https://$raw" else raw
        if (url.length > MaxLinkLength) return@forEach
        val end = match.range.first + raw.length
        if (end <= match.range.first) return@forEach
        links += MessageLink(start = match.range.first, end = end, url = url)
    }
    return links
}
