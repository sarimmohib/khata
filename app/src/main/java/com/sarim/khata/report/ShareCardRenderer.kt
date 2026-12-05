package com.sarim.khata.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import com.sarim.khata.domain.DateUtil
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.Money
import com.sarim.khata.domain.Text
import java.io.File
import kotlin.math.abs

/**
 * One person's balance as a compact flash card.
 *
 * The card is drawn, not screenshotted, so it looks the same on every device and
 * carries no private detail beyond the name and the figure.
 */
data class ShareCardData(
    val personName: String,
    val balance: Long,
    val currencySymbol: String,
    val gave: Long,
    val took: Long,
    val entryCount: Int,
    val lastDate: Long?,
    val note: String = "",
) {
    val direction: Direction? get() = when {
        balance > 0L -> Direction.GAVE
        balance < 0L -> Direction.TOOK
        else -> null
    }
    val headline: String
        get() = when {
            balance > 0L -> "OWES YOU"
            balance < 0L -> "YOU OWE THEM"
            else -> "ALL SETTLED"
        }
    val subline: String
        get() = when {
            balance > 0L -> "you gave, they pay back"
            balance < 0L -> "they gave, you pay back"
            else -> "nothing outstanding"
        }
}

/**
 * Draws a share card to a PNG.
 *
 * The palette is written out rather than read from the theme, because this runs
 * off-screen where no composition exists. The colours match the app's light look.
 */
object ShareCardRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1350

    private const val INK = 0xFF171D1A.toInt()
    private const val MUTED = 0xFF3F4944.toInt()
    private const val FAINT = 0xFF6F7973.toInt()
    private const val PAPER = 0xFFFAFDFB.toInt()
    private const val BONE = 0xFFF3F8F5.toInt()
    private const val GREEN = 0xFF2E7A61.toInt()
    private const val GREEN_WASH = 0xFFB8E6D6.toInt()
    private const val BLUE = 0xFF2B5D8C.toInt()
    private const val BLUE_WASH = 0xFFCFE4FF.toInt()

    fun render(data: ShareCardData): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val accent = when (data.direction) {
            Direction.GAVE -> GREEN
            Direction.TOOK -> BLUE
            null -> FAINT
        }
        val wash = when (data.direction) {
            Direction.GAVE -> GREEN_WASH
            Direction.TOOK -> BLUE_WASH
            null -> 0xFFE0EAE4.toInt()
        }

        // Page.
        canvas.drawColor(BONE)

        val pad = 64f
        val card = RectF(pad, pad, WIDTH - pad, HEIGHT - pad)
        val radius = 56f

        // Card body with a soft shadow so it lifts off the page.
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x22000000
            setShadowLayer(24f, 0f, 10f, 0x30000000)
        }
        canvas.drawRoundRect(card, radius, radius, shadow)

        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PAPER }
        canvas.drawRoundRect(card, radius, radius, body)

        // Spine down the margin, the app's signature.
        val spine = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.save()
        canvas.clipRect(card)
        canvas.drawRect(card.left, card.top, card.left + 18f, card.bottom, spine)
        canvas.restore()

        var y = card.top + 96f
        val left = card.left + 76f
        val right = card.right - 60f

        // "KHATA" mark.
        val mark = textPaint(30f, FAINT, Typeface.MONOSPACE, bold = true)
        canvas.drawText("KHATA", left, y, mark)
        val date = textPaint(26f, FAINT, Typeface.MONOSPACE)
        val stamp = DateUtil.iso(DateUtil.todayEpochDay())
        canvas.drawText(stamp, right - date.measureText(stamp), y, date)
        y += 96f

        // Name.
        val namePaint = textPaint(64f, INK, Typeface.SANS_SERIF, bold = true)
        y = drawWrapped(canvas, data.personName, namePaint, left, y, right - left, 76f, maxLines = 2)
        y += 20f

        // Headline: who owes whom.
        val headline = textPaint(34f, accent, Typeface.MONOSPACE, bold = true)
        canvas.drawText(data.headline, left, y, headline)
        y += 44f
        val subline = textPaint(28f, MUTED, Typeface.SANS_SERIF)
        canvas.drawText(data.subline, left, y, subline)
        y += 120f

        // The figure, as large as it will go on one line.
        val amountText = if (data.balance == 0L) {
            "Settled"
        } else {
            "${data.currencySymbol} ${Money.toGrouped(abs(data.balance))}"
        }
        var size = 150f
        val amountPaint = textPaint(size, accent, Typeface.MONOSPACE, bold = true)
        while (amountPaint.measureText(amountText) > (right - left) && size > 60f) {
            size -= 6f
            amountPaint.textSize = size
        }
        canvas.drawText(amountText, left, y, amountPaint)
        y += 96f

        // A wash panel with the two columns, split by a page rule.
        val panelTop = y
        val panelBottom = panelTop + 300f
        val panel = RectF(left - 24f, panelTop, right + 24f, panelBottom)
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = wash }
        canvas.drawRoundRect(panel, 36f, 36f, panelPaint)

        val columnWidth = (panel.width() - 96f) / 2f
        val midX = panel.left + 48f + columnWidth
        val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = FAINT
            alpha = 90
            strokeWidth = 2f
        }
        canvas.drawLine(midX, panelTop + 48f, midX, panelBottom - 48f, rule)

        val labelPaint = textPaint(26f, MUTED, Typeface.MONOSPACE, bold = true)
        val valuePaint = textPaint(52f, INK, Typeface.MONOSPACE, bold = true)
        val gaveX = panel.left + 48f
        val tookX = midX + 40f

        canvas.drawText("I GAVE", gaveX, panelTop + 84f, labelPaint)
        canvas.drawText(Money.toCompact(data.gave), gaveX, panelTop + 168f, valuePaint)
        canvas.drawText("I TOOK", tookX, panelTop + 84f, labelPaint)
        canvas.drawText(Money.toCompact(data.took), tookX, panelTop + 168f, valuePaint)

        val metaPaint = textPaint(26f, MUTED, Typeface.MONOSPACE)
        val entries = if (data.entryCount == 1) "1 ENTRY" else "${data.entryCount} ENTRIES"
        canvas.drawText(entries, gaveX, panelBottom - 60f, metaPaint)
        data.lastDate?.let { last ->
            val label = "LAST ${DateUtil.formatShort(last).uppercase()}"
            canvas.drawText(label, tookX, panelBottom - 60f, metaPaint)
        }

        y = panelBottom + 80f

        // Optional note.
        if (data.note.isNotBlank()) {
            val notePaint = textPaint(30f, MUTED, Typeface.SANS_SERIF)
            y = drawWrapped(
                canvas,
                Text.oneLine(data.note),
                notePaint,
                left,
                y,
                right - left,
                40f,
                maxLines = 2,
            )
        }

        // Footer: how to read it, so the card explains itself to whoever receives it.
        val footer = textPaint(24f, FAINT, Typeface.MONOSPACE)
        val footerText = "I gave − I took = balance"
        canvas.drawText(footerText, left, card.bottom - 56f, footer)

        return bitmap
    }

    fun write(context: Context, data: ShareCardData, fileName: String): File {
        // The shared cache is the conventional place for a file another app will
        // read, and it is covered by the provider's cache-path.
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, fileName)
        render(data).let { bitmap ->
            file.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bitmap.recycle()
        }
        return file
    }

    private fun textPaint(size: Float, color: Int, typeface: Typeface, bold: Boolean = false): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            this.typeface = if (bold) {
                Typeface.create(typeface, Typeface.BOLD)
            } else {
                typeface
            }
        }

    /** Draws text wrapped to [maxWidth], returning the y after the last line. */
    private fun drawWrapped(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        maxLines: Int,
    ): Float {
        val words = text.split(' ')
        var line = StringBuilder()
        var y = startY
        var drawn = 0
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                canvas.drawText(line.toString(), x, y, paint)
                y += lineHeight
                drawn++
                if (drawn >= maxLines) return y
                line = StringBuilder(word)
            } else {
                line = StringBuilder(candidate)
            }
        }
        if (line.isNotEmpty() && drawn < maxLines) {
            canvas.drawText(line.toString(), x, y, paint)
            y += lineHeight
        }
        return y
    }
}
