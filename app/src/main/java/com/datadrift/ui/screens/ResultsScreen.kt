package com.datadrift.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.datadrift.data.alerts.AlertManager
import com.datadrift.ui.components.*
import com.datadrift.ui.theme.*
import com.datadrift.ui.viewmodel.DriftUiState
import com.datadrift.ui.viewmodel.DriftViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    viewModel: DriftViewModel,
    onFeatureClick: (Int) -> Unit,
    onNavigateToCharts: () -> Unit,
    onBack: () -> Unit
) {
    val uiState = viewModel.uiState.collectAsState().value as? DriftUiState.Success ?: return
    val filteredResults = viewModel.filteredResults.collectAsState().value
    val filterSeverity = viewModel.filterSeverity.collectAsState().value
    val history = viewModel.driftHistory.collectAsState().value

    // Generate alerts
    val alertManager = remember { AlertManager() }
    val alerts = remember(uiState.results) {
        alertManager.checkForAlerts(uiState.results)
    }

    // Calculate statistics
    val statistics = remember(uiState.results) {
        uiState.results.mapNotNull { result ->
            val values = if (result.type == "Numerical") {
                // In a real app, you'd extract these from the data
                emptyList<Double>()
            } else {
                emptyList<String>()
            }
            null // Simplified for demo
        }
    }

    var showHistory by remember { mutableStateOf(false) }
    var showAlerts by remember { mutableStateOf(alerts.isNotEmpty()) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A0E1A), Color(0xFF0D1B2A))))
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            "Drift Analysis Results",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = DriftOnSurface,
                        navigationIconContentColor = DriftOnSurface
                    )
                )
            }
        ) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                // ── Quick Stats Row ──────────────────────────────────────────────
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard("Total Features", uiState.summary.totalFeatures.toString(), DriftBlueLight)
                    StatCard("Drifted", uiState.summary.driftedFeatures.toString(), SeverityMedium)
                    StatCard("High Risk", uiState.summary.highDrift.toString(), SeverityHigh)
                }
                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = {
                        onNavigateToCharts()
                    },

                    modifier = Modifier.fillMaxWidth(),

                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan
                    ),

                    shape = RoundedCornerShape(12.dp)
                ) {

                    Text(
                        "Open Analytics Charts",

                        style = MaterialTheme.typography.labelLarge.copy(
                            color = BgDeep,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                // ── Drift Status Banner ──────────────────────────────────────────
                DriftBanner(uiState.summary.overallDrift)

                // ── Alerts Section ───────────────────────────────────────────────
                if (showAlerts && alerts.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DriftCard),
                        shape  = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Active Alerts (${alerts.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = SeverityHigh
                                    )
                                )
                                IconButton(
                                    onClick = { showAlerts = false },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Close", tint = DriftSubText, modifier = Modifier.size(16.dp))
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                alerts.take(5).forEach { alert ->
                                    AlertCard(alert)
                                }
                                if (alerts.size > 5) {
                                    Text(
                                        "+${alerts.size - 5} more alerts",
                                        style = MaterialTheme.typography.labelSmall.copy(color = DriftSubText)
                                    )
                                }
                            }
                        }
                    }
                }

                // ── Filter Chips ─────────────────────────────────────────────────
                Card(
                    colors = CardDefaults.cardColors(containerColor = DriftCard),
                    shape  = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            "Filter by severity",
                            style = MaterialTheme.typography.labelSmall.copy(color = DriftSubText)
                        )
                        Spacer(Modifier.height(8.dp))
                        FilterChips(filterSeverity) { newFilter ->
                            viewModel.setFilter(newFilter)
                        }
                    }
                }

                // ── History Toggle ───────────────────────────────────────────────
                if (history.isNotEmpty()) {
                    Button(
                        onClick = { showHistory = !showHistory },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(10.dp)),
                        colors = ButtonDefaults.buttonColors(containerColor = DriftBlueMid.copy(alpha = 0.2f))
                    ) {
                        Text(
                            if (showHistory) "Hide history" else "Show history (${history.size} runs)",
                            style = MaterialTheme.typography.labelMedium.copy(color = DriftBlueLight)
                        )
                    }
                }

                // ── History Timeline ─────────────────────────────────────────────
                if (showHistory && history.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DriftCard),
                        shape  = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                "Analysis history",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = DriftOnSurface
                                )
                            )
                            Spacer(Modifier.height(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                history.reversed().take(10).forEachIndexed { idx, point ->
                                    HistoryTimelineItem(
                                        point,
                                        isLatest = idx == 0
                                    )
                                }
                            }
                        }
                    }
                }

                // ── Results List ─────────────────────────────────────────────────
                Card(
                    colors = CardDefaults.cardColors(containerColor = DriftCard),
                    shape  = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            "Detailed results (${filteredResults.size})",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = DriftOnSurface
                            )
                        )
                        Spacer(Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            filteredResults.forEachIndexed { index, result ->
                                FeatureCard(
                                    result=result,
                                    onClick = {
                                        val originalIndex = uiState.results.indexOf(result)

                                        if (originalIndex >= 0) {
                                            onFeatureClick(originalIndex)
                                        }
                                    }
                                )

                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }
}