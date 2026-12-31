package com.datadrift.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datadrift.BuildConfig
import com.datadrift.ui.viewmodel.*


@Composable internal fun report(vm:DriftViewModel, back:()->Unit):DriftUiState.Success? {
    val state = vm.uiState.collectAsState().value as? DriftUiState.Success
    if(state==null) LaunchedEffect(Unit) { back() }
    return state
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun ResultsScreen(viewModel:DriftViewModel,onFeatureClick:(Int)->Unit,onNavigateToCharts:()->Unit,onOpenHistory:()->Unit,onBack:()->Unit) {
    val state=report(viewModel,onBack) ?: return
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    var allAlerts by rememberSaveable { mutableStateOf(false) }
    val alerts by viewModel.visibleAlerts.collectAsState()
    val context=LocalContext.current
    val rows=remember(state.results,search,filter) {
        state.results.withIndex().filter { (_,r) ->
            r.feature.contains(search.trim(),ignoreCase=true) &&
            (filter=="All" || r.severity==filter || filter=="Drifted" && r.driftDetected)
        }
    }
    Page(if(state.isSample) "Sample results" else "Results",onBack,action={
        IconButton(onClick={
            val text=buildString {
                appendLine("DataDrift "+BuildConfig.VERSION_NAME+if(state.isSample) " • Sample" else "")
                appendLine("${state.summary.driftedFeatures} of ${state.results.size} features drifted")
                state.results.forEach {
                    appendLine(it.feature.take(120)+" • "+it.severity+" • PSI "+it.score()+" • "+it.extra())
                }
            }
            val share=android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type="text/plain"
                putExtra(android.content.Intent.EXTRA_TEXT,text)
            }
            context.startActivity(android.content.Intent.createChooser(share,"Share analysis"))
        }) { Icon(Icons.Default.Share,"Share all feature names and scores") }
    }) {
        item {
            Panel {
                Text("${state.summary.driftedFeatures} of ${state.results.size} features drifted",
                    style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                Note("${state.summary.highDrift} high severity  ·  Drifted features first")
                val skipped=state.results.count { it.severity=="Not compared" }
                if(skipped>0) Note("Columns not compared: $skipped")
                Button(onClick=onNavigateToCharts,modifier=Modifier.fillMaxWidth()) { Text("View analytics") }
                if(!state.isSample) {
                    if(!state.saved) Note("This run could not be saved to history.")
                    TextButton(onClick=onOpenHistory) { Text("Open history") }
                }
            }
        }
        if(alerts.isNotEmpty()) item(key="alerts") {
            Panel(modifier=Modifier.animateItemPlacement().animateContentSize()) {
                Heading("Alerts (${alerts.size})")
                (if(allAlerts) alerts else alerts.take(3)).forEach { alert ->
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Text(alert.featureName+" · "+alert.severity, Modifier.weight(1f),color=tone(alert.severity))
                        IconButton(onClick={viewModel.dismissAlert(alert.featureName,alert.severity)}) {
                            Icon(Icons.Default.Close,"Dismiss "+alert.featureName)
                        }
                    }
                }
                if(alerts.size>3) TextButton(onClick={allAlerts=!allAlerts}) {
                    Text(if(allAlerts) "Show fewer" else "Show all ${alerts.size}")
                }
            }
        }
        item {
            OutlinedTextField(search,{search=it},singleLine=true,label={Text("Search features")},modifier=Modifier.fillMaxWidth())
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf("All","Drifted","High","Medium","Low","No Drift","Not compared").forEach { level ->
                    FilterChip(filter==level,{filter=level},{Text(level)})
                }
            }
        }
        if(rows.isEmpty()) item { Note("No features match this search and filter.") }
        items(rows,key={it.index}) { (i,r) ->
            Panel({onFeatureClick(i)},Modifier.animateItemPlacement()) {
                Heading(r.feature)
                Metric(r.type,r.severity,tone(r.severity))
                HorizontalDivider()
                Note("PSI  "+r.score()+"     ·     "+r.extra())
                if(r.missingSupported && r.driftDetected) Note("Missing or invalid values changed.")
                if(r.issue==null && r.lowConfidence) Note("Low confidence · fewer than 100 values")
            }
        }
    }
}
