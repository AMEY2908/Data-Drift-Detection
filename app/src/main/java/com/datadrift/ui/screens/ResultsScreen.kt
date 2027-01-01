package com.datadrift.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datadrift.data.alerts.DriftAlert
import com.datadrift.data.engine.headline
import com.datadrift.data.model.DriftResult
import com.datadrift.ui.theme.DisplayFont
import com.datadrift.ui.viewmodel.DriftUiState
import com.datadrift.ui.viewmodel.DriftViewModel
import kotlinx.coroutines.launch

@Composable internal fun report(vm: DriftViewModel, back: () -> Unit): DriftUiState.Success? {
    val state = vm.uiState.collectAsState().value as? DriftUiState.Success
    if (state == null) LaunchedEffect(Unit) { back() }
    return state
}

@Composable
fun ResultsScreen(viewModel: DriftViewModel, onFeatureClick: (Int) -> Unit, onNavigateToCharts: () -> Unit, onBack: () -> Unit) {
    val state = report(viewModel, onBack) ?: return
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    val alerts by viewModel.visibleAlerts.collectAsState()
    var sharing by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val counts = remember(state.results) { state.results.groupingBy { it.severity }.eachCount() }
    val rows = remember(state.results, search, filter) {
        state.results.withIndex().filter { (_, r) ->
            r.feature.contains(search.trim(), ignoreCase = true) && (filter == "All" || r.severity == filter)
        }
    }
    Box(Modifier.fillMaxSize()) {
    Page(if (state.isSample) "Sample results" else "Results", onBack, action = {
        IconButton(onClick = { sharing = true }) { Icon(Icons.Default.Share, "Share or save a report") }
    }) {
        item(key = "summary") {
            Panel {
                Summary(state.results.size, state.summary.driftedFeatures, counts)
                if (!state.isSample && state.savedId == null) Note("This run could not be saved to history.")
                FilledTonalButton(onClick = onNavigateToCharts, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("View analytics", fontWeight = FontWeight.Bold)
                }
            }
        }
        item(key = "changes") { Changes(state.results.filter { it.driftDetected }) }
        if (alerts.isNotEmpty()) item(key = "alerts") {
            Alerts(alerts, Modifier.animateItem()) { viewModel.dismissAlert(it.featureName, it.severity) }
        }
        item(key = "filters") {
            Filters(search, { search = it }, filter, { filter = it }, state.results.size, counts)
        }
        if (rows.isEmpty()) item { Note("No features match this search and filter.") }
        items(rows.withIndex().toList(), key = { it.value.index }) { (place, row) ->
            FeatureRow(row.index, row.value, Modifier.animateItem().enter(place)) { onFeatureClick(row.index) }
        }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = LocalBarSpace.current))
    }
    if (sharing) ReportSheet(state.report, onMessage = { scope.launch { snackbar.showSnackbar(it) } }, onClose = { sharing = false })
}

/** The biggest changes in plain words. */
@Composable
private fun Changes(drifted: List<DriftResult>) {
    var all by rememberSaveable { mutableStateOf(false) }
    Panel(modifier = Modifier.animateContentSize()) {
        Heading("What changed")
        if (drifted.isEmpty()) Note("No column changed more than chance explains.")
        (if (all) drifted else drifted.take(3)).forEach { result ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.padding(top = 7.dp).size(8.dp).clip(CircleShape).background(fill(result.severity)))
                Text(result.headline(), style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (drifted.size > 3) TextButton(onClick = { all = !all }) { Text(if (all) "Show fewer" else "Show all ${drifted.size}") }
    }
}

@Composable
private fun Summary(total: Int, drifted: Int, counts: Map<String, Int>) {
    // Always show the main three. Others appear only when they are used.
    val shown = levels.filter { it in listOf("High", "Medium", "No Drift") || counts[it] != null }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Ring(levels.map { (counts[it] ?: 0) to fill(it) }, 136.dp, 15.dp,
            Modifier.clearAndSetSemantics { contentDescription = "$drifted of $total features drifted" }) {
            CountUp(drifted, TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 38.sp), palette.onSurface)
            Text("of $total drifted", color = palette.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            shown.forEach { level ->
                val count = counts[level] ?: 0
                Row(Modifier.clearAndSetSemantics { contentDescription = "$count ${levelName(level)}" },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CountUp(count, TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 23.sp, textAlign = TextAlign.End),
                        tone(level), Modifier.widthIn(min = 30.dp))
                    Text(levelName(level), color = palette.onSurfaceVariant, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun Alerts(alerts: List<DriftAlert>, modifier: Modifier, onDismiss: (DriftAlert) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Panel(modifier = modifier.animateContentSize(), padding = 0.dp) {
        Column {
            Row(Modifier.fillMaxWidth().clickable(onClickLabel = if (open) "Hide" else "Show") { open = !open }.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Heading("Alerts (${alerts.size})", Modifier.weight(1f))
                Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = palette.onSurfaceVariant)
            }
            if (open) alerts.forEach { alert ->
                Row(Modifier.padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(alert.featureName, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Badge(alert.severity)
                    IconButton(onClick = { onDismiss(alert) }) { Icon(Icons.Default.Close, "Dismiss " + alert.featureName, tint = palette.onSurfaceVariant) }
                }
            }
            if (open) Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun Filters(search: String, onSearch: (String) -> Unit, filter: String, onFilter: (String) -> Unit, total: Int, counts: Map<String, Int>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SearchField(search, onSearch, "Search features")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf("All") + levels.filter { counts[it] != null }).forEach { level ->
                FilterChip(filter == level, { onFilter(level) }, {
                    Text("${levelName(level)} ${counts[level] ?: total}", fontWeight = FontWeight.Bold)
                }, shape = CircleShape, border = null, colors = FilterChipDefaults.filterChipColors(
                    containerColor = palette.surface, labelColor = palette.onSurfaceVariant,
                    selectedContainerColor = palette.primary, selectedLabelColor = palette.onPrimary))
            }
        }
    }
}

@Composable
internal fun SearchField(text: String, onChange: (String) -> Unit, hint: String) {
    TextField(text, onChange, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text(hint) },
        leadingIcon = { Icon(Icons.Default.Search, null) }, shape = RoundedCornerShape(16.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = palette.surface, unfocusedContainerColor = palette.surface,
            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent, unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent))
}

@Composable
private fun FeatureRow(index: Int, result: DriftResult, modifier: Modifier, onClick: () -> Unit) {
    Panel(onClick, modifier, padding = 14.dp) {
        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.width(4.dp).fillMaxHeight().clip(CircleShape).background(fill(result.severity)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(result.feature, Modifier.travels("name-$index"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium)
                Text(result.issue ?: "${result.type} · score ${number(result.driftScore)}", color = palette.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                val remark = when {
                    result.missingDrives && result.driftDetected && result.issue == null -> "From missing or invalid values"
                    result.issue == null && result.lowConfidence -> "Low confidence · under 100 rows"
                    else -> null
                }
                if (remark != null) Text(remark, color = palette.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Badge(result.severity, Modifier.padding(top = 3.dp).travels("badge-$index"))
            }
            MiniChart(result)
        }
    }
}
