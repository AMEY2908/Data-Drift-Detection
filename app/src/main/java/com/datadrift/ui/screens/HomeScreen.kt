package com.datadrift.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.datadrift.BuildConfig
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.unit.sp
import com.datadrift.ui.theme.*
import com.datadrift.ui.viewmodel.DriftUiState
import com.datadrift.ui.viewmodel.DriftViewModel
import kotlin.math.*

@Composable
private fun selectedName(uri: Uri?): String? {
    if (uri == null) return null
    val resolver = LocalContext.current.contentResolver
    return key(uri) {
        val name by produceState("Selected CSV", uri) {
            value = withContext(Dispatchers.IO) {
                try {
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0 && it.moveToFirst()) it.getString(index) else null
                    }?.takeIf { it.isNotBlank() } ?: "Selected CSV"
                } catch (_: RuntimeException) {
                    "Selected CSV"
                }
            }
        }
        name
    }
}

@Composable
fun HomeScreen(
    viewModel           : DriftViewModel,
    onNavigateToResults : () -> Unit,
    onNavigateToSettings: () -> Unit = {}
) {
    val context      = LocalContext.current
    val referenceUri by viewModel.referenceUri.collectAsState()
    val currentUri   by viewModel.currentUri.collectAsState()
    val uiState      by viewModel.uiState.collectAsState()
    val isLoading    = uiState is DriftUiState.Loading

    LaunchedEffect(uiState) {
        if (uiState is DriftUiState.Success && viewModel.takeResultsNavigation()) {
            onNavigateToResults()
        }
    }

    val refPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        viewModel.setReferenceUri(it)
    }
    val curPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) {
        viewModel.setCurrentUri(it)
    }

    // ── Animated background pulse ─────────────────────────────────────────────
    val infiniteTransition = rememberInfiniteTransition(label = "bg")
    val pulse by infiniteTransition.animateFloat(
        initialValue   = 0f,
        targetValue    = 1f,
        animationSpec  = infiniteRepeatable(tween(4000, easing = EaseInOutSine)),
        label          = "pulse"
    )
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue  = 0f,
        targetValue   = 360f,
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing)),
        label         = "orbit"
    )

    // ── Staggered entrance animations ────────────────────────────────────────
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val headerAlpha   by animateFloatAsState(if (visible) 1f else 0f, tween(250, 0),   label = "h")
    val card1Alpha    by animateFloatAsState(if (visible) 1f else 0f, tween(250, 80), label = "c1")
    val card2Alpha    by animateFloatAsState(if (visible) 1f else 0f, tween(250, 130), label = "c2")
    val btnAlpha      by animateFloatAsState(if (visible) 1f else 0f, tween(250, 180), label = "btn")
    val statsAlpha    by animateFloatAsState(if (visible) 1f else 0f, tween(250, 220), label = "st")

    val headerOffset  by animateFloatAsState(if (visible) 0f else 40f, tween(280, 0, EaseOutBack),   label = "ho")
    val card1Offset   by animateFloatAsState(if (visible) 0f else 30f, tween(280, 80, EaseOutBack), label = "c1o")
    val card2Offset   by animateFloatAsState(if (visible) 0f else 30f, tween(280, 130, EaseOutBack), label = "c2o")
    val btnOffset     by animateFloatAsState(if (visible) 0f else 20f, tween(280, 180, EaseOutBack), label = "bo")

    Box(Modifier.fillMaxSize()) {

        // ── Animated mesh background ─────────────────────────────────────────
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(BgDeep, Color(0xFF050D1F), BgDeep)
                )
            )
            // Glowing orbs
            val cx = size.width * 0.5f
            val r1x = cx + cos(Math.toRadians(orbitAngle.toDouble())).toFloat() * size.width * 0.35f
            val r1y = size.height * 0.2f + sin(Math.toRadians(orbitAngle.toDouble())).toFloat() * 60f
            drawCircle(
                brush  = Brush.radialGradient(
                    listOf(NeonCyan.copy(alpha = 0.12f + pulse * 0.06f), Color.Transparent),
                    center = Offset(r1x, r1y), radius = 280f
                ),
                center = Offset(r1x, r1y), radius = 280f
            )
            val r2x = cx + cos(Math.toRadians((orbitAngle + 180).toDouble())).toFloat() * size.width * 0.3f
            val r2y = size.height * 0.7f + sin(Math.toRadians((orbitAngle + 90).toDouble())).toFloat() * 50f
            drawCircle(
                brush  = Brush.radialGradient(
                    listOf(NeonPurple.copy(alpha = 0.10f + pulse * 0.04f), Color.Transparent),
                    center = Offset(r2x, r2y), radius = 220f
                ),
                center = Offset(r2x, r2y), radius = 220f
            )
            // Grid dots
            val spacing = 44f
            var x = 0f
            while (x < size.width) {
                var y = 0f
                while (y < size.height) {
                    drawCircle(
                        color  = NeonCyan.copy(alpha = 0.04f),
                        center = Offset(x, y),
                        radius = 1.2f
                    )
                    y += spacing
                }
                x += spacing
            }
        }

        // ── Settings button overlay ──────────────────────────────────────────
        IconButton(
            enabled = !isLoading,
            onClick = onNavigateToSettings,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 48.dp, end = 16.dp)
                .size(40.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = TextSecondary,
                modifier = Modifier.size(22.dp)
            )
        }

        // ── Scrollable content ───────────────────────────────────────────────
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(top = 60.dp, bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // ── Logo + Title ─────────────────────────────────────────────────
            Box(
                Modifier
                    .alpha(headerAlpha)
                    .offset(y = headerOffset.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Glowing icon circle
                    Box(
                        Modifier
                            .size(80.dp)
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(NeonCyan.copy(0.35f), Color.Transparent)
                                    ),
                                    radius = 80f
                                )
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF002233), Color(0xFF001A44))
                                )
                            )
                            .border(1.5.dp, NeonCyan.copy(0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("⚡", fontSize = 34.sp)
                    }

                    Spacer(Modifier.height(20.dp))

                    // Neon label
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(NeonCyan.copy(0.08f))
                            .border(1.dp, NeonCyan.copy(0.3f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 14.dp, vertical = 5.dp)
                    ) {
                        Text(
                            "ML MONITORING  ·  v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = NeonCyan, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        "Data Drift\nDetector",
                        style = MaterialTheme.typography.displayMedium.copy(
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                            lineHeight = 42.sp
                        )
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        "Detect distribution shifts using PSI & KS\nstatistical tests across all features",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )
                    )
                }
            }

            Spacer(Modifier.height(36.dp))

            // ── Mini stat strip ───────────────────────────────────────────────
            Box(Modifier.alpha(statsAlpha)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BgCard)
                        .border(1.dp, BorderNeon, RoundedCornerShape(14.dp))
                        .padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MiniStat("PSI", "Test", NeonCyan)
                    VerticalDivider()
                    MiniStat("KS", "Test", NeonPurple)
                    VerticalDivider()
                    MiniStat("4", "Severity Levels", NeonGreen)
                    VerticalDivider()
                    MiniStat("2", "CSV Files", NeonOrange)
                }
            }

            Spacer(Modifier.height(10.dp))

            // ── Section label ─────────────────────────────────────────────────
            Box(Modifier.alpha(card1Alpha).offset(y = card1Offset.dp).fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(3.dp, 16.dp).background(NeonCyan, RoundedCornerShape(2.dp)))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "UPLOAD DATASETS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = TextSecondary, letterSpacing = 2.sp
                        )
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        enabled = !isLoading,
                        onClick = { viewModel.runSample(context) },
                        colors = ButtonDefaults.textButtonColors(contentColor = NeonCyan)
                    ) { Text("Run sample") }
                }
            }

            Spacer(Modifier.height(8.dp))

            // ── Reference Upload Card ─────────────────────────────────────────
            Box(Modifier.alpha(card1Alpha).offset(y = card1Offset.dp)) {
                NeonUploadCard(
                    label      = "Reference Dataset",
                    sublabel   = "Historical / baseline data",
                    emoji      = "📂",
                    fileName   = selectedName(referenceUri),
                    accentColor= NeonCyan,
                    stepNumber = "01",
                    enabled    = !isLoading,
                    onClick    = { refPicker.launch("text/*") }
                )
            }

            Spacer(Modifier.height(2.dp))

            // Connector line between cards
            Box(Modifier.alpha(card2Alpha)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        enabled = !isLoading && (referenceUri != null || currentUri != null),
                        onClick = viewModel::swapFiles,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = NeonCyan, disabledContentColor = TextSecondary
                        )
                    ) { Text("↕  Swap files") }
                }
            }

            Spacer(Modifier.height(2.dp))

            // ── Current Upload Card ───────────────────────────────────────────
            Box(Modifier.alpha(card2Alpha).offset(y = card2Offset.dp)) {
                NeonUploadCard(
                    label      = "Current Dataset",
                    sublabel   = "New / production data",
                    emoji      = "📊",
                    fileName   = selectedName(currentUri),
                    accentColor= NeonPurple,
                    stepNumber = "02",
                    enabled    = !isLoading,
                    onClick    = { curPicker.launch("text/*") }
                )
            }

            Spacer(Modifier.height(18.dp))

            // ── Error banner ──────────────────────────────────────────────────
            AnimatedVisibility(
                visible = uiState is DriftUiState.Error,
                enter   = fadeIn() + slideInVertically(),
                exit    = fadeOut()
            ) {
                val msg = (uiState as? DriftUiState.Error)?.message ?: ""
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NeonRed.copy(0.08f))
                        .border(1.dp, NeonRed.copy(0.4f), RoundedCornerShape(12.dp))
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("⚠", fontSize = 16.sp)
                        Spacer(Modifier.width(10.dp))
                        Text(msg, style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFFFA6AF)))
                    }
                }
            }

            // ── Detect Button ─────────────────────────────────────────────────
            val canDetect = referenceUri != null && currentUri != null && !isLoading
            Box(
                Modifier
                    .alpha(btnAlpha)
                    .offset(y = btnOffset.dp)
                    .fillMaxWidth()
            ) {
                DetectButton(
                    enabled   = canDetect,
                    isLoading = isLoading,
                    onClick   = { viewModel.runDetection(context) }
                )
            }

            Spacer(Modifier.height(36.dp))

            // ── How it works ──────────────────────────────────────────────────
            Box(Modifier.alpha(statsAlpha)) {
                HowItWorksSection()
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Neon Upload Card
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun NeonUploadCard(
    label      : String,
    sublabel   : String,
    emoji      : String,
    fileName   : String?,
    accentColor: Color,
    stepNumber : String,
    enabled    : Boolean,
    onClick    : () -> Unit
) {
    val picked = fileName != null
    val borderAlpha by animateFloatAsState(if (picked) 0.8f else 0.25f, tween(300), label = "ba")
    val bgAlpha     by animateFloatAsState(if (picked) 0.12f else 0.04f, tween(300), label = "bga")

    val scale by animateFloatAsState(
        targetValue   = if (picked) 1f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label         = "scale"
    )

    Card(
        enabled = enabled,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .drawBehind {
                if (picked) {
                    drawRoundRect(
                        brush       = Brush.horizontalGradient(
                            listOf(accentColor.copy(0.2f), Color.Transparent)
                        ),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
                        blendMode   = BlendMode.Plus
                    )
                }
            },
        shape  = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.5.dp, accentColor.copy(borderAlpha))
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            accentColor.copy(bgAlpha),
                            BgCard.copy(0.95f)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {

                // Step badge
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (picked)
                                Brush.linearGradient(listOf(accentColor.copy(0.3f), accentColor.copy(0.1f)))
                            else
                                Brush.linearGradient(listOf(BgCardElevated, BgCardElevated))
                        )
                        .border(1.dp, accentColor.copy(if (picked) 0.6f else 0.2f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (picked) {
                        Text("✓", fontSize = 18.sp, color = accentColor)
                    } else {
                        Text(emoji, fontSize = 18.sp)
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stepNumber,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = accentColor.copy(0.7f), letterSpacing = 1.sp
                            )
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            label,
                            style = MaterialTheme.typography.titleMedium.copy(color = TextPrimary)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (picked) fileName!! else sublabel,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (picked) accentColor else TextSecondary
                        ),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }

                // Arrow or check
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(if (picked) 0.2f else 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (picked) "✓" else "→",
                        fontSize = 13.sp,
                        color    = accentColor
                    )
                }
            }

            // Picked glow line at bottom
            if (picked) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(0.6f)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, accentColor.copy(0.6f), Color.Transparent)
                            )
                        )
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Detect Button
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun DetectButton(
    enabled  : Boolean,
    isLoading: Boolean,
    onClick  : () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "btn")
    val shimmer by infiniteTransition.animateFloat(
        initialValue  = -1f,
        targetValue   = 2f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)),
        label         = "shimmer"
    )

    Box(
        Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (enabled)
                    Brush.linearGradient(
                        listOf(Color(0xFF003D66), NeonBlue.copy(0.8f), Color(0xFF003D66)),
                        start = Offset(shimmer * 600f, 0f),
                        end   = Offset(shimmer * 600f + 600f, 0f)
                    )
                else
                    Brush.linearGradient(listOf(BgCard, BgCardElevated))
            )
            .border(
                1.5.dp,
                if (enabled) NeonCyan.copy(0.7f) else BorderSubtle,
                RoundedCornerShape(16.dp)
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier    = Modifier.size(20.dp),
                    color       = NeonCyan,
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    "Analyzing distributions…",
                    style = MaterialTheme.typography.titleMedium.copy(color = NeonCyan)
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("⚡", fontSize = 18.sp)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Detect Data Drift",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color      = if (enabled) TextPrimary else TextMuted,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
        // Disabled overlay
        if (!enabled && !isLoading) {
            Text(
                "Upload both CSV files to continue",
                style = MaterialTheme.typography.labelSmall.copy(color = TextMuted),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// How It Works
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun HowItWorksSection() {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f).height(1.dp).background(
                Brush.horizontalGradient(listOf(Color.Transparent, BorderSubtle))
            ))
            Spacer(Modifier.width(12.dp))
            Text(
                "HOW IT WORKS",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TextMuted, letterSpacing = 2.sp
                )
            )
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f).height(1.dp).background(
                Brush.horizontalGradient(listOf(BorderSubtle, Color.Transparent))
            ))
        }

        Spacer(Modifier.height(20.dp))

        val steps = listOf(
            Triple("Upload", "Add reference & current\nCSV datasets", NeonCyan),
            Triple("Analyze", "PSI + KS test run on\nevery feature column", NeonPurple),
            Triple("Report", "Severity levels with\nfull interpretation", NeonGreen)
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            steps.forEach { (title, desc, color) ->
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(BgCard)
                        .border(1.dp, color.copy(0.2f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(color.copy(0.12f))
                            .border(1.dp, color.copy(0.4f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = color, fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        desc,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextMuted, textAlign = TextAlign.Center, lineHeight = 15.sp
                        )
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Helpers
// ─────────────────────────────────────────────────────────────────────────────
@Composable
private fun MiniStat(value: String, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge.copy(
                color = color, fontWeight = FontWeight.ExtraBold
            )
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
        )
    }
}

@Composable
private fun VerticalDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(32.dp)
            .background(BorderSubtle)
    )
}
