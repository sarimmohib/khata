package com.sarim.khata.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The add-as-you-go rule, stated as tests.
 *
 * The user's own example: "if I give someone 300 that means when he pays it back,
 * I have to add 300 with an 'I took' status."
 */
class LedgerTest {

    private fun entry(
        id: String,
        amount: Long,
        direction: Direction,
        date: Long = 20708L,
        kind: EntryKind = EntryKind.NORMAL,
        note: String = "",
    ) = LedgerEntry(
        id = id,
        personId = "p1",
        amount = amount,
        direction = direction,
        kind = kind,
        category = Categories.FOOD,
        date = date,
        createdAt = date,
        note = note,
    )

    @Test
    fun `giving 300 leaves them owing 300`() {
        val gave = entry("a", 30000L, Direction.GAVE)
        assertEquals(30000L, Ledger.balance(listOf(gave)))
        assertTrue(Ledger.summarize(listOf(gave)).theyOweMe)
    }

    @Test
    fun `paying back 300 as I took clears the balance`() {
        val gave = entry("a", 30000L, Direction.GAVE)
        val took = entry("b", 30000L, Direction.TOOK, date = 20709L, kind = EntryKind.SETTLEMENT)
        val entries = listOf(gave, took)
        assertEquals(0L, Ledger.balance(entries))
        val summary = Ledger.summarize(entries)
        assertTrue(summary.isSettled)
        assertEquals(30000L, summary.gave)
        assertEquals(30000L, summary.took)
    }

    @Test
    fun `full settlement produces the opposite entry for the exact balance`() {
        val draft = Ledger.fullSettlement("p1", 30000L, date = 20710L)
        assertNotNull(draft)
        assertEquals(Direction.TOOK, draft!!.direction)
        assertEquals(30000L, draft.amount)
    }

    @Test
    fun `a balance I owe settles as I gave`() {
        val draft = Ledger.fullSettlement("p1", -45000L, date = 20710L)
        assertNotNull(draft)
        assertEquals(Direction.GAVE, draft!!.direction)
        assertEquals(45000L, draft.amount)
    }

    @Test
    fun `a settled balance has nothing left to settle`() {
        assertNull(Ledger.fullSettlement("p1", 0L))
    }

    @Test
    fun `partial repayment leaves the remainder owing`() {
        val entries = listOf(
            entry("a", 30000L, Direction.GAVE),
            entry("b", 12000L, Direction.TOOK, date = 20709L),
        )
        assertEquals(18000L, Ledger.balance(entries))
        assertFalse(Ledger.summarize(entries).isSettled)
    }

    @Test
    fun `repaying one entry uses the opposite direction and links back`() {
        val gave = entry("a", 30000L, Direction.GAVE)
        val draft = Ledger.repayEntry(gave)
        assertEquals(Direction.TOOK, draft.direction)
        assertEquals(30000L, draft.amount)
        assertEquals(listOf("a"), draft.links)
    }

    @Test
    fun `repay amount is capped at the entry amount`() {
        val gave = entry("a", 30000L, Direction.GAVE)
        assertEquals(30000L, Ledger.repayEntry(gave, amount = 99999L).amount)
        assertEquals(1L, Ledger.repayEntry(gave, amount = 0L).amount)
    }

    @Test
    fun `allocation pays the oldest entry first on both sides`() {
        val entries = listOf(
            entry("a", 10000L, Direction.GAVE, date = 20701L),
            entry("b", 10000L, Direction.GAVE, date = 20702L),
            entry("c", 15000L, Direction.TOOK, date = 20703L),
        )
        val allocation = Ledger.allocate(entries)
        // What I took pays the oldest "I gave" entries first.
        assertEquals(10000L, allocation["a"]!!.paid)
        assertEquals(5000L, allocation["b"]!!.paid)
        assertEquals(5000L, allocation["b"]!!.remaining)
        // What I gave pays the oldest "I took" entries first.
        assertEquals(15000L, allocation["c"]!!.paid)
        assertEquals(0L, allocation["c"]!!.remaining)
        // The invariant: open gave minus open took equals the balance.
        val openGave = allocation.values.filter { it.entry.direction == Direction.GAVE }.sumOf { it.remaining }
        val openTook = allocation.values.filter { it.entry.direction == Direction.TOOK }.sumOf { it.remaining }
        assertEquals(Ledger.balance(entries), openGave - openTook)
    }

