package ru.fet1sov.akinorev.ui.format

private val MentionRegex = Regex("(^|[^A-Za-z0-9_])@([A-Za-z0-9]{3,24})(?![A-Za-z0-9_])")
private val SpecialMentionRegex = Regex("(^|[^A-Za-z0-9_])@(everyone|here)(?![A-Za-z0-9_])", RegexOption.IGNORE_CASE)
private val CodeSplitRegex = Regex("```[\\s\\S]*?```|`[^`]*`")
private val MentionTokenRegex = Regex("\\[\\[mention:([A-Za-z0-9]{3,24})]]")
private val SpecialTokenRegex = Regex("\\[\\[mention-(everyone|here)]]")
private val BioEmojiRegex = Regex(":\\s*[a-zA-Z][a-zA-Z0-9_]{0,31}\\s*:")

const val MentionCardsLimit = 3
const val MentionSendLimit = 50
const val MentionBioMax = 12

data class MentionMeta(
    val usernames: List<String>,
    val everyone: Boolean,
    val here: Boolean,
) {
    val isEmpty: Boolean get() = usernames.isEmpty() && !everyone && !here
}

private fun isSpecialMention(name: String): Boolean {
    val value = name.lowercase()
    return value == "everyone" || value == "here"
}

private fun splitCode(text: String): List<String> {
    val parts = mutableListOf<String>()
    var last = 0
    CodeSplitRegex.findAll(text).forEach { match ->
        parts += text.substring(last, match.range.first)
        parts += match.value
        last = match.range.last + 1
    }
    parts += text.substring(last)
    return parts
}

private fun isInsideUrl(text: String, offset: Int): Boolean {
    if (offset <= 0) return false
    val prefix = text.substring(0, offset)
    val lastSpace = prefix.indexOfLast { it.isWhitespace() }
    val tail = if (lastSpace >= 0) prefix.substring(lastSpace + 1) else prefix
    return tail.startsWith("http://", ignoreCase = true) || tail.startsWith("https://", ignoreCase = true)
}

fun extractMentionedUsernames(text: String, limit: Int = MentionCardsLimit): List<String> {
    if (text.isBlank() || limit <= 0) return emptyList()
    val found = mutableListOf<String>()
    val seen = HashSet<String>()
    val parts = splitCode(text)
    for (index in parts.indices step 2) {
        val part = parts[index]
        MentionRegex.findAll(part).forEach { match ->
            val name = match.groupValues[2]
            if (name.isBlank() || isSpecialMention(name)) return@forEach
            if (isInsideUrl(part, match.range.first)) return@forEach
            val key = name.lowercase()
            if (seen.add(key)) {
                found += name
                if (found.size >= limit) return found
            }
        }
    }
    return found
}

fun findSpecialMentions(text: String): Pair<Boolean, Boolean> {
    if (text.isBlank()) return false to false
    var everyone = false
    var here = false
    val parts = splitCode(text)
    for (index in parts.indices step 2) {
        val part = parts[index]
        SpecialMentionRegex.findAll(part).forEach { match ->
            if (isInsideUrl(part, match.range.first)) return@forEach
            when (match.groupValues[2].lowercase()) {
                "everyone" -> everyone = true
                "here" -> here = true
            }
        }
    }
    return everyone to here
}

fun buildMentionMeta(text: String): MentionMeta? {
    val usernames = extractMentionedUsernames(text, MentionSendLimit)
    val (everyone, here) = findSpecialMentions(text)
    val meta = MentionMeta(usernames = usernames, everyone = everyone, here = here)
    return meta.takeUnless { it.isEmpty }
}

fun markMentionTokens(text: String, special: Boolean = true): String {
    if (text.isEmpty()) return text
    val parts = splitCode(text)
    val out = StringBuilder()
    parts.forEachIndexed { index, part ->
        if (index % 2 == 1) {
            out.append(part)
            return@forEachIndexed
        }
        var value = part
        if (special) {
            value = linkifySpecialMentions(value)
        }
        value = linkifyMentions(value)
        out.append(value)
    }
    return out.toString()
}

private fun linkifySpecialMentions(text: String): String {
    val matches = SpecialMentionRegex.findAll(text).toList()
    if (matches.isEmpty()) return text
    val out = StringBuilder()
    var last = 0
    for (match in matches) {
        if (isInsideUrl(text, match.range.first)) continue
        out.append(text, last, match.range.first)
        val lead = match.groupValues[1]
        out.append(lead)
        out.append("[[mention-").append(match.groupValues[2].lowercase()).append("]]")
        last = match.range.last + 1
    }
    out.append(text, last, text.length)
    return out.toString()
}

private fun linkifyMentions(text: String): String {
    val matches = MentionRegex.findAll(text).toList()
    if (matches.isEmpty()) return text
    val out = StringBuilder()
    var last = 0
    for (match in matches) {
        val name = match.groupValues[2]
        if (isSpecialMention(name) || isInsideUrl(text, match.range.first)) continue
        out.append(text, last, match.range.first)
        out.append(match.groupValues[1])
        out.append("[[mention:").append(name).append("]]")
        last = match.range.last + 1
    }
    out.append(text, last, text.length)
    return out.toString()
}

fun extractMentionNames(text: String): List<String> {
    if (text.isEmpty()) return emptyList()
    val names = LinkedHashSet<String>()
    MentionTokenRegex.findAll(text).forEach { match ->
        val name = match.groupValues[1]
        if (name.length >= 3) names += name
    }
    MentionRegex.findAll(text).forEach { match ->
        val name = match.groupValues[2]
        if (name.isBlank() || isSpecialMention(name)) return@forEach
        if (isInsideUrl(text, match.range.first)) return@forEach
        names += name
    }
    return names.toList()
}

fun truncateBio(text: String, max: Int = MentionBioMax): String {
    val clean = BioEmojiRegex.replace(text, " ").replace(Regex("\\s+"), " ").trim()
    val chars = clean.codePoints().toArray()
    if (chars.size <= max) return clean
    return String(chars, 0, max).trimEnd() + "…"
}

data class SpecialMentionToken(val kind: String)

fun parseSpecialMentionToken(text: String): SpecialMentionToken? {
    val match = SpecialTokenRegex.matchEntire(text) ?: return null
    val kind = match.groupValues[1].lowercase()
    return SpecialMentionToken(if (kind == "here") "here" else "everyone")
}

fun parseMentionToken(text: String): String? =
    MentionTokenRegex.matchEntire(text)?.groupValues?.getOrNull(1)
