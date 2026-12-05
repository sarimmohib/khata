package com.sarim.khata.domain

/**
 * The wording used when you nudge someone, in three languages.
 * Nothing is sent anywhere: these strings are handed to SMS, WhatsApp, email or
 * the share sheet, whichever the user picks.
 */
object Messages {

    enum class Language(val code: String, val label: String) {
        ENGLISH("en", "English"),
        ROMAN_URDU("ro", "Roman Urdu"),
        URDU("ur", "اردو");

        companion object {
            fun fromCode(code: String?): Language =
                entries.firstOrNull { it.code == code } ?: ENGLISH
        }
    }

    /** "they owe me" / "I owe them", per language. */
    fun directionPhrase(direction: Direction, language: Language): String = when (language) {
        Language.ENGLISH -> if (direction == Direction.GAVE) "you owe me" else "I owe you"
        Language.ROMAN_URDU -> if (direction == Direction.GAVE) "aap ne mujhe dene hain" else "mujhe aap ko dene hain"
        Language.URDU -> if (direction == Direction.GAVE) "آپ کو مجھے دینے ہیں" else "مجھے آپ کو دینے ہیں"
    }

    /** The full reminder message. */
    fun reminder(
        personName: String,
        balance: Long,
        currency: String,
        language: Language,
        includeAmount: Boolean = true,
    ): String {
        val amount = Money.toGrouped(kotlin.math.abs(balance))
        val phrase = directionPhrase(if (balance > 0) Direction.GAVE else Direction.TOOK, language)
        val money = if (includeAmount) "$currency $amount" else "the amount"
        return when (language) {
            Language.ENGLISH ->
                "Hi $personName, a quick reminder: $phrase $money. Whenever it's convenient, thanks."
            Language.ROMAN_URDU ->
                "Assalam o alaikum $personName, yaad dilana tha: $phrase $money. Jab sahulat ho, shukriya."
            Language.URDU ->
                "السلام علیکم $personName، یاد دلانا تھا: $phrase $money۔ جب سہولت ہو، شکریہ۔"
        }
    }

    /** A neutral statement line, e.g. "12 Nov 2026 · I gave · Rs 300.00". */
    fun entryLine(entry: LedgerEntry, currency: String): String {
        val label = if (entry.direction == Direction.GAVE) "I gave" else "I took"
        val note = if (entry.note.isBlank()) "" else " — ${Text.oneLine(entry.note)}"
        return "${DateUtil.formatMedium(entry.date)} · $label · $currency ${Money.toGrouped(entry.amount)}$note"
    }

    /** Full statement text for sharing. */
    fun statementText(
        personName: String,
        rows: List<EntryWithBalance>,
        balance: Long,
        currency: String,
        language: Language = Language.ENGLISH,
    ): String = buildString {
        appendLine("Khata — $personName")
        appendLine()
        rows.forEach { row ->
            val e = row.entry
            val label = if (e.direction == Direction.GAVE) "I gave" else "I took"
            val note = if (e.note.isBlank()) "" else " (${Text.oneLine(e.note)})"
            appendLine(
                "${DateUtil.iso(e.date)}  $label  $currency ${Money.toGrouped(e.amount)}$note" +
                    "  → ${Money.toGrouped(row.runningBalance)}"
            )
        }
        appendLine()
        val phrase = directionPhrase(if (balance > 0) Direction.GAVE else Direction.TOOK, language)
        appendLine(
            if (balance == 0L) "Balance: settled." else "Balance: $phrase $currency ${Money.toGrouped(kotlin.math.abs(balance))}."
        )
    }

    /** A short receipt for a single entry. */
    fun receipt(entry: LedgerEntry, personName: String, currency: String, running: Long): String = buildString {
        appendLine("Khata receipt")
        appendLine("$personName · ${DateUtil.formatMedium(entry.date)}")
        appendLine(if (entry.direction == Direction.GAVE) "I gave" else "I took")
        appendLine("$currency ${Money.toGrouped(entry.amount)}")
        if (entry.note.isNotBlank()) appendLine(Text.oneLine(entry.note))
        if (entry.tags.isNotEmpty()) appendLine(entry.tags.joinToString(", "))
        appendLine("Balance after: $currency ${Money.toGrouped(kotlin.math.abs(running))}")
    }
}
