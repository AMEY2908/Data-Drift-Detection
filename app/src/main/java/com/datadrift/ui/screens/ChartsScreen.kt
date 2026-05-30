package com.datadrift.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.datadrift.data.model.historicalTrend
import com.datadrift.data.model.toTopDriftingFeatures
import com.datadrift.ui.components.CategoryComparisonChart
import com.datadrift.ui.components.DistributionComparisonChart
import com.datadrift.ui.components.DriftTrendChart

import com.datadrift.ui.components.PsiBarChart
import com.datadrift.ui.components.SeverityPieChart
import com.datadrift.ui.components.TopDriftingFeaturesChart

import com.datadrift.ui.theme.*
import com.datadrift.ui.viewmodel.DriftUiState
import com.datadrift.ui.viewmodel.DriftViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartsScreen(
    viewModel: DriftViewModel,
    onBack: () -> Unit
) {
    val uiState      by viewModel.uiState.collectAsState()
    val driftHistory by viewModel.driftHistory.collectAsState()

    val successState = uiState as? DriftUiState.Success ?: return

    val results         = successState.results
    val listState       = rememberLazyListState()

    // ── Real trend data from history ──────────────────────────────────────────
    val trendPoints = remember(driftHistory) {
        historicalTrend(driftHistory)
    }

    // ── Real top-drifting features with actual deltaPsi ───────────────────────
    // previousPsiByFeature comes from the second-to-last run (if any)
    val previousPsiByFeature = remember(driftHistory) {
        if (driftHistory.size >= 2) driftHistory[driftHistory.lastIndex - 1].psiByFeature
        else emptyMap()
    }
    val topDriftingFeatures = remember(results, previousPsiByFeature) {
        results.toTopDriftingFeatures(limit = 5, previousPsiByFeature = previousPsiByFeature)
    }
    val hasHistory = driftHistory.size >= 2

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0E1A), Color(0xFF0D1B2A))
                )
            )
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            "Analytics Charts",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color      = TextPrimary
                            )
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint               = TextPrimary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { padding ->

            LazyColumn(
                state             = listState,
                modifier          = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                contentPadding      = PaddingValues(bottom = 28.dp)
            ) {
                item { Spacer(Modifier.height(6.dp)) }

                // ── Severity pie ─────────────────────────────────────────────
                item {
                    AnimatedVisibility(
                        visible = true,
                        enter   = fadeIn(tween(500)) + slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(500))
                    ) {
                        Box(Modifier.graphicsLayer { alpha = 0.98f; scaleX = 0.99f; scaleY = 0.99f }) {
                            SeverityPieChart(results)
                        }
                    }
                }

                // ── PSI bar chart ────────────────────────────────────────────
                item {
                    AnimatedVisibility(
                        visible = true,
                        enter   = fadeIn(tween(700)) + slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(700))
                    ) {
                        Box(Modifier.graphicsLayer { alpha = 0.98f; scaleX = 0.99f; scaleY = 0.99f }) {
                            PsiBarChart(results)
                        }
                    }
                }

                // ── Top drifting features (real deltaPsi) ────────────────────
                item {
                    AnimatedVisibility(
                        visible = true,
                        enter   = fadeIn(tween(900)) + slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(900))
                    ) {
                        Box(Modifier.graphicsLayer { alpha = 0.98f; scaleX = 0.99f; scaleY = 0.99f }) {
                            TopDriftingFeaturesChart(
                                features   = topDriftingFeatures,
                                hasHistory = hasHistory
                            )
                        }
                    }
                }

                // ── Drift trend line (real history) ──────────────────────────
                item {
                    AnimatedVisibility(
                        visible = true,
                        enter   = fadeIn(tween(1100)) + slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(1100))
                    ) {
                        Box(Modifier.graphicsLayer { alpha = 0.98f; scaleX = 0.99f; scaleY = 0.99f }) {
                            DriftTrendChart(trendPoints = trendPoints)
                        }
                    }
                }

                // ── Distribution comparison ──────────────────────────────────
                item {
                    AnimatedVisibility(
                        visible = true,
                        enter   = fadeIn(tween(1300)) + slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(1300))
                    ) {
                        Box(Modifier.graphicsLayer { alpha = 0.98f; scaleX = 0.99f; scaleY = 0.99f }) {
                            DistributionComparisonChart(results)
                        }
                    }
                }

                // ── Category comparison ──────────────────────────────────────
                item {
                    AnimatedVisibility(
                        visible = true,
                        enter   = fadeIn(tween(1500)) + slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(1500))
                    ) {
                        Box(Modifier.graphicsLayer { alpha = 0.98f; scaleX = 0.99f; scaleY = 0.99f }) {
                            CategoryComparisonChart(results)
                        }
                    }
                }

                // ── Legend ───────────────────────────────────────────────────
                item {
                    AnimatedVisibility(
                        visible = true,
                        enter   = fadeIn(tween(1700)) + slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(1700))
                    ) {
                        Box(Modifier.graphicsLayer { alpha = 0.98f; scaleX = 0.99f; scaleY = 0.99f }) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors   = CardDefaults.cardColors(containerColor = DriftCard),
                                shape    = RoundedCornerShape(14.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        "Chart Insights",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color      = DriftOnSurface
                                        )
                                    )
                                    Text(
                                        "• Pie chart shows drift severity distribution\n" +
                                        "• PSI bars compare drift intensity across features\n" +
                                        "• Top features ranked by PSI with Δ vs previous run\n" +
                                        "• Trend line tracks drifted-feature % across runs\n" +
                                        "• Distribution & category charts visualise feature shifts",
                                        style = MaterialTheme.typography.bodySmall.copy(color = DriftSubText)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
