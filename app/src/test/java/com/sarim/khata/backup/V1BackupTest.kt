package com.sarim.khata.backup

import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.EntryKind
import com.sarim.khata.domain.Ledger
import com.sarim.khata.domain.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reads a v1 backup and checks that the import is lossless.
 *
 * The fixture is a small synthetic book shaped exactly like the v1 format the
 * older app writes — same field names, same types, same `payments` list — so the
 * conversion is exercised without shipping anyone's real ledger.
 */
class V1BackupTest {

    /**
     * Three people, five entries, two of which carry a v1 `payments` list:
     * one full repayment and one partial.
     */
    private val fixture = """
        {
          "version": 1,
          "settings": { "currency": "PKR", "themeMode": "SYSTEM", "dynamicColor": true },
          "people": [
            { "id": "p-amber", "name": "Amber", "note": "", "colorIndex": 0, "createdAt": 1791584304137 },
            { "id": "p-blue", "name": "Blue", "note": "a note", "colorIndex": 3, "createdAt": 1791587075917 },
            { "id": "p-cedar", "name": "Cedar", "note": "", "colorIndex": 6, "createdAt": 1791646541930 }
          ],
          "entries": [
            {
              "id": "e-1", "personId": "p-amber", "amount": 16000, "direction": "LENT",
              "category": "FOOD", "tags": ["nashta"], "note": "breakfast",
              "date": 20708, "dueDate": null, "payments": [], "createdAt": 1791586458039
            },
            {
              "id": "e-2", "personId": "p-amber", "amount": 36000, "direction": "LENT",
              "category": "DRINK", "tags": [], "note": "two coffees",
              "date": 20717, "dueDate": null,
              "payments": [
                { "id": "pay-1", "amount": 36000, "date": 20746, "note": "Settled" }
              ],
              "createdAt": 1791587171177
            },
            {
              "id": "e-3", "personId": "p-blue", "amount": 14000, "direction": "BORROWED",
              "category": "FOOD", "tags": ["pizza"], "note": "",
              "date": 20737, "dueDate": null,
              "payments": [
                { "id": "pay-2", "amount": 13400, "date": 20774, "note": "Settle up" }
              ],
              "createdAt": 1791713258965
            },
            {
              "id": "e-4", "personId": "p-blue", "amount": 44000, "direction": "LENT",
              "category": "LOAN", "tags": [], "note": "",
              "date": 20736, "dueDate": null, "payments": [], "createdAt": 1791587462579
            },
            {
              "id": "e-5", "personId": "p-cedar", "amount": 70000, "direction": "BORROWED",
              "category": "BILLS", "tags": [], "note": "a longer note\nwith a second line",
              "date": 20732, "dueDate": 20760, "payments": [], "createdAt": 1791586928350
            }
          ]
        }
    """.trimIndent()

    private fun parse() = BackupCodec.parse(fixture)

    /** Net balance per person name, computed by the add-as-you-go rule. */
    private fun netByName(parsed: ParsedBackup): Map<String, Long> {
        val names = parsed.people.associate { it.id to it.name }
        return parsed.entries
            .groupBy { it.personId }
            .mapKeys { names[it.key] ?: it.key }
            .mapValues { (_, rows) ->
                rows.sumOf { row ->
                    val dir = Direction.fromStorage(row.direction)
                    if (EntryKind.fromStorage(row.kind) == EntryKind.NOTE) 0L else dir.sign * row.amount
                }
            }
    }

    @Test
    fun `parses as version 1 with no errors`() {
        val parsed = parse()
        assertEquals(1, parsed.version)
        assertTrue("Errors: ${parsed.errors}", parsed.isValid)
        assertTrue(parsed.warnings.isEmpty())
    }

    @Test
    fun `settings are read`() {
        val parsed = parse()
        assertNotNull(parsed.settings)
        assertEquals("PKR", parsed.settings!!.currency)
        assertEquals("SYSTEM", parsed.settings!!.themeMode)
        assertEquals(true, parsed.settings!!.dynamicColor)
    }

    @Test
    fun `people keep ids, names, colours and creation times`() {
        val parsed = parse()
        assertEquals(3, parsed.people.size)
        val amber = parsed.people.first { it.id == "p-amber" }
        assertEquals("Amber", amber.name)
        assertEquals(0, amber.colorIndex)
        assertEquals(1791584304137L, amber.createdAt)
        val blue = parsed.people.first { it.id == "p-blue" }
        assertEquals("a note", blue.note)
        assertEquals(3, blue.colorIndex)
    }

