package com.datadrift.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.datadrift.data.history.MEANINGFUL_CHANGE
import com.datadrift.data.history.RunChange
import com.datadrift.data.history.SavedColumn
import com.datadrift.data.history.SavedRun
import com.datadrift.data.history.TrendPoint
import com.datadrift.data.history.compareRuns
import com.datadrift.ui.viewmodel.HistoryViewModel
import kotlin.math.abs

/** Scores of a past run. Charts need the CSV values, which are not saved. */
@Composable
fun SavedRunScreen(viewModel: HistoryViewModel, runId: Long, onBack: () -> Unit) {
    val saved by remember(runId) { viewModel.run(runId) }.collectAsState(initial = null)
    var open by rememberSaveable { mutableStateOf<Long?>(null) }
    Page(saved?.run?.title ?: "Saved run", onBack) {
        val data = saved ?: return@Page
        item {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    RunRing(data.run)
                    Column(Modifier.weight(1f)) { RunFacts(data.run) }
                }
                Note("Saved scores only. Compare the files again to see charts.")
            }
        }
        itemsIndexed(data.columns.sortedBy { it.position }, key = { _, column -> column.id }) { place, column ->
            Panel({ open = if (open == column.id) null else column.id }, Modifier.enter(place).animateContentSize()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Heading(column.feature, Modifier.weight(1f))
                    Badge(column.severity)
                }
                Metric(column.type, if (column.severity == "Not compared") "No score" else "Score ${number(column.score)}")
                if (open == column.id) ColumnHistory(viewModel, data.run, column) else Note("Tap for the reason and trend")
            }
        }
    }
}

@Composable
private fun ColumnHistory(viewModel: HistoryViewModel, run: SavedRun, column: SavedColumn) {
    val points by remember(run.columnsKey, column.feature) { viewModel.trend(run, column.feature) }
        .collectAsState(initial = emptyList())
    Text(column.reason)
    Trend(points)
}

/** Drift score of one feature across saved runs that have the same columns. */
@Composable
internal fun Trend(points: List<TrendPoint>) {
    if (points.size < 2) {
        Note("A trend appears after two saved runs with the same columns.")
        return
    }
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }
    val line = palette.primary
    val grid = palette.outlineVariant
    val surface = palette.surface
    val shades = points.map { fill(it.severity) }
    val shown = reveal()
    val top = points.maxOf { it.score }.coerceAtLeast(MEANINGFUL_CHANGE)
    Text("Trend across ${points.size} runs", fontWeight = FontWeight.SemiBold)
    Canvas(
        Modifier.fillMaxWidth().height(120.dp)
            .semantics {
                contentDescription = "Drift score trend. First ${number(points.first().score)}, latest ${number(points.last().score)}."
            }
            .pointerInput(points.size) {
                detectTapGestures { picked = (it.x / size.width * points.size).toInt().coerceIn(0, points.lastIndex) }
            }
    ) {
        val inset = 8.dp.toPx()
        val base = size.height - inset
        for (i in 0..2) (inset + (base - inset) * i / 2).let { drawLine(grid, Offset(0f, it), Offset(size.width, it), 1.dp.toPx()) }
        // Centre each point in its tap area.
        val spots = points.mapIndexed { i, p ->
            Offset(size.width * (i + 0.5f) / points.size, base - ((base - inset) * p.score / top).toFloat())
        }
        clipRect(right = size.width * shown.value) { spots.zipWithNext().forEach { (a, b) -> drawLine(line, a, b, 2.dp.toPx()) } }
        spots.forEachIndexed { i, spot ->
            if (spot.x > size.width * shown.value) return@forEachIndexed
            val radius = if (i == picked) 7.dp.toPx() else 5.dp.toPx()
            drawCircle(surface, radius + 2.dp.toPx(), spot)
            drawCircle(shades[i], radius, spot)
        }
    }
    val point = picked?.let(points::getOrNull) ?: points.last()
    Text("${point.title}  ·  ${number(point.score)}  ·  ${levelName(point.severity)}", fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.bodyMedium)
    Note("${dateTime(point.createdAt)}  ·  top line is ${number(top)}. Tap a point for its score.")
}

@Composable
fun CompareRunsScreen(viewModel: HistoryViewModel, olderId: Long, newerId: Long, onBack: () -> Unit) {
    val older by remember(olderId) { viewModel.run(olderId) }.collectAsState(initial = null)
    val newer by remember(newerId) { viewModel.run(newerId) }.collectAsState(initial = null)
    Page("Compare runs", onBack) {
        val a = older ?: return@Page
        val b = newer ?: return@Page
        val changes = compareRuns(a.columns, b.columns)
        val counts = changes.groupingBy { it.status }.eachCount()
        item {
            Panel {
                Heading("Older · ${a.run.title}")
                RunFacts(a.run)
                HorizontalDivider()
                Heading("Newer · ${b.run.title}")
                RunFacts(b.run)
            }
        }
        item {
            Panel {
                Heading("Summary")
                RunChange.Status.entries.forEach { status -> counts[status]?.let { Metric(status.label, "$it") } }
                Note("A drift score must move by at least $MEANINGFUL_CHANGE to count as better or worse.")
                if (a.run.columnsKey != b.run.columnsKey) Note("These runs have different columns, so only shared ones can be compared.")
            }
        }
        items(changes, key = { it.feature }) { change ->
            Panel {
                Heading(change.feature)
                Metric("Result", change.status.label, when (change.status) {
                    RunChange.Status.WORSE -> tone("High")
                    RunChange.Status.IMPROVED -> tone("No Drift")
                    else -> palette.onSurface
                })
                change.before?.let { Metric("Older", "${levelName(it.severity)} · ${number(it.score)}") }
                change.after?.let { Metric("Newer", "${levelName(it.severity)} · ${number(it.score)}") }
                if (change.before != null && change.after != null && change.status != RunChange.Status.UNKNOWN && abs(change.delta) >= 0.0005)
                    Metric("Change", (if (change.delta > 0) "+" else "") + number(change.delta))
            }
        }
    }
}
