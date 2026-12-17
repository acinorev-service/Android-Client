package ru.fet1sov.akinorev.model

import java.time.Instant

const val MinScheduledPostDelayMillis = 60_000L
const val MaxScheduledPostAheadMillis = 365L * 24L * 60L * 60L * 1000L

fun isValidScheduledPostTime(
    millis: Long,
    nowMillis: Long = System.currentTimeMillis(),
): Boolean = millis >= nowMillis + MinScheduledPostDelayMillis &&
    millis <= nowMillis + MaxScheduledPostAheadMillis

fun scheduledPostTimeIso(millis: Long): String = Instant.ofEpochMilli(millis).toString()
