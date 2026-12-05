package com.sarim.khata.domain

/**
 * The only two statuses an entry can have.
 *
 * The whole app is built on this pair: giving money and receiving money are both
 * entries, and a repayment is simply an entry in the opposite direction.
 *
 * - [GAVE]: I gave them money. They owe me. v1 backup calls this `LENT`.
 * - [TOOK]: I took money from them. I owe them. v1 backup calls this `BORROWED`.
 *
 * `GAVE - TOOK` is the balance: positive means they owe me, negative means I owe them.
 */
enum class Direction(
    val storage: String,
    val v1Name: String,
    val englishLabel: String,
    val romanUrduLabel: String,
) {
    GAVE("GAVE", "LENT", "I gave", "maine diye"),
    TOOK("TOOK", "BORROWED", "I took", "maine liye");

    val opposite: Direction get() = if (this == GAVE) TOOK else GAVE

    /** +1 for GAVE, -1 for TOOK, so a balance is a plain sum. */
    val sign: Int get() = if (this == GAVE) 1 else -1

    /** The verb the other person would use, e.g. "they owe me" / "I owe them". */
    val theyOweMe: Boolean get() = this == GAVE

    companion object {
        fun fromStorage(value: String): Direction =
            entries.firstOrNull { it.storage.equals(value, ignoreCase = true) }
                ?: throw IllegalArgumentException("Unknown direction: $value")

        fun fromStorageOrNull(value: String?): Direction? =
            entries.firstOrNull { it.storage.equals(value, ignoreCase = true) }

        /** v1 uses `LENT` / `BORROWED`; anything else is not a direction. */
        fun fromV1(value: String?): Direction? = when (value?.trim()?.uppercase()) {
            "LENT", "GAVE", "GIVEN" -> GAVE
            "BORROWED", "TOOK", "TAKEN" -> TOOK
            else -> null
        }

        /** The CSV file uses `Lent (they owe me)` / `Borrowed (I owe them)`. */
        fun fromCsv(value: String?): Direction? {
            val v = value?.trim()?.lowercase() ?: return null
            return when {
                v.startsWith("lent") || v.startsWith("gave") || v.startsWith("given") -> GAVE
                v.startsWith("borrowed") || v.startsWith("took") || v.startsWith("taken") -> TOOK
                else -> null
            }
        }

        /** The CSV label for an entry, matching the reference export. */
        fun csvLabel(direction: Direction): String = when (direction) {
            GAVE -> "Lent (they owe me)"
            TOOK -> "Borrowed (I owe them)"
        }
    }
}
