package com.sarim.khata.domain

/** A person, as the domain and the ledger maths see them. */
data class LedgerPerson(
    val id: String,
    val name: String,
    val note: String = "",
    val phone: String = "",
    val colorIndex: Int = 0,
    val createdAt: Long = 0L,
    val archived: Boolean = false,
    val favorite: Boolean = false,
    val pinnedNote: String = "",
    val defaultCategory: String? = null,
    val defaultTags: List<String> = emptyList(),
    val defaultDirection: Direction? = null,
    val messageLanguage: String = "en",
    val isPrivate: Boolean = false,
    val contactLookupKey: String? = null,
)

/** An entry, as the domain and the ledger maths see it. */
data class LedgerEntry(
    val id: String,
    val personId: String,
    val amount: Long,
    val direction: Direction,
    val kind: EntryKind = EntryKind.NORMAL,
    val category: String = Categories.OTHER,
    val tags: List<String> = emptyList(),
    val note: String = "",
    val date: Long,
    val dueDate: Long? = null,
    val createdAt: Long = 0L,
    val links: List<String> = emptyList(),
    val splitGroupId: String? = null,
    val recurringRuleId: String? = null,
) {
    /** +amount for GAVE, -amount for TOOK, 0 for a note. This is what a balance sums. */
    val signed: Long get() = if (kind.affectsBalance) direction.sign * amount else 0L
}

/** An entry with the running balance that follows it. */
data class EntryWithBalance(
    val entry: LedgerEntry,
    val runningBalance: Long,
    /** Amount of this entry already covered by opposite-direction entries. */
    val paid: Long = 0L,
    /** amount - paid. */
    val remaining: Long = 0L,
)

/** Rolled-up numbers for one person, or for the whole book. */
data class LedgerSummary(
    val gave: Long,
    val took: Long,
    val entryCount: Int,
    val firstDate: Long?,
    val lastDate: Long?,
    val overdueCount: Int,
) {
    /** Positive: they owe me. Negative: I owe them. Zero: settled. */
    val net: Long get() = gave - took
    val isSettled: Boolean get() = net == 0L
    val theyOweMe: Boolean get() = net > 0L
    val iOweThem: Boolean get() = net < 0L
    val absolute: Long get() = kotlin.math.abs(net)
}

/** An entry plus how much of it is still open, from the oldest-first settlement pass. */
data class Allocation(
    val entry: LedgerEntry,
    val paid: Long,
) {
    val remaining: Long get() = entry.amount - paid
    val isFullyPaid: Boolean get() = remaining <= 0L
}

/** Receivable or payable amounts bucketed by how old the open entry is. */
data class Ageing(
    val current: Long,
    val days8to30: Long,
    val days31to90: Long,
    val daysOver90: Long,
) {
    val total: Long get() = current + days8to30 + days31to90 + daysOver90
}

/** Opening balance, the entries in range, and the closing balance. */
data class Statement(
    val opening: Long,
    val entries: List<EntryWithBalance>,
    val closing: Long,
    val gaveInRange: Long,
    val tookInRange: Long,
)

/** What one settled balance looks like before it is turned into an entry. */
data class SettlementDraft(
    val personId: String,
    val amount: Long,
    val direction: Direction,
    val date: Long,
    val note: String,
    val links: List<String>,
)

/**
 * The ledger rules.
 *
 * The only rule that matters: **every movement of money is its own entry.** Giving
 * 300 is a GAVE entry. Being paid back is a TOOK entry of 300. Nothing is ever
 * marked "paid" on the original row; the balance is simply the sum of every entry,
 * GAVE minus TOOK, and it goes back to zero when the opposite entry lands.
 *
 * Because of that, "how much of this entry is still open" is a derived question,
 * not stored state. [allocate] answers it by paying the oldest entries first.
 */
object Ledger {

    /** The balance of a list of entries: GAVE minus TOOK. */
    fun balance(entries: List<LedgerEntry>): Long = entries.sumOf { it.signed }

    /**
     * Oldest-first settlement.
     *
     * Money taken pays the oldest "I gave" entries first; money given pays the
     * oldest "I took" entries first. Each side is capped at what its entries are
     * worth, so `sum(remaining of GAVE) - sum(remaining of TOOK)` always equals the
     * balance. A single entry never shows more paid than its own amount.
     */
    fun allocate(entries: List<LedgerEntry>): Map<String, Allocation> {
        val money = entries.filter { it.kind.affectsBalance && it.amount > 0L }
        val gave = money.filter { it.direction == Direction.GAVE }.sortedWith(OLDEST_FIRST)
        val took = money.filter { it.direction == Direction.TOOK }.sortedWith(OLDEST_FIRST)
        val paidOnGave = allocateSide(gave, took.sumOf { it.amount })
        val paidOnTook = allocateSide(took, gave.sumOf { it.amount })
        return (paidOnGave + paidOnTook)
    }

    private fun allocateSide(side: List<LedgerEntry>, pool: Long): Map<String, Allocation> {
        var left = pool
        return side.associate { entry ->
            val paid = minOf(entry.amount, left).coerceAtLeast(0L)
            left -= paid
            entry.id to Allocation(entry, paid)
        }
    }

    /** Entries with their running balance, oldest first. */
    fun runningBalance(entries: List<LedgerEntry>): List<EntryWithBalance> {
        val sorted = entries.sortedWith(OLDEST_FIRST)
        val allocation = allocate(sorted)
        var running = 0L
        return sorted.map { entry ->
            running += entry.signed
            val a = allocation[entry.id]
            EntryWithBalance(
                entry = entry,
                runningBalance = running,
                paid = a?.paid ?: 0L,
                remaining = a?.remaining ?: entry.amount,
            )
        }
    }

