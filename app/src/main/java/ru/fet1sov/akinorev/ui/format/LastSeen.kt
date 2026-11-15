package ru.fet1sov.akinorev.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import ru.fet1sov.akinorev.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun rememberNowTicker(): Long {
    val now = produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(TickMillis)
            value = System.currentTimeMillis()
        }
    }
    return now.value
}

@Composable
fun lastSeenText(
    lastSeenMillis: Long?,
    now: Long = rememberNowTicker(),
): String {
    if (lastSeenMillis == null || lastSeenMillis <= 0L) {
        return stringResource(R.string.messages_status_offline)
    }
    val diff = now - lastSeenMillis
    if (diff < 0L) return stringResource(R.string.messages_status_offline)

    return when {
        diff < MinuteMillis -> {
            val seconds = (diff / 1_000L).toInt().coerceAtLeast(1)
            pluralStringResource(R.plurals.messages_status_seconds_ago, seconds, seconds)
        }

        diff < HourMillis -> {
            val minutes = (diff / MinuteMillis).toInt()
            pluralStringResource(R.plurals.messages_status_minutes_ago, minutes, minutes)
        }

        diff < ThreeHoursMillis -> {
            val hours = (diff / HourMillis).toInt()
            pluralStringResource(R.plurals.messages_status_hours_ago, hours, hours)
        }

        diff < DayMillis -> stringResource(
            R.string.messages_status_was_at_time,
            formatClock(lastSeenMillis),
        )

        else -> {
            val days = (diff / DayMillis).toInt()
            when {
                days <= 1 -> stringResource(R.string.messages_status_one_day_offline)
                days < 7 -> pluralStringResource(
                    R.plurals.messages_status_days_offline,
                    days,
                    days,
                )

                days == 7 -> stringResource(R.string.messages_status_week_offline)
                else -> stringResource(
                    R.string.messages_status_since_date,
                    formatDate(lastSeenMillis),
                )
            }
        }
    }
}

@Composable
fun deviceLabel(device: String): String = when (device.lowercase(Locale.ROOT)) {
    "mobile" -> stringResource(R.string.messages_status_mobile)
    else -> stringResource(R.string.messages_status_desktop)
}

fun formatClock(millis: Long): String =
    ClockFormatter.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

private val ClockFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

fun formatDate(millis: Long): String {
    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    return DateFormatter.format(date)
}

private val DateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.getDefault())

@Composable
fun chatDateLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.messages_date_today)
    today.minusDays(1) -> stringResource(R.string.messages_date_yesterday)
    else -> DateFormatter.format(date)
}

@Composable
fun conversationTimeLabel(millis: Long?, today: LocalDate): String {
    if (millis == null || millis <= 0L) return ""
    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    return if (date == today) formatClock(millis) else ShortDateFormatter.format(date)
}

private val ShortDateFormatter = DateTimeFormatter.ofPattern("dd.MM", Locale.getDefault())

private const val TickMillis = 1_000L
private const val MinuteMillis = 60_000L
private const val HourMillis = 3_600_000L
private const val ThreeHoursMillis = 10_800_000L
private const val DayMillis = 86_400_000L
