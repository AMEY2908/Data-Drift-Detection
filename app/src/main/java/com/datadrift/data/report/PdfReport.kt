package com.datadrift.data.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import com.datadrift.R
import com.datadrift.data.engine.headline
import com.datadrift.data.model.DriftResult
import com.datadrift.data.model.ShareBin
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

// A4 in points, 72 per inch.
private const val WIDTH = PdfReport.WIDTH
private const val HEIGHT = PdfReport.HEIGHT
private const val EDGE = 40f
private const val INNER = WIDTH - 2 * EDGE
private const val BOTTOM = HEIGHT - 48f

private const val INK = 0xFF121A2E.toInt()
private const val MUTED = 0xFF5D6884.toInt()
private const val LINE = 0xFFE3E7F2.toInt()
private const val REFERENCE = 0xFF2F6BFF.toInt()
private const val CURRENT = 0xFFF0468A.toInt()

private val LEVELS = listOf("High", "Medium", "Low", "No Drift", "Not compared")
private fun fill(level: String) = when (level) {
    "High" -> 0xFFE5383B.toInt()
    "Medium" -> 0xFFE07A00.toInt()
    "Low" -> 0xFFC99A00.toInt()
    "Not compared" -> 0xFF76819C.toInt()
    else -> 0xFF12A270.toInt()
}

/** A strip of the page with a known height. [header] is repeated when the strip starts a new page. */
private class Block(val height: Float, val header: Block? = null, val draw: Canvas.(y: Float) -> Unit)

/** Draws a printable report. Always light, whatever theme the app uses. */
class PdfReport(context: Context, private val report: Report) {
    private fun face(font: Int) = ResourcesCompat.getFont(context.applicationContext, font) ?: Typeface.DEFAULT
    private val context = context.applicationContext
    private val regular = face(R.font.manrope_400)
    private val bold = face(R.font.manrope_700)
    private val display = face(R.font.space_grotesk_700)

