package com.datadrift.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.datadrift.data.util.PickedFile
import com.datadrift.data.util.describeFile
import com.datadrift.ui.theme.DisplayFont
import com.datadrift.ui.theme.StatusBarIcons
import com.datadrift.ui.viewmodel.DriftUiState
import com.datadrift.ui.viewmodel.DriftViewModel
import com.datadrift.ui.viewmodel.HistoryViewModel
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun pickedFile(uri: Uri?): PickedFile? {
    if (uri == null) return null
    val context = LocalContext.current
    return key(uri) {
        val file by produceState(PickedFile("Selected CSV", null), uri) {
            value = withContext(Dispatchers.IO) { describeFile(context, uri) }
        }
        file
    }
}

@Composable
fun HomeScreen(
    viewModel: DriftViewModel,
    history: HistoryViewModel,
    opening: Opening,
    onOpenRun: (Long) -> Unit,
    onOpenResults: () -> Unit,
    onChooseColumns: () -> Unit
) {
    val context = LocalContext.current
    val referenceUri by viewModel.referenceUri.collectAsState()
    val currentUri by viewModel.currentUri.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val loading = uiState as? DriftUiState.Loading
    val runs by history.runs.collectAsState()
    val lastRun = remember(runs) { runs?.maxWithOrNull(compareBy({ it.createdAt }, { it.id })) }

    LaunchedEffect(uiState) {
        if (uiState is DriftUiState.Success && viewModel.takeResultsNavigation()) onOpenResults()
    }

    val pickReference = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { viewModel.setReferenceUri(it) }
    val pickCurrent = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { viewModel.setCurrentUri(it) }
    val reference = pickedFile(referenceUri)
    val current = pickedFile(currentUri)

    val list = rememberLazyListState()
    // The header is dark in both themes, so its status bar needs light icons until it scrolls away.
    val headerOnTop by remember { derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset < 300 } }
    StatusBarIcons(light = headerOnTop || isDark)

    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
        val screenWidth = constraints.maxWidth
        val screenHeight = constraints.maxHeight
        val column = Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 680.dp).padding(horizontal = 18.dp)
        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(bottom = 24.dp + LocalBarSpace.current)) {
            item {
                Header(opening, screenWidth, screenHeight, busy = loading != null, onSample = { viewModel.runSample(context) })
            }
            item {
                Box(column.overlap().rises(opening, 0)) {
                    FilesCard(reference, current, enabled = loading == null,
                        onReference = { pickReference.launch("*/*") }, onCurrent = { pickCurrent.launch("*/*") }, onSwap = viewModel::swapFiles)
                }
            }
            item {
                Column(column.rises(opening, 1), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    (uiState as? DriftUiState.Error)?.let {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.errorContainer).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(it.message, color = palette.onErrorContainer)
                            val count = it.unmatched.size
                            if (count > 0) Button(onClick = { viewModel.skipUnmatched(context) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.onErrorContainer, contentColor = palette.errorContainer)) {
                                Text(if (count == 1) "Skip 1 column and compare" else "Skip $count columns and compare", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (loading == null) Choices(viewModel, canChooseColumns = reference != null && current != null, onChooseColumns)
                    if (loading == null) MainButton("Detect drift", enabled = reference != null && current != null) { viewModel.runDetection(context) }
                    else Progress(loading, viewModel::cancelAnalysis)
                    if (reference == null || current == null)
                        Note("Choose two UTF-8 CSVs with matching column names. Your files stay on this device.")
                }
            }
            if (lastRun != null) item {
                Column(column.padding(top = 22.dp).rises(opening, 2), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Heading("Last run")
                    // The open result still has its charts, so prefer it to the saved scores.
                    val live = (uiState as? DriftUiState.Success)?.savedId == lastRun.id
                    Panel(if (loading != null) null else ({ if (live) onOpenResults() else onOpenRun(lastRun.id) })) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            RunRing(lastRun)
                            Column(Modifier.weight(1f)) {
                                Text(lastRun.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Note("${lastRun.driftedFeatures} of ${lastRun.totalFeatures} columns drifted")
                                Note(dateTime(lastRun.createdAt))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Profile and column choices for the next comparison. */
@Composable
private fun Choices(viewModel: DriftViewModel, canChooseColumns: Boolean, onChooseColumns: () -> Unit) {
    val profiles by viewModel.profiles.collectAsState()
    val active by viewModel.profile.collectAsState()
    val setup by viewModel.setup.collectAsState()
    var choosing by rememberSaveable { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Choice("Profile", active?.name ?: "Default", Icons.Outlined.Bookmark, true, Modifier.weight(1f)) { choosing = true }
        val skipped = setup.skipped.size
        val columns = when {
            skipped > 0 -> "$skipped skipped"
            setup.types.isNotEmpty() -> "Types changed"
            else -> "All included"
        }
        Choice("Columns", if (canChooseColumns) columns else "Choose files first", Icons.Outlined.ViewColumn, canChooseColumns, Modifier.weight(1f), onChooseColumns)
    }
    if (choosing) ProfileSheet(profiles, active, viewModel::use, viewModel::saveProfile, viewModel::deleteProfile) { choosing = false }
}

@Composable
private fun Choice(label: String, value: String, icon: ImageVector, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick, modifier, enabled, RoundedCornerShape(18.dp), palette.surface) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = if (enabled) palette.primary else palette.onSurfaceVariant)
            Column {
                Text(label, color = palette.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                Text(value, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) palette.onSurface else palette.onSurfaceVariant)
            }
        }
    }
}

/** Pulls an item up over the header. */
private fun Modifier.overlap() = layout { measurable, constraints ->
    val content = measurable.measure(constraints)
    val up = 28.dp.roundToPx()
    layout(content.width, content.height - up + 14.dp.roundToPx()) { content.place(0, -up) }
}

@Composable
private fun Header(opening: Opening, screenWidth: Int, screenHeight: Int, busy: Boolean, onSample: () -> Unit) {
    val dark = isDark
    Column(
        Modifier.fillMaxWidth()
            .drawBehind {
                if (dark) {
                    drawRect(Color(0xFF0C111C))
                    drawRect(Brush.radialGradient(listOf(Color(0xFF22407A), Color.Transparent), Offset.Zero, this.size.width * .85f))
                    drawRect(Brush.radialGradient(listOf(Color(0xFF5D2350), Color.Transparent), Offset(size.width, 0f), this.size.width * .75f))
                    // Fade into the page instead of ending in a hard edge.
                    val end = minOf(this.size.height, this.size.width * .75f)
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF0C111C)), end * .4f, end))
                } else {
                    // Square while it fills the screen, rounded once it is a header.
                    val radius = 30.dp.toPx() * opening.fold
                    clipRect {
                        drawRoundRect(Brush.linearGradient(listOf(Color(0xFF3446EA), Color(0xFF7A3FF2), Color(0xFFC23D8C)), Offset.Zero, Offset(size.width, size.height)),
                            Offset(0f, -radius), this.size.copy(height = this.size.height + radius), androidx.compose.ui.geometry.CornerRadius(radius))
                    }
                }
            }
            .layout { measurable, constraints ->
                val content = measurable.measure(constraints)
                val height = lerp(maxOf(screenHeight, content.height), content.height, opening.fold)
                layout(content.width, height) { content.place(0, 0) }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .wrapContentWidth().widthIn(max = 680.dp).padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 44.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("DataDrift", Modifier.semantics { heading() }.graphicsLayer {
                    val away = 1 - opening.fold
                    val scale = 1 + .4f * away
                    alpha = opening.name
                    transformOrigin = TransformOrigin(0f, .5f)
                    scaleX = scale
                    scaleY = scale
                    // Centre of the screen while the header is unfolded.
                    translationX = away * ((screenWidth - size.width * scale) / 2 - 20.dp.toPx())
                    translationY = away * screenHeight * .38f
                }, color = Color.White, fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 32.sp, letterSpacing = (-.6).sp)
                Text("See what changed in your data", Modifier.graphicsLayer { alpha = opening.details },
                    color = Color.White.copy(alpha = .85f), style = MaterialTheme.typography.bodyMedium)
            }
            Surface(onClick = onSample, enabled = !busy, shape = CircleShape, color = Color.White.copy(alpha = .16f), contentColor = Color.White,
                modifier = Modifier.graphicsLayer { alpha = opening.details }) {
                Row(Modifier.padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PlayArrow, null, Modifier.size(20.dp))
                    Text("Sample", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Curves(opening, busy, Modifier.fillMaxWidth().height(112.dp))
    }
}

/** Reference and Current as two bell curves. They sway while an analysis runs. */
@Composable
private fun Curves(opening: Opening, busy: Boolean, modifier: Modifier) {
    val colors = if (isDark) listOf(Color(0xFF4C9BFF), Color(0xFFFF6FA5)) else listOf(Color.White, Color.White)
    val turn = if (busy) rememberInfiniteTransition(label = "sway")
        .animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "sway") else null
    val strength = animateFloatAsState(if (busy) 1f else 0f, tween(400), label = "strength")
    Canvas(modifier) {
        val sway = sin(turn?.value ?: 0f) * strength.value * .06f
        val drawn = opening.curves
        val filled = opening.curveFill
        repeat(2) { k ->
            val middle = .36f + .26f * k + if (k == 0) sway else -sway
            val spread = .13f + .02f * k
            val line = Path()
            for (i in 0..90) {
                val x = i / 90f
                val z = (x - middle) / spread
                val y = size.height * (.97f - (.92f - .13f * k) * exp(-z * z / 2))
                if (i == 0) line.moveTo(0f, y) else line.lineTo(x * size.width, y)
            }
            clipRect(right = size.width * drawn) { drawPath(line, colors[k], style = Stroke(2.5.dp.toPx())) }
            line.lineTo(size.width, size.height)
            line.lineTo(0f, size.height)
            line.close()
            drawPath(line, Brush.verticalGradient(listOf(colors[k].copy(alpha = .5f), Color.Transparent)), alpha = filled)
        }
    }
}

