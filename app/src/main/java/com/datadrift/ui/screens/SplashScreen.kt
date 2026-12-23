package com.datadrift.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datadrift.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onSplashComplete: () -> Unit) {

    // Auto-navigate after 2.5 seconds
    LaunchedEffect(Unit) {
        delay(2500)
        onSplashComplete()
    }

    // Simple loading bar progress
    val loadProgress by animateFloatAsState(
        targetValue   = 1f,
        animationSpec = tween(2000, easing = LinearEasing),
        label         = "load"
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(BgDeep),
        contentAlignment = Alignment.Center
    ) {

        // Main content
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 40.dp)
        ) {

            // ── Logo icon ─────────────────────────────────────────────────────
            Box(
                Modifier
                    .size(90.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF001A33), Color(0xFF0A0E1A))
                        )
                    )
                    .then(
                        Modifier.background(
                            color = NeonCyan.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(24.dp)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Border drawn via Canvas
                Canvas(Modifier.size(90.dp)) {
                    drawRoundRect(
                        color        = NeonCyan.copy(alpha = 0.4f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(24.dp.toPx()),
                        style        = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
                    )
                }

                // Bar chart icon
                Canvas(Modifier.size(42.dp)) {
                    val bars     = listOf(0.45f, 1.0f, 0.65f, 0.85f, 0.5f)
                    val gap      = 4f
                    val barWidth = (size.width - gap * (bars.size - 1)) / bars.size
                    bars.forEachIndexed { i, h ->
                        val barH  = size.height * h
                        val bx    = i * (barWidth + gap)
                        val color = when {
                            h >= 0.9f -> NeonCyan
                            h >= 0.7f -> NeonCyan.copy(0.75f)
                            h >= 0.5f -> NeonCyan.copy(0.55f)
                            else      -> NeonCyan.copy(0.35f)
                        }
                        drawRoundRect(
                            color        = color,
                            topLeft      = Offset(bx, size.height - barH),
                            size         = androidx.compose.ui.geometry.Size(barWidth, barH),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            // ── App name ──────────────────────────────────────────────────────
            Text(
                "DataDrift",
                style = MaterialTheme.typography.displayMedium.copy(
                    color         = TextPrimary,
                    fontWeight    = FontWeight.Black,
                    letterSpacing = (-1).sp,
                    fontSize      = 38.sp
                )
            )

            Spacer(Modifier.height(6.dp))

            // Neon underline
            Box(
                Modifier
                    .width(100.dp)
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, NeonCyan, Color.Transparent)
                        )
                    )
            )

            Spacer(Modifier.height(10.dp))

            // ── Subtitle ──────────────────────────────────────────────────────
            Text(
                "Detection System",
                style = MaterialTheme.typography.labelLarge.copy(
                    color         = TextSecondary,
                    letterSpacing = 3.sp,
                    fontWeight    = FontWeight.Normal
                )
            )

            Spacer(Modifier.height(60.dp))

            // ── Loading bar ───────────────────────────────────────────────────
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .width(180.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(BorderSubtle)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(loadProgress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(1.dp))
                            .background(NeonCyan.copy(0.7f))
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    "Loading…",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextMuted, letterSpacing = 1.sp
                    )
                )
            }
        }

        // ── Version ───────────────────────────────────────────────────────────
        Text(
            "v${com.datadrift.BuildConfig.VERSION_NAME}",
            style    = MaterialTheme.typography.labelSmall.copy(color = TextMuted),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
        )
    }
}
