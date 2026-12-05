package com.sarim.khata.backup

import com.sarim.khata.domain.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reads a CSV in the reference layout and checks the columns and the `Paid`
 * conversion.
 *
 * The fixture uses invented names and amounts; the layout is the one the reference
 * export uses:
 * `Date,Person,Type,Category,Tags,Note,Amount,Paid,Remaining,Due Date,Settled`
 */
class CsvCodecTest {

    private val fixture = buildString {
        appendLine(CsvCodec.HEADER.joinToString(","))
        appendLine("2026-09-12,Amber,Lent (they owe me),Food,nashta,,160.00,0.00,160.00,,no")
        appendLine("2026-09-21,Blue,Lent (they owe me),Drinks,,two coffees,360.00,360.00,0.00,,yes")
        appendLine("2026-10-11,Cedar,Borrowed (I owe them),Food,pizza,,140.00,134.00,6.00,,no")
        appendLine("2026-10-20,Amber,Borrowed (I owe them),Food,biryani,\"line one")
        appendLine("line two\",417.00,0.00,417.00,,no")
        appendLine("2026-11-03,Dune,Lent (they owe me),Loan,,,500.00,0.00,500.00,2026-12-01,no")
    }

    private fun parse() = CsvCodec.parse(fixture)

    @Test
    fun `header and row count are right`() {
        val result = parse()
        assertTrue("Errors: ${result.errors}", result.errors.isEmpty())
        assertEquals(CsvCodec.HEADER, result.header)
        assertEquals(5, result.rows.size)
        assertTrue(result.invalidRows.isEmpty())
    }

    @Test
    fun `directions map to gave and took`() {
        val result = parse()
        assertEquals(3, result.rows.count { it.direction == Direction.GAVE })
        assertEquals(2, result.rows.count { it.direction == Direction.TOOK })
    }

    @Test
    fun `amounts are read as minor units and names normalised`() {
        val result = parse()
        val first = result.rows.first()
        assertEquals(16000L, first.amount)
        assertEquals("Amber", first.personName)
        assertEquals(Direction.GAVE, first.direction)
        assertEquals("FOOD", first.category)
        assertEquals(20708L, first.date)
    }

    @Test
    fun `paid column is read and remaining derived`() {
        val result = parse()
        val blue = result.rows.first { it.personName == "Blue" }
        assertEquals(36000L, blue.paid)
        assertEquals(0L, blue.remaining)
        assertTrue(blue.settled)

        val cedar = result.rows.first { it.personName == "Cedar" }
        assertEquals(13400L, cedar.paid)
        assertEquals(600L, cedar.remaining)
        assertFalse(cedar.settled)
    }

    @Test
    fun `a note with an embedded newline is one row`() {
        val result = parse()
        val amber = result.rows.first { it.note.contains("line one") }
        assertEquals(41700L, amber.amount)
        assertTrue(amber.note.contains("\n"))
        assertTrue(amber.note.contains("line two"))
    }

    @Test
    fun `tags split on spaces`() {
        val result = parse()
        assertEquals(listOf("nashta"), result.rows.first().tags)
    }

    @Test
    fun `a due date is read`() {
        val result = parse()
        // 2026-12-01 is epoch day 20788.
        assertEquals(20788L, result.rows.first { it.personName == "Dune" }.dueDate)
        assertEquals(null, result.rows.first { it.personName == "Amber" }.dueDate)
    }

    @Test
    fun `converting yields the expected net balances`() {
        val result = parse()
        val (people, entries) = CsvCodec.toEntities(result)
        val names = people.associate { it.id to it.name }
        val net = entries.groupBy { it.personId }.mapKeys { names[it.key]!! }
            .mapValues { (_, rows) -> rows.sumOf { Direction.fromStorage(it.direction).sign * it.amount } }
        // Amber: gave 160, took 417 -> -257.
        assertEquals(-25700L, net["Amber"])
        // Blue: gave 360, took 360 back -> 0.
        assertEquals(0L, net["Blue"])
        // Cedar: took 140, gave 134 back -> -6.
        assertEquals(-600L, net["Cedar"])
        // Dune: gave 500 -> 500.
        assertEquals(50000L, net["Dune"])
    }

    @Test
    fun `paid rows become settlement entries in the opposite direction`() {
        val result = parse()
        val (_, entries) = CsvCodec.toEntities(result)
        val settlements = entries.filter { it.kind == "SETTLEMENT" }
        assertEquals(2, settlements.size)
        assertEquals(5 + 2, entries.size)
        settlements.forEach { settlement ->
            val source = entries.first { it.id == com.sarim.khata.data.Json.decodeList(settlement.links).first() }
            assertEquals(
                Direction.fromStorage(source.direction).opposite.storage,
                settlement.direction,
            )
        }
    }

