package com.sarim.khata.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * Every amount in the app is an integer number of minor units (paisa for PKR).
 * Floating point is never used for money, so balances cannot drift.
 *
 * The v1 backup format stores amounts the same way (`16000` means Rs 160.00),
 * which is why the importer needs no scaling at all.
 */
object Money {

    /** 100 paisa = 1 rupee. */
    const val MINOR_PER_MAJOR = 100L

    /** Upper bound accepted for a single entry: 9,999,999,999.99. */
    const val MAX_MINOR = 999_999_999_99L

    private val ACCEPTED = Regex("^\\d{1,12}(\\.\\d{0,2})?$")

    /**
     * Parses what a person may type or what a file may contain into minor units.
     * Accepts `150`, `150.5`, `150.50`, `1,500`, `1 500`, `Rs 150`, `PKR 150`, `₨150`, `$150`.
     * Returns null for anything that is not a non-negative amount with at most two decimals.
     */
    fun parse(raw: String): Long? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        for (prefix in listOf("Rs.", "Rs", "PKR", "₨", "$", "€", "£")) {
            if (s.startsWith(prefix, ignoreCase = true)) {
                s = s.removePrefix(prefix).trim()
                break
            }
        }
        s = s.replace(",", "").replace(" ", "").replace(" ", "")
        if (!ACCEPTED.matches(s)) return null
        return try {
            val minor = BigDecimal(s).movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact()
            if (minor > MAX_MINOR) null else minor
        } catch (_: ArithmeticException) {
            null
        } catch (_: NumberFormatException) {
            null
        }
    }

    /** Parses, or throws — for internal callers that have already validated the text. */
    fun parseOrThrow(raw: String): Long =
        parse(raw) ?: throw IllegalArgumentException("Not a valid amount: $raw")

    /** `16000` -> `"160.00"`, with no grouping and always two decimals. */
    fun toPlain(minor: Long): String = BigDecimal.valueOf(minor, 2).toPlainString()

    /** `16000` -> `"1,600.00"` in the given locale. */
    fun toGrouped(minor: Long, locale: Locale = Locale.getDefault()): String {
        val nf = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
            isGroupingUsed = true
        }
        return nf.format(BigDecimal.valueOf(minor, 2))
    }

    /** `16000` -> `"1,600"` when the amount is whole, `"1,600.50"` otherwise. */
    fun toCompact(minor: Long, locale: Locale = Locale.getDefault()): String {
        val whole = minor % MINOR_PER_MAJOR == 0L
        val nf = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = if (whole) 0 else 2
            maximumFractionDigits = 2
            isGroupingUsed = true
        }
        return nf.format(BigDecimal.valueOf(minor, 2))
    }

    /** Prefix with the configured symbol, e.g. `Rs 1,600.00`. */
    fun display(minor: Long, symbol: String, locale: Locale = Locale.getDefault()): String =
        if (symbol.isBlank()) toGrouped(minor, locale) else "$symbol ${toGrouped(minor, locale)}"

    /** Percentage of [part] against [whole], to one decimal, or 0 when [whole] is 0. */
    fun percent(part: Long, whole: Long): Double =
        if (whole == 0L) 0.0 else part.toDouble() * 100.0 / whole.toDouble()

    /** `a / n` split evenly in minor units, with the remainder handed to the first buckets. */
    fun splitEvenly(total: Long, buckets: Int): List<Long> {
        require(buckets > 0) { "buckets must be positive" }
        val base = total / buckets
        val remainder = (total - base * buckets).toInt()
        return List(buckets) { i -> if (i < remainder) base + 1 else base }
    }
}
