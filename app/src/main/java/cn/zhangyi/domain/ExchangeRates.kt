package cn.zhangyi.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

object ExchangeRates {
    // Federal Reserve Board H.10, November 20, 2026 observations.
    // https://www.federalreserve.gov/releases/h10/20261123/
    const val snapshotDate = "2026-11-20"

    private val unitsPerDollar = mapOf(
        "USD" to BigDecimal.ONE,
        "CNY" to BigDecimal("6.6770"),
        "JPY" to BigDecimal("158.7600"),
        "HKD" to BigDecimal("7.8370"),
        "TWD" to BigDecimal("32.9700"),
        "KRW" to BigDecimal("1342.4100"),
        "SGD" to BigDecimal("1.2893"),
        "CAD" to BigDecimal("1.4323"),
        "CHF" to BigDecimal("0.8394")
    )
    private val dollarsPerUnit = mapOf(
        "EUR" to BigDecimal("1.0981"),
        "GBP" to BigDecimal("1.3104"),
        "AUD" to BigDecimal("0.6639")
    )
    private val supported = unitsPerDollar.keys + dollarsPerUnit.keys

    private data class Ratio(val numerator: BigDecimal, val denominator: BigDecimal) {
        operator fun plus(other: Ratio) = Ratio(
            numerator * other.denominator + other.numerator * denominator,
            denominator * other.denominator
        )
    }

    private fun exactConversion(amount: Long, from: String, to: String): Ratio? {
        if (from !in supported || to !in supported) return null
        val original = BigDecimal.valueOf(amount, Money.digits(from))
        if (from == to) return Ratio(original, BigDecimal.ONE)
        return Ratio(
            original * (dollarsPerUnit[from] ?: BigDecimal.ONE) * (unitsPerDollar[to] ?: BigDecimal.ONE),
            (unitsPerDollar[from] ?: BigDecimal.ONE) * (dollarsPerUnit[to] ?: BigDecimal.ONE)
        )
    }

    /** Converts minor units to target major units, leaving currency rounding to the caller. */
    fun convert(amount: Long, from: String, to: String): BigDecimal? = exactConversion(amount, from, to)?.let {
        it.numerator.divide(it.denominator, MathContext.DECIMAL128)
    }

    /** Rounds only the final total. An unavailable rate leaves the full total unavailable. */
    fun total(rows: List<Totals>, currency: String): BigDecimal? {
        if (rows.isEmpty()) return null
        val sum = rows.fold(Ratio(BigDecimal.ZERO, BigDecimal.ONE)) { result, row ->
            val converted = exactConversion(row.amount, row.currency, currency) ?: return null
            result + converted
        }
        return sum.numerator.divide(sum.denominator, Money.digits(currency), RoundingMode.HALF_UP)
    }
}

fun Preferences.withRecentCurrency(currency: String): Preferences {
    require(currency in Money.currencies)
    return copy(recentCurrencies = listOf(currency) + recentCurrencies.filterNot { it == currency })
}