    @Test
    fun `the writer round trips the reference layout`() {
        val rows = listOf(
            CsvCodec.ExportRow(
                date = 20708L, personName = "Amber", direction = Direction.GAVE,
                category = "FOOD", tags = listOf("nashta"), note = "two coffees",
                amount = 16000L, paid = 0L, remaining = 16000L, dueDate = null, settled = false,
            ),
            CsvCodec.ExportRow(
                date = 20709L, personName = "Blue", direction = Direction.TOOK,
                category = "DRINK", tags = emptyList(), note = "with, comma",
                amount = 36000L, paid = 36000L, remaining = 0L, dueDate = 20720L, settled = true,
            ),
        )
        val text = CsvCodec.write(rows)
        assertTrue(text.startsWith(CsvCodec.HEADER.joinToString(",")))
        assertTrue(text.contains("\"with, comma\""))
        val reparsed = CsvCodec.parse(text)
        assertEquals(2, reparsed.rows.size)
        assertEquals(16000L, reparsed.rows[0].amount)
        assertEquals("two coffees", reparsed.rows[0].note)
        assertEquals(listOf("nashta"), reparsed.rows[0].tags)
        assertEquals(36000L, reparsed.rows[1].paid)
        assertTrue(reparsed.rows[1].settled)
        assertEquals(20720L, reparsed.rows[1].dueDate)
    }

    @Test
    fun `quoted cells with embedded newlines survive`() {
        val text = CsvCodec.HEADER.joinToString(",") + "\r\n" +
            "2026-10-20,Amber,Lent,Food,,\"line one\nline two\",417.00,0.00,417.00,,no\r\n"
        val result = CsvCodec.parse(text)
        assertEquals(1, result.rows.size)
        assertEquals("line one\nline two", result.rows[0].note)
        assertEquals(41700L, result.rows[0].amount)
    }

    @Test
    fun `a missing column is reported rather than guessed`() {
        val text = "Date,Person,Amount\r\n2026-10-20,Amber,417.00\r\n"
        val result = CsvCodec.parse(text)
        assertTrue(result.errors.isNotEmpty())
        assertTrue(result.errors.first().contains("Type"))
    }

    @Test
    fun `bad rows are flagged with their line number`() {
        val text = CsvCodec.HEADER.joinToString(",") + "\r\n" +
            "2026-10-20,Amber,Lent,Food,,,417.00,0.00,417.00,,no\r\n" +
            "not-a-date,Blue,Lent,Food,,,abc,0.00,0.00,,no\r\n"
        val result = CsvCodec.parse(text)
        assertEquals(2, result.rows.size)
        assertEquals(1, result.validRows.size)
        assertEquals(3, result.invalidRows.first().lineNumber)
        assertTrue(result.invalidRows.first().errors.any { it.contains("date") })
        assertTrue(result.invalidRows.first().errors.any { it.contains("amount") })
    }

    @Test
    fun `a utf8 bom is stripped`() {
        val text = "\uFEFF" + CsvCodec.HEADER.joinToString(",") + "\r\n" +
            "2026-10-20,Amber,Lent,Food,,,417.00,0.00,417.00,,no\r\n"
        val result = CsvCodec.parse(text)
        assertEquals(CsvCodec.HEADER, result.header)
        assertEquals(1, result.rows.size)
    }

    @Test
    fun `escaped quotes inside a cell are unescaped`() {
        val text = CsvCodec.HEADER.joinToString(",") + "\r\n" +
            "2026-10-20,Amber,Lent,Food,,,417.00,0.00,417.00,,no\r\n"
        val withQuote = text.replace("Amber", "\"A\"\"mber\"")
        val result = CsvCodec.parse(withQuote)
        // The reader unescapes `""` to `"`, then the name is normalised for display.
        assertEquals("A\"mber", result.rows[0].personName)
        assertEquals("a\"mber", result.rows[0].personName.lowercase())
    }

    @Test
    fun `paid is capped at the amount`() {
        val text = CsvCodec.HEADER.joinToString(",") + "\r\n" +
            "2026-10-20,Amber,Lent,Food,,,100.00,500.00,0.00,,no\r\n"
        val result = CsvCodec.parse(text)
        assertEquals(10000L, result.rows[0].paid)
        assertTrue(result.warnings.any { it.contains("more than the amount") })
    }
}
