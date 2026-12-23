package ru.fet1sov.akinorev.feature.messages.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoDurationFormatTest {
    @Test
    fun formatVideoDuration_formatsSecondsMinutesAndHours() {
        assertEquals("0:00", formatVideoDuration(0L))
        assertEquals("0:03", formatVideoDuration(3000L))
        assertEquals("1:05", formatVideoDuration(65_000L))
        assertEquals("59:59", formatVideoDuration(3_599_000L))
        assertEquals("1:00:00", formatVideoDuration(3_600_000L))
        assertEquals("1:01:01", formatVideoDuration(3_661_000L))
        assertEquals("0:00", formatVideoDuration(-1_000L))
    }

    @Test
    fun resolveVideoDurationMs_prefersPlayerDurationAndFallsBackToAttachment() {
        assertEquals(12_000L, resolveVideoDurationMs(12_000, 3_000L))
        assertEquals(3_000L, resolveVideoDurationMs(0, 3_000L))
        assertEquals(3_000L, resolveVideoDurationMs(-1, 3_000L))
        assertEquals(0L, resolveVideoDurationMs(0, 0L))
        assertEquals(0L, resolveVideoDurationMs(-5, -10L))
    }
}