    @Test
    fun `an entry keeps amount, direction, date, tags and note`() {
        val parsed = parse()
        val entry = parsed.entries.first { it.id == "e-1" }
        assertEquals(16000L, entry.amount)
        assertEquals(Direction.GAVE.storage, entry.direction)
        assertEquals("FOOD", entry.category)
        assertEquals(20708L, entry.date)
        assertEquals(1791586458039L, entry.createdAt)
        assertEquals(listOf("nashta"), com.sarim.khata.data.Json.decodeList(entry.tags))
        assertEquals("breakfast", entry.note)
    }

    @Test
    fun `a due date survives`() {
        val parsed = parse()
        assertEquals(20760L, parsed.entries.first { it.id == "e-5" }.dueDate)
        assertEquals(null, parsed.entries.first { it.id == "e-1" }.dueDate)
    }

    @Test
    fun `a multi-line note survives`() {
        val parsed = parse()
        val note = parsed.entries.first { it.id == "e-5" }.note
        assertTrue(note.contains("\n"))
        assertTrue(note.contains("second line"))
    }

    @Test
    fun `five entries plus one converted entry per payment`() {
        val parsed = parse()
        assertEquals(5, parsed.entries.count { EntryKind.fromStorage(it.kind) == EntryKind.NORMAL })
        assertEquals(2, parsed.convertedPayments)
        assertEquals(7, parsed.entries.size)
    }

    @Test
    fun `a full payment becomes an opposite-direction entry linked back`() {
        val parsed = parse()
        val settlement = parsed.entries.first { it.id == "pay-1" }
        assertEquals(Direction.TOOK.storage, settlement.direction)
        assertEquals(36000L, settlement.amount)
        assertEquals(20746L, settlement.date)
        assertEquals("Settled", settlement.note)
        assertEquals(EntryKind.SETTLEMENT.storage, settlement.kind)
        assertEquals(listOf("e-2"), com.sarim.khata.data.Json.decodeList(settlement.links))
        // The original entry is untouched: still GAVE, still 36000.
        val original = parsed.entries.first { it.id == "e-2" }
        assertEquals(Direction.GAVE.storage, original.direction)
        assertEquals(36000L, original.amount)
    }

    @Test
    fun `a partial payment becomes a partial settlement`() {
        val parsed = parse()
        val settlement = parsed.entries.first { it.id == "pay-2" }
        // The original was BORROWED, so the repayment is GAVE.
        assertEquals(Direction.GAVE.storage, settlement.direction)
        assertEquals(13400L, settlement.amount)
        assertEquals("Settle up", settlement.note)
    }

    @Test
    fun `net balances follow the add-as-you-go rule`() {
        val parsed = parse()
        val net = netByName(parsed)
        // Amber: gave 160 + 360, took 360 back -> 160.
        assertEquals(16000L, net["Amber"])
        // Blue: gave 440, took 140, gave 134 back -> 440 - 140 + 134 = 434.
        assertEquals(43400L, net["Blue"])
        // Cedar: took 700 -> -700.
        assertEquals(-70000L, net["Cedar"])
        assertEquals(-10600L, net.values.sum())
    }

    @Test
    fun `the whole book balances through the ledger rule`() {
        val parsed = parse()
        val ledger = parsed.entries.map { it.toLedgerEntry() }
        val summary = Ledger.summarize(ledger)
        assertEquals(16000L + 36000L + 44000L + 13400L, summary.gave)
        assertEquals(36000L + 14000L + 70000L, summary.took)
        assertEquals(-10600L, summary.net)
        assertEquals(7, summary.entryCount)
    }

    @Test
    fun `allocation never overpays an entry`() {
        val parsed = parse()
        val ledger = parsed.entries.map { it.toLedgerEntry() }
        val allocation = Ledger.allocate(ledger)
        assertTrue(allocation.values.all { it.paid in 0L..it.entry.amount })
        val openGave = allocation.values.filter { it.entry.direction == Direction.GAVE }.sumOf { it.remaining }
        val openTook = allocation.values.filter { it.entry.direction == Direction.TOOK }.sumOf { it.remaining }
        assertEquals(Ledger.balance(ledger), openGave - openTook)
    }

