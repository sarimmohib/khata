package com.sarim.khata.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecurringTest {

    @Test
    fun `daily and weekly step by whole days`() {
        assertEquals(20709L, Recurring.nextDate(20708L, RecurrenceUnit.DAILY, 1, null))
        assertEquals(20710L, Recurring.nextDate(20708L, RecurrenceUnit.DAILY, 2, null))
        assertEquals(20715L, Recurring.nextDate(20708L, RecurrenceUnit.WEEKLY, 1, null))
        assertEquals(20722L, Recurring.nextDate(20708L, RecurrenceUnit.WEEKLY, 2, null))
    }

    @Test
    fun `monthly keeps the day of month`() {
        // 2026-09-12 + 1 month = 2026-10-12
        val next = Recurring.nextDate(20708L, RecurrenceUnit.MONTHLY, 1, null)
        assertEquals(DateUtil.parseIso("2026-10-12"), next)
    }

    @Test
    fun `a 31st rule clamps to the last day of a shorter month`() {
        // 2026-01-31 + 1 month = 2026-02-28
        val jan31 = DateUtil.parseIso("2026-01-31")!!
        val next = Recurring.nextDate(jan31, RecurrenceUnit.MONTHLY, 1, null)
        assertEquals(DateUtil.parseIso("2026-02-28"), next)
    }

    @Test
    fun `a rule that has ended returns null`() {
        assertNull(Recurring.nextDate(20708L, RecurrenceUnit.WEEKLY, 1, endDate = 20710L))
        assertEquals(20715L, Recurring.nextDate(20708L, RecurrenceUnit.WEEKLY, 1, endDate = 20715L))
    }

    @Test
    fun `preview lists the next occurrences and stops at the end date`() {
        val rule = RecurrenceRule(
            id = "r1", personId = "p1", amount = 1000L, direction = Direction.GAVE,
            category = Categories.LOAN, tags = emptyList(), note = "",
            unit = RecurrenceUnit.WEEKLY, interval = 1, nextDate = 20708L, endDate = 20722L,
        )
        assertEquals(listOf(20708L, 20715L, 20722L), Recurring.preview(rule, count = 10))
    }

    @Test
    fun `due occurrences are the ones on or before today`() {
        val rule = RecurrenceRule(
            id = "r1", personId = "p1", amount = 1000L, direction = Direction.GAVE,
            category = Categories.LOAN, tags = emptyList(), note = "",
            unit = RecurrenceUnit.WEEKLY, interval = 1, nextDate = 20708L,
        )
        assertEquals(listOf(20708L, 20715L, 20722L), Recurring.dueOccurrences(rule, today = 20722L))
        assertEquals(listOf(20708L), Recurring.dueOccurrences(rule, today = 20708L))
        assertTrue(Recurring.dueOccurrences(rule, today = 20707L).isEmpty())
    }

    @Test
    fun `describe reads naturally`() {
        assertEquals("Every day", Recurring.describe(RecurrenceUnit.DAILY, 1))
        assertEquals("Every week", Recurring.describe(RecurrenceUnit.WEEKLY, 1))
        assertEquals("Every 2 weeks", Recurring.describe(RecurrenceUnit.WEEKLY, 2))
        assertEquals("Every 3 months", Recurring.describe(RecurrenceUnit.MONTHLY, 3))
        // A zero interval is treated as one, never as an infinite loop.
        assertEquals("Every month", Recurring.describe(RecurrenceUnit.MONTHLY, 0))
    }

    @Test
    fun `zero interval never loops forever`() {
        val rule = RecurrenceRule(
            id = "r1", personId = "p1", amount = 1000L, direction = Direction.GAVE,
            category = Categories.LOAN, tags = emptyList(), note = "",
            unit = RecurrenceUnit.DAILY, interval = 0, nextDate = 20708L,
        )
        assertTrue(Recurring.dueOccurrences(rule, today = 20710L).isNotEmpty())
        assertEquals(20709L, Recurring.nextDate(20708L, RecurrenceUnit.DAILY, 0, null))
    }

    @Test
    fun `dates round trip through epoch days`() {
        assertEquals(20708L, DateUtil.parseIso("2026-09-12"))
        assertEquals("2026-09-12", DateUtil.iso(20708L))
        assertEquals("2026-09-12", DateUtil.iso(DateUtil.parseIso("2026-09-12")!!))
        assertFalse(DateUtil.parseIso("not a date") != null)
    }
}
