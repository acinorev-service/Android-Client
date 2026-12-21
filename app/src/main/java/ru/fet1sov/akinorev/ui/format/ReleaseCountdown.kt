package ru.fet1sov.akinorev.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import ru.fet1sov.akinorev.R

data class ReleaseCountdown(val pending: Boolean, val text: String)

@Composable
fun rememberReleaseCountdown(releaseAtMillis: Long?): ReleaseCountdown {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(releaseAtMillis) {
        while (releaseAtMillis != null) {
            delay(ReleaseTickMillis)
            now = System.currentTimeMillis()
        }
    }

    val leftMs = (releaseAtMillis ?: 0L) - now
    val pending = releaseAtMillis != null && leftMs > 0L
    val totalMinutes = if (pending) ((leftMs + 59_999L) / 60_000L).toInt() else 0
    val days = totalMinutes / 1440
    val text = when {
        !pending -> ""
        days >= 1 -> pluralStringResource(R.plurals.release_days, days, days)
        else -> stringResource(
            R.string.release_hours_minutes,
            (totalMinutes % 1440) / 60,
            totalMinutes % 60,
        )
    }
    return ReleaseCountdown(pending = pending, text = text)
}

private const val ReleaseTickMillis = 30_000L