    /** Same as [runningBalance] but newest first, which is how the UI lists them. */
    fun runningBalanceNewestFirst(entries: List<LedgerEntry>): List<EntryWithBalance> =
        runningBalance(entries).asReversed()

    fun summarize(entries: List<LedgerEntry>, now: Long = DateUtil.todayEpochDay()): LedgerSummary {
        val money = entries.filter { it.kind.affectsBalance }
        var gave = 0L
        var took = 0L
        var first: Long? = null
        var last: Long? = null
        var overdue = 0
        for (e in money) {
            if (e.direction == Direction.GAVE) gave += e.amount else took += e.amount
            if (first == null || e.date < first!!) first = e.date
            if (last == null || e.date > last!!) last = e.date
            if (DateUtil.isOverdue(e.dueDate, now)) overdue++
        }
        return LedgerSummary(gave, took, money.size, first, last, overdue)
    }

    /** Open amounts of [direction]'s entries, bucketed by age. */
    fun ageing(
        entries: List<LedgerEntry>,
        direction: Direction,
        now: Long = DateUtil.todayEpochDay(),
    ): Ageing {
        val allocation = allocate(entries)
        var current = 0L
        var d8 = 0L
        var d31 = 0L
        var d90 = 0L
        for (a in allocation.values) {
            if (a.entry.direction != direction || a.remaining <= 0L) continue
            val age = DateUtil.daysAgo(a.entry.date, now)
            when {
                // Future-dated and the first week are both "current".
                age <= 7L -> current += a.remaining
                age <= 30L -> d8 += a.remaining
                age <= 90L -> d31 += a.remaining
                else -> d90 += a.remaining
            }
        }
        return Ageing(current, d8, d31, d90)
    }

    /** Statement for an inclusive date range; `null` bounds mean unbounded. */
    fun statement(entries: List<LedgerEntry>, from: Long?, to: Long?): Statement {
        val before = entries.filter { from == null || it.date < from }
        val inRange = entries.filter { (from == null || it.date >= from) && (to == null || it.date <= to) }
        val opening = balance(before)
        val allocation = allocate(inRange)
        // The running column on a statement starts from the opening balance, so the
        // last line always equals the closing balance.
        var running = opening
        val rows = inRange.sortedWith(OLDEST_FIRST).map { entry ->
            running += entry.signed
            val a = allocation[entry.id]
            EntryWithBalance(
                entry = entry,
                runningBalance = running,
                paid = a?.paid ?: 0L,
                remaining = a?.remaining ?: entry.amount,
            )
        }
        val gave = inRange.filter { it.direction == Direction.GAVE }.sumOf { it.amount }
        val took = inRange.filter { it.direction == Direction.TOOK }.sumOf { it.amount }
        return Statement(
            opening = opening,
            entries = rows,
            closing = opening + balance(inRange),
            gaveInRange = gave,
            tookInRange = took,
        )
    }

    /**
     * The entry that settles a balance in full.
     *
     * If they owe me 300, this is a TOOK entry of 300 — "I took". If I owe them 300,
     * it is a GAVE entry of 300 — "I gave". The amount is always the absolute balance.
     */
    fun fullSettlement(
        personId: String,
        balance: Long,
        date: Long = DateUtil.todayEpochDay(),
        createdAt: Long = 0L,
        openEntryIds: List<String> = emptyList(),
        note: String? = null,
    ): SettlementDraft? {
        if (balance == 0L) return null
        return SettlementDraft(
            personId = personId,
            amount = kotlin.math.abs(balance),
            direction = if (balance > 0L) Direction.TOOK else Direction.GAVE,
            date = date,
            note = note ?: if (balance > 0L) "Settled" else "Settled",
            links = openEntryIds,
        )
    }

    /**
     * The opposite entry that pays back one specific entry.
     * A GAVE entry of 300 is paid back by a TOOK entry of 300.
     */
    fun repayEntry(
        entry: LedgerEntry,
        amount: Long = entry.amount,
        date: Long = DateUtil.todayEpochDay(),
        note: String = "Settled",
    ): SettlementDraft = SettlementDraft(
        personId = entry.personId,
        amount = amount.coerceIn(1L, entry.amount),
        direction = entry.direction.opposite,
        date = date,
        note = note,
        links = listOf(entry.id),
    )

    /** Open entries of one direction, oldest first — what a settlement would close. */
    fun openEntries(entries: List<LedgerEntry>, direction: Direction): List<LedgerEntry> =
        allocate(entries).values
            .filter { it.entry.direction == direction && it.remaining > 0L }
            .sortedWith(compareBy<Allocation> { it.entry.date }.thenBy { it.entry.createdAt }.thenBy { it.entry.id })
            .map { it.entry }

    /** What the balance becomes if [amount] is added in [direction]. */
    fun previewBalance(current: Long, amount: Long, direction: Direction): Long =
        current + direction.sign * amount

    /** "This settles the balance", "still owed", or "overpaid by". */
    fun previewVerdict(current: Long, amount: Long, direction: Direction): PreviewVerdict {
        val after = previewBalance(current, amount, direction)
        return when {
            after == 0L -> PreviewVerdict.SETTLES
            (current > 0L && after < 0L) || (current < 0L && after > 0L) -> PreviewVerdict.FLIPS
            after == current -> PreviewVerdict.NO_CHANGE
            else -> PreviewVerdict.PARTIAL
        }
    }

    /** Chronological order: date, then creation time, then id so it is stable. */
    val OLDEST_FIRST: Comparator<LedgerEntry> =
        compareBy<LedgerEntry> { it.date }.thenBy { it.createdAt }.thenBy { it.id }
}

enum class PreviewVerdict { SETTLES, FLIPS, PARTIAL, NO_CHANGE }
