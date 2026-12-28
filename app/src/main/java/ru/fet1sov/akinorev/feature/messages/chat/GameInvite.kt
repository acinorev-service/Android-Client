package ru.fet1sov.akinorev.feature.messages.chat

/**
 * Приглашение в игру — маркер `[[mt-invite:gameId:ROOM:createdAt]]` внутри текста
 * сообщения, как в utils/gameInvite.ts веб-клиента.
 */
internal data class GameInviteRaw(
    val gameId: String,
    val room: String,
    val createdAtMillis: Long,
)

internal val GameInviteTtlMillis = 2 * 60 * 60 * 1000L
internal const val GameInviteGraceMillis = 30_000L

private val GameInviteMarker = Regex(
    "\\[\\[mt-invite:([A-Za-z0-9-]{1,64}):([A-Z0-9]{3,12}):(\\d{10,16})]]",
)

internal fun buildGameInviteMarker(
    gameId: String,
    room: String,
    createdAtMillis: Long = System.currentTimeMillis(),
): String = "[[mt-invite:$gameId:${room.uppercase()}:$createdAtMillis]]"

internal fun parseGameInvite(text: String): GameInviteRaw? {
    if (text.isEmpty()) return null
    val match = GameInviteMarker.find(text) ?: return null
    val createdAt = match.groupValues[3].toLongOrNull() ?: return null
    if (createdAt <= 0) return null
    return GameInviteRaw(
        gameId = match.groupValues[1],
        room = match.groupValues[2],
        createdAtMillis = createdAt,
    )
}

internal fun stripGameInviteMarkers(text: String): String {
    if (!text.contains("[[mt-invite:")) return text
    return GameInviteMarker.replace(text, "")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()
}

internal fun isGameInviteExpired(createdAtMillis: Long, now: Long): Boolean =
    now - createdAtMillis > GameInviteTtlMillis
