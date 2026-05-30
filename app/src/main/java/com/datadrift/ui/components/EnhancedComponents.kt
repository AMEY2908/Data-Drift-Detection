package com.datadrift.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datadrift.data.alerts.DriftAlert
import com.datadrift.data.analysis.DataQualityIssue
import com.datadrift.data.analysis.FeatureStatistics
//import com.datadrift.data.model.HistoricalDriftPoint
import com.datadrift.ui.theme.*
import com.datadrift.ui.viewmodel.HistoricalDriftPoint

// ─────────────────────────────────────────────────────────────────────────────
// Alert Card — shows active drift alerts
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun AlertCard(alert: DriftAlert, onDismiss: () -> Unit = {}, modifier: Modifier = Modifier) {
    val bgColor = when (alert.severity) {
        "High"   -> SeverityHigh.copy(alpha = 0.15f)
        "Medium" -> SeverityMedium.copy(alpha = 0.15f)
        "Low"    -> SeverityLow.copy(alpha = 0.15f)
        else     -> Color(0xFF1E293B)
    }
    val borderColor = when (alert.severity) {
        "High"   -> SeverityHigh
        "Medium" -> SeverityMedium
        "Low"    -> SeverityLow
        else     -> BorderSubtle
    }
    val icon = when (alert.severity) {
        "High"   -> "⚠️"
        "Medium" -> "⚡"
        "Low"    -> "ℹ️"
        else     -> "•"
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(12.dp)),
        colors   = CardDefaults.cardColors(containerColor = bgColor),
        shape    = RoundedCornerShape(12.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically
        ) {
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(icon, fontSize = 16.sp)
                Column(Modifier.weight(1f)) {
                    Text(
                        text  = alert.featureName,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color      = DriftOnSurface
                        )
                    )
                    Text(
                        text  = alert.message,
                        style = MaterialTheme.typography.labelSmall.copy(color = DriftSubText)
                    )
                }
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = DriftSubText, modifier = Modifier.size(16.dp))
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Statistics Card — shows feature statistics
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun StatisticsCard(stats: FeatureStatistics, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors   = CardDefaults.cardColors(containerColor = DriftCard),
        shape    = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text  = stats.featureName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text  = stats.type,
                        style = MaterialTheme.typography.labelSmall.copy(color = DriftSubText)
                    )
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (stats.dataQualityScore >= 80) SeverityNone.copy(0.15f)
                            else if (stats.dataQualityScore >= 60) SeverityLow.copy(0.15f)
                            else SeverityMedium.copy(0.15f)
                        )
                        .padding(8.dp)
                ) {
                    Text(
                        "${String.format("%.0f%%", stats.dataQualityScore)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color      = if (stats.dataQualityScore >= 80) SeverityNone else SeverityMedium
                        )
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            if (stats.type == "Numerical" && stats.mean != null) {
                StatRow("Mean", String.format("%.2f", stats.mean))
                StatRow("Std Dev", String.format("%.2f", stats.stdDev ?: 0.0))
                StatRow("Min", String.format("%.2f", stats.min ?: 0.0))
                StatRow("Max", String.format("%.2f", stats.max ?: 0.0))
            } else if (stats.type == "Categorical") {
                StatRow("Unique values", stats.uniqueValues.toString())
                StatRow("Top category", stats.topCategory)
                StatRow("Dominance", String.format("%.1f%%", (stats.topCategoryFreq.toDouble() / stats.totalRecords) * 100))
            }

            StatRow("Total records", stats.totalRecords.toString())
            if (stats.missingCount > 0) {
                StatRow("Missing", "${stats.missingCount} (${String.format("%.1f%%", stats.missingPercent)})")
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = DriftSubText))
        Text(value, style = MaterialTheme.typography.labelSmall.copy(color = DriftOnSurface, fontWeight = FontWeight.Medium))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Data Quality Issue Card
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun QualityIssueCard(issue: DataQualityIssue, modifier: Modifier = Modifier) {
    val bgColor = when (issue.severity) {
        "high"   -> SeverityHigh.copy(alpha = 0.1f)
        "medium" -> SeverityMedium.copy(alpha = 0.1f)
        else     -> SeverityLow.copy(alpha = 0.1f)
    }
    val borderColor = when (issue.severity) {
        "high"   -> SeverityHigh
        "medium" -> SeverityMedium
        else     -> SeverityLow
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(10.dp)),
        colors   = CardDefaults.cardColors(containerColor = bgColor),
        shape    = RoundedCornerShape(10.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text  = issue.issueType.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelMedium.copy(
                    color = borderColor,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text  = issue.message,
                style = MaterialTheme.typography.labelSmall.copy(color = DriftOnSurface)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// History timeline item
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun HistoryTimelineItem(
    point: HistoricalDriftPoint,
    isLatest: Boolean = false,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Card(
        onClick  = onClick,
        modifier = modifier.fillMaxWidth(),
        colors   = CardDefaults.cardColors(containerColor = DriftCard),
        shape    = RoundedCornerShape(10.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text  = point.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text  = java.text.SimpleDateFormat("MMM dd, HH:mm").format(java.util.Date(point.timestamp)),
                        style = MaterialTheme.typography.labelSmall.copy(color = DriftSubText)
                    )
                }
                if (isLatest) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(NeonCyan.copy(alpha = 0.2f))
                            .padding(6.dp, 3.dp)
                    ) {
                        Text("Latest", style = MaterialTheme.typography.labelSmall.copy(color = NeonCyan, fontWeight = FontWeight.SemiBold))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text  = "Drifted: ${point.summaryData.driftedFeatures}/${point.summaryData.totalFeatures}",
                style = MaterialTheme.typography.labelSmall.copy(color = DriftOnSurface)
            )
            Text(
                text  = "High severity: ${point.summaryData.highDrift}",
                style = MaterialTheme.typography.labelSmall.copy(color = DriftSubText)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Alerts section
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun AlertsSection(alerts: List<DriftAlert>, modifier: Modifier = Modifier) {
    if (alerts.isEmpty()) return

    Column(modifier) {
        Text(
            "Active Alerts",
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                color      = DriftOnSurface
            )
        )
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(alerts) { alert ->
                AlertCard(alert)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Statistics section
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun StatisticsSection(statistics: List<FeatureStatistics>, modifier: Modifier = Modifier) {
    if (statistics.isEmpty()) return

    Column(modifier) {
        Text(
            "Feature Statistics",
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                color      = DriftOnSurface
            )
        )
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(statistics) { stats ->
                StatisticsCard(stats)
            }
        }
    }
}
