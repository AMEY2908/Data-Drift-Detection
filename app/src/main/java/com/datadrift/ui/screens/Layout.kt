package com.datadrift.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datadrift.data.history.SavedRun
import com.datadrift.data.model.DriftResult
import com.datadrift.data.report.severityName
import com.datadrift.ui.theme.DisplayFont
import kotlin.math.roundToInt

internal val palette @Composable get() = MaterialTheme.colorScheme
internal val isDark @Composable get() = palette.background.luminance() < 0.4f

/** Room that screens leave for the bottom bar, which floats above them. */
internal val LocalBarSpace = compositionLocalOf { 0.dp }

internal fun number(n: Double): String = java.lang.String.format(java.util.Locale.US,
    if (kotlin.math.abs(n) >= 100000 || n != 0.0 && kotlin.math.abs(n) < 0.001) "%.3g" else "%.3f", n)
/** Short form for tiles, where a cut-off exponent would change the meaning. */
internal fun brief(n: Double): String {
    val size = kotlin.math.abs(n)
    val pattern = when {
        n == 0.0 -> return "0"
        size < 0.001 -> return "<0.001"
        size >= 1e6 -> "%.1e"
        size >= 1000 -> "%,.0f"
        size >= 100 -> "%.1f"
        size >= 1 -> "%.2f"
        else -> "%.3f"
    }
    return java.lang.String.format(java.util.Locale.US, pattern, n)
}
internal fun DriftResult.score() = if (issue == null) number(psi) else "—"
internal fun DriftResult.extra() = issue ?: wasserstein?.let { "W₁  " + number(it) } ?: "JS  " + number(jsBits ?: 0.0) + " bits"

// ── Severity and file colours ────────────────────────────────────────────────

internal val levels = listOf("High", "Medium", "Low", "No Drift", "Not compared")
internal fun levelName(level: String) = severityName(level)

/** Severity colour that is readable as text on a card. */
@Composable internal fun tone(level: String): Color = when (level) {
    "High" -> palette.error
    "Medium" -> if (isDark) Color(0xFFFFB454) else Color(0xFFA84300)
    "Low" -> if (isDark) Color(0xFFF0DC6A) else Color(0xFF6F5B00)
    "Not compared" -> palette.onSurfaceVariant
    else -> if (isDark) Color(0xFF3DDC97) else Color(0xFF0B7A54)
}

/** Brighter severity colour for rings and bars, never for text. */
@Composable internal fun fill(level: String): Color = when (level) {
    "High" -> if (isDark) Color(0xFFFF6B6B) else Color(0xFFE5383B)
    "Medium" -> if (isDark) Color(0xFFFFB454) else Color(0xFFE07A00)
    "Low" -> if (isDark) Color(0xFFF0DC6A) else Color(0xFFC99A00)
    "Not compared" -> palette.outline
    else -> if (isDark) Color(0xFF3DDC97) else Color(0xFF12A270)
}

// File colours stay separate from severity colours and pass colour-blind checks on both card colours.
internal val referenceTint @Composable get() = if (isDark) Color(0xFF3D8BF2) else Color(0xFF2F6BFF)
internal val currentTint @Composable get() = if (isDark) Color(0xFFE8588F) else Color(0xFFF0468A)

// ── Motion ───────────────────────────────────────────────────────────────────

/**
 * Runs from 0 to 1 once, when an element first appears. Read it only while drawing, so each frame
 * redraws without recomposing. Android's "Remove animations" setting makes it jump to 1.
 */
@Composable internal fun reveal(duration: Int = 450, delay: Int = 0): State<Float> {
    var played by rememberSaveable { mutableStateOf(false) }
    val value = remember { Animatable(if (played) 1f else 0f) }
    LaunchedEffect(Unit) {
        played = true
        value.animateTo(1f, tween(duration, delay, FastOutSlowInEasing))
    }
    return value.asState()
}

/** Fades and lifts a list item in. The first items follow one another, later ones appear at once. */
@Composable internal fun Modifier.enter(index: Int): Modifier {
    val shown = reveal(320, if (index < 8) index * 45 else 0)
    return graphicsLayer {
        alpha = shown.value
        translationY = (1 - shown.value) * 32.dp.toPx()
    }
}

/** Whole number that counts up when it first appears. */
@Composable internal fun CountUp(value: Int, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val shown = reveal(800)
    val text by remember(value) { derivedStateOf { (value * shown.value).roundToInt().toString() } }
    Text(text, modifier, style = style, color = color)
}

@OptIn(ExperimentalSharedTransitionApi::class)
internal val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
internal val LocalScreenScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Moves this element to the one with the same [key] on the next screen. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable internal fun Modifier.travels(key: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val screen = LocalScreenScope.current ?: return this
    return with(shared) { this@travels.sharedBounds(rememberSharedContentState(key), screen) }
}

// ── Building blocks ──────────────────────────────────────────────────────────

@Composable internal fun Panel(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    body: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val shade = Color(0xFF2B3666)
    // Dark cards stand out by colour. Light ones need a soft shadow.
    val lift = if (isDark) Modifier else Modifier.shadow(8.dp, shape, ambientColor = shade.copy(alpha = .25f), spotColor = shade.copy(alpha = .25f))
    Surface(modifier.fillMaxWidth().then(lift), shape, color = palette.surface) {
        Column(Modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(padding),
            verticalArrangement = Arrangement.spacedBy(8.dp), content = body)
    }
}

