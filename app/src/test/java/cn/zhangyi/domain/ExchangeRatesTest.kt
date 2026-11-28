package cn.zhangyi.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class ExchangeRatesTest {
    @Test
    fun supportsEveryCurrencyPairAndRespectsMinorUnits() {
        Money.currencies.forEach { source ->
            Money.currencies.forEach { target ->
                assertNotNull("$source to $target", ExchangeRates.convert(1, source, target))
            }
        }
        assertEquals("6.677", ExchangeRates.convert(100, "USD", "CNY")?.stripTrailingZeros()?.toPlainString())
        assertEquals("1.0981", ExchangeRates.convert(100, "EUR", "USD")?.stripTrailingZeros()?.toPlainString())
        assertEquals(BigDecimal("150"), ExchangeRates.convert(150, "JPY", "JPY"))
        assertNull(ExchangeRates.convert(100, "XXX", "USD"))
    }

    @Test
    fun roundsOnceAfterSummingCurrencies() {
        val monthly = listOf(Totals("USD", 1), Totals("EUR", 1))
        assertEquals(BigDecimal("3"), ExchangeRates.total(monthly, "JPY"))
        assertEquals(BigDecimal("7.00"), ExchangeRates.total(listOf(Totals("TWD", 27475)), "CHF"))
        assertNull(ExchangeRates.total(emptyList(), "JPY"))
        assertNull(ExchangeRates.total(monthly + Totals("XXX", 1), "JPY"))
    }

    @Test
    fun selectingACurrencyAgainMovesItToFrontWithoutDuplicates() {
        val preferences = Preferences().withRecentCurrency("CNY").withRecentCurrency("EUR").withRecentCurrency("CNY")
        assertEquals(listOf("CNY", "EUR"), preferences.recentCurrencies)
    }
}
