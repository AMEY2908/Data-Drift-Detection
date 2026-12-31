package com.datadrift.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.datadrift.data.model.BoxStats
import com.datadrift.data.model.Distribution
import com.datadrift.data.model.ShareBin
import java.util.Locale
import kotlin.math.abs

internal fun percent(share: Double): String = when {
    share > 0 && share < 0.001 -> "<0.1%"
    else -> String.format(Locale.US, "%.1f%%", 100 * share)
}

private class TableRow(val label: String, val reference: String, val current: String)

/** Card with a legend, the chart and a table of the same values for screen readers and exact reading. */
@Composable
private fun ChartPanel(title: String, note: String, rows: List<TableRow>, chart: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Panel(modifier = Modifier.animateContentSize()) {
        Heading(title)
        Note(note)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            FileKey("Reference", referenceTint)
            FileKey("Current", currentTint)
        }
        chart()
        TextButton(onClick = { open = !open }) { Text(if (open) "Hide values" else "Show values") }
        if (open) {
            ValueRow(TableRow("", "Reference", "Current"), palette.onSurfaceVariant)
            rows.forEach {
                HorizontalDivider()
                ValueRow(it, palette.onSurface)
            }
        }
    }
}

@Composable
private fun ValueRow(row: TableRow, color: Color) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val style = MaterialTheme.typography.bodyMedium
        Text(row.label, Modifier.weight(1.4f), color = palette.onSurfaceVariant, style = style)
        Text(row.reference, Modifier.weight(1f), color = color, style = style, textAlign = TextAlign.End)
        Text(row.current, Modifier.weight(1f), color = color, style = style, textAlign = TextAlign.End)
    }
}

/** A coloured dot beside plain text, so colour is never the only cue. */
@Composable
internal fun FileKey(name: String, tint: Color, ink: Color = palette.onSurfaceVariant) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(tint))
        Text(name, color = ink, style = MaterialTheme.typography.bodySmall)
    }
}

/** Percentage plot with a zero baseline. Tap or drag sideways to pick one of [slots]. */
@Composable
private fun SharePlot(
    description: String,
    top: Int,
    xLabels: List<Pair<Float, String>>,
    slots: Int,
    onPick: (Int) -> Unit,
    height: Dp = 190.dp,
    draw: DrawScope.(Rect, Float) -> Unit
) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.merge(TextStyle(color = palette.onSurfaceVariant))
    val grid = palette.outlineVariant
    val pick by rememberUpdatedState(onPick)
    val shown = reveal()
    val yLabels = listOf(0, top / 2, top).map { it to measurer.measure("$it%", style) }
    val gutter = yLabels.maxOf { it.second.size.width } + with(LocalDensity.current) { 8.dp.toPx() }
    fun slot(x: Float, width: Int) = ((x - gutter) / (width - gutter) * slots).toInt().coerceIn(0, slots - 1)

    Canvas(
        Modifier.fillMaxWidth().height(height)
            .semantics { contentDescription = description }
            .pointerInput(slots, gutter) { detectTapGestures { pick(slot(it.x, size.width)) } }
            .pointerInput(slots, gutter) { detectHorizontalDragGestures { change, _ -> pick(slot(change.position.x, size.width)) } }
    ) {
        val textHeight = yLabels.first().second.size.height
        val plot = Rect(gutter, textHeight / 2f, size.width, size.height - textHeight - 6.dp.toPx())
        yLabels.forEach { (value, text) ->
            val y = plot.bottom - plot.height * value / top
            drawLine(grid, Offset(plot.left, y), Offset(plot.right, y), 1.dp.toPx())
            drawText(text, topLeft = Offset(gutter - 8.dp.toPx() - text.size.width, y - textHeight / 2f))
        }
        var nextFree = 0f
        xLabels.forEach { (fraction, label) ->
            val text = measurer.measure(label, style, maxLines = 1)
            val x = (plot.left + plot.width * fraction - text.size.width / 2f)
                .coerceIn(plot.left, maxOf(plot.left, plot.right - text.size.width))
            // Skip a label that would touch the previous one.
            if (x >= nextFree && x + text.size.width <= size.width + 1) {
                drawText(text, topLeft = Offset(x, plot.bottom + 6.dp.toPx()))
                nextFree = x + text.size.width + 6.dp.toPx()
            }
        }
        draw(plot, shown.value)
    }
}