    @Test
    fun `an entry is never shown as more paid than its own amount`() {
        val entries = listOf(
            entry("a", 10000L, Direction.GAVE, date = 20701L),
            entry("b", 50000L, Direction.TOOK, date = 20702L),
        )
        val allocation = Ledger.allocate(entries)
        assertTrue(allocation.values.all { it.paid in 0L..it.entry.amount })
        // The 50,000 I took is only covered by the 10,000 I gave, and the 10,000 I
        // gave is fully covered by what I took.
        assertEquals(10000L, allocation["a"]!!.paid)
        assertEquals(10000L, allocation["b"]!!.paid)
        assertEquals(40000L, allocation["b"]!!.remaining)
    }

    @Test
    fun `running balance is cumulative and matches the total`() {
        val entries = listOf(
            entry("a", 16000L, Direction.GAVE, date = 20708L),
            entry("b", 9000L, Direction.GAVE, date = 20709L),
            entry("c", 10000L, Direction.TOOK, date = 20716L),
            entry("d", 25000L, Direction.GAVE, date = 20731L),
        )
        val rows = Ledger.runningBalance(entries)
        assertEquals(listOf(16000L, 25000L, 15000L, 40000L), rows.map { it.runningBalance })
        assertEquals(Ledger.balance(entries), rows.last().runningBalance)
    }

    @Test
    fun `newest first is the same list reversed`() {
        val entries = listOf(
            entry("a", 100L, Direction.GAVE, date = 1L),
            entry("b", 200L, Direction.GAVE, date = 2L),
        )
        val newest = Ledger.runningBalanceNewestFirst(entries)
        assertEquals(listOf("b", "a"), newest.map { it.entry.id })
        assertEquals(listOf(300L, 100L), newest.map { it.runningBalance })
    }

    @Test
    fun `entries on the same day are ordered by creation time`() {
        val entries = listOf(
            entry("b", 200L, Direction.GAVE, date = 5L).copy(createdAt = 20L),
            entry("a", 100L, Direction.GAVE, date = 5L).copy(createdAt = 10L),
        )
        assertEquals(listOf("a", "b"), Ledger.runningBalance(entries).map { it.entry.id })
    }

    @Test
    fun `notes do not touch the balance`() {
        val note = entry("n", 0L, Direction.GAVE, kind = EntryKind.NOTE, note = "remember this")
        val gave = entry("a", 5000L, Direction.GAVE)
        assertEquals(5000L, Ledger.balance(listOf(note, gave)))
        assertEquals(1, Ledger.summarize(listOf(note, gave)).entryCount)
    }

    @Test
    fun `statement carries the opening balance forward`() {
        val entries = listOf(
            entry("a", 10000L, Direction.GAVE, date = 20701L),
            entry("b", 4000L, Direction.GAVE, date = 20705L),
            entry("c", 9000L, Direction.TOOK, date = 20710L),
            entry("d", 2000L, Direction.GAVE, date = 20712L),
        )
        val statement = Ledger.statement(entries, from = 20705L, to = 20710L)
        assertEquals(10000L, statement.opening)
        assertEquals(listOf("b", "c"), statement.entries.map { it.entry.id })
        // The running column starts from the opening balance, not from zero.
        assertEquals(14000L, statement.entries[0].runningBalance)
        assertEquals(5000L, statement.entries[1].runningBalance)
        assertEquals(5000L, statement.closing)
        assertEquals(4000L, statement.gaveInRange)
        assertEquals(9000L, statement.tookInRange)
    }