    @Test
    fun `exporting back to v1 preserves the book`() {
        val parsed = parse()
        val json = BackupCodec.toV1Json(parsed.people, parsed.entries, parsed.settings)
        val reparsed = BackupCodec.parse(json)
        assertTrue(reparsed.isValid)
        assertEquals(1, reparsed.version)
        assertEquals(parsed.people.size, reparsed.people.size)
        assertEquals(parsed.entries.size, reparsed.entries.size)
        // The settlements stay as entries because v1 `payments` is written empty.
        assertEquals(0, reparsed.convertedPayments)
        assertEquals(parsed.netBalance, reparsed.netBalance)
        val before = parsed.entries.associate { it.id to (it.amount to it.direction) }
        reparsed.entries.forEach { row ->
            assertEquals("amount changed for ${row.id}", before[row.id]!!.first, row.amount)
            assertEquals("direction changed for ${row.id}", before[row.id]!!.second, row.direction)
        }
    }

    @Test
    fun `a v2 round trip is lossless and keeps the settlement links`() {
        val parsed = parse()
        val json = BackupCodec.toV2Json(parsed.people, parsed.entries, settings = parsed.settings)
        val reparsed = BackupCodec.parse(json)
        assertTrue(reparsed.isValid)
        assertEquals(2, reparsed.version)
        assertEquals(parsed.entries.size, reparsed.entries.size)
        assertEquals(parsed.netBalance, reparsed.netBalance)
        val original = parsed.entries.first { it.id == "pay-1" }
        val roundTripped = reparsed.entries.first { it.id == original.id }
        assertEquals(
            com.sarim.khata.data.Json.decodeList(original.links),
            com.sarim.khata.data.Json.decodeList(roundTripped.links),
        )
    }

    @Test
    fun `the checksum is stable across a v2 round trip`() {
        val parsed = parse()
        val reparsed = BackupCodec.parse(
            BackupCodec.toV2Json(parsed.people, parsed.entries)
        )
        assertEquals(
            BackupCodec.checksum(parsed.people, parsed.entries),
            BackupCodec.checksum(reparsed.people, reparsed.entries),
        )
    }

    @Test
    fun `malformed files fail with a message instead of crashing`() {
        assertFalse(BackupCodec.parse("not json").isValid)
        assertFalse(BackupCodec.parse("[1,2,3]").isValid)
        assertFalse(BackupCodec.parse("{}").isValid)
        assertTrue(BackupCodec.parse("""{"version":1,"people":[],"entries":[]}""").errors.isNotEmpty())
    }

    @Test
    fun `an unknown direction is skipped with a warning`() {
        val json = """
            {
              "version": 1,
              "people": [{"id":"p1","name":"Ali","note":"","colorIndex":0,"createdAt":1}],
              "entries": [
                {"id":"e1","personId":"p1","amount":100,"direction":"LENT","category":"FOOD","tags":[],"note":"","date":20708,"dueDate":null,"payments":[],"createdAt":1},
                {"id":"e2","personId":"p1","amount":100,"direction":"SIDEWAYS","category":"FOOD","tags":[],"note":"","date":20708,"dueDate":null,"payments":[],"createdAt":2}
              ]
            }
        """.trimIndent()
        val parsed = BackupCodec.parse(json)
        assertTrue(parsed.isValid)
        assertEquals(1, parsed.entries.size)
        assertEquals("e1", parsed.entries.first().id)
        assertTrue(parsed.warnings.any { it.contains("SIDEWAYS") })
    }

    @Test
    fun `an entry for an unknown person is dropped`() {
        val json = """
            {
              "version": 1,
              "people": [{"id":"p1","name":"Ali","note":"","colorIndex":0,"createdAt":1}],
              "entries": [
                {"id":"e1","personId":"ghost","amount":100,"direction":"LENT","category":"FOOD","tags":[],"note":"","date":20708,"dueDate":null,"payments":[],"createdAt":1}
              ]
            }
        """.trimIndent()
        val parsed = BackupCodec.parse(json)
        assertTrue(parsed.entries.isEmpty())
        assertTrue(parsed.warnings.any { it.contains("unknown person") })
    }

    @Test
    fun `amounts stay in minor units through the codec`() {
        val parsed = parse()
        assertEquals(16000L, parsed.entries.first { it.id == "e-1" }.amount)
        assertEquals("160.00", Money.toPlain(parsed.entries.first { it.id == "e-1" }.amount))
    }

    @Test
    fun `version detection is cheap and safe`() {
        assertEquals(1, BackupCodec.peekVersion("""{"version":1}"""))
        assertEquals(2, BackupCodec.peekVersion("""{"version":2}"""))
        assertEquals(null, BackupCodec.peekVersion("nonsense"))
    }
}
