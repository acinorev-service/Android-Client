package ru.fet1sov.akinorev.ui.format

private val SingleMarkerRegex = Regex("^:([a-zA-Z0-9_]{1,32}):$")

fun singleEmojiMarker(text: String): String =
    SingleMarkerRegex.matchEntire(text.trim())?.groupValues?.getOrNull(1)?.lowercase().orEmpty()

private fun isRegionalIndicator(cp: Int): Boolean = cp in 0x1F1E6..0x1F1FF

private fun isEmojiBase(cp: Int): Boolean =
    cp in 0x1F000..0x1FAFF ||
        cp in 0x2600..0x27BF ||
        cp in 0x2300..0x23FF ||
        cp in 0x2B00..0x2BFF ||
        cp == 0x203C ||
        cp == 0x2049 ||
        cp == 0x2122 ||
        cp == 0x2139 ||
        cp == 0x3030 ||
        cp == 0x303D ||
        cp == 0x3297 ||
        cp == 0x3299 ||
        isRegionalIndicator(cp)

private fun isModifierOrJoin(cp: Int): Boolean =
    cp == 0xFE0F ||
        cp == 0xFE0E ||
        cp == 0x200D ||
        cp in 0x1F3FB..0x1F3FF ||
        cp in 0xE0020..0xE007F

private fun graphemeCount(text: String): Int {
    val cps = text.codePoints().toArray()
    var count = 0
    var index = 0
    while (index < cps.size) {
        val cp = cps[index]
        if (isModifierOrJoin(cp)) {
            index++
            continue
        }
        count++
        index++
        if (isRegionalIndicator(cp) && index < cps.size && isRegionalIndicator(cps[index])) {
            index++
        }
        while (index < cps.size) {
            val next = cps[index]
            if (next == 0x200D) {
                index++
                if (index < cps.size) index++
                continue
            }
            if (isModifierOrJoin(next)) {
                index++
                continue
            }
            break
        }
    }
    return count
}

fun isSingleEmojiText(text: String): Boolean {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return false
    val cps = trimmed.codePoints().toArray()
    if (cps.any { Character.isLetterOrDigit(it) }) return false
    if (cps.none { isEmojiBase(it) }) return false
    return graphemeCount(trimmed) == 1
}

fun isImageMarkerOnly(text: String): Boolean {
    if (text.isBlank()) return false
    val stripped = ImageMarkerOnlyRegex.replace(text, "").trim()
    return stripped.isEmpty()
}

private val ImageMarkerOnlyRegex = Regex("(\\[\\[img:\\d+]]\\s*)+")

fun stripImageMarkers(text: String): String =
    text.replace(Regex("\\[\\[img:\\d+]]"), "").trim()

private val GameInviteMarkerRegex = Regex(
    "\\[\\[mt-invite:[A-Za-z0-9-]{1,64}:[A-Z0-9]{3,12}:\\d{10,16}]]",
)

fun stripGameInviteMarkers(text: String): String =
    text.replace(GameInviteMarkerRegex, "").replace(Regex("\\n{3,}"), "\n\n").trim()
