package com.sarim.khata.backup

import com.sarim.khata.data.EntryEntity
import com.sarim.khata.data.Json
import com.sarim.khata.data.PersonEntity
import com.sarim.khata.domain.Categories
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.EntryKind
import com.sarim.khata.domain.Money
import com.sarim.khata.domain.Text
import java.util.UUID

/** One parsed CSV row, before it becomes an entry. */
data class CsvRow(
    val lineNumber: Int,
    val date: Long?,
    val personName: String,
    val direction: Direction?,
    val category: String,
    val tags: List<String>,
    val note: String,
    val amount: Long?,
    val paid: Long,
    val remaining: Long,
    val dueDate: Long?,
    val settled: Boolean,
    val rawType: String,
    val errors: List<String>,
) {
    val isValid: Boolean get() = errors.isEmpty() && date != null && direction != null && amount != null
}

/** What a CSV file contains once parsed. */
data class CsvParseResult(
    val header: List<String>,
    val rows: List<CsvRow>,
    val warnings: List<String>,
    val errors: List<String>,
) {
    val validRows: List<CsvRow> get() = rows.filter { it.isValid }
    val invalidRows: List<CsvRow> get() = rows.filterNot { it.isValid }
    val peopleNames: List<String> get() = validRows.map { it.personName }.distinct().sorted()
}

/**
 * Reads and writes the CSV layout of `khata-2026-12-06.csv`:
 *
 * `Date,Person,Type,Category,Tags,Note,Amount,Paid,Remaining,Due Date,Settled`
 *
 * `Amount`, `Paid` and `Remaining` are written in major units (`160.00`), which is
 * the opposite of the JSON backup, so every value goes through [Money.parse].
 *
 * `Paid` is how the CSV expressed a repayment. In the add-as-you-go model it
 * becomes a separate entry in the opposite direction, so `Paid` is read, converted,
 * and then written back as that entry. `Remaining` and `Settled` are derived and
 * recomputed on export.
 */
object CsvCodec {

    val HEADER = listOf(
        "Date", "Person", "Type", "Category", "Tags", "Note",
        "Amount", "Paid", "Remaining", "Due Date", "Settled",
    )

    // ---- Reading ----------------------------------------------------------