@Composable
private fun FilesCard(
    reference: PickedFile?,
    current: PickedFile?,
    enabled: Boolean,
    onReference: () -> Unit,
    onCurrent: () -> Unit,
    onSwap: () -> Unit
) {
    var turns by remember { mutableIntStateOf(0) }
    val angle by animateFloatAsState(turns * 180f, label = "swap")
    Panel(padding = 0.dp) {
        Column {
            FileRow("Reference", reference, "Choose the older CSV", referenceTint, enabled, from = 1, onReference)
            Box(contentAlignment = Alignment.CenterEnd) {
                HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = palette.outlineVariant)
                FilledTonalIconButton(
                    onClick = { turns++; onSwap() }, enabled = enabled && (reference != null || current != null),
                    modifier = Modifier.padding(end = 26.dp).size(40.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = palette.surfaceVariant, contentColor = palette.onSurface,
                        disabledContainerColor = palette.surfaceVariant)
                ) { Icon(Icons.Default.SwapVert, "Swap files", Modifier.rotate(angle)) }
            }
            FileRow("Current", current, "Choose the newer CSV", currentTint, enabled, from = -1, onCurrent)
        }
    }
}

/** [from] is the direction a swapped name arrives from: 1 for below, -1 for above. */
@Composable
private fun FileRow(role: String, file: PickedFile?, hint: String, tint: Color, enabled: Boolean, from: Int, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(enabled, onClickLabel = "Choose file", onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(tint.copy(alpha = .15f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Description, null, tint = tint)
        }
        Column(Modifier.weight(1f)) {
            Text(role, color = palette.onSurfaceVariant, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
            AnimatedContent(file, transitionSpec = {
                (slideInVertically { from * it } + fadeIn()) togetherWith (slideOutVertically { from * it } + fadeOut())
            }, label = "file") { shown ->
                Column {
                    Text(shown?.name ?: hint, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyLarge)
                    Text(shown?.size ?: if (shown == null) "Tap to browse" else "CSV file", color = palette.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        AnimatedContent(file != null, transitionSpec = {
            (scaleIn(spring(Spring.DampingRatioMediumBouncy)) + fadeIn()) togetherWith (scaleOut() + fadeOut())
        }, label = "tick") { chosen ->
            val icon: ImageVector = if (chosen) Icons.Default.Check else Icons.Default.Add
            Icon(icon, if (chosen) "Chosen" else null, tint = tint)
        }
    }
}

@Composable
private fun Progress(loading: DriftUiState.Loading, onCancel: () -> Unit) {
    Panel {
        val amount = loading.progress
        val shown by animateFloatAsState(amount ?: 0f, label = "progress")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(loading.step, fontWeight = FontWeight.Bold)
                if (amount != null) Note("${(shown * 100).roundToInt()}%")
            }
            TextButton(onClick = onCancel) { Text("Cancel", fontWeight = FontWeight.Bold) }
        }
        val bar = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
        if (amount == null) LinearProgressIndicator(bar, trackColor = palette.surfaceVariant)
        else LinearProgressIndicator(progress = { shown }, modifier = bar, trackColor = palette.surfaceVariant, drawStopIndicator = {})
    }
}
