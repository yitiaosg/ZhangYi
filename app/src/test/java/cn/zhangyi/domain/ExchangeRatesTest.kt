package cn.zhangyi.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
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

    @Test fun manuallyCalibratedCrossRatesAndSettingsOnlyBackups() {
        val rates = mapOf("EUR" to "0.8", "CNY" to "7.2")
        assertEquals("9", ExchangeRates.convert(100, "EUR", "CNY", rates)?.stripTrailingZeros()?.toPlainString())
        assertEquals(BigDecimal("2.00"), ExchangeRates.total(listOf(Totals("EUR", 80), Totals("CNY", 720)), "USD", rates))
        val prefs = Preferences(groupByCategory = true, exchangeRateOverrides = rates)
        val backup = BackupCodec.decode(BackupCodec.encode(null, prefs))
        assertNull(backup.data)
        assertEquals(prefs, backup.settings)
        assertFalse(ExchangeRates.isValidOverrides(mapOf("USD" to "2")))
        assertThrows(IllegalArgumentException::class.java) { ExchangeRates.parseUnitsPerUsd("0") }
        assertThrows(IllegalArgumentException::class.java) { ExchangeRates.parseUnitsPerUsd("1e3") }
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.encode(null, null) }
    }
}
