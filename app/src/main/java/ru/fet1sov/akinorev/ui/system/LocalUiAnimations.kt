package ru.fet1sov.akinorev.ui.system

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

val LocalUiAnimationsEnabled = staticCompositionLocalOf { true }

val LocalHolidayDecorationsEnabled = staticCompositionLocalOf { true }

class HolidaySnowflakesSuppression {
    private var activeCount = 0
    var suppressed by mutableStateOf(false)
        private set

    fun acquire() {
        activeCount += 1
        suppressed = true
    }

    fun release() {
        activeCount = (activeCount - 1).coerceAtLeast(0)
        suppressed = activeCount > 0
    }
}

val LocalHolidaySnowflakesSuppression = staticCompositionLocalOf { HolidaySnowflakesSuppression() }