private fun axisTop(share: Double) = listOf(2, 4, 10, 20, 30, 40, 50, 60, 80, 100).first { it >= minOf(100.0, 100 * share - 1e-9) }

@Composable
internal fun HistogramChart(data: Distribution) {
    val bins = data.bins
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }
    val reference = referenceTint
    val current = currentTint
    val focus = palette.onSurface.copy(alpha = 0.08f)
    val labels = if (data.discrete) bins.mapIndexed { i, bin -> (i + 0.5f) / bins.size to bin.label }
        else listOf(0f to data.low, 0.5f to (data.low + data.high) / 2, 1f to data.high).map { it.first to axisNumber(it.second) }
    val peak = bins.maxByOrNull { it.reference }!!
    val peakNow = bins.maxByOrNull { it.current }!!
    ChartPanel(
        "Distribution",
        "Share of values in each " + (if (data.discrete) "value" else "range") +
            if (data.clipped) " · end bars include more extreme values" else "",
        bins.map { TableRow(it.label, percent(it.reference), percent(it.current)) }
    ) {
        SharePlot(
            "Histogram. Reference peaks at ${peak.label} with ${percent(peak.reference)}. " +
                "Current peaks at ${peakNow.label} with ${percent(peakNow.current)}.",
            axisTop(bins.maxOf { maxOf(it.reference, it.current) }), labels, bins.size, { picked = it }
        ) { plot, grown ->
            val top = axisTop(bins.maxOf { maxOf(it.reference, it.current) })
            val slot = plot.width / bins.size
            val gap = 2.dp.toPx()
            // Two thin bars per slot stay readable where overlapping fills would mix colours.
            val bar = ((slot - 3 * gap) / 2).coerceIn(1f, 24.dp.toPx())
            bins.forEachIndexed { i, bin ->
                val middle = plot.left + slot * (i + 0.5f)
                if (i == picked) drawRect(focus, Offset(middle - slot / 2, plot.top), Size(slot, plot.height))
                column(reference, middle - gap / 2 - bar, bar, plot, grown * 100 * bin.reference / top)
                column(current, middle + gap / 2, bar, plot, grown * 100 * bin.current / top)
            }
        }
        val bin = picked?.let(bins::getOrNull)
        Readout(bin?.let { "${it.label}  ·  Reference ${percent(it.reference)}  ·  Current ${percent(it.current)}" })
    }
}

private fun DrawScope.column(color: Color, x: Float, width: Float, plot: Rect, fraction: Double) {
    val height = (plot.height * fraction).toFloat()
    if (height <= 0f) return
    val radius = minOf(4.dp.toPx(), width / 2, height)
    // Rounded at the data end, square on the baseline.
    drawPath(Path().apply {
        addRoundRect(androidx.compose.ui.geometry.RoundRect(
            Rect(x, plot.bottom - height, x + width, plot.bottom),
            topLeft = CornerRadius(radius), topRight = CornerRadius(radius)
        ))
    }, color)
}

@Composable
private fun Readout(text: String?) = Text(
    text ?: "Tap or slide across the chart for exact values.",
    style = MaterialTheme.typography.bodyMedium,
    fontWeight = if (text == null) FontWeight.Normal else FontWeight.SemiBold,
    color = if (text == null) palette.onSurfaceVariant else palette.onSurface
)

