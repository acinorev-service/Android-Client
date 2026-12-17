package ru.fet1sov.akinorev.ui.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatEmojiTest {
    @Test
    fun singleMarkerIsCaseInsensitiveTrimmed() {
        assertEquals("pepe", singleEmojiMarker(" :PePe: "))
        assertEquals("", singleEmojiMarker(":pepe: text"))
        assertEquals("", singleEmojiMarker("text"))
    }

    @Test
    fun detectsSingleUnicodeEmojiClusters() {
        assertTrue(isSingleEmojiText("😀"))
        assertTrue(isSingleEmojiText(" 👍🏽 "))
        assertTrue(isSingleEmojiText("👨‍👩‍👧‍👦"))
        assertTrue(isSingleEmojiText("🇷🇺"))
        assertFalse(isSingleEmojiText("😀😀"))
        assertFalse(isSingleEmojiText("😀a"))
        assertFalse(isSingleEmojiText(":pepe:"))
        assertFalse(isSingleEmojiText(""))
    }

    @Test
    fun stripsImageAndGameMarkers() {
        assertEquals("hello", stripImageMarkers("hello [[img:0]]"))
        assertEquals("hello", isImageMarkerOnly("[[img:1]] [[img:2]]").let { if (it) "hello" else "" })
        assertTrue(isImageMarkerOnly("[[img:1]] [[img:2]]"))
        assertFalse(isImageMarkerOnly("[[img:1]] text"))
        val invite = "[[mt-invite:game-1:ABCDE:1700000000000]] привет"
        assertEquals("привет", stripGameInviteMarkers(invite))
    }
}
