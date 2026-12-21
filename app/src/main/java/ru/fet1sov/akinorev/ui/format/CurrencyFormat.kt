package ru.fet1sov.akinorev.ui.format

import ru.fet1sov.akinorev.model.AppCurrency
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

const val MinTopUpRubles: Double = 100.0
const val MaxTopUpRubles: Double = 100000.0
val QuickTopUpRubles: List<Double> = listOf(100.0, 300.0, 500.0, 1000.0, 3000.0)

fun convertFromRubles(value: Double, currency: AppCurrency): Double {
    val safe = if (value.isFinite()) value else 0.0
    return safe / currency.rate
}

fun convertToRubles(value: Double, currency: AppCurrency): Double {
    val safe = if (value.isFinite()) value else 0.0
    return safe * currency.rate
}

fun formatCurrencyAmount(
    value: Double,
    currency: AppCurrency,
    precise: Boolean = false,
): String {
    val safe = if (value.isFinite()) value else 0.0
    val sign = if (safe < 0) "-" else ""
    val absolute = abs(safe)
    val decimals = if (precise) max(currency.decimals, 2) else currency.decimals
    val isWhole = abs(absolute - absolute.roundToLong()) < 1e-9
    val text = if (isWhole && !precise) {
        absolute.roundToLong().toString()
    } else {
        BigDecimal.valueOf(absolute)
            .setScale(decimals, RoundingMode.HALF_UP)
            .toPlainString()
    }
    val dot = text.indexOf('.')
    val integerPart = if (dot >= 0) text.substring(0, dot) else text
    val fractionPart = if (dot >= 0) text.substring(dot + 1) else ""
    val grouped = integerPart.reversed().chunked(3).joinToString(" ").reversed()
    val body = if (fractionPart.isNotEmpty()) "$grouped.$fractionPart" else grouped
    return if (currency.prefix) {
        "$sign${currency.symbol}$body"
    } else {
        "$sign$body ${currency.symbol}"
    }
}

fun parseAmountInput(text: String): Double {
    val normalized = text.replace(" ", "").replace("\u00A0", "").replace(',', '.')
    val parsed = normalized.toDoubleOrNull() ?: return 0.0
    return if (parsed.isFinite() && parsed > 0) parsed else 0.0
}

fun roundForInput(value: Double, currency: AppCurrency): String {
    val safe = if (value.isFinite()) max(0.0, value) else 0.0
    return if (currency.decimals == 0) {
        safe.roundToLong().toString()
    } else {
        BigDecimal.valueOf(safe)
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    }
}

fun minTopUpAmount(currency: AppCurrency): Double =
    max(1.0, ceil(MinTopUpRubles / currency.rate))

fun maxTopUpAmount(currency: AppCurrency): Double =
    floor(MaxTopUpRubles / currency.rate)

fun quickTopUpAmounts(currency: AppCurrency): List<Double> {
    val min = minTopUpAmount(currency)
    return QuickTopUpRubles.map { rub ->
        val converted = rub / currency.rate
        val rounded = if (currency.decimals == 0) {
            (converted / 100.0).roundToInt().toDouble() * 100.0
        } else {
            max(1.0, converted.roundToInt().toDouble())
        }
        max(rounded, min)
    }
}

fun convertAmount(amount: Double, from: AppCurrency, to: AppCurrency): String {
    if (amount <= 0 || from == to) return roundForInput(amount, to)
    val rubles = convertToRubles(amount, from)
    return roundForInput(convertFromRubles(rubles, to), to)
}

fun formatRate(currency: AppCurrency): String =
    BigDecimal.valueOf(currency.rate).stripTrailingZeros().toPlainString()
