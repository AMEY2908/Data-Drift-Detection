package com.datadrift.ui.components


import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.datadrift.data.model.DriftResult
import com.datadrift.data.model.DriftTrendPoint
import com.datadrift.data.model.TopDriftingFeature
import com.datadrift.ui.theme.*
import kotlin.math.abs
import kotlin.math.min

// ─────────────────────────────────────────────
// PSI BAR CHART
// ─────────────────────────────────────────────

@Composable
fun PsiBarChart(
    results: List<DriftResult>
) {

    Card(
        modifier = Modifier.fillMaxWidth(),

        colors = CardDefaults.cardColors(
            containerColor = DriftCard
        ),

        shape = RoundedCornerShape(14.dp)
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Text(
                "PSI Comparison",

                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = DriftOnSurface
                )
            )

            Spacer(Modifier.height(16.dp))

            Column(
                verticalArrangement =
                    Arrangement.spacedBy(16.dp)
            ) {

                results.sortedByDescending {
                    it.psi
                }.take(8).forEach { result ->

                    Column {

                        Row(
                            modifier = Modifier.fillMaxWidth(),

                            horizontalArrangement =
                                Arrangement.SpaceBetween
                        ) {

                            Text(
                                result.feature,

                                color = DriftOnSurface,

                                fontSize = 13.sp
                            )

                            Text(
                                String.format(
                                    "%.3f",
                                    result.psi
                                ),

                                color = when (
                                    result.severity
                                ) {
                                    "High" -> SeverityHigh
                                    "Medium" -> SeverityMedium
                                    "Low" -> SeverityLow
                                    else -> SeverityNoDrift
                                },

                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        LinearProgressIndicator(
                            progress = {
                                min(
                                    result.psi.toFloat(),
                                    1f
                                )
                            },

                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp),

                            color = when (
                                result.severity
                            ) {
                                "High" -> SeverityHigh
                                "Medium" -> SeverityMedium
                                "Low" -> SeverityLow
                                else -> SeverityNoDrift
                            },

                            trackColor = BorderSubtle
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────
// SEVERITY PIE CHART
// ─────────────────────────────────────────────

@Composable
fun SeverityPieChart(
    results: List<DriftResult>
) {

    val noDrift =
        results.count {
            it.severity == "No Drift"
        }

    val low =
        results.count {
            it.severity == "Low"
        }

    val medium =
        results.count {
            it.severity == "Medium"
        }

    val high =
        results.count {
            it.severity == "High"
        }

    val total = maxOf(results.size, 1)

    Card(
        modifier = Modifier.fillMaxWidth(),

        colors = CardDefaults.cardColors(
            containerColor = DriftCard
        ),

        shape = RoundedCornerShape(14.dp)
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Text(
                "Severity Distribution",

                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = DriftOnSurface
                )
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),

                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Canvas(
                    modifier = Modifier.size(180.dp)
                ) {

                    var startAngle = -90f

                    val values = listOf(
                        noDrift to SeverityNoDrift,
                        low to SeverityLow,
                        medium to SeverityMedium,
                        high to SeverityHigh
                    )

                    values.forEach { (value, color) ->

                        val sweep =
                            (value.toFloat() / total) * 360f

                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(
                                width = 42f,
                                cap = StrokeCap.Round
                            )
                        )

                        startAngle += sweep
                    }
                }

                Spacer(Modifier.width(18.dp))

                Column(
                    verticalArrangement =
                        Arrangement.spacedBy(10.dp)
                ) {

                    PieLegend(
                        "No Drift",
                        noDrift,
                        SeverityNoDrift
                    )

                    PieLegend(
                        "Low",
                        low,
                        SeverityLow
                    )

                    PieLegend(
                        "Medium",
                        medium,
                        SeverityMedium
                    )

                    PieLegend(
                        "High",
                        high,
                        SeverityHigh
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────
// DISTRIBUTION CHART
// ─────────────────────────────────────────────

@Composable
fun DistributionComparisonChart(
    results: List<DriftResult>
) {

    Card(
        modifier = Modifier.fillMaxWidth(),

        colors = CardDefaults.cardColors(
            containerColor = DriftCard
        ),

        shape = RoundedCornerShape(14.dp)
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Text(
                "Distribution Comparison",

                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = DriftOnSurface
                )
            )

            Spacer(Modifier.height(16.dp))

            results.filter {
                it.type == "Numerical"
            }.take(5).forEach { result ->

                Column {

                    Text(
                        result.feature,

                        color = DriftOnSurface,

                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),

                        horizontalArrangement =
                            Arrangement.SpaceEvenly,

                        verticalAlignment =
                            Alignment.Bottom
                    ) {

                        DistributionBar(
                            "Reference",
                            (30..100).random(),
                            NeonCyan
                        )

                        DistributionBar(
                            "Current",
                            (30..100).random(),
                            SeverityMedium
                        )
                    }

                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

// ─────────────────────────────────────────────
// CATEGORY CHART
// ─────────────────────────────────────────────

@Composable
fun CategoryComparisonChart(
    results: List<DriftResult>
) {

    Card(
        modifier = Modifier.fillMaxWidth(),

        colors = CardDefaults.cardColors(
            containerColor = DriftCard
        ),

        shape = RoundedCornerShape(14.dp)
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Text(
                "Category Comparison",

                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = DriftOnSurface
                )
            )

            Spacer(Modifier.height(16.dp))

            results.filter {
                it.type == "Categorical"
            }.take(5).forEach { result ->

                Column {

                    Row(
                        modifier = Modifier.fillMaxWidth(),

                        horizontalArrangement =
                            Arrangement.SpaceBetween
                    ) {

                        Text(
                            result.feature,
                            color = DriftOnSurface
                        )

                        Text(
                            result.severity,
                            color = when (result.severity) {
                                "High" -> SeverityHigh
                                "Medium" -> SeverityMedium
                                "Low" -> SeverityLow
                                else -> SeverityNoDrift
                            }
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    LinearProgressIndicator(
                        progress = {
                            min(
                                result.psi.toFloat(),
                                1f
                            )
                        },

                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),

                        color = when (result.severity) {
                            "High" -> SeverityHigh
                            "Medium" -> SeverityMedium
                            "Low" -> SeverityLow
                            else -> SeverityNoDrift
                        },

                        trackColor = BorderSubtle
                    )

                    Spacer(Modifier.height(18.dp))
                }
            }
        }
    }
}

// ─────────────────────────────────────────────
// HELPERS
// ─────────────────────────────────────────────

@Composable
private fun PieLegend(
    label: String,
    count: Int,
    color: Color
) {

    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {

        Box(
            modifier = Modifier
                .size(12.dp)
                .background(
                    color,
                    CircleShape
                )
        )

        Spacer(Modifier.width(8.dp))

        Text(
            "$label ($count)",

            color = DriftOnSurface,

            fontSize = 12.sp
        )
    }
}

@Composable
private fun DistributionBar(
    label: String,
    height: Int,
    color: Color
) {

    Column(
        horizontalAlignment =
            Alignment.CenterHorizontally
    ) {

        Box(
            modifier = Modifier
                .width(42.dp)
                .height(height.dp)
                .background(
                    color,
                    RoundedCornerShape(
                        topStart = 10.dp,
                        topEnd = 10.dp
                    )
                )
        )

        Spacer(Modifier.height(6.dp))

        Text(
            label,

            color = DriftSubText,

            fontSize = 11.sp
        )
    }
}
// ─────────────────────────────────────────────
// DRIFT TREND CHART
// ─────────────────────────────────────────────

/**
 * Line chart showing the fraction of drifted features across successive
 * analysis runs. Data comes from real HistoricalDriftPoint history via
 * [historicalTrend]. Shows an empty state when fewer than 2 runs exist.
 */
@Composable
fun DriftTrendChart(trendPoints: List<DriftTrendPoint>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors   = CardDefaults.cardColors(containerColor = DriftCard),
        shape    = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Drift Trend Over Runs",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color      = DriftOnSurface
                )
            )
            Text(
                "Fraction of features drifting across analysis runs",
                style = MaterialTheme.typography.labelSmall.copy(color = DriftSubText)
            )

            Spacer(Modifier.height(16.dp))

            if (trendPoints.size < 2) {
                // Empty state
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(NeonCyan.copy(alpha = 0.04f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("📈", fontSize = 28.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Run at least 2 analyses to see trend",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color     = DriftSubText,
                                textAlign = TextAlign.Center
                            )
                        )
                        if (trendPoints.size == 1) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "1 run recorded — 1 more needed",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = NeonCyan.copy(alpha = 0.7f)
                                )
                            )
                        }
                    }
                }
            } else {
                val maxShare = trendPoints.maxOf { it.driftedShare }.coerceAtLeast(0.1f)

                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val w       = size.width
                    val h       = size.height
                    val n       = trendPoints.size
                    val padTop  = 12f
                    val padBot  = 24f

                    fun xOf(i: Int) = if (n == 1) w / 2f else i * w / (n - 1).toFloat()
                    fun yOf(share: Float) = padTop + (1f - share / maxShare) * (h - padTop - padBot)

                    // Filled area under the line
                    val fillPath = Path().apply {
                        moveTo(xOf(0), yOf(trendPoints[0].driftedShare))
                        for (i in 1 until n) {
                            lineTo(xOf(i), yOf(trendPoints[i].driftedShare))
                        }
                        lineTo(xOf(n - 1), h - padBot)
                        lineTo(xOf(0), h - padBot)
                        close()
                    }
                    drawPath(
                        path  = fillPath,
                        brush = Brush.verticalGradient(
                            listOf(NeonCyan.copy(alpha = 0.25f), NeonCyan.copy(alpha = 0.0f)),
                            startY = padTop, endY = h - padBot
                        ),
                        style = Fill
                    )

                    // Line segments
                    for (i in 0 until n - 1) {
                        val x1 = xOf(i);     val y1 = yOf(trendPoints[i].driftedShare)
                        val x2 = xOf(i + 1); val y2 = yOf(trendPoints[i + 1].driftedShare)
                        drawLine(
                            color       = NeonCyan,
                            start       = Offset(x1, y1),
                            end         = Offset(x2, y2),
                            strokeWidth = 3f,
                            cap         = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }

                    // Dots
                    trendPoints.forEachIndexed { i, pt ->
                        drawCircle(color = NeonCyan,          radius = 6f, center = Offset(xOf(i), yOf(pt.driftedShare)))
                        drawCircle(color = DriftCard,         radius = 3f, center = Offset(xOf(i), yOf(pt.driftedShare)))
                    }
                }

                Spacer(Modifier.height(8.dp))

                // X-axis labels
                Row(Modifier.fillMaxWidth()) {
                    val labelIndices = when {
                        trendPoints.size <= 5 -> trendPoints.indices.toList()
                        else -> listOf(0) +
                            (1 until trendPoints.lastIndex).filter {
                                it % ((trendPoints.size - 1) / 3) == 0
                            } +
                            listOf(trendPoints.lastIndex)
                    }
                    trendPoints.indices.forEach { i ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (i in labelIndices) {
                                Text(
                                    trendPoints[i].label,
                                    style   = MaterialTheme.typography.labelSmall.copy(
                                        color    = DriftSubText,
                                        fontSize = 9.sp
                                    ),
                                    textAlign = TextAlign.Center,
                                    maxLines  = 1
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Summary row
                val latest = trendPoints.last()
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Latest: ${"%.0f%%".format(latest.driftedShare * 100)} drifted",
                        style = MaterialTheme.typography.labelSmall.copy(color = NeonCyan, fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        "${trendPoints.size} runs recorded",
                        style = MaterialTheme.typography.labelSmall.copy(color = DriftSubText)
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────
// TOP DRIFTING FEATURES CHART
// ─────────────────────────────────────────────

/**
 * Ranked bar chart of the top drifting features by PSI.
 * Shows real Δ PSI badges when [hasHistory] is true (≥ 2 runs exist).
 * When [hasHistory] is false the delta column is hidden entirely so
 * users never see the misleading 0.0 from a single-run baseline.
 */
@Composable
fun TopDriftingFeaturesChart(
    features  : List<TopDriftingFeature>,
    hasHistory: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors   = CardDefaults.cardColors(containerColor = DriftCard),
        shape    = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Top Drifting Features",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color      = DriftOnSurface
                        )
                    )
                    Text(
                        if (hasHistory) "Ranked by PSI · Δ vs previous run"
                        else            "Ranked by PSI · run again to see Δ",
                        style = MaterialTheme.typography.labelSmall.copy(color = DriftSubText)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (features.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No drifting features detected",
                        style = MaterialTheme.typography.bodySmall.copy(color = DriftSubText)
                    )
                }
            } else {
                val maxPsi = features.maxOf { it.psi }.coerceAtLeast(0.01)

                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    features.forEachIndexed { rank, feature ->
                        val barFraction = (feature.psi / maxPsi).toFloat().coerceIn(0f, 1f)
                        val barColor = when {
                            feature.psi >= 0.5 -> SeverityHigh
                            feature.psi >= 0.2 -> SeverityMedium
                            feature.psi >= 0.1 -> SeverityLow
                            else               -> SeverityNoDrift
                        }

                        Column {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment     = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Rank badge
                                Box(
                                    Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(barColor.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "${rank + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color      = barColor,
                                            fontWeight = FontWeight.Bold,
                                            fontSize   = 10.sp
                                        )
                                    )
                                }

                                // Feature name
                                Text(
                                    feature.feature,
                                    style    = MaterialTheme.typography.bodySmall.copy(color = DriftOnSurface),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                // PSI value
                                Text(
                                    "%.4f".format(feature.psi),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color      = barColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                )

                                // Delta badge — only when real history exists
                                if (hasHistory && feature.deltaPsi != 0.0) {
                                    val deltaColor = if (feature.deltaPsi > 0) SeverityHigh else NeonGreen
                                    val deltaSign  = if (feature.deltaPsi > 0) "▲" else "▼"
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(deltaColor.copy(alpha = 0.12f))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            "$deltaSign ${"%.3f".format(abs(feature.deltaPsi))}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color      = deltaColor,
                                                fontSize   = 9.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                    }
                                } else if (hasHistory) {
                                    // Delta exactly 0: no change
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(DriftSubText.copy(alpha = 0.08f))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            "= 0",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color    = DriftSubText,
                                                fontSize = 9.sp
                                            )
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(4.dp))

                            // Animated PSI bar
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(barColor.copy(alpha = 0.12f))
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(barFraction)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(barColor.copy(0.7f), barColor)
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