@Composable
internal fun CumulativeChart(data: Distribution) {
    val curve = data.curve
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }
    val reference = referenceTint
    val current = currentTint
    val surface = palette.surface
    val ink = palette.onSurfaceVariant
    val gap = data.gap
    val distance = abs(gap.reference - gap.current)
    val gapText = if (distance == 0.0) "The curves are identical."
        else "Largest gap ${percent(distance)} at ${axisNumber(gap.x)} (KS distance, dashed line)"
    val span = data.high - data.low
    fun position(x: Double) = if (span > 0) ((x - data.low) / span).coerceIn(0.0, 1.0).toFloat() else 0.5f
    ChartPanel(
        "Cumulative share",
        "Share of values at or below each point",
        (0 until curve.size step 10).map { curve[it] }.distinct()
            .map { TableRow("Up to ${axisNumber(it.x)}", percent(it.reference), percent(it.current)) }
    ) {
        val ends = if (span > 0) listOf(0f to data.low, 0.5f to (data.low + data.high) / 2, 1f to data.high) else listOf(0.5f to data.low)
        SharePlot("Cumulative curves. $gapText", 100, ends.map { it.first to axisNumber(it.second) }, curve.size, { picked = it }) { plot, grown ->
            fun y(share: Double) = plot.bottom - (plot.height * share).toFloat()
            if (distance > 0) {
                val x = plot.left + plot.width * position(gap.x)
                drawLine(ink, Offset(x, plot.top), Offset(x, plot.bottom), 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
            }
            fun line(color: Color, share: (Int) -> Double) {
                val path = Path().apply {
                    moveTo(plot.left, y(share(0)))
                    for (i in 1 until curve.size) {
                        // Step rather than slope: the share only changes at real values.
                        val x = plot.left + plot.width * i / (curve.size - 1)
                        lineTo(x, y(share(i - 1)))
                        lineTo(x, y(share(i)))
                    }
                }
                // Uncover the finished path from left to right.
                clipRect(right = plot.left + plot.width * grown + 2.dp.toPx()) {
                    drawPath(path, color, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
                }
            }
            line(reference) { curve[it].reference }
            line(current) { curve[it].current }
            picked?.let(curve::getOrNull)?.let { point ->
                val x = plot.left + plot.width * picked!! / (curve.size - 1)
                drawLine(ink, Offset(x, plot.top), Offset(x, plot.bottom), 1.dp.toPx())
                for ((color, share) in listOf(reference to point.reference, current to point.current)) {
                    drawCircle(surface, 6.dp.toPx(), Offset(x, y(share)))
                    drawCircle(color, 4.dp.toPx(), Offset(x, y(share)))
                }
            }
        }
        Note(gapText)
        val point = picked?.let(curve::getOrNull)
        Readout(point?.let { "Up to ${axisNumber(it.x)}  ·  Reference ${percent(it.reference)}  ·  Current ${percent(it.current)}" })
    }
}

private fun axisNumber(value: Double): String = when {
    abs(value) >= 1e6 || value != 0.0 && abs(value) < 1e-3 -> String.format(Locale.US, "%.2e", value)
    abs(value) >= 1000 -> String.format(Locale.US, "%,.0f", value)
    else -> String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.').let { if (it == "-0") "0" else it }
}

@Composable
internal fun BoxChart(data: Distribution) {
    val boxes = listOf(Triple("Reference", data.referenceBox, referenceTint), Triple("Current", data.currentBox, currentTint))
    val low = boxes.minOf { it.second.whiskerLow }
    val high = boxes.maxOf { it.second.whiskerHigh }
    val a = data.referenceBox
    val b = data.currentBox
    fun row(label: String, value: (BoxStats) -> Double) = TableRow(label, axisNumber(value(a)), axisNumber(value(b)))
    ChartPanel(
        "Spread",
        "Box holds the middle half of the values. The line inside is the median.",
        listOf(
            row("Upper whisker") { it.whiskerHigh }, row("75th percentile") { it.q3 }, row("Median") { it.median },
            row("25th percentile") { it.q1 }, row("Lower whisker") { it.whiskerLow },
            TableRow("Outliers", "${a.outliers}", "${b.outliers}")
        )
    ) {
        val line = palette.outline
        val surface = palette.surface
        boxes.forEach { (name, box, tint) ->
            Metric(name, "Median ${axisNumber(box.median)}")
            Canvas(Modifier.fillMaxWidth().height(28.dp).semantics {
                contentDescription = "$name box plot. Median ${axisNumber(box.median)}, middle half from " +
                    "${axisNumber(box.q1)} to ${axisNumber(box.q3)}, ${box.outliers} outliers."
            }) {
                val inset = 2.dp.toPx()
                fun x(value: Double) = if (high > low) inset + ((value - low) / (high - low)).toFloat() * (size.width - 2 * inset) else size.width / 2
                val middle = size.height / 2
                drawLine(line, Offset(x(box.whiskerLow), middle), Offset(x(box.whiskerHigh), middle), 2.dp.toPx())
                for (end in listOf(box.whiskerLow, box.whiskerHigh))
                    drawLine(line, Offset(x(end), middle - 6.dp.toPx()), Offset(x(end), middle + 6.dp.toPx()), 2.dp.toPx())
                val width = maxOf(x(box.q3) - x(box.q1), 6.dp.toPx())
                val left = (x(box.q1) + x(box.q3) - width) / 2
                drawRoundRect(tint, Offset(left, middle - 10.dp.toPx()), Size(width, 20.dp.toPx()), CornerRadius(4.dp.toPx()))
                if (box.q3 > box.q1) drawLine(surface, Offset(x(box.median), middle - 10.dp.toPx()),
                    Offset(x(box.median), middle + 10.dp.toPx()), 3.dp.toPx())
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(axisNumber(low), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = palette.onSurfaceVariant)
            Text(axisNumber(high), style = MaterialTheme.typography.labelSmall, color = palette.onSurfaceVariant)
        }
        if (a.outliers + b.outliers > 0)
            Note("Outliers not drawn: ${a.outliers} in Reference, ${b.outliers} in Current.")
    }
}

/** Horizontal bar with its value outside the end, so nothing is clipped. */
@Composable
private fun ValueBar(fraction: Double, value: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Bar(fraction.toFloat(), tint, Modifier.weight(1f))
        Text(value, Modifier.widthIn(min = 52.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
internal fun CategoryChart(categories: List<ShareBin>) {
    val top = categories.maxOf { maxOf(it.reference, it.current) }.coerceAtLeast(1e-9)
    Panel {
        Heading("Category shares")
        Note("Share of values in each file · largest change first")
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            FileKey("Reference", referenceTint)
            FileKey("Current", currentTint)
        }
        categories.forEach { bin ->
            Column(
                Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "${bin.label}. Reference ${percent(bin.reference)}, Current ${percent(bin.current)}."
                },
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(bin.label, maxLines = 2, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                ValueBar(bin.reference / top, percent(bin.reference), referenceTint)
                ValueBar(bin.current / top, percent(bin.current), currentTint)
            }
        }
    }
}

/** Shows which ranges or categories add most to PSI. Tap a row for the two shares behind it. */
@Composable
internal fun PsiBreakdown(bins: List<ShareBin>, numeric: Boolean) {
    val top = bins.maxOf { it.psi }.coerceAtLeast(1e-12)
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    Panel {
        Heading("What drives the PSI")
        Note(
            if (numeric) "Each bar is one range of Reference values. Tap a row for its shares."
            else "Each bar is one category. Tap a row for its shares."
        )
        bins.forEachIndexed { i, bin ->
            // Ranges that add nothing would only push the useful rows down.
            if (bin.psi >= 0.0005) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { open = if (open == i) null else i }
                .animateContentSize().heightIn(min = 48.dp).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(bin.label, maxLines = 2, style = MaterialTheme.typography.bodyMedium)
                ValueBar(bin.psi / top, number(bin.psi), palette.onSurfaceVariant)
                if (open == i) Note("Reference ${percent(bin.reference)}  ·  Current ${percent(bin.current)}")
            }
        }
        val hidden = bins.count { it.psi < 0.0005 }
        if (hidden > 0) Note("Rows adding less than 0.0005 are hidden: $hidden")
    }
}
