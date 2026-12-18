package ru.fet1sov.akinorev.model

import ru.fet1sov.akinorev.R

enum class AppCurrency(
    val code: String,
    val symbol: String,
    val nameRes: Int,
) {
    Rub("RUB", "₽", R.string.currency_rub),
    Usd("USD", "$", R.string.currency_usd),
    Eur("EUR", "€", R.string.currency_eur),
    Byn("BYN", "Br", R.string.currency_byn),
    Kzt("KZT", "₸", R.string.currency_kzt),
    ;

    companion object {
        const val DefaultCode = "RUB"

        fun fromCode(code: String?): AppCurrency =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: Rub
    }
}