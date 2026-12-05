package com.sarim.khata.domain

import java.time.LocalDate

enum class RecurrenceUnit(val label: String, val days: Long?) {
    DAILY("Daily", 1L),
    WEEKLY("Weekly", 7L),
    MONTHLY("Monthly", null),
    YEARLY("Yearly", null),
}

/** A rule that generates the same entry again and again. */
data class RecurrenceRule(
    val id: String,
    val personId: String,
    val amount: Long,
    val direction: Direction,
    val category: String,
    val tags: List<String>,
    val note: String,
    val unit: RecurrenceUnit,
    val interval: Int = 1,
    val nextDate: Long,
    val endDate: Long? = null,
    val active: Boolean = true,
    val lastGenerated: Long? = null,
) {
    val every: Int get() = interval.coerceAtLeast(1)
}

/** Pure date maths for recurring rules; no Android, so it is unit-tested directly. */
object Recurring {

    /** The occurrence after [from], or null when the rule has ended. */
    fun nextDate(from: Long, unit: RecurrenceUnit, interval: Int, endDate: Long?): Long? {
        val step = interval.coerceAtLeast(1)
        val next = when (unit) {
            RecurrenceUnit.DAILY -> from + step
            RecurrenceUnit.WEEKLY -> from + step * 7L
            RecurrenceUnit.MONTHLY -> {
                val d = DateUtil.fromEpochDay(from).plusMonths(step.toLong())
                clampToMonth(d)
            }
            RecurrenceUnit.YEARLY -> {
                val d = DateUtil.fromEpochDay(from).plusYears(step.toLong())
                clampToMonth(d)
            }
        }
        return if (endDate != null && next > endDate) null else next
    }

    /** Keeps a 31st-of-month rule on the last day of a shorter month. */
    private fun clampToMonth(date: LocalDate): Long {
        val lastDay = date.withDayOfMonth(1).plusMonths(1).minusDays(1).dayOfMonth
        return date.withDayOfMonth(minOf(date.dayOfMonth, lastDay)).toEpochDay()
    }

    /** The next [count] occurrences from [rule.nextDate], for the preview. */
    fun preview(rule: RecurrenceRule, count: Int = 5, from: Long = rule.nextDate): List<Long> {
        val out = mutableListOf<Long>()
        var cursor = from
        repeat(count) {
            if (rule.endDate != null && cursor > rule.endDate) return out
            out += cursor
            cursor = nextDate(cursor, rule.unit, rule.interval, rule.endDate) ?: return out
        }
        return out
    }

    /** Occurrences that are due on or before [today], oldest first. */
    fun dueOccurrences(rule: RecurrenceRule, today: Long = DateUtil.todayEpochDay()): List<Long> {
        val out = mutableListOf<Long>()
        var cursor = rule.nextDate
        var guard = 0
        while (cursor <= today && guard < 500) {
            if (rule.endDate != null && cursor > rule.endDate) break
            out += cursor
            cursor = nextDate(cursor, rule.unit, rule.interval, rule.endDate) ?: break
            guard++
        }
        return out
    }

    /** Human label: "Every 2 weeks". */
    fun describe(unit: RecurrenceUnit, interval: Int): String {
        val n = interval.coerceAtLeast(1)
        val singular = when (unit) {
            RecurrenceUnit.DAILY -> "day"
            RecurrenceUnit.WEEKLY -> "week"
            RecurrenceUnit.MONTHLY -> "month"
            RecurrenceUnit.YEARLY -> "year"
        }
        return if (n == 1) "Every $singular" else "Every $n ${singular}s"
    }
}
