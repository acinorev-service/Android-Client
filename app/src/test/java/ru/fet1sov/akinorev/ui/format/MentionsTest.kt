package ru.fet1sov.akinorev.ui.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MentionsTest {
    @Test
    fun extractsUniqueUsernamesOutsideCodeAndUrls() {
        val names = extractMentionedUsernames(
            "@alice привет @Bob и @alice, ссылка https://site/@user и `@code`",
        )
        assertEquals(listOf("alice", "Bob"), names)
        assertTrue(extractMentionedUsernames("@alice @bob @carol @dave").size == 3)
    }

    @Test
    fun specialMentionsDetectedAndNotInUsernames() {
        assertTrue(extractMentionedUsernames("@everyone @here @user").none { it == "everyone" || it == "here" })
        val (everyone, here) = findSpecialMentions("@everyone @here")
        assertTrue(everyone)
        assertTrue(here)
        val meta = buildMentionMeta("@alice @everyone")
        assertEquals(listOf("alice"), meta?.usernames)
        assertTrue(meta?.everyone == true)
        assertFalse(meta?.here == true)
        assertNull(buildMentionMeta("plain text"))
    }

    @Test
    fun marksTokensAndParsesThemBack() {
        val marked = markMentionTokens("hi @alice @everyone https://x.test/@bob `@code`")
        assertTrue(marked.contains("[[mention:alice]]"))
        assertTrue(marked.contains("[[mention-everyone]]"))
        assertTrue(marked.contains("https://x.test/@bob"))
        assertTrue(marked.contains("`@code`"))
        assertEquals("alice", parseMentionToken("[[mention:alice]]"))
        assertEquals("here", parseSpecialMentionToken("[[mention-here]]")?.kind)
    }

    @Test
    fun truncatesBioAndRemovesEmojiMarkers() {
        val bio = truncateBio("Привет :pepe: это очень длинное описание", 10)
        assertTrue(bio.startsWith("Привет это"))
        assertTrue(bio.endsWith("…"))
        assertFalse(bio.contains(":pepe:"))
        assertEquals("Коротко", truncateBio("Коротко", 20))
    }
}
