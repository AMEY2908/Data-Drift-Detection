package com.datadrift.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datadrift.data.model.DriftResult
import com.datadrift.ui.theme.*

// ─────────────────────────────────────────────────────────────────────────────
// Stat Card (for the summary row)
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun StatCard(
    label : String,
    value : String,
    color : Color = DriftBlueLight,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .shadow(8.dp, RoundedCornerShape(16.dp)),
        colors   = CardDefaults.cardColors(containerColor = DriftCard),
        shape    = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text  = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color      = color,
                    fontSize   = 28.sp
                )
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text  = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color    = DriftSubText,
                    fontSize = 11.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Severity Badge
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun SeverityBadge(severity: String, modifier: Modifier = Modifier) {
    val color = severityColor(severity)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.15f))
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text  = severity,
            style = MaterialTheme.typography.labelMedium.copy(
                color      = color,
                fontWeight = FontWeight.SemiBold,
                fontSize   = 11.sp
            )
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// PSI Progress Bar
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun PsiBar(psi: Double, modifier: Modifier = Modifier) {
    val fraction = (psi / 1.0).coerceIn(0.0, 1.0).toFloat()
    val color    = severityColor(
        when {
            psi < 0.1 -> "No Drift"
            psi < 0.2 -> "Low"
            psi < 0.5 -> "Medium"
            else      -> "High"
        }
    )
    val animFraction by animateFloatAsState(
        targetValue  = fraction,
        animationSpec = tween(800, easing = FastOutSlowInEasing),
        label        = "psiBar"
    )

    Column(modifier) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("PSI", style = MaterialTheme.typography.labelSmall.copy(color = DriftSubText))
            Text("%.4f".format(psi), style = MaterialTheme.typography.labelSmall.copy(color = color, fontWeight = FontWeight.Bold))
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF1E293B))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(animFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.horizontalGradient(listOf(color.copy(alpha = 0.7f), color))
                    )
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Feature Row Card
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun FeatureCard(
    result  : DriftResult,
    onClick : () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick  = onClick,
        modifier = modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(14.dp)),
        colors   = CardDefaults.cardColors(containerColor = DriftCard),
        shape    = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text  = result.feature,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            color      = DriftOnSurface
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text  = result.type,
                        style = MaterialTheme.typography.labelSmall.copy(color = DriftSubText)
                    )
                }
                SeverityBadge(result.severity)
            }
            Spacer(Modifier.height(10.dp))
            PsiBar(result.psi)
            if (result.type == "Numerical") {
                Spacer(Modifier.height(6.dp))
                Text(
                    text  = "KS p-value: ${result.ksPValue}",
                    style = MaterialTheme.typography.labelSmall.copy(color = DriftSubText)
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// File Upload Card
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun FileUploadCard(
    label   : String,
    fileName: String?,
    onClick : () -> Unit,
    modifier: Modifier = Modifier
) {
    val picked = fileName != null
    val borderColor = if (picked) DriftAccent else Color(0xFF334155)
    val bgColor     = if (picked) DriftAccent.copy(alpha = 0.05f) else DriftCard

    Card(
        onClick  = onClick,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(14.dp)),
        colors   = CardDefaults.cardColors(containerColor = bgColor),
        shape    = RoundedCornerShape(14.dp)
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (picked) DriftAccent.copy(alpha = 0.2f) else Color(0xFF1E293B)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text  = if (picked) "✓" else "↑",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = if (picked) DriftAccent else DriftSubText
                    )
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text  = label,
                    style = MaterialTheme.typography.labelMedium.copy(color = DriftSubText)
                )
                Text(
                    text  = fileName ?: "Tap to select CSV",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color      = if (picked) DriftOnSurface else DriftSubText,
                        fontWeight = if (picked) FontWeight.Medium else FontWeight.Normal
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Filter Chip Row
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun FilterChips(
    selected : String,
    onSelect : (String) -> Unit
) {
    val filters = listOf("All", "Drifted", "No Drift", "Low", "Medium", "High")
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        filters.forEach { f ->
            val isSelected = f == selected
            FilterChip(
                selected = isSelected,
                onClick  = { onSelect(f) },
                label    = { Text(f, fontSize = 12.sp) },
                colors   = FilterChipDefaults.filterChipColors(
                    selectedContainerColor      = DriftBlueLight,
                    selectedLabelColor          = Color.White,
                    containerColor              = DriftCard,
                    labelColor                  = DriftSubText
                )
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Overall Drift Banner
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun DriftBanner(overallDrift: Boolean) {
    val (bgColor, icon, message) = if (overallDrift)
        Triple(SeverityHigh.copy(alpha = 0.15f),  "⚠️", "Data Drift Detected")
    else
        Triple(SeverityNone.copy(alpha = 0.15f),  "✅", "No Data Drift Detected")

    val borderColor = if (overallDrift) SeverityHigh else SeverityNone

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(1.dp, borderColor.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 20.sp)
            Spacer(Modifier.width(10.dp))
            Text(
                text  = message,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color      = if (overallDrift) SeverityHigh else SeverityNone
                )
            )
        }
    }
}
