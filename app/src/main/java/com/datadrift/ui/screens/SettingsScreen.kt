package com.datadrift.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datadrift.data.alerts.AlertThreshold
import com.datadrift.ui.theme.*
import kotlin.math.roundToInt

// ─────────────────────────────────────────────────────────────────────────────
// SettingsScreen
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentThresholds   : AlertThreshold = AlertThreshold(),
    onThresholdsChanged : (AlertThreshold) -> Unit = {},
    onBack              : () -> Unit = {}
) {
    // ── Local state ───────────────────────────────────────────────────────────
    var lowSlider    by remember { mutableStateOf(currentThresholds.lowThreshold.toFloat()) }
    var mediumSlider by remember { mutableStateOf(currentThresholds.mediumThreshold.toFloat()) }
    var highSlider   by remember { mutableStateOf(currentThresholds.highThreshold.toFloat()) }

    var enableNotifications by remember { mutableStateOf(currentThresholds.enableNotifications) }
    var notifyLow           by remember { mutableStateOf(currentThresholds.notifyOnLow) }
    var notifyMedium        by remember { mutableStateOf(currentThresholds.notifyOnMedium) }
    var notifyHigh          by remember { mutableStateOf(currentThresholds.notifyOnHigh) }

    var savedSnackbar by remember { mutableStateOf(false) }

    // Clamp: low < medium < high, all in (0, 1]
    val clampedLow    = lowSlider.coerceIn(0.01f, mediumSlider - 0.01f)
    val clampedMedium = mediumSlider.coerceIn(clampedLow + 0.01f, highSlider - 0.01f)
    val clampedHigh   = highSlider.coerceIn(clampedMedium + 0.01f, 1.0f)

    val isDirty = clampedLow    != currentThresholds.lowThreshold.toFloat()
              || clampedMedium != currentThresholds.mediumThreshold.toFloat()
              || clampedHigh   != currentThresholds.highThreshold.toFloat()
              || enableNotifications != currentThresholds.enableNotifications
              || notifyLow     != currentThresholds.notifyOnLow
              || notifyMedium  != currentThresholds.notifyOnMedium
              || notifyHigh    != currentThresholds.notifyOnHigh

    // ── Entrance animation ────────────────────────────────────────────────────
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(500), label = "alpha")
    val offsetY by animateFloatAsState(if (visible) 0f else 32f, tween(500, easing = EaseOutCubic), label = "oy")

    Box(Modifier.fillMaxSize()) {

        // ── Background ────────────────────────────────────────────────────────
        Canvas(Modifier.fillMaxSize()) {
            drawRect(brush = Brush.verticalGradient(listOf(BgDeep, Color(0xFF060E20), BgDeep)))
            // subtle top glow
            drawCircle(
                brush  = Brush.radialGradient(
                    listOf(NeonPurple.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(size.width * 0.8f, 0f), radius = size.width * 0.7f
                ),
                center = Offset(size.width * 0.8f, 0f), radius = size.width * 0.7f
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                "Settings",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                "Drift thresholds & alerts",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = TextPrimary)
                        }
                    },
                    actions = {
                        // Dirty-state indicator pill
                        AnimatedVisibility(
                            visible = isDirty,
                            enter   = fadeIn() + scaleIn(),
                            exit    = fadeOut() + scaleOut()
                        ) {
                            Box(
                                Modifier
                                    .padding(end = 16.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(NeonCyan.copy(alpha = 0.15f))
                                    .border(1.dp, NeonCyan.copy(0.4f), RoundedCornerShape(20.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    "Unsaved",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = NeonCyan,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor         = Color.Transparent,
                        titleContentColor      = TextPrimary,
                        navigationIconContentColor = TextPrimary
                    )
                )
            },
            snackbarHost = {
                SnackbarHost(remember { SnackbarHostState() }) // placeholder — we use custom overlay
            }
        ) { padding ->

            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .alpha(alpha)
                    .offset(y = offsetY.dp)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                // ── PSI Threshold Visual Bar ──────────────────────────────────
                PsiThresholdBar(clampedLow, clampedMedium, clampedHigh)

                // ── Threshold Sliders ─────────────────────────────────────────
                NeonCard {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        SectionHeader(
                            title    = "PSI Thresholds",
                            subtitle = "Drag sliders to set drift severity boundaries"
                        )

                        ThresholdSlider(
                            label       = "Low  ·  No Drift boundary",
                            value       = clampedLow,
                            onValueChange = {
                                lowSlider = it.coerceAtMost(mediumSlider - 0.01f)
                            },
                            color       = SeverityLow,
                            range       = 0.01f..0.49f,
                            badgeText   = "< %.2f".format(clampedLow)
                        )

                        ThresholdSlider(
                            label       = "Medium  ·  Low boundary",
                            value       = clampedMedium,
                            onValueChange = {
                                mediumSlider = it
                                    .coerceAtLeast(clampedLow + 0.01f)
                                    .coerceAtMost(highSlider - 0.01f)
                            },
                            color       = SeverityMedium,
                            range       = 0.02f..0.74f,
                            badgeText   = "< %.2f".format(clampedMedium)
                        )

                        ThresholdSlider(
                            label       = "High  ·  Medium boundary",
                            value       = clampedHigh,
                            onValueChange = {
                                highSlider = it.coerceAtLeast(clampedMedium + 0.01f)
                            },
                            color       = SeverityHigh,
                            range       = 0.03f..1.0f,
                            badgeText   = "≥ %.2f".format(clampedHigh)
                        )

                        // Info box
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NeonCyan.copy(alpha = 0.05f))
                                .border(1.dp, NeonCyan.copy(0.12f), RoundedCornerShape(10.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                "PSI (Population Stability Index) measures how much a distribution has shifted. " +
                                "The three sliders define where No Drift ends and Low, Medium, and High begin.",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color      = TextSecondary,
                                    lineHeight = 18.sp
                                )
                            )
                        }
                    }
                }

                // ── Severity Legend ───────────────────────────────────────────
                SeverityLegendCard(clampedLow, clampedMedium, clampedHigh)

                // ── Notification Toggles ──────────────────────────────────────
                NeonCard {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment     = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(NeonCyan.copy(0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Notifications,
                                        contentDescription = null,
                                        tint     = NeonCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        "Alert Notifications",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color      = TextPrimary
                                        )
                                    )
                                    Text(
                                        "Get alerted when drift is detected",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                                    )
                                }
                            }
                            Switch(
                                checked         = enableNotifications,
                                onCheckedChange = { enableNotifications = it },
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor   = NeonCyan.copy(0.7f),
                                    checkedThumbColor   = NeonCyan,
                                    uncheckedTrackColor = TextMuted.copy(0.4f)
                                )
                            )
                        }

                        AnimatedVisibility(
                            visible = enableNotifications,
                            enter   = expandVertically() + fadeIn(),
                            exit    = shrinkVertically() + fadeOut()
                        ) {
                            Column {
                                Spacer(Modifier.height(16.dp))
                                HorizontalDivider(color = BorderSubtle)
                                Spacer(Modifier.height(8.dp))

                                NotifyToggleRow(
                                    label    = "Low severity drift",
                                    subtitle = "PSI < %.2f".format(clampedMedium),
                                    checked  = notifyLow,
                                    onChange = { notifyLow = it },
                                    dotColor = SeverityLow
                                )
                                NotifyToggleRow(
                                    label    = "Medium severity drift",
                                    subtitle = "%.2f ≤ PSI < %.2f".format(clampedMedium, clampedHigh),
                                    checked  = notifyMedium,
                                    onChange = { notifyMedium = it },
                                    dotColor = SeverityMedium
                                )
                                NotifyToggleRow(
                                    label    = "High severity drift",
                                    subtitle = "PSI ≥ %.2f — critical".format(clampedHigh),
                                    checked  = notifyHigh,
                                    onChange = { notifyHigh = it },
                                    dotColor = SeverityHigh
                                )
                            }
                        }
                    }
                }

                // ── Action Buttons ────────────────────────────────────────────
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Reset to defaults
                    OutlinedButton(
                        onClick = {
                            lowSlider           = 0.1f
                            mediumSlider        = 0.2f
                            highSlider          = 0.5f
                            enableNotifications = true
                            notifyLow           = false
                            notifyMedium        = true
                            notifyHigh          = true
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape  = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = TextSecondary
                        )
                    ) {
                        Icon(Icons.Default.Refresh, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Reset",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }

                    // Save
                    Button(
                        onClick = {
                            onThresholdsChanged(
                                AlertThreshold(
                                    lowThreshold        = clampedLow.toDouble(),
                                    mediumThreshold     = clampedMedium.toDouble(),
                                    highThreshold       = clampedHigh.toDouble(),
                                    enableNotifications = enableNotifications,
                                    notifyOnLow         = notifyLow,
                                    notifyOnMedium      = notifyMedium,
                                    notifyOnHigh        = notifyHigh
                                )
                            )
                            savedSnackbar = true
                            onBack()
                        },
                        modifier = Modifier.weight(2f).height(48.dp),
                        shape  = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                    ) {
                        Icon(Icons.Default.Check, null, Modifier.size(16.dp), tint = BgDeep)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Save Settings",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color      = BgDeep,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// PSI visual threshold bar
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PsiThresholdBar(low: Float, medium: Float, high: Float) {
    NeonCard {
        Column(Modifier.padding(20.dp)) {
            SectionHeader(
                title    = "Threshold Preview",
                subtitle = "Live view of your severity boundaries"
            )
            Spacer(Modifier.height(16.dp))

            // Segmented bar
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val segments = listOf(
                        low    to SeverityNone,
                        medium to SeverityLow,
                        high   to SeverityMedium,
                        1.0f   to SeverityHigh
                    )
                    var x = 0f
                    var prev = 0f
                    for ((threshold, color) in segments) {
                        val segW = (threshold - prev) * w
                        drawRect(color = color.copy(alpha = 0.85f), topLeft = Offset(x, 0f), size = Size(segW, h))
                        // divider line
                        if (threshold < 1f) {
                            drawLine(
                                color       = BgDeep,
                                start       = Offset(x + segW, 0f),
                                end         = Offset(x + segW, h),
                                strokeWidth = 2f
                            )
                        }
                        x   += segW
                        prev = threshold
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Labels row
            Row(Modifier.fillMaxWidth()) {
                val labels = listOf(
                    "No Drift" to SeverityNone,
                    "Low"      to SeverityLow,
                    "Medium"   to SeverityMedium,
                    "High"     to SeverityHigh
                )
                val widths  = listOf(low, medium - low, high - medium, 1f - high)
                labels.zip(widths).forEach { (labelColor, w) ->
                    val (label, color) = labelColor
                    Box(Modifier.weight(w.coerceAtLeast(0.001f)), contentAlignment = Alignment.Center) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color      = color,
                                fontWeight = FontWeight.SemiBold,
                                fontSize   = 9.sp
                            ),
                            textAlign = TextAlign.Center,
                            maxLines  = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Marker ticks
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("0.0",  style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
                Text("0.25", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
                Text("0.5",  style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
                Text("0.75", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
                Text("1.0",  style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Severity legend card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SeverityLegendCard(low: Float, medium: Float, high: Float) {
    NeonCard {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(title = "Severity Ranges", subtitle = "Based on your current settings")
            Spacer(Modifier.height(4.dp))

            LegendRow(
                label  = "No Drift",
                range  = "PSI 0.00 – %.2f".format(low),
                color  = SeverityNone,
                icon   = "✓"
            )
            LegendRow(
                label  = "Low",
                range  = "PSI %.2f – %.2f".format(low, medium),
                color  = SeverityLow,
                icon   = "~"
            )
            LegendRow(
                label  = "Medium",
                range  = "PSI %.2f – %.2f".format(medium, high),
                color  = SeverityMedium,
                icon   = "!"
            )
            LegendRow(
                label  = "High",
                range  = "PSI ≥ %.2f".format(high),
                color  = SeverityHigh,
                icon   = "⚠"
            )
        }
    }
}

@Composable
private fun LegendRow(label: String, range: String, color: Color, icon: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.07f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(icon, style = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = FontWeight.Bold))
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            label,
            style    = MaterialTheme.typography.labelMedium.copy(color = color, fontWeight = FontWeight.SemiBold),
            modifier = Modifier.weight(1f)
        )
        Text(
            range,
            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Threshold slider row
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ThresholdSlider(
    label        : String,
    value        : Float,
    onValueChange: (Float) -> Unit,
    color        : Color,
    range        : ClosedFloatingPointRange<Float>,
    badgeText    : String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium.copy(color = TextSecondary)
            )
            Box(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(color.copy(alpha = 0.18f))
                    .border(1.dp, color.copy(0.4f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color      = color,
                        fontWeight = FontWeight.Bold,
                        fontSize   = 10.sp
                    )
                )
            }
        }

        Slider(
            value         = value,
            onValueChange = { onValueChange((it * 100).roundToInt() / 100f) },  // 2dp steps
            valueRange    = range,
            modifier      = Modifier.fillMaxWidth(),
            colors        = SliderDefaults.colors(
                thumbColor           = color,
                activeTrackColor     = color,
                inactiveTrackColor   = color.copy(alpha = 0.2f),
                activeTickColor      = Color.Transparent,
                inactiveTickColor    = Color.Transparent
            )
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Notification toggle row
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun NotifyToggleRow(
    label    : String,
    subtitle : String,
    checked  : Boolean,
    onChange : (Boolean) -> Unit,
    dotColor : Color
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment     = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (checked) dotColor else TextMuted.copy(0.4f))
            )
            Column {
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color      = if (checked) TextPrimary else TextSecondary,
                        fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal
                    )
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp)
                )
            }
        }
        Checkbox(
            checked         = checked,
            onCheckedChange = onChange,
            colors = CheckboxDefaults.colors(
                checkedColor          = dotColor,
                uncheckedColor        = TextMuted,
                checkmarkColor        = BgDeep
            )
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Shared composables
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun NeonCard(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BgCard)
            .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
    ) {
        content()
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                color      = TextPrimary
            )
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
        )
    }
}