    private fun text(size: Float, color: Int = INK, face: Typeface = regular) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = face
    }
    private fun paint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    /** Draws one line, cut with an ellipsis when it is wider than [room]. */
    private fun Canvas.line(value: String, x: Float, y: Float, style: TextPaint, room: Float = INNER, end: Boolean = false) {
        val shown = TextUtils.ellipsize(value.replace('\n', ' '), style, room, TextUtils.TruncateAt.END).toString()
        drawText(shown, if (end) x - style.measureText(shown) else x, y, style)
    }

    private fun paragraph(value: String, style: TextPaint, gap: Float, x: Float = EDGE, width: Float = INNER): Block {
        val layout = StaticLayout.Builder.obtain(value, 0, value.length, style, width.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f, 1f).setMaxLines(6).setEllipsize(TextUtils.TruncateAt.END).build()
        return Block(layout.height + gap) { y ->
            save()
            translate(x, y)
            layout.draw(this)
            restore()
        }
    }

    private fun title(value: String) = Block(34f) { y -> line(value, EDGE, y + 22f, text(15f, face = bold)) }

    fun write(output: OutputStream) {
        val document = PdfDocument()
        try {
            for (i in pages.indices) {
                val page = document.startPage(PdfDocument.PageInfo.Builder(WIDTH, HEIGHT, i + 1).create())
                draw(page.canvas, i)
                document.finishPage(page)
            }
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    companion object {
        const val WIDTH = 595
        const val HEIGHT = 842
    }

    private val pages by lazy { paginate(blocks()) }
    val pageCount: Int get() = pages.size

    /** Draws one page on a canvas of [WIDTH] by [HEIGHT] points. */
    fun draw(canvas: Canvas, index: Int) {
        pages[index].forEach { (y, block) -> block.draw(canvas, y) }
        val small = text(8.5f, MUTED)
        canvas.line("DataDrift ${report.appVersion}", EDGE, HEIGHT - 24f, small)
        canvas.line("Page ${index + 1} of ${pages.size}", WIDTH - EDGE, HEIGHT - 24f, small, end = true)
    }

    private fun paginate(blocks: List<Block>): List<List<Pair<Float, Block>>> {
        val pages = mutableListOf(mutableListOf<Pair<Float, Block>>())
        var y = 0f
        for (block in blocks) {
            if (y + block.height > BOTTOM && pages.last().isNotEmpty()) {
                pages += mutableListOf<Pair<Float, Block>>()
                y = EDGE
                block.header?.let {
                    pages.last() += y to it
                    y += it.height
                }
            }
            pages.last() += y to block
            y += block.height
        }
        return pages
    }

    private fun blocks(): List<Block> = buildList {
        add(cover())
        add(overview())
        val drifted = report.results.filter { it.driftDetected }
        add(title("What changed"))
        if (drifted.isEmpty()) add(paragraph("No column changed more than chance explains.", text(11f), 8f))
        drifted.take(5).forEach { add(paragraph("•  " + it.headline(), text(11f), 5f)) }
        if (drifted.size > 5) add(paragraph("${drifted.size - 5} more are listed in the table.", text(10f, MUTED), 6f))

        add(title("All columns"))
        val head = tableHead()
        add(head)
        report.results.forEach { add(tableRow(it, head)) }

        val charts = drifted.filter { it.distribution != null || it.categories.isNotEmpty() }.take(6)
        if (charts.isNotEmpty()) {
            add(Block(14f) {})
            // Keep the heading on the same page as the first chart.
            val first = chart(charts.first())
            val heading = title("Largest changes")
            add(Block(heading.height + first.height) { y -> heading.draw(this, y); first.draw(this, y + heading.height) })
            charts.drop(1).forEach { add(chart(it)) }
        }
        add(paragraph("Ratings use the Population Stability Index and count only changes larger than chance explains. " +
            "Check how the data was collected before changing a model.", text(9f, MUTED), 0f))
    }

    private fun cover() = Block(124f) { y ->
        val band = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, WIDTH.toFloat(), 104f,
                intArrayOf(0xFF3446EA.toInt(), 0xFF7A3FF2.toInt(), 0xFFC23D8C.toInt()), null, Shader.TileMode.CLAMP)
        }
        drawRect(0f, y, WIDTH.toFloat(), y + 104f, band)
        val white = 0xFFFFFFFF.toInt()
        line(if (report.isSample) "Data drift report · Sample" else "Data drift report", EDGE, y + 44f, text(24f, white, display))
        line("${report.referenceName}  →  ${report.currentName}", EDGE, y + 66f, text(11f, white, bold))
        val date = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.SHORT)
            .format(Instant.ofEpochMilli(report.createdAt).atZone(ZoneId.systemDefault()))
        line(date, EDGE, y + 83f, text(10f, white))
    }

    private fun overview(): Block {
        val counts = LEVELS.map { level -> level to report.results.count { it.severity == level } }.filter { it.second > 0 }
        return Block(maxOf(128f, 24f + counts.size * 22f)) { y ->
            val ring = RectF(EDGE + 8f, y + 8f, EDGE + 104f, y + 104f)
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 13f }
            var start = -90f
            val gap = if (counts.size > 1) 3f else 0f
            for ((level, count) in counts) {
                val sweep = 360f * count / report.results.size
                stroke.color = fill(level)
                drawArc(ring, start + gap / 2, maxOf(sweep - gap, 1f), false, stroke)
                start += sweep
            }
            val number = text(26f, face = display)
            val shown = report.drifted.toString()
            line(shown, ring.centerX() - number.measureText(shown) / 2, ring.centerY() + 5f, number)
            val note = text(8.5f, MUTED)
            val of = "of ${report.results.size} drifted"
            line(of, ring.centerX() - note.measureText(of) / 2, ring.centerY() + 18f, note)
            counts.forEachIndexed { i, (level, count) ->
                val row = y + 34f + i * 22f
                drawCircle(EDGE + 142f, row - 4f, 4.5f, paint(fill(level)))
                line("$count", EDGE + 156f, row, text(13f, face = bold))
                line(severityName(level), EDGE + 184f, row, text(11.5f, MUTED))
            }
        }
    }

    // Left edges of the table columns. The last two are right-aligned.
    private val xs = floatArrayOf(EDGE, EDGE + 190f, EDGE + 270f, EDGE + 410f, WIDTH - EDGE)

    private fun tableHead() = Block(20f) { y ->
        val style = text(9f, MUTED, bold)
        line("Column", xs[0], y + 12f, style)
        line("Type", xs[1], y + 12f, style)
        line("Rating", xs[2], y + 12f, style)
        line("Drift score", xs[3], y + 12f, style, end = true)
        line("Missing", xs[4], y + 12f, style, end = true)
        drawLine(EDGE, y + 18f, WIDTH - EDGE, y + 18f, paint(LINE))
    }

    private fun tableRow(r: DriftResult, head: Block) = Block(21f, head) { y ->
        line(r.feature, xs[0], y + 14f, text(10f, face = bold), xs[1] - xs[0] - 10f)
        line(r.type, xs[1], y + 14f, text(10f, MUTED))
        drawCircle(xs[2] + 4f, y + 10.5f, 3.5f, paint(fill(r.severity)))
        line(severityName(r.severity), xs[2] + 13f, y + 14f, text(10f))
        line(if (r.severity == "Not compared") "—" else decimal(r.driftScore), xs[3], y + 14f, text(10f), end = true)
        line("${share(r.referenceMissing)} → ${share(r.currentMissing)}", xs[4], y + 14f, text(10f, MUTED), end = true)
        drawLine(EDGE, y + 20f, WIDTH - EDGE, y + 20f, paint(LINE))
    }

    private fun chart(r: DriftResult) = Block(178f) { y ->
        val name = text(12f, face = bold)
        line(r.feature, EDGE, y + 14f, name, 300f)
        line(severityName(r.severity) + " · " + decimal(r.driftScore), WIDTH - EDGE, y + 14f, text(10f, MUTED, bold), end = true)
        line(r.headline(), EDGE, y + 30f, text(10f, MUTED))
        val bins = r.distribution?.bins ?: r.categories
        val plot = RectF(EDGE + 34f, y + 44f, WIDTH - EDGE, y + 138f)
        val top = bins.maxOf { maxOf(it.reference, it.current) }.coerceAtLeast(1e-9)
        val small = text(8f, MUTED)
        for ((part, label) in listOf(1f to share(top), .5f to share(top / 2), 0f to "0%")) {
            val level = plot.bottom - plot.height() * part
            drawLine(plot.left, level, plot.right, level, paint(LINE))
            line(label, plot.left - 6f, level + 3f, small, end = true)
        }
        val slot = plot.width() / bins.size
        val bar = minOf(slot / 2 - 1.5f, 22f)
        bins.forEachIndexed { i, bin ->
            val middle = plot.left + slot * (i + .5f)
            column(middle - .75f - bar, bar, plot, bin.reference / top, REFERENCE)
            column(middle + .75f, bar, plot, bin.current / top, CURRENT)
        }
        xLabels(r, bins, plot, slot, small)
        drawCircle(EDGE + 38f, y + 161f, 3.5f, paint(REFERENCE))
        line("Reference", EDGE + 46f, y + 164f, small)
        drawCircle(EDGE + 98f, y + 161f, 3.5f, paint(CURRENT))
        line("Current", EDGE + 106f, y + 164f, small)
    }

    private fun Canvas.xLabels(r: DriftResult, bins: List<ShareBin>, plot: RectF, slot: Float, style: TextPaint) {
        val range = r.distribution
        if (range != null && !range.discrete) {
            line(decimal(range.low), plot.left, plot.bottom + 11f, style)
            line(decimal(range.high), plot.right, plot.bottom + 11f, style, end = true)
        } else bins.forEachIndexed { i, bin ->
            val shown = TextUtils.ellipsize(bin.label.replace('\n', ' '), style, slot - 3f, TextUtils.TruncateAt.END).toString()
            line(shown, plot.left + slot * (i + .5f) - style.measureText(shown) / 2, plot.bottom + 11f, style)
        }
    }

    private fun Canvas.column(x: Float, width: Float, plot: RectF, fraction: Double, color: Int) {
        val height = (plot.height() * fraction).toFloat()
        if (height <= 0f) return
        val radius = minOf(3f, width / 2, height)
        drawPath(Path().apply {
            addRoundRect(RectF(x, plot.bottom - height, x + width, plot.bottom),
                floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f), Path.Direction.CW)
        }, paint(color))
    }

    private fun share(value: Double) = if (value > 0 && value < .01) "<1%" else String.format(Locale.US, "%.0f%%", 100 * value)
    private fun decimal(value: Double): String = when {
        value != 0.0 && kotlin.math.abs(value) < .001 -> if (value > 0) "<0.001" else String.format(Locale.US, "%.1e", value)
        kotlin.math.abs(value) >= 1e7 -> String.format(Locale.US, "%.2e", value)
        kotlin.math.abs(value) >= 1000 -> String.format(Locale.US, "%,.0f", value)
        else -> String.format(Locale.US, "%.3f", value).trimEnd('0').trimEnd('.')
    }
}
