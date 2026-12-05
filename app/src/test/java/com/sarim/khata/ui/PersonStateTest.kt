package com.sarim.khata.ui

import com.sarim.khata.data.EntryEntity
import com.sarim.khata.data.LedgerRow
import com.sarim.khata.domain.Direction
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Guards the person screen's balance.
 *
 * The rows arrive newest-first and each carries a cumulative running balance, so
 * the current balance is the first row's value. Reading the last row instead gives
 * the balance after the oldest entry, which is wrong on any ledger with more than
 * one entry.
 */
class PersonStateTest {

    private fun row(id: String, amount: Long, direction: Direction, running: Long) = LedgerRow(
        entry = EntryEntity(
            id = id,
            personId = "p1",
            amount = amount,
            direction = direction.storage,
            date = 20708L,
        ),
        personName = "Ali",
        runningBalance = running,
        paid = 0L,
        remaining = amount,
        attachmentCount = 0,
    )

    @Test
    fun `balance is the newest row, not the oldest`() {
        // Newest first: the newest row carries the final cumulative balance.
        val rows = listOf(
            row("c", 5000L, Direction.TOOK, 140000L),
            row("b", 30000L, Direction.GAVE, 145000L),
            row("a", 16000L, Direction.GAVE, 16000L),
        )
        val state = PersonState(rows = rows, isLoading = false)
        assertEquals(140000L, state.balance)
    }

    @Test
    fun `gave and took are totals over every row`() {
        val rows = listOf(
            row("c", 5000L, Direction.TOOK, 140000L),
            row("b", 30000L, Direction.GAVE, 145000L),
            row("a", 16000L, Direction.GAVE, 16000L),
        )
        val state = PersonState(rows = rows, isLoading = false)
        assertEquals(46000L, state.gave)
        assertEquals(5000L, state.took)
        assertEquals(41000L, state.gave - state.took)
    }

    @Test
    fun `an empty ledger has a zero balance`() {
        assertEquals(0L, PersonState(isLoading = false).balance)
    }

    @Test
    fun `a single entry is both first and last`() {
        val state = PersonState(rows = listOf(row("a", 16000L, Direction.GAVE, 16000L)), isLoading = false)
        assertEquals(16000L, state.balance)
    }
}