    /** RFC 4180 reader: quoted fields, escaped quotes, embedded newlines, BOM. */
    fun parse(text: String): CsvParseResult {
        val warnings = mutableListOf<String>()
        val errors = mutableListOf<String>()
        val content = text.removePrefix("\uFEFF")
        val records = readRecords(content)
        if (records.isEmpty()) {
            return CsvParseResult(emptyList(), emptyList(), warnings, listOf("The file is empty."))
        }
        val headerRow = records.first()
        val header = headerRow.map { it.trim().trim('"') }
        val index = header.withIndex().associate { it.value.lowercase() to it.index }

        fun col(names: List<String>): Int = names.firstNotNullOfOrNull { index[it.lowercase()] } ?: -1

        val iDate = col(listOf("date", "day"))
        val iPerson = col(listOf("person", "name", "party"))
        val iType = col(listOf("type", "direction", "kind"))
        val iCategory = col(listOf("category", "cat"))
        val iTags = col(listOf("tags", "tag"))
        val iNote = col(listOf("note", "notes", "description", "memo"))
        val iAmount = col(listOf("amount", "value", "total"))
        val iPaid = col(listOf("paid", "repaid", "settled amount"))
        val iRemaining = col(listOf("remaining", "balance", "left"))
        val iDue = col(listOf("due date", "duedate", "due"))
        val iSettled = col(listOf("settled", "done", "closed"))

        if (iPerson < 0 || iAmount < 0 || iType < 0) {
            errors += "The file needs Person, Type and Amount columns. Found: ${header.joinToString(", ")}"
            return CsvParseResult(header, emptyList(), warnings, errors)
        }
        if (iDate < 0) warnings += "No Date column; entries will use today's date."
        if (iPaid < 0) warnings += "No Paid column; no repayments will be created."

        val rows = mutableListOf<CsvRow>()
        for ((n, record) in records.drop(1).withIndex()) {
            val lineNumber = n + 2
            if (record.all { it.isBlank() }) continue
            val rowErrors = mutableListOf<String>()

            fun field(i: Int): String = if (i in record.indices) record[i].trim() else ""

            val dateText = field(iDate)
            val date = if (dateText.isBlank()) {
                if (iDate >= 0) rowErrors += "Missing date." else DateUtil.todayEpochDay()
                null
            } else {
                DateUtil.parseIso(dateText) ?: run {
                    rowErrors += "Unreadable date \"$dateText\"."
                    null
                }
            }

            val personName = field(iPerson)
            if (personName.isBlank()) rowErrors += "Missing person."

            val typeText = field(iType)
            val direction = Direction.fromCsv(typeText) ?: run {
                rowErrors += "Unknown type \"$typeText\"."
                null
            }

            val amount = Money.parse(field(iAmount)) ?: run {
                rowErrors += "Unreadable amount \"${field(iAmount)}\"."
                null
            }
            val paid = if (iPaid >= 0) Money.parse(field(iPaid)) ?: 0L else 0L
            if (amount != null && paid > amount) {
                warnings += "Line $lineNumber: paid (${Money.toPlain(paid)}) is more than the amount; capped."
            }
            val cappedPaid = if (amount != null) paid.coerceAtMost(amount) else paid
            val remaining = if (amount != null) amount - cappedPaid else 0L

            val dueText = field(iDue)
            val dueDate = if (dueText.isBlank()) null else DateUtil.parseIso(dueText) ?: run {
                warnings += "Line $lineNumber: unreadable due date \"$dueText\"; ignored."
                null
            }

            val settledText = field(iSettled).lowercase()
            val settled = settledText == "yes" || settledText == "true" || settledText == "1" ||
                settledText == "y" || (amount != null && remaining == 0L && amount > 0L)

            rows += CsvRow(
                lineNumber = lineNumber,
                date = date,
                personName = Text.normalizeName(personName),
                direction = direction,
                category = Categories.fromCsvName(field(iCategory)),
                tags = splitTags(field(iTags)),
                note = field(iNote),
                amount = amount,
                paid = cappedPaid,
                remaining = remaining,
                dueDate = dueDate,
                settled = settled,
                rawType = typeText,
                errors = rowErrors,
            )
        }
        if (rows.isEmpty()) warnings += "The file has a header but no data rows."
        return CsvParseResult(header, rows, warnings, errors)
    }

