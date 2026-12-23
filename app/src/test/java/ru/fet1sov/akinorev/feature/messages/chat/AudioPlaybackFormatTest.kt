package ru.fet1sov.akinorev.feature.messages.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioPlaybackFormatTest {
    @Test
    fun formatPlaybackSpeed_formatsWholeAndFractionalSpeeds() {
        assertEquals("1×", formatPlaybackSpeed(1f))
        assertEquals("1.5×", formatPlaybackSpeed(1.5f))
        assertEquals("2×", formatPlaybackSpeed(2f))
    }

    @Test
    fun nextPlaybackSpeed_cyclesByClicks() {
        assertEquals(1.5f, nextPlaybackSpeed(1f), 0.001f)
        assertEquals(2f, nextPlaybackSpeed(1.5f), 0.001f)
        assertEquals(1f, nextPlaybackSpeed(2f), 0.001f)
        assertEquals(1.5f, nextPlaybackSpeed(0f), 0.001f)
    }
}
