package ru.fet1sov.akinorev.ui.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class HolidaySeasonTest {
    @Test
    fun inactiveOnNovember30AndActiveOnDecember1() {
        assertFalse(isHolidaySeason(LocalDate.of(2026, 11, 30)))
        assertTrue(isHolidaySeason(LocalDate.of(2026, 12, 1)))
    }

    @Test
    fun activeThroughWholeDecember() {
        for (day in 1..31) {
            assertTrue(isHolidaySeason(LocalDate.of(2026, 12, day)))
        }
    }

    @Test
    fun activeAcrossNewYearBoundary() {
        assertTrue(isHolidaySeason(LocalDate.of(2026, 12, 31)))
        assertTrue(isHolidaySeason(LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun activeFromJanuary1ThroughJanuary15() {
        for (day in 1..15) {
            assertTrue(isHolidaySeason(LocalDate.of(2027, 1, day)))
        }
    }

    @Test
    fun inactiveFromJanuary16() {
        assertFalse(isHolidaySeason(LocalDate.of(2027, 1, 16)))
        for (day in 16..31) {
            assertFalse(isHolidaySeason(LocalDate.of(2027, 1, day)))
        }
    }

    @Test
    fun inactiveInOtherMonths() {
        val months = listOf(2, 3, 4, 5, 6, 7, 8, 9, 10, 11)
        months.forEach { month ->
            assertFalse(isHolidaySeason(LocalDate.of(2026, month, 1)))
            assertFalse(isHolidaySeason(LocalDate.of(2026, month, 15)))
        }
    }

    @Test
    fun countsDownToNextLocalMidnight() {
        assertEquals(
            30_000L,
            millisUntilNextLocalMidnight(LocalDateTime.of(2026, 12, 1, 23, 59, 30)),
        )
        assertEquals(
            500L,
            millisUntilNextLocalMidnight(LocalDateTime.of(2027, 1, 15, 23, 59, 59, 500_000_000)),
        )
        assertTrue(
            millisUntilNextLocalMidnight(LocalDateTime.of(2026, 12, 1, 0, 0, 0)) > 0L,
        )
    }
}
