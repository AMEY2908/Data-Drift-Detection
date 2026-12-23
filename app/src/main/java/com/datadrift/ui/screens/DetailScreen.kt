package com.datadrift.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datadrift.data.model.DriftResult
import com.datadrift.ui.components.PsiBar
import com.datadrift.ui.components.SeverityBadge
import com.datadrift.ui.theme.*
import com.datadrift.ui.viewmodel.DriftUiState
import com.datadrift.ui.viewmodel.DriftViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    viewModel   : DriftViewModel,
    featureIndex: Int,
    onBack      : () -> Unit
) {
    val uiState = viewModel.uiState.collectAsState().value as? DriftUiState.Success ?: return
    val result  = uiState.results.getOrNull(featureIndex) ?: return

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
                            result.feature,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back",tint=TextPrimary)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor    = Color.Transparent,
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
                // ── Header Card ──────────────────────────────────────────────
                Card(
                    colors = CardDefaults.cardColors(containerColor = DriftCard),
                    shape  = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment     = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    result.feature,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        color      = DriftOnSurface
                                    )
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TypeChip(result.type)
                                    Spacer(Modifier.width(8.dp))
                                    SeverityBadge(result.severity)
                                }
                            }
                            DriftIndicatorCircle(result)
                        }
                        Spacer(Modifier.height(16.dp))
                        PsiBar(result.psi, Modifier.fillMaxWidth())
                    }
                }

                // ── Stats Table ──────────────────────────────────────────────
                Card(
                    colors   = CardDefaults.cardColors(containerColor = DriftCard),
                    shape    = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text(
                            "Statistical Metrics",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = DriftSubText, fontWeight = FontWeight.SemiBold
                            )
                        )
                        Spacer(Modifier.height(12.dp))
                        MetricRow("Feature",       result.feature)
                        MetricRow("Type",          result.type)
                        MetricRow("PSI Score",     "%.4f".format(result.psi))
                        MetricRow("Excluded (reference)", result.referenceExcluded.toString())
                        MetricRow("Excluded (current)", result.currentExcluded.toString())
                        MetricRow("Severity",      result.severity)
                        MetricRow("Drift Detected", if (result.driftDetected) "Yes" else "No")
                        if (result.type == "Numerical") {
                            MetricRow("KS p-value", result.ksPValue)
                        }
                    }
                }

                // ── Interpretation ───────────────────────────────────────────
                Card(
                    colors   = CardDefaults.cardColors(containerColor = DriftCard),
                    shape    = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text(
                            "Interpretation",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = DriftSubText, fontWeight = FontWeight.SemiBold
                            )
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            interpretationText(result),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color      = DriftOnSurface.copy(alpha = 0.85f),
                                lineHeight = 22.sp
                            )
                        )
                    }
                }

                // ── PSI Reference Guide ──────────────────────────────────────
                Card(
                    colors   = CardDefaults.cardColors(containerColor = DriftCard),
                    shape    = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text(
                            "PSI Reference Guide",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = DriftSubText, fontWeight = FontWeight.SemiBold
                            )
                        )
                        Spacer(Modifier.height(12.dp))
                        PsiReferenceRow("< 0.1",   "No Drift",  "No retraining needed",            SeverityNone)
                        PsiReferenceRow("0.1–0.2", "Low",       "Monitor closely",                 SeverityLow)
                        PsiReferenceRow("0.2–0.5", "Medium",    "Investigate; possible retraining", SeverityMedium)
                        PsiReferenceRow("> 0.5",   "High",      "Significant drift; retrain model", SeverityHigh)
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment     = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = DriftSubText))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(color = DriftOnSurface, fontWeight = FontWeight.Medium))
    }
    HorizontalDivider(color = Color(0xFF1E293B), thickness = 0.5.dp)
}

@Composable
private fun TypeChip(type: String) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(DriftBlueMid.copy(alpha = 0.3f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            type,
            style = MaterialTheme.typography.labelSmall.copy(
                color = DriftBlueLight, fontWeight = FontWeight.SemiBold, fontSize = 10.sp
            )
        )
    }
}

@Composable
private fun DriftIndicatorCircle(result: DriftResult) {
    val color = severityColor(result.severity)
    Box(
        Modifier
            .size(64.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(color.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (result.driftDetected) "⚠" else "✓",
            fontSize = 26.sp
        )
    }
}

@Composable
private fun PsiReferenceRow(range: String, label: String, desc: String, color: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .width(60.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color.copy(alpha = 0.15f))
                .padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            Text(range, style = MaterialTheme.typography.labelSmall.copy(color = color, fontSize = 10.sp))
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium.copy(color = color, fontWeight = FontWeight.SemiBold))
            Text(desc,  style = MaterialTheme.typography.bodySmall.copy(color = DriftSubText, fontSize = 11.sp))
        }
    }
}

private fun interpretationText(result: DriftResult): String {
    val base = when (result.severity) {
        "No Drift" -> "The distribution of '${result.feature}' has remained stable. No action is required. The PSI of ${
            "%.4f".format(result.psi)
        } is below the 0.1 threshold."
        "Low"      -> "Minor distributional shift detected in '${result.feature}' (PSI = ${
            "%.4f".format(result.psi)
        }). Monitor this feature over time and check for data pipeline changes."
        "Medium"   -> "Moderate drift detected in '${result.feature}' (PSI = ${
            "%.4f".format(result.psi)
        }). Investigate the root cause. Consider whether model retraining or feature engineering is needed."
        "High"     -> "Severe drift detected in '${result.feature}' (PSI = ${
            "%.4f".format(result.psi)
        }). This likely indicates a significant change in the data source. Investigate the source and check model performance before retraining."
        else       -> ""
    }
    val ksNote = if (result.type == "Numerical" && result.ksPValue != "NA") {
        val pVal = result.ksPValue.toDoubleOrNull() ?: 1.0
        "\n\nKS Test p-value: ${result.ksPValue}. " +
            if (pVal < 0.05) "Evidence of a distribution change at the 5% level. Ties can affect this estimate."
            else "No statistically significant distributional difference detected by the KS test."
    } else ""
    return base + ksNote
}
