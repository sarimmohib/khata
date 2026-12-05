package com.sarim.khata.domain

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Dates are stored as epoch days, exactly as the v1 backup stores them
 * (`"date": 20708` is 2026-09-12). Nothing here converts to a time zone unless
 * a wall-clock instant is genuinely needed.
 */
object DateUtil {

    val EPOCH: LocalDate = LocalDate.of(1970, 1, 1)

    fun today(zone: ZoneId = ZoneId.systemDefault()): LocalDate = LocalDate.now(zone)

    fun todayEpochDay(zone: ZoneId = ZoneId.systemDefault()): Long = today(zone).toEpochDay()

    fun toEpochDay(date: LocalDate): Long = date.toEpochDay()

    fun fromEpochDay(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

    fun fromEpochDayOrNull(epochDay: Long?): LocalDate? = epochDay?.let { LocalDate.ofEpochDay(it) }

    /** `yyyy-MM-dd`, the format the CSV export uses. */
    fun iso(epochDay: Long): String = fromEpochDay(epochDay).format(ISO)

    fun parseIso(text: String): Long? = try {
        LocalDate.parse(text.trim(), ISO).toEpochDay()
    } catch (_: Exception) {
        // Accept a few other spellings people paste in.
        val alt = listOf("d/M/yyyy", "dd/MM/yyyy", "M/d/yyyy", "dd-MM-yyyy", "d MMM yyyy", "MMM d, yyyy")
            .firstNotNullOfOrNull { pattern ->
                try {
                    LocalDate.parse(text.trim(), DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
                        .toEpochDay()
                } catch (_: Exception) {
                    null
                }
            }
        alt
    }

    fun formatMedium(epochDay: Long, locale: Locale = Locale.getDefault()): String =
        fromEpochDay(epochDay).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

    fun formatShort(epochDay: Long, locale: Locale = Locale.getDefault()): String =
        fromEpochDay(epochDay).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale))

    fun formatMonth(epochDay: Long, locale: Locale = Locale.getDefault()): String =
        fromEpochDay(epochDay).format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))

    fun formatYearMonth(year: Int, month: Int, locale: Locale = Locale.getDefault()): String =
        LocalDate.of(year, month, 1).format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))

    /** Whole days from [from] to [to]; negative when [to] is in the past. */
    fun daysBetween(from: Long, to: Long): Long = to - from

    fun daysAgo(epochDay: Long, now: Long = todayEpochDay()): Long = now - epochDay

    fun isOverdue(dueDate: Long?, now: Long = todayEpochDay()): Boolean =
        dueDate != null && dueDate < now

    fun startOfWeek(epochDay: Long): Long {
        val d = fromEpochDay(epochDay)
        return d.minusDays((d.dayOfWeek.value - 1).toLong()).toEpochDay()
    }

    fun startOfMonth(epochDay: Long): Long = fromEpochDay(epochDay).withDayOfMonth(1).toEpochDay()

    fun endOfMonth(epochDay: Long): Long =
        fromEpochDay(epochDay).withDayOfMonth(1).plusMonths(1).minusDays(1).toEpochDay()

    fun startOfYear(epochDay: Long): Long = fromEpochDay(epochDay).withDayOfYear(1).toEpochDay()

    /** Inclusive range end for a period starting at [start] and lasting [days]. */
    fun endOfRange(start: Long, days: Long): Long = start + days - 1

    private val ISO: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH)
}

/** Calendar periods offered by insights and reports. */
enum class Period(val label: String) {
    THIS_WEEK("This week"),
    THIS_MONTH("This month"),
    THIS_QUARTER("This quarter"),
    THIS_YEAR("This year"),
    LAST_30_DAYS("Last 30 days"),
    LAST_90_DAYS("Last 90 days"),
    ALL("All time"),
    CUSTOM("Custom");

    /** Inclusive epoch-day range; `null` end means "no upper bound". */
    fun range(now: Long = DateUtil.todayEpochDay()): LongRange? = when (this) {
        THIS_WEEK -> DateUtil.startOfWeek(now)..now
        THIS_MONTH -> DateUtil.startOfMonth(now)..now
        THIS_QUARTER -> {
            val d = DateUtil.fromEpochDay(now)
            val qStartMonth = ((d.monthValue - 1) / 3) * 3 + 1
            LocalDate.of(d.year, qStartMonth, 1).toEpochDay()..now
        }
        THIS_YEAR -> DateUtil.startOfYear(now)..now
        LAST_30_DAYS -> (now - 29)..now
        LAST_90_DAYS -> (now - 89)..now
        ALL, CUSTOM -> null
    }

    /** The same length of time immediately before [range], for comparisons. */
    fun previousRange(now: Long = DateUtil.todayEpochDay()): LongRange? {
        val r = range(now) ?: return null
        val length = r.last - r.first + 1
        return (r.first - length)..(r.first - 1)
    }
}
