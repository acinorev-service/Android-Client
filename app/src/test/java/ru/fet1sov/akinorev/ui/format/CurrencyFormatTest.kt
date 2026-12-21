package ru.fet1sov.akinorev.ui.format

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.fet1sov.akinorev.model.AppCurrency

class CurrencyFormatTest {
    @Test
    fun formatCurrencyAmount_usesSymbolPlacementAndDecimals() {
        assertEquals("1 234.50 ₽", formatCurrencyAmount(1234.5, AppCurrency.Rub, precise = true))
        assertEquals("$1 234.50", formatCurrencyAmount(1234.5, AppCurrency.Usd, precise = true))
        assertEquals("Br10.20", formatCurrencyAmount(10.2, AppCurrency.Byn, precise = true))
        assertEquals("526 ₸", formatCurrencyAmount(526.3, AppCurrency.Kzt))
        assertEquals("-100 ₽", formatCurrencyAmount(-100.0, AppCurrency.Rub))
    }

    @Test
    fun conversions_useCurrencyRates() {
        assertEquals(92.5, convertToRubles(1.0, AppCurrency.Usd), 0.0001)
        assertEquals(0.19, convertToRubles(1.0, AppCurrency.Kzt), 0.0001)
        assertEquals(10.0, convertFromRubles(925.0, AppCurrency.Usd), 0.0001)
    }

    @Test
    fun limits_matchWebLogic() {
        assertEquals(100.0, minTopUpAmount(AppCurrency.Rub), 0.0)
        assertEquals(100000.0, maxTopUpAmount(AppCurrency.Rub), 0.0)
        assertEquals(2.0, minTopUpAmount(AppCurrency.Usd), 0.0)
        assertEquals(1081.0, maxTopUpAmount(AppCurrency.Usd), 0.0)
        assertEquals(1.0, minTopUpAmount(AppCurrency.Eur), 0.0)
        assertEquals(996.0, maxTopUpAmount(AppCurrency.Eur), 0.0)
        assertEquals(4.0, minTopUpAmount(AppCurrency.Byn), 0.0)
        assertEquals(3460.0, maxTopUpAmount(AppCurrency.Byn), 0.0)
        assertEquals(527.0, minTopUpAmount(AppCurrency.Kzt), 0.0)
        assertEquals(526315.0, maxTopUpAmount(AppCurrency.Kzt), 0.0)
    }

    @Test
    fun quickAmounts_areConvertedAndRounded() {
        assertEquals(listOf(100.0, 300.0, 500.0, 1000.0, 3000.0), quickTopUpAmounts(AppCurrency.Rub))
        assertEquals(listOf(2.0, 3.0, 5.0, 11.0, 32.0), quickTopUpAmounts(AppCurrency.Usd))
        assertEquals(listOf(1.0, 3.0, 5.0, 10.0, 30.0), quickTopUpAmounts(AppCurrency.Eur))
        assertEquals(listOf(4.0, 10.0, 17.0, 35.0, 104.0), quickTopUpAmounts(AppCurrency.Byn))
        assertEquals(listOf(527.0, 1600.0, 2600.0, 5300.0, 15800.0), quickTopUpAmounts(AppCurrency.Kzt))
    }

    @Test
    fun parseAmountInput_acceptsCommaAndSpaces() {
        assertEquals(1000.5, parseAmountInput("1 000,50"), 0.0)
        assertEquals(300.0, parseAmountInput("300"), 0.0)
        assertEquals(0.0, parseAmountInput(""), 0.0)
        assertEquals(0.0, parseAmountInput("-5"), 0.0)
        assertEquals(0.0, parseAmountInput("abc"), 0.0)
    }

    @Test
    fun roundForInput_and_convertAmount() {
        assertEquals("5", roundForInput(5.0, AppCurrency.Usd))
        assertEquals("10.81", roundForInput(10.810810, AppCurrency.Usd))
        assertEquals("526", roundForInput(526.0, AppCurrency.Kzt))
        assertEquals("925", convertAmount(10.0, AppCurrency.Usd, AppCurrency.Rub))
        assertEquals("10.81", convertAmount(1000.0, AppCurrency.Rub, AppCurrency.Usd))
        assertEquals("1000", convertAmount(1000.0, AppCurrency.Rub, AppCurrency.Rub))
        assertEquals("", "")
    }

    @Test
    fun formatRate_stripsTrailingZeros() {
        assertEquals("1", formatRate(AppCurrency.Rub))
        assertEquals("92.5", formatRate(AppCurrency.Usd))
        assertEquals("100.4", formatRate(AppCurrency.Eur))
        assertEquals("28.9", formatRate(AppCurrency.Byn))
        assertEquals("0.19", formatRate(AppCurrency.Kzt))
    }
}
