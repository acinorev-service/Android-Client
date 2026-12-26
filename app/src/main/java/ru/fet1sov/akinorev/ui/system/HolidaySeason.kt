package ru.fet1sov.akinorev.ui.system

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

fun isHolidaySeason(date: LocalDate = LocalDate.now()): Boolean {
    return (date.monthValue == 12 && date.dayOfMonth >= 1) ||
        (date.monthValue == 1 && date.dayOfMonth <= 15)
}

fun millisUntilNextLocalMidnight(now: LocalDateTime = LocalDateTime.now()): Long {
    val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
    return Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1L)
}

@Composable
fun rememberHolidaySeason(): Boolean {
    var seasonActive by remember { mutableStateOf(isHolidaySeason()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(millisUntilNextLocalMidnight())
            seasonActive = isHolidaySeason()
        }
    }
    return seasonActive
}
