package ru.fet1sov.akinorev.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.fet1sov.akinorev.ui.system.HolidaySnowflakesSuppression
import kotlin.math.PI

class HolidaySnowflakesTest {
    @Test
    fun doesNotPushOutsideCursorRadius() {
        val target = snowflakePushTarget(
            centerX = 300f,
            centerY = 50f,
            pointerX = 50f,
            pointerY = 50f,
            fallbackAngle = 0f,
            radiusPx = 200f,
            maxPushPx = 80f,
        )

        assertEquals(0f, target.x, 0f)
        assertEquals(0f, target.y, 0f)
    }

    @Test
    fun pushesAwayInOppositeDirections() {
        val right = snowflakePushTarget(
            centerX = 150f,
            centerY = 50f,
            pointerX = 50f,
            pointerY = 50f,
            fallbackAngle = 0f,
            radiusPx = 200f,
            maxPushPx = 80f,
        )
        val left = snowflakePushTarget(
            centerX = -50f,
            centerY = 50f,
            pointerX = 50f,
            pointerY = 50f,
            fallbackAngle = 0f,
            radiusPx = 200f,
            maxPushPx = 80f,
        )

        assertEquals(20f, right.x, 0.001f)
        assertEquals(0f, right.y, 0.001f)
        assertEquals(-20f, left.x, 0.001f)
        assertEquals(0f, left.y, 0.001f)
    }

    @Test
    fun pushesDiagonallyAwayFromPointer() {
        val target = snowflakePushTarget(
            centerX = 100f,
            centerY = 100f,
            pointerX = 0f,
            pointerY = 0f,
            fallbackAngle = 0f,
            radiusPx = 200f,
            maxPushPx = 80f,
        )

        assertTrue(target.x > 0f)
        assertTrue(target.y > 0f)
        assertEquals(target.x, target.y, 0.001f)
    }

    @Test
    fun usesFallbackDirectionAtPointerCenter() {
        val target = snowflakePushTarget(
            centerX = 50f,
            centerY = 50f,
            pointerX = 50f,
            pointerY = 50f,
            fallbackAngle = (PI / 2).toFloat(),
            radiusPx = 200f,
            maxPushPx = 80f,
        )

        assertEquals(0f, target.x, 0.001f)
        assertEquals(80f, target.y, 0.001f)
    }

    @Test
    fun pushStrengthGrowsCloserToPointer() {
        val near = snowflakePushTarget(60f, 50f, 50f, 50f, 0f, 200f, 80f)
        val farther = snowflakePushTarget(120f, 50f, 50f, 50f, 0f, 200f, 80f)

        assertTrue(near.x > farther.x)
        assertTrue(farther.x > 0f)
    }

    @Test
    fun tracksNestedGameWindowSuppression() {
        val suppression = HolidaySnowflakesSuppression()
        assertFalse(suppression.suppressed)

        suppression.acquire()
        assertTrue(suppression.suppressed)

        suppression.acquire()
        suppression.release()
        assertTrue(suppression.suppressed)

        suppression.release()
        assertFalse(suppression.suppressed)
    }
}
