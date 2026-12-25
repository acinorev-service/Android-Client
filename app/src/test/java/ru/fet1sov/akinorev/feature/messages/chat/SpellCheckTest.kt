package ru.fet1sov.akinorev.feature.messages.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpellCheckTest {
    @Test
    fun maskPreservesLengthAndMasksIgnoredTokens() {
        val input = "hi @user123 https://example.com/a [[img:0]] $EmojiPlaceholder слово"
        val masked = maskSpellCheckText(input)
        assertEquals(input.length, masked.length)
        assertTrue(masked.startsWith("hi "))
        assertFalse(masked.contains("@user123"))
        assertFalse(masked.contains("https://"))
        assertFalse(masked.contains("[[img:0]]"))
        assertFalse(masked.contains(EmojiPlaceholderChar))
        assertTrue(masked.contains("слово"))
    }

    @Test
    fun maskDoesNotChangeOffsetsOfPlainWords() {
        val input = "привет @someone мир"
        val masked = maskSpellCheckText(input)
        assertEquals(input.length, masked.length)
        assertEquals(input.indexOf("мир"), masked.indexOf("мир"))
        assertEquals(input.indexOf("привет"), masked.indexOf("привет"))
    }

    @Test
    fun chunksSkipTextWithoutLetters() {
        assertTrue(splitSpellCheckChunks("").isEmpty())
        assertTrue(splitSpellCheckChunks("123 456 !!! ###").isEmpty())
    }

    @Test
    fun chunksSplitLongTextAtWordBoundaries() {
        val text = List(60) { "слово" }.joinToString(" ")
        val chunks = splitSpellCheckChunks(text, maxLength = SpellChunkMaxLength)
        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.size > 1)
        var covered = 0
        chunks.forEach { chunk ->
            assertTrue(chunk.start >= 0)
            assertTrue(chunk.end <= text.length)
            assertTrue(chunk.start < chunk.end)
            assertTrue(chunk.end - chunk.start <= SpellChunkMaxLength)
            assertTrue(text.substring(chunk.start, chunk.end).any { it.isLetter() })
            covered += chunk.end - chunk.start
        }
        assertTrue(covered >= text.count { it.isLetter() })
    }

    @Test
    fun chunksPreserveOffsetsAfterLeadingPunctuation() {
        val text = "!!! привет мир"
        val chunks = splitSpellCheckChunks(text)
        assertEquals(1, chunks.size)
        assertEquals("привет".length + 1 + "мир".length, chunks[0].end - chunks[0].start)
        assertTrue(chunks[0].start > 0)
        assertEquals("привет", text.substring(chunks[0].start, chunks[0].start + "привет".length))
    }
}
