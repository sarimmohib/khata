package com.sarim.khata.domain

import com.sarim.khata.data.ItemEntity

/**
 * Which way a thing moved.
 *
 * - [LENT]: they have my thing and owe it back.
 * - [BORROWED]: I have theirs and owe it back.
 *
 * Deliberately the same two directions as money, so the app has one mental model —
 * but kept in a separate table, because a thing comes back as itself and must never
 * move a balance.
 */
enum class ItemState(val storage: String, val label: String, val theyHaveIt: Boolean) {
    LENT("LENT", "I lent it", true),
    BORROWED("BORROWED", "I borrowed it", false);

    val opposite: ItemState get() = if (this == LENT) BORROWED else LENT

    companion object {
        fun fromStorage(value: String?): ItemState =
            entries.firstOrNull { it.storage.equals(value, ignoreCase = true) } ?: LENT
    }
}

/** A thing lent or borrowed, as the UI needs it. */
data class ItemRow(
    val id: String,
    val personId: String,
    val personName: String,
    val name: String,
    val description: String,
    val state: ItemState,
    val condition: String,
    val estimatedValue: Long,
    val quantity: Int,
    val lentDate: Long,
    val dueDate: Long?,
    val returnedAt: Long?,
    val note: String,
    val tags: List<String>,
) {
    val isReturned: Boolean get() = returnedAt != null
    val isOutstanding: Boolean get() = returnedAt == null
    val isOverdue: Boolean get() = isOutstanding && DateUtil.isOverdue(dueDate)

    /** How long it has been out, in days. */
    fun daysOut(now: Long = DateUtil.todayEpochDay()): Long =
        (returnedAt ?: now) - lentDate

    /** "3 days out", "today", "overdue by 2 days". */
    fun durationLabel(now: Long = DateUtil.todayEpochDay()): String {
        val days = daysOut(now)
        return when {
            isReturned && days <= 0L -> "returned today"
            isReturned -> "returned after $days ${if (days == 1L) "day" else "days"}"
            days <= 0L -> "out today"
            days == 1L -> "out 1 day"
            else -> "out $days days"
        }
    }
}

/** What the editor collects for a thing. */
data class ItemDraft(
    val personId: String,
    val name: String,
    val description: String = "",
    val state: ItemState = ItemState.LENT,
    val condition: String = "",
    val estimatedValue: Long = 0L,
    val quantity: Int = 1,
    val lentDate: Long = DateUtil.todayEpochDay(),
    val dueDate: Long? = null,
    val note: String = "",
    val tags: List<String> = emptyList(),
)

fun ItemEntity.toItemRow(personName: String): ItemRow = ItemRow(
    id = id,
    personId = personId,
    personName = personName,
    name = name,
    description = description,
    state = ItemState.fromStorage(state),
    condition = condition,
    estimatedValue = estimatedValue,
    quantity = quantity,
    lentDate = lentDate,
    dueDate = dueDate,
    returnedAt = returnedAt,
    note = note,
    tags = com.sarim.khata.data.Json.decodeList(tags),
)

/** Counts for the stuff screen's header. */
data class ItemSummary(
    val lentOut: Int,
    val borrowedIn: Int,
    val returned: Int,
    val overdue: Int,
) {
    val outstanding: Int get() = lentOut + borrowedIn
}
