package com.sarim.khata.report

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.sarim.khata.data.Json
import com.sarim.khata.data.LedgerRow
import com.sarim.khata.domain.Categories
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.Money
import java.io.File

/** One line of a statement, ready to print. */
data class StatementLine(
    val date: Long,
    val label: String,
    val note: String,
    val amount: Long,
    val direction: Direction,
    val running: Long,
)

/** A person statement: opening balance, the entries, the closing balance. */
data class StatementData(
    val personName: String,
    val currencySymbol: String,
    val opening: Long,
    val lines: List<StatementLine>,
    val gave: Long,
    val took: Long,
    val closing: Long,
    val from: Long?,
    val to: Long?,
) {
    val rangeLabel: String
        get() = when {
            from == null && to == null -> "All time"
            from != null && to != null -> "${DateUtil.iso(from)} to ${DateUtil.iso(to)}"
            from != null -> "From ${DateUtil.iso(from)}"
            to != null -> "Until ${DateUtil.iso(to)}"
            else -> "All time"
        }
}

object StatementBuilder {

    fun fromRows(
        personName: String,
        currencySymbol: String,
        rows: List<LedgerRow>,
        from: Long? = null,
        to: Long? = null,
    ): StatementData {
        // Rows arrive newest-first; a statement reads oldest-first.
        val ordered = rows.sortedWith(compareBy({ it.entry.date }, { it.entry.createdAt }))
        val opening = ordered
            .filter { from != null && it.entry.date < from }
            .sumOf { Direction.fromStorage(it.entry.direction).sign * it.entry.amount }
        val inRange = ordered.filter {
            (from == null || it.entry.date >= from) && (to == null || it.entry.date <= to)
        }
        var running = opening
        val lines = inRange.map { row ->
            val direction = Direction.fromStorage(row.entry.direction)
            running += direction.sign * row.entry.amount
            StatementLine(
                date = row.entry.date,
                label = if (direction == Direction.GAVE) "I gave" else "I took",
                note = row.entry.note.ifBlank { Json.decodeList(row.entry.tags).joinToString(", ") },
                amount = row.entry.amount,
                direction = direction,
                running = running,
            )
        }
        return StatementData(
            personName = personName,
            currencySymbol = currencySymbol,
            opening = opening,
            lines = lines,
            gave = inRange.filter { it.entry.direction == Direction.GAVE.storage }.sumOf { it.entry.amount },
            took = inRange.filter { it.entry.direction == Direction.TOOK.storage }.sumOf { it.entry.amount },
            closing = running,
            from = from,
            to = to,
        )
    }
}

/** Plain-text rendering, used for the share sheet and the clipboard. */
object TextExporter {

    fun statement(data: StatementData): String = buildString {
        appendLine("Khata — ${data.personName}")
        appendLine(data.rangeLabel)
        appendLine()
        if (data.opening != 0L) {
            appendLine("Opening balance: ${signed(data.opening, data.currencySymbol)}")
            appendLine()
        }
        data.lines.forEach { line ->
            appendLine(
                "${DateUtil.iso(line.date)}  ${line.label.padEnd(6)}  " +
                    "${data.currencySymbol} ${Money.toGrouped(line.amount).padStart(12)}  " +
                    "bal ${Money.toGrouped(kotlin.math.abs(line.running))}"
            )
            if (line.note.isNotBlank()) appendLine("        ${line.note}")
        }
        appendLine()
        appendLine("I gave: ${data.currencySymbol} ${Money.toGrouped(data.gave)}")
        appendLine("I took: ${data.currencySymbol} ${Money.toGrouped(data.took)}")
        appendLine("Balance: ${signed(data.closing, data.currencySymbol)}")
    }

    fun signed(amount: Long, symbol: String): String = when {
        amount > 0L -> "they owe you $symbol ${Money.toGrouped(amount)}"
        amount < 0L -> "you owe them $symbol ${Money.toGrouped(-amount)}"
        else -> "settled"
    }

    /**
     * Writes any text to the shared cache and returns the file.
     *
     * The cache is where a file another app will read belongs, and it is covered by the
     * provider's cache-path.
     */
    fun write(context: Context, text: String, fileName: String): File {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(text)
        return file
    }

    /**
     * The whole book as one text report.
     *
     * Used by the Reports screen: a person-by-person summary followed by the totals, so
     * the file is readable on its own without the app.
     */
    fun wholeBook(
        people: List<com.sarim.khata.data.PersonEntity>,
        entries: List<com.sarim.khata.data.EntryEntity>,
        symbol: String,
        title: String = "Summary",
    ): String = buildString {
        val names = people.associate { it.id to it.name }
        val byPerson = entries.groupBy { it.personId }

        appendLine("Khata — $title")
        appendLine(DateUtil.iso(DateUtil.todayEpochDay()))
        appendLine()

        val rows = people.map { person ->
            val net = byPerson[person.id].orEmpty().sumOf {
                Direction.fromStorage(it.direction).sign * it.amount
            }
            Triple(person.name, net, byPerson[person.id].orEmpty().size)
        }.sortedByDescending { kotlin.math.abs(it.second) }

        appendLine("PEOPLE".padEnd(24) + "BALANCE".padStart(16) + "ENTRIES".padStart(9))
        rows.forEach { (name, net, count) ->
            val balance = when {
                net > 0L -> "+${Money.toGrouped(net)}"
                net < 0L -> "-${Money.toGrouped(-net)}"
                else -> "settled"
            }
            appendLine(name.take(22).padEnd(24) + balance.padStart(16) + count.toString().padStart(9))
        }

        appendLine()
        val gave = entries.filter { it.direction == Direction.GAVE.storage }.sumOf { it.amount }
        val took = entries.filter { it.direction == Direction.TOOK.storage }.sumOf { it.amount }
        appendLine("I gave: $symbol ${Money.toGrouped(gave)}")
        appendLine("I took: $symbol ${Money.toGrouped(took)}")
        appendLine("Net: ${signed(gave - took, symbol)}")
        appendLine()
        appendLine("${entries.size} entries across ${people.size} people")
        if (names.isEmpty()) appendLine("(no people yet)")
    }
}