    /**
     * Tags in the reference file are space separated (`shawarma burger`,
     * `kiraya biryani`), sometimes with `+` or `,`. A tag containing `|` is kept
     * whole, which is how this app writes multi-word tags back out.
     */
    fun splitTags(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split('|', ',', ';')
            .flatMap { part -> if (part.contains('|')) listOf(part) else part.split(Regex("\\s+")) }
            .map { it.trim().trim('+') }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    /** Tags as one CSV cell. `|` separates tags so spaces inside a tag survive. */
    fun joinTags(tags: List<String>): String = tags.joinToString(" | ")

    // ---- Converting -------------------------------------------------------

    /**
     * Turns valid rows into people and entries.
     *
     * [existing] maps an already-known name (folded) to its person id, so the same
     * person is not created twice. `Paid` becomes an opposite-direction entry
     * linked to the row it settles — the add-as-you-go model.
     */
    fun toEntities(
        result: CsvParseResult,
        existing: Map<String, String> = emptyMap(),
        now: Long = System.currentTimeMillis(),
    ): Pair<List<PersonEntity>, List<EntryEntity>> {
        val people = linkedMapOf<String, PersonEntity>()
        val entries = mutableListOf<EntryEntity>()
        val byName = existing.toMutableMap()

        for (row in result.validRows) {
            val key = Text.foldKey(row.personName)
            val personId = byName.getOrPut(key) {
                val id = UUID.randomUUID().toString()
                people[key] = PersonEntity(
                    id = id,
                    name = row.personName,
                    note = "",
                    phone = "",
                    colorIndex = (byName.size + people.size) % 12,
                    createdAt = now,
                    updatedAt = now,
                )
                id
            }
            val date = row.date ?: DateUtil.todayEpochDay()
            val amount = row.amount ?: continue
            val direction = row.direction ?: continue
            val entryId = UUID.randomUUID().toString()
            val baseNote = row.note
            entries += EntryEntity(
                id = entryId,
                personId = personId,
                amount = amount,
                direction = direction.storage,
                kind = EntryKind.NORMAL.storage,
                category = row.category,
                tags = Json.encodeList(row.tags),
                note = baseNote,
                date = date,
                dueDate = row.dueDate,
                createdAt = now + entries.size,
                updatedAt = now + entries.size,
                links = "[]",
                fingerprint = BackupCodec.fingerprint(
                    personId, amount, direction, date, row.category, row.tags, baseNote,
                ),
            )
            if (row.paid > 0L) {
                val paidDirection = direction.opposite
                val paidNote = "Settled"
                entries += EntryEntity(
                    id = UUID.randomUUID().toString(),
                    personId = personId,
                    amount = row.paid,
                    direction = paidDirection.storage,
                    kind = EntryKind.SETTLEMENT.storage,
                    category = row.category,
                    tags = Json.encodeList(row.tags),
                    note = paidNote,
                    date = date,
                    dueDate = null,
                    createdAt = now + entries.size,
                    updatedAt = now + entries.size,
                    links = Json.encodeList(listOf(entryId)),
                    fingerprint = BackupCodec.fingerprint(
                        personId, row.paid, paidDirection, date, row.category, row.tags, paidNote,
                    ),
                )
            }
        }
        return people.values.toList() to entries
    }

    // ---- Writing ----------------------------------------------------------

    /** One export row. `paid` and `remaining` are derived from the entries. */
    data class ExportRow(
        val date: Long,
        val personName: String,
        val direction: Direction,
        val category: String,
        val tags: List<String>,
        val note: String,
        val amount: Long,
        val paid: Long,
        val remaining: Long,
        val dueDate: Long?,
        val settled: Boolean,
    )

    fun write(rows: List<ExportRow>, customCategoryNames: Map<String, String> = emptyMap()): String =
        buildString {
            append(HEADER.joinToString(",")).append("\r\n")
            rows.forEach { row ->
                append(escape(DateUtil.iso(row.date))).append(',')
                append(escape(row.personName)).append(',')
                append(escape(Direction.csvLabel(row.direction))).append(',')
                append(escape(Categories.toCsvName(row.category, customCategoryNames))).append(',')
                append(escape(joinTags(row.tags))).append(',')
                append(escape(row.note)).append(',')
                append(Money.toPlain(row.amount)).append(',')
                append(Money.toPlain(row.paid)).append(',')
                append(Money.toPlain(row.remaining)).append(',')
                append(row.dueDate?.let { DateUtil.iso(it) } ?: "").append(',')
                append(if (row.settled) "yes" else "no").append("\r\n")
            }
        }

    /** Quotes a cell when it contains a comma, quote, newline or leading/trailing space. */
    fun escape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') ||
            value.contains('\r') || value != value.trim()
        if (!needsQuotes) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }

    private fun readRecords(text: String): List<List<String>> {
        val records = mutableListOf<List<String>>()
        var field = StringBuilder()
        var record = mutableListOf<String>()
        var inQuotes = false
        var i = 0
        fun endField() {
            record.add(field.toString())
            field = StringBuilder()
        }
        fun endRecord() {
            endField()
            records.add(record)
            record = mutableListOf()
        }
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes -> when {
                    c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                        field.append('"'); i++
                    }
                    c == '"' -> inQuotes = false
                    else -> field.append(c)
                }
                c == '"' -> inQuotes = true
                c == ',' -> endField()
                c == '\r' -> {
                    if (i + 1 < text.length && text[i + 1] == '\n') i++
                    endRecord()
                }
                c == '\n' -> endRecord()
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || record.isNotEmpty()) endRecord()
        return records
    }
}
