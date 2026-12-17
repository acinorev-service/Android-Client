package ru.fet1sov.akinorev.ui.icons

import java.util.Locale

fun deviceIconKind(device: String): AppIconKind? = when (device.trim().lowercase(Locale.ROOT)) {
    "" -> null
    "mobile" -> AppIconKind.Phone
    else -> AppIconKind.Monitor
}

const val PhoneIconAspectRatio: Float = 19f / 26f
