package ru.fet1sov.akinorev.ui.format

/**
 * Маркеры смайликов в тексте: `:name:` и `{{emoji:name}}`.
 * Второй вариант встречается в описании серверного API, поэтому поддерживаем оба.
 */
internal val EmojiMarkerRegex = Regex(
    "(^|\\s)(?:\\{\\{emoji:([a-zA-Z0-9_]{1,32})\\}\\}|:([a-zA-Z0-9_]{1,32}):)(?=\$|\\s|[.,!?])",
)

fun findEmojiNames(text: String): Set<String> {
    if (text.isBlank()) return emptySet()
    return buildSet {
        EmojiMarkerRegex.findAll(text).forEach { match ->
            val name = match.groupValues[2].ifBlank { match.groupValues[3] }.lowercase()
            if (name.isNotEmpty()) add(name)
        }
    }
}

fun isEmojiOnly(text: String): Boolean {
    if (text.isBlank()) return false
    if (EmojiMarkerRegex.find(text) == null) return false
    return EmojiMarkerRegex.replace(text, "").replace("\uFFFC", "").isBlank()
}
