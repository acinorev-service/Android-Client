package ru.fet1sov.akinorev.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduledPostTest {
    private val now = 1_800_000_000_000L

    @Test
    fun validation_acceptsFutureWithinYear() {
        assertTrue(isValidScheduledPostTime(now + 60_000L, now))
        assertTrue(isValidScheduledPostTime(now + 24L * 60L * 60L * 1000L, now))
    }

    @Test
    fun validation_rejectsPastAndTooFarTime() {
        assertFalse(isValidScheduledPostTime(now + 59_000L, now))
        assertFalse(isValidScheduledPostTime(now + MaxScheduledPostAheadMillis + 1L, now))
    }

    @Test
    fun isoFormat_serializesUtcInstant() {
        assertEquals("2027-01-15T09:00:00Z", scheduledPostTimeIso(now + 3_600_000L))
    }
}
