package com.sarim.khata.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitTest {

    private fun p(id: String, name: String, vararg extra: Pair<String, Any?>) = SplitParticipant(
        personId = id,
        name = name,
        exact = extra.firstOrNull { it.first == "exact" }?.second as? Long,
        percent = extra.firstOrNull { it.first == "percent" }?.second as? Double,
        shares = extra.firstOrNull { it.first == "shares" }?.second as? Double,
        isPayer = extra.firstOrNull { it.first == "payer" }?.second as? Boolean ?: false,
    )

    @Test
    fun `equal split adds up to the total even when it does not divide`() {
        val result = Split.compute(1000L, SplitMethod.EQUAL, listOf(p("a", "A"), p("b", "B"), p("c", "C")))
        assertEquals(listOf(334L, 333L, 333L), result.shares.map { it.amount })
        assertTrue(result.isBalanced)
        assertEquals(1000L, result.assigned)
    }

    @Test
    fun `exact split keeps what was typed`() {
        val result = Split.compute(
            1000L,
            SplitMethod.EXACT,
            listOf(p("a", "A", "exact" to 600L), p("b", "B", "exact" to 400L)),
        )
        assertEquals(listOf(600L, 400L), result.shares.map { it.amount })
        assertTrue(result.isBalanced)
    }

    @Test
    fun `exact split that does not add up reports the leftover`() {
        val result = Split.compute(
            1000L,
            SplitMethod.EXACT,
            listOf(p("a", "A", "exact" to 500L), p("b", "B", "exact" to 300L)),
        )
        assertFalse(result.isBalanced)
        assertEquals(200L, result.leftover)
    }

    @Test
    fun `percentage split adds up to the total`() {
        val result = Split.compute(
            1000L,
            SplitMethod.PERCENT,
            listOf(p("a", "A", "percent" to 33.3), p("b", "B", "percent" to 33.3), p("c", "C", "percent" to 33.4)),
        )
        assertEquals(1000L, result.assigned)
        assertTrue(result.isBalanced)
    }

    @Test
    fun `shares split respects weights`() {
        val result = Split.compute(
            900L,
            SplitMethod.SHARES,
            listOf(p("a", "A", "shares" to 2.0), p("b", "B", "shares" to 1.0)),
        )
        assertEquals(listOf(600L, 300L), result.shares.map { it.amount })
    }

    @Test
    fun `zero weights fall back to an even split`() {
        val result = Split.compute(
            900L,
            SplitMethod.SHARES,
            listOf(p("a", "A", "shares" to 0.0), p("b", "B", "shares" to 0.0)),
        )
        assertEquals(listOf(450L, 450L), result.shares.map { it.amount })
    }

    @Test
    fun `excluded participants get nothing`() {
        val result = Split.compute(
            900L,
            SplitMethod.EQUAL,
            listOf(p("a", "A"), p("b", "B"), p("c", "C").copy(included = false)),
        )
        assertEquals(listOf(450L, 450L), result.shares.map { it.amount })
    }

    @Test
    fun `with no payer everyone owes me their share`() {
        val result = Split.compute(900L, SplitMethod.EQUAL, listOf(p("a", "A"), p("b", "B")))
        val drafts = Split.entriesFor(result, date = 20708L)
        assertTrue(drafts.all { it.direction == Direction.GAVE })
        assertEquals(listOf(450L, 450L), drafts.map { it.amount })
    }

    @Test
    fun `when someone else paid, I owe the others their share`() {
        val result = Split.compute(
            900L,
            SplitMethod.EQUAL,
            listOf(p("a", "A", "payer" to true), p("b", "B")),
        )
        val drafts = Split.entriesFor(result, date = 20708L)
        val payerDraft = drafts.first { it.personId == "a" }
        val otherDraft = drafts.first { it.personId == "b" }
        // The payer is owed their own share; I owe the other person theirs.
        assertEquals(Direction.GAVE, payerDraft.direction)
        assertEquals(Direction.TOOK, otherDraft.direction)
        assertEquals(450L, otherDraft.amount)
    }

    @Test
    fun `empty participants produce nothing`() {
        val result = Split.compute(900L, SplitMethod.EQUAL, emptyList())
        assertTrue(result.shares.isEmpty())
        assertEquals(900L, result.leftover)
    }

    @Test
    fun `zero total produces nothing`() {
        val result = Split.compute(0L, SplitMethod.EQUAL, listOf(p("a", "A")))
        assertTrue(result.shares.isEmpty())
    }
}