/** PDF rendering through Android's own PdfDocument, so no library is needed. */
object PdfExporter {

    private const val PAGE_WIDTH = 595   // A4 at 72 dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val LINE_HEIGHT = 16f

    fun writeStatement(context: Context, data: StatementData, fileName: String): File {
        val document = PdfDocument()
        val title = Paint().apply { textSize = 18f; isFakeBoldText = true }
        val heading = Paint().apply { textSize = 12f; isFakeBoldText = true }
        val body = Paint().apply { textSize = 10f }
        val small = Paint().apply { textSize = 8f }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = MARGIN

        fun newPage() {
            document.finishPage(page)
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN
        }

        fun line(text: String, paint: Paint, extra: Float = 0f) {
            if (y > PAGE_HEIGHT - MARGIN) newPage()
            canvas.drawText(text, MARGIN, y, paint)
            y += LINE_HEIGHT + extra
        }

        line("Khata — ${data.personName}", title, 4f)
        line(data.rangeLabel, small, 8f)
        if (data.opening != 0L) {
            line("Opening balance: ${TextExporter.signed(data.opening, data.currencySymbol)}", heading, 6f)
        }

        line("Date", heading)
        canvas.drawText("Status", MARGIN + 90f, y - LINE_HEIGHT, heading)
        canvas.drawText("Amount", MARGIN + 200f, y - LINE_HEIGHT, heading)
        canvas.drawText("Balance", MARGIN + 320f, y - LINE_HEIGHT, heading)
        y += 4f

        data.lines.forEach { entry ->
            if (y > PAGE_HEIGHT - MARGIN - LINE_HEIGHT * 2) newPage()
            val rowY = y
            canvas.drawText(DateUtil.iso(entry.date), MARGIN, rowY, body)
            canvas.drawText(entry.label, MARGIN + 90f, rowY, body)
            canvas.drawText(
                "${if (entry.direction == Direction.GAVE) "+" else "−"}${Money.toGrouped(entry.amount)}",
                MARGIN + 200f,
                rowY,
                body,
            )
            canvas.drawText(Money.toGrouped(kotlin.math.abs(entry.running)), MARGIN + 320f, rowY, body)
            y += LINE_HEIGHT
            if (entry.note.isNotBlank()) {
                canvas.drawText(entry.note.take(90), MARGIN + 20f, y, small)
                y += LINE_HEIGHT - 4f
            }
        }

        y += 8f
        line("I gave: ${data.currencySymbol} ${Money.toGrouped(data.gave)}", body)
        line("I took: ${data.currencySymbol} ${Money.toGrouped(data.took)}", body)
        line("Balance: ${TextExporter.signed(data.closing, data.currencySymbol)}", heading)
        line("", small)
        line("Generated by Khata on ${DateUtil.iso(DateUtil.todayEpochDay())}", small)

        document.finishPage(page)

        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.outputStream().use { document.writeTo(it) }
        document.close()
        return file
    }
}

/** Turns a file into a URI another app may read, and builds the share intent. */
object Share {

    fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun text(context: Context, text: String, subject: String): android.content.Intent =
        android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_SUBJECT, subject)
            putExtra(android.content.Intent.EXTRA_TEXT, text)
        }

    /**
     * Shares a file as itself.
     *
     * The `ClipData` is not decoration: without it the URI read permission often
     * fails to reach the app the user picks, and that app then falls back to
     * wrapping the file in an archive instead of opening the image.
     */
    fun file(context: Context, file: File, mimeType: String, subject: String): android.content.Intent {
        val uri = uriFor(context, file)
        return android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(android.content.Intent.EXTRA_SUBJECT, subject)
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri(file.name, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun sms(phone: String, body: String): android.content.Intent =
        android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
            data = android.net.Uri.parse("smsto:$phone")
            putExtra("sms_body", body)
        }

    fun email(address: String, subject: String, body: String): android.content.Intent =
        android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
            data = android.net.Uri.parse("mailto:$address")
            putExtra(android.content.Intent.EXTRA_SUBJECT, subject)
            putExtra(android.content.Intent.EXTRA_TEXT, body)
        }

    fun whatsapp(phone: String, body: String): android.content.Intent =
        android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
            val digits = phone.filter { it.isDigit() }
            data = android.net.Uri.parse("https://wa.me/$digits?text=${android.net.Uri.encode(body)}")
        }

    fun dial(phone: String): android.content.Intent =
        android.content.Intent(android.content.Intent.ACTION_DIAL).apply {
            data = android.net.Uri.parse("tel:$phone")
        }
}
