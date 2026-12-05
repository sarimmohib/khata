package com.sarim.khata.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** One participant of a split. */
data class SplitParticipant(
    val personId: String,
    val name: String,
    /** Exact amount in minor units; null means "work it out from the method". */
    val exact: Long? = null,
    /** Percentage 0..100 for the percentage method. */
    val percent: Double? = null,
    /** Weight for the shares method, e.g. 2 for "two shares". */
    val shares: Double? = null,
    /** True when this person is the one who paid the bill. */
    val isPayer: Boolean = false,
    val included: Boolean = true,
)

enum class SplitMethod(val label: String) {
    EQUAL("Equally"),
    EXACT("Exact amounts"),
    PERCENT("By percentage"),
    SHARES("By shares"),
}

/** The outcome for one participant: what they owe the payer. */
data class SplitShare(
    val personId: String,
    val name: String,
    val amount: Long,
    val isPayer: Boolean,
)

data class SplitResult(
    val total: Long,
    val method: SplitMethod,
    val shares: List<SplitShare>,
    val payerId: String?,
) {
    val assigned: Long get() = shares.sumOf { it.amount }
    val leftover: Long get() = total - assigned
    val isBalanced: Boolean get() = leftover == 0L
}

/**
 * Splits one bill into one entry per participant.
 *
 * Rounding is done in minor units and the leftover paisa go to the first
 * participants, so the parts always add up to exactly the total. With no payer
 * chosen, "I" am the payer: every participant gets a GAVE entry (they owe me).
 * With a payer chosen, everyone except the payer owes the payer, so the entries
 * are GAVE on the payer's side and TOOK on the others — see [entriesFor].
 */
object Split {

    fun compute(
        total: Long,
        method: SplitMethod,
        participants: List<SplitParticipant>,
        payerId: String? = null,
    ): SplitResult {
        val included = participants.filter { it.included }
        if (included.isEmpty() || total <= 0L) {
            return SplitResult(total, method, emptyList(), payerId)
        }
        val amounts: List<Long> = when (method) {
            SplitMethod.EQUAL -> Money.splitEvenly(total, included.size)
            SplitMethod.EXACT -> included.map { (it.exact ?: 0L).coerceAtLeast(0L) }
            SplitMethod.PERCENT -> distributeWeighted(total, included) { it.percent ?: 0.0 }
            SplitMethod.SHARES -> distributeWeighted(total, included) { it.shares ?: 0.0 }
        }
        val shares = included.mapIndexed { i, p ->
            SplitShare(p.personId, p.name, amounts[i], p.isPayer || p.personId == payerId)
        }
        return SplitResult(total, method, shares, payerId)
    }

    /** Largest-remainder distribution so the weights add up to exactly [total]. */
    private fun distributeWeighted(
        total: Long,
        participants: List<SplitParticipant>,
        weight: (SplitParticipant) -> Double,
    ): List<Long> {
        val weights = participants.map { weight(it).coerceAtLeast(0.0) }
        val sum = weights.sum()
        if (sum <= 0.0) return Money.splitEvenly(total, participants.size)
        val exact = weights.map { BigDecimal.valueOf(total).multiply(BigDecimal.valueOf(it)) }
            .map { it.divide(BigDecimal.valueOf(sum), 8, RoundingMode.HALF_UP) }
        val floors = exact.map { it.setScale(0, RoundingMode.FLOOR).longValueExact() }
        var leftover = total - floors.sum()
        val order = exact.indices.sortedByDescending { exact[it] - floors[it].toBigDecimal() }
        val result = floors.toMutableList()
        var i = 0
        while (leftover > 0 && order.isNotEmpty()) {
            result[order[i % order.size]] += 1
            leftover--
            i++
        }
        while (leftover < 0 && order.isNotEmpty()) {
            val idx = order[(order.size - 1 - (i % order.size))]
            if (result[idx] > 0) {
                result[idx] -= 1
                leftover++
            }
            i++
        }
        return result
    }

    /**
     * Turns shares into entry drafts.
     *
     * - No payer, or I am the payer: every other participant gets a GAVE entry
     *   (they owe me their share). I get nothing.
     * - Somebody else paid: the payer gets a GAVE entry for the whole bill
     *   (they are owed it), and every other participant gets a TOOK entry for
     *   their share (I owe them, because they covered my part).
     */
    fun entriesFor(result: SplitResult, date: Long = DateUtil.todayEpochDay()): List<SettlementDraft> {
        val payer = result.shares.firstOrNull { it.isPayer }
        return if (payer == null) {
            result.shares.map { share ->
                SettlementDraft(
                    personId = share.personId,
                    amount = share.amount,
                    direction = Direction.GAVE,
                    date = date,
                    note = "Split share",
                    links = emptyList(),
                )
            }
        } else {
            result.shares.map { share ->
                if (share.personId == payer.personId) {
                    SettlementDraft(
                        personId = share.personId,
                        amount = share.amount,
                        direction = Direction.GAVE,
                        date = date,
                        note = "Split: paid the bill",
                        links = emptyList(),
                    )
                } else {
                    SettlementDraft(
                        personId = share.personId,
                        amount = share.amount,
                        direction = Direction.TOOK,
                        date = date,
                        note = "Split: ${payer.name} paid",
                        links = emptyList(),
                    )
                }
            }
        }
    }
}
