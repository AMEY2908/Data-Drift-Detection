package com.datadrift.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datadrift.data.model.DriftResult
import com.datadrift.ui.components.*
import com.datadrift.ui.theme.*
import com.datadrift.ui.viewmodel.DriftUiState
import com.datadrift.ui.viewmodel.DriftViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    viewModel     : DriftViewModel,
    onFeatureClick: (Int) -> Unit,
    onBack        : () -> Unit
) {
    val uiState        by viewModel.uiState.collectAsState()
    val filterSeverity by viewModel.filterSeverity.collectAsState()
    val filtered       by viewModel.filteredResults.collectAsState()
    val successState   = uiState as? DriftUiState.Success ?: return

    val allResults = successState.results
    val summary    = successState.summary
//    val filtered   = viewModel.filteredResults(allResults)

    Box(
        Modifier
            .fillMaxSize()
            .background(BgDeep)
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                "Drift Report",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold, color = TextPrimary
                                )
                            )
                            Text(
                                "${allResults.size} features analyzed",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    actions = {
                        TextButton(onClick = { viewModel.reset(); onBack() }) {
                            Text("↺  Reset", color = NeonCyan, fontSize = 13.sp)
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier        = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding  = PaddingValues(bottom = 36.dp)
            ) {

                // ── Overall Banner ────────────────────────────────────────────
                item {
                    Spacer(Modifier.height(4.dp))
                    DriftBanner(summary.overallDrift)
                }

                // ── Summary stat cards ────────────────────────────────────────
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatCard("Total",   "${summary.totalFeatures}",   NeonCyan,   Modifier.weight(1f))
                        StatCard("Drifted", "${summary.driftedFeatures}", NeonOrange, Modifier.weight(1f))
                        StatCard("High",    "${summary.highDrift}",       NeonRed,    Modifier.weight(1f))
                    }
                }

                // ── PIE CHART ─────────────────────────────────────────────────
                item {
                    SeverityPieChart(allResults)
                }

                // ── PSI BAR CHART ─────────────────────────────────────────────
                item {
                    PsiBarChart(allResults)
                }

                // ── Drift Type breakdown ──────────────────────────────────────
                item {
                    DriftTypeBreakdown(allResults)
                }

                // ── Filters ───────────────────────────────────────────────────
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(3.dp, 16.dp).background(NeonCyan, RoundedCornerShape(2.dp)))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "FEATURES  (${filtered.size})",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = TextSecondary, letterSpacing = 2.sp
                            )
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val filters = listOf("All", "Drifted", "No Drift", "Low", "Medium", "High")
                        items(filters.size) { i ->
                            val f = filters[i]
                            val isSelected = f == filterSeverity
                            val chipColor  = when (f) {
                                "No Drift" -> NeonGreen
                                "Low"      -> NeonYellow
                                "Medium"   -> NeonOrange
                                "High"     -> NeonRed
                                "Drifted"  -> NeonOrange
                                else       -> NeonCyan
                            }
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (isSelected) chipColor.copy(0.2f)
                                        else BgCard
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) chipColor.copy(0.8f) else BorderSubtle,
                                        RoundedCornerShape(20.dp)
                                    )
                                    .clickable { viewModel.setFilter(f) }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    f,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = if (isSelected) chipColor else TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }

                // ── Feature cards ─────────────────────────────────────────────
                if (filtered.isEmpty()) {
                    item {
                        Box(
                            Modifier.fillMaxWidth().padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No features match this filter", color = TextSecondary)
                        }
                    }
                } else {
                    itemsIndexed(filtered) { _, result ->
                        val originalIndex = allResults.indexOfFirst { it.feature == result.feature }
                        FeatureCard(
                            result  = result,
                            onClick = { if (originalIndex >= 0) onFeatureClick(originalIndex) }
                        )
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 🥧 Severity Pie Chart
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun SeverityPieChart(results: List<DriftResult>) {
    val noDrift = results.count { it.severity == "No Drift" }
    val low     = results.count { it.severity == "Low" }
    val medium  = results.count { it.severity == "Medium" }
    val high    = results.count { it.severity == "High" }
    val total   = results.size.toFloat().coerceAtLeast(1f)

    val segments = listOf(
        Triple("No Drift", noDrift, NeonGreen),
        Triple("Low",      low,     NeonYellow),
        Triple("Medium",   medium,  NeonOrange),
        Triple("High",     high,    NeonRed)
    ).filter { it.second > 0 }

    // Animate pie sweep
    val animProgress by animateFloatAsState(
        targetValue   = 1f,
        animationSpec = tween(1200, easing = EaseOutCubic),
        label         = "pie"
    )

    // Rotate animation for glow ring
    val infiniteTransition = rememberInfiniteTransition(label = "pieRing")
    val ringRotation by infiniteTransition.animateFloat(
        initialValue  = 0f,
        targetValue   = 360f,
        animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing)),
        label         = "ring"
    )

    Card(
        colors   = CardDefaults.cardColors(containerColor = BgCard),
        shape    = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp)) {

            // Header
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Severity Distribution",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary, fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        "Feature breakdown by drift level",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                    )
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(NeonCyan.copy(0.1f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        "PIE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = NeonCyan, letterSpacing = 2.sp, fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Pie canvas
                Box(
                    Modifier.size(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Canvas(
                        Modifier.size(160.dp).rotate(ringRotation)
                    ) {
                        // Outer glow ring
                        drawCircle(
                            brush = Brush.sweepGradient(
                                listOf(NeonCyan.copy(0.0f), NeonCyan.copy(0.15f), NeonCyan.copy(0.0f))
                            ),
                            radius = size.width / 2f,
                            style  = Stroke(width = 3f)
                        )
                    }

                    androidx.compose.foundation.Canvas(Modifier.size(148.dp)) {
                        val strokeWidth = 28f
                        val radius      = (size.width - strokeWidth) / 2f
                        val center      = Offset(size.width / 2f, size.height / 2f)
                        var startAngle  = -90f

                        segments.forEach { (_, count, color) ->
                            val sweepAngle = (count / total) * 360f * animProgress
                            // Shadow arc
                            drawArc(
                                color      = color.copy(0.2f),
                                startAngle = startAngle + 1f,
                                sweepAngle = sweepAngle - 2f,
                                useCenter  = false,
                                topLeft    = Offset(strokeWidth / 2f + 3f, strokeWidth / 2f + 3f),
                                size       = Size(size.width - strokeWidth - 6f, size.height - strokeWidth - 6f),
                                style      = Stroke(width = strokeWidth + 4f, cap = StrokeCap.Round)
                            )
                            // Main arc
                            drawArc(
                                brush      = Brush.sweepGradient(
                                    listOf(color.copy(0.7f), color, color.copy(0.8f)),
                                    center  = center
                                ),
                                startAngle = startAngle + 1f,
                                sweepAngle = sweepAngle - 2f,
                                useCenter  = false,
                                topLeft    = Offset(strokeWidth / 2f, strokeWidth / 2f),
                                size       = Size(size.width - strokeWidth, size.height - strokeWidth),
                                style      = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            startAngle += sweepAngle
                        }
                    }

                    // Center label
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${results.size}",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = TextPrimary, fontWeight = FontWeight.Black
                            )
                        )
                        Text(
                            "features",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                        )
                    }
                }

                Spacer(Modifier.width(20.dp))

                // Legend
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    segments.forEach { (label, count, color) ->
                        val pct = ((count / total) * 100).toInt()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelMedium.copy(color = TextPrimary)
                                )
                                // Mini percentage bar
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(BorderSubtle)
                                ) {
                                    val barAnim by animateFloatAsState(
                                        targetValue   = pct / 100f,
                                        animationSpec = tween(1000, easing = EaseOutCubic),
                                        label         = "legBar$label"
                                    )
                                    Box(
                                        Modifier
                                            .fillMaxWidth(barAnim)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(color.copy(0.7f))
                                    )
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "$count ($pct%)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = color, fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 📊 PSI Bar Chart
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun PsiBarChart(results: List<DriftResult>) {
    // Show top 8 by PSI descending
    val topResults = results.sortedByDescending { it.psi }.take(8)
    val maxPsi     = topResults.maxOfOrNull { it.psi }?.coerceAtLeast(0.1) ?: 0.5

    Card(
        colors   = CardDefaults.cardColors(containerColor = BgCard),
        shape    = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp)) {

            // Header
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "PSI Score by Feature",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TextPrimary, fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        "Top ${topResults.size} features ranked by drift",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                    )
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(NeonPurple.copy(0.1f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        "BAR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = NeonPurple, letterSpacing = 2.sp, fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Threshold reference lines labels
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                Spacer(Modifier.width(80.dp))
                Box(Modifier.weight(1f)) {
                    // 0.1 marker
                    Box(
                        Modifier
                            .fillMaxWidth((0.1f / maxPsi).toFloat().coerceIn(0f,1f))
                    ) {
                        Text("0.1", style = MaterialTheme.typography.labelSmall.copy(
                            color = NeonGreen.copy(0.7f), fontSize = 8.sp
                        ), modifier = Modifier.align(Alignment.CenterEnd))
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Bars
            topResults.forEach { result ->
                val fraction   = (result.psi / maxPsi).toFloat().coerceIn(0f, 1f)
                val barColor   = severityColor(result.severity)
                val barAnim by animateFloatAsState(
                    targetValue   = fraction,
                    animationSpec = tween(900, easing = EaseOutCubic),
                    label         = "bar${result.feature}"
                )

                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Feature name
                    Text(
                        result.feature.take(10),
                        style    = MaterialTheme.typography.labelSmall.copy(color = TextSecondary),
                        modifier = Modifier.width(78.dp),
                        maxLines = 1
                    )
                    Spacer(Modifier.width(6.dp))

                    // Bar track
                    Box(
                        Modifier
                            .weight(1f)
                            .height(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(BgCardElevated)
                    ) {
                        // Threshold line at 0.1
                        val threshX = (0.1f / maxPsi).toFloat().coerceIn(0f, 1f)
                        Box(
                            Modifier
                                .fillMaxWidth(threshX)
                                .fillMaxHeight()
                                .background(Color.Transparent)
                        )
                        Box(
                            Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .offset(x = (threshX * 200).dp)
                                .background(NeonGreen.copy(0.3f))
                        )

                        // Animated fill bar
                        Box(
                            Modifier
                                .fillMaxWidth(barAnim)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(barColor.copy(0.5f), barColor)
                                    )
                                )
                        )

                        // PSI value label inside bar
                        Text(
                            "%.3f".format(result.psi),
                            style    = MaterialTheme.typography.labelSmall.copy(
                                color      = Color.White.copy(0.9f),
                                fontWeight = FontWeight.Bold,
                                fontSize   = 9.sp
                            ),
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 6.dp)
                        )
                    }

                    Spacer(Modifier.width(6.dp))
                    // Severity dot
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            // Legend for threshold
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(16.dp).height(1.dp).background(NeonGreen.copy(0.5f)))
                Spacer(Modifier.width(6.dp))
                Text(
                    "PSI 0.1 threshold (drift boundary)",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp)
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 🔵 Drift Type Breakdown (Numerical vs Categorical)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun DriftTypeBreakdown(results: List<DriftResult>) {
    val numerical    = results.count { it.type == "Numerical" }
    val categorical  = results.count { it.type == "Categorical" }
    val numDrifted   = results.count { it.type == "Numerical"   && it.driftDetected }
    val catDrifted   = results.count { it.type == "Categorical" && it.driftDetected }

    Card(
        colors   = CardDefaults.cardColors(containerColor = BgCard),
        shape    = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                "Feature Type Analysis",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TextPrimary, fontWeight = FontWeight.Bold
                )
            )
            Text(
                "Numerical vs Categorical drift",
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
            )

            Spacer(Modifier.height(16.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TypeCard(
                    label       = "Numerical",
                    total       = numerical,
                    drifted     = numDrifted,
                    color       = NeonCyan,
                    icon        = "📈",
                    modifier    = Modifier.weight(1f)
                )
                TypeCard(
                    label       = "Categorical",
                    total       = categorical,
                    drifted     = catDrifted,
                    color       = NeonPurple,
                    icon        = "🏷️",
                    modifier    = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TypeCard(
    label   : String,
    total   : Int,
    drifted : Int,
    color   : Color,
    icon    : String,
    modifier: Modifier = Modifier
) {
    val driftRatio = if (total > 0) drifted.toFloat() / total else 0f
    val animRatio  by animateFloatAsState(
        targetValue   = driftRatio,
        animationSpec = tween(1000, easing = EaseOutCubic),
        label         = "typeRatio$label"
    )

    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(0.06f))
            .border(1.dp, color.copy(0.25f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(icon, fontSize = 22.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = color, fontWeight = FontWeight.SemiBold
            )
        )
        Spacer(Modifier.height(10.dp))

        // Circular progress ring
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.size(64.dp)) {
                // Background ring
                drawCircle(
                    color = BorderSubtle,
                    style = Stroke(width = 7f)
                )
                // Progress arc
                drawArc(
                    brush      = Brush.sweepGradient(
                        listOf(color.copy(0.4f), color),
                        center  = Offset(size.width / 2f, size.height / 2f)
                    ),
                    startAngle = -90f,
                    sweepAngle = animRatio * 360f,
                    useCenter  = false,
                    style      = Stroke(width = 7f, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "$drifted",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = color, fontWeight = FontWeight.Black
                    )
                )
                Text(
                    "/$total",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            "${(driftRatio * 100).toInt()}% drifted",
            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
        )
    }
}
