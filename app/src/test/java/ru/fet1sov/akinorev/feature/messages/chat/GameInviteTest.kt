package ru.fet1sov.akinorev.feature.messages.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameInviteTest {
    @Test
    fun buildAndParseMarker_roundTripsGameRoomAndTime() {
        val marker = buildGameInviteMarker("game-1", "ab12cd", 1_700_000_000_000L)

        assertEquals("[[mt-invite:game-1:AB12CD:1700000000000]]", marker)
        val parsed = parseGameInvite("Приглашаю в игру.\n\n$marker")
        assertEquals("game-1", parsed?.gameId)
        assertEquals("AB12CD", parsed?.room)
        assertEquals(1_700_000_000_000L, parsed?.createdAtMillis)
    }

    @Test
    fun stripMarkers_removesInviteAndTrimsExtraNewlines() {
        val marker = buildGameInviteMarker("game-1", "AB12CD", 1_700_000_000_000L)

        assertEquals("Приглашаю в игру.", stripGameInviteMarkers("Приглашаю в игру.\n\n$marker"))
    }

    @Test
    fun parseGameInvite_returnsNullForInvalidText() {
        assertNull(parseGameInvite(""))
        assertNull(parseGameInvite("[[mt-invite:game-1:ab:1700000000000]]"))
        assertNull(parseGameInvite("[[mt-invite:game-1:AB12CD:0]]"))
    }

    @Test
    fun isGameInviteExpired_respectsTtl() {
        val createdAt = 1_700_000_000_000L
        assertTrue(isGameInviteExpired(createdAt, createdAt + GameInviteTtlMillis + 1))
    }
}