@Composable internal fun Heading(s: String, modifier: Modifier = Modifier) =
    Text(s, modifier, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
@Composable internal fun Note(s: String) = Text(s, color = palette.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
@Composable internal fun Metric(label: String, value: String, color: Color = palette.onSurface) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), color = palette.onSurfaceVariant)
        Text(value, Modifier.weight(1f), color = color, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
    }
}

/** Severity as a tinted pill. The word carries the meaning, the colour supports it. */
@Composable internal fun Badge(level: String, modifier: Modifier = Modifier) {
    Text(levelName(level), modifier.clip(CircleShape).background(fill(level).copy(alpha = .14f)).padding(horizontal = 11.dp, vertical = 4.dp),
        color = tone(level), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelMedium, maxLines = 1)
}

/** Small labelled number, used in rows of two or three. */
@Composable internal fun RowScope.Tile(label: String, value: String) {
    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(palette.surfaceContainer).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(value, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, color = palette.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
    }
}

/** Main action. It shrinks slightly while pressed. */
@Composable internal fun MainButton(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) .97f else 1f, label = "press")
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 56.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value },
        enabled = enabled, shape = RoundedCornerShape(18.dp), interactionSource = touches) {
        Text(text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
    }
}

/** Ring split into parts, which sweep in from the top. */
@Composable internal fun Ring(parts: List<Pair<Int, Color>>, diameter: Dp, thickness: Dp, modifier: Modifier = Modifier, center: @Composable ColumnScope.() -> Unit) {
    val shown = reveal(900)
    val track = palette.surfaceVariant
    val used = parts.filter { it.first > 0 }
    val total = used.sumOf { it.first }.coerceAtLeast(1)
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(thickness.toPx())
            val inset = thickness.toPx() / 2
            val box = Size(size.width - 2 * inset, size.height - 2 * inset)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), box, style = stroke)
            val gap = if (used.size > 1) 4f else 0f
            var start = 0f
            for ((count, color) in used) {
                val sweep = 360f * count / total
                val visible = minOf(sweep - gap, 360f * shown.value - start)
                if (visible > 0) drawArc(color, start - 90f + gap / 2, visible, false, Offset(inset, inset), box, style = stroke)
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = center)
    }
}

/** Ring for a saved run. Severity below High is not stored per run, so it shares one colour. */
@Composable internal fun RunRing(run: SavedRun) {
    Ring(listOf(run.highDrift to fill("High"), run.driftedFeatures - run.highDrift to fill("Medium"),
        run.totalFeatures - run.driftedFeatures to fill("No Drift")), 60.dp, 7.dp) {
        Text("${run.driftedFeatures}", fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}

/** Reference and Current side by side in miniature. The details page shows the same data with labels. */
@Composable internal fun MiniChart(result: DriftResult, modifier: Modifier = Modifier) {
    val bins = result.distribution?.bins ?: result.categories
    if (bins.isEmpty()) return
    val shown = reveal(500, 150)
    val reference = referenceTint
    val current = currentTint
    Canvas(modifier.size(84.dp, 38.dp)) {
        val top = bins.maxOf { maxOf(it.reference, it.current) }.coerceAtLeast(1e-9)
        val slot = size.width / bins.size
        val bar = (slot / 2 - 1.dp.toPx() / 2).coerceAtLeast(1f)
        fun column(share: Double, x: Float, color: Color) {
            if (share <= 0) return
            val height = maxOf((size.height * share / top).toFloat(), 1.5.dp.toPx()) * shown.value
            drawRoundRect(color, Offset(x, size.height - height), Size(bar, height), CornerRadius(minOf(1.5.dp.toPx(), bar / 2)))
        }
        bins.forEachIndexed { i, bin ->
            column(bin.reference, i * slot, reference)
            column(bin.current, i * slot + slot / 2, current)
        }
    }
}

/** Horizontal bar with a square start and a rounded end. */
@Composable internal fun Bar(fraction: Float, tint: Color, modifier: Modifier = Modifier) {
    val shown = reveal()
    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        val width = size.width * fraction.coerceIn(0f, 1f) * shown.value
        val radius = CornerRadius(minOf(4.dp.toPx(), width / 2))
        if (width > 0f) drawPath(Path().apply {
            addRoundRect(RoundRect(Rect(0f, 0f, width, size.height), topRight = radius, bottomRight = radius))
        }, tint)
    }
}

@Composable internal fun Page(title: String, back: (() -> Unit)? = null, action: @Composable () -> Unit = {}, body: LazyListScope.() -> Unit) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(start = if (back == null) 20.dp else 6.dp, end = 8.dp).heightIn(min = 60.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (back != null) IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text(title, Modifier.weight(1f), fontFamily = DisplayFont, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            action()
        }
        LazyColumn(Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(18.dp, 6.dp, 18.dp, 24.dp + LocalBarSpace.current),
            verticalArrangement = Arrangement.spacedBy(12.dp), content = body)
    }
}
