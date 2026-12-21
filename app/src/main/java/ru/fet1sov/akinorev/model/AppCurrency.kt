package ru.fet1sov.akinorev.model

import ru.fet1sov.akinorev.R

enum class AppCurrency(
    val code: String,
    val symbol: String,
    val nameRes: Int,
    val rate: Double,
    val decimals: Int,
    val prefix: Boolean,
) {
    Rub("RUB", "₽", R.string.currency_rub, 1.0, 2, false),
    Usd("USD", "$", R.string.currency_usd, 92.5, 2, true),
    Eur("EUR", "€", R.string.currency_eur, 100.4, 2, true),
    Byn("BYN", "Br", R.string.currency_byn, 28.9, 2, true),
    Kzt("KZT", "₸", R.string.currency_kzt, 0.19, 0, false),
    ;

    companion object {
        const val DefaultCode = "RUB"

        fun fromCode(code: String?): AppCurrency =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: Rub
    }
}