    @Test
    fun `ageing buckets open amounts by how old they are`() {
        val now = 20800L
        val entries = listOf(
            entry("fresh", 1000L, Direction.GAVE, date = now - 2L),
            entry("week", 2000L, Direction.GAVE, date = now - 20L),
            entry("month", 3000L, Direction.GAVE, date = now - 60L),
            entry("old", 4000L, Direction.GAVE, date = now - 200L),
        )
        val ageing = Ledger.ageing(entries, Direction.GAVE, now)
        assertEquals(1000L, ageing.current)
        assertEquals(2000L, ageing.days8to30)
        assertEquals(3000L, ageing.days31to90)
        assertEquals(4000L, ageing.daysOver90)
        assertEquals(10000L, ageing.total)
    }

    @Test
    fun `future dated entries count as current`() {
        val now = 20800L
        val entries = listOf(entry("future", 1000L, Direction.GAVE, date = now + 30L))
        val ageing = Ledger.ageing(entries, Direction.GAVE, now)
        assertEquals(1000L, ageing.current)
        assertEquals(0L, ageing.days8to30)
    }

    @Test
    fun `preview says when an amount settles the balance`() {
        assertEquals(PreviewVerdict.SETTLES, Ledger.previewVerdict(30000L, 30000L, Direction.TOOK))
        assertEquals(PreviewVerdict.PARTIAL, Ledger.previewVerdict(30000L, 10000L, Direction.TOOK))
        assertEquals(PreviewVerdict.FLIPS, Ledger.previewVerdict(30000L, 50000L, Direction.TOOK))
        assertEquals(PreviewVerdict.SETTLES, Ledger.previewVerdict(-30000L, 30000L, Direction.GAVE))
        assertEquals(PreviewVerdict.NO_CHANGE, Ledger.previewVerdict(30000L, 0L, Direction.TOOK))
    }

    @Test
    fun `preview balance applies the sign of the direction`() {
        assertEquals(20000L, Ledger.previewBalance(30000L, 10000L, Direction.TOOK))
        assertEquals(40000L, Ledger.previewBalance(30000L, 10000L, Direction.GAVE))
    }

    @Test
    fun `open entries are the ones a settlement would close`() {
        val entries = listOf(
            entry("a", 10000L, Direction.GAVE, date = 1L),
            entry("b", 10000L, Direction.GAVE, date = 2L),
            entry("c", 15000L, Direction.TOOK, date = 3L),
        )
        val open = Ledger.openEntries(entries, Direction.GAVE)
        // "a" is already fully covered by what I took, so only "b" is still open.
        assertEquals(listOf("b"), open.map { it.id })
        // Settling the remaining balance links only the open entry.
        val draft = Ledger.fullSettlement("p1", Ledger.balance(entries), openEntryIds = open.map { it.id })
        assertEquals(5000L, draft!!.amount)
        assertEquals(Direction.TOOK, draft.direction)
        assertEquals(listOf("b"), draft.links)
    }

    @Test
    fun `overdue is detected from the due date`() {
        val e = entry("a", 100L, Direction.GAVE).copy(dueDate = 20700L)
        assertTrue(Ledger.summarize(listOf(e), now = 20710L).overdueCount == 1)
        assertTrue(Ledger.summarize(listOf(e), now = 20700L).overdueCount == 0)
        assertFalse(DateUtil.isOverdue(null, 20710L))
    }

    @Test
    fun `direction names map to and from the v1 backup`() {
        assertEquals(Direction.GAVE, Direction.fromV1("LENT"))
        assertEquals(Direction.TOOK, Direction.fromV1("BORROWED"))
        assertNull(Direction.fromV1("SOMETHING"))
        assertEquals(Direction.GAVE, Direction.fromCsv("Lent (they owe me)"))
        assertEquals(Direction.TOOK, Direction.fromCsv("Borrowed (I owe them)"))
        assertEquals("LENT", Direction.GAVE.v1Name)
        assertEquals("BORROWED", Direction.TOOK.v1Name)
    }
}
