package com.datadrift.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.datadrift.data.history.RoomHistoryRepository
import com.datadrift.data.history.SavedRun
import com.datadrift.ui.viewmodel.HistoryViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch

internal fun dateTime(millis: Long): String = DateTimeFormatter
    .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    .format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onOpen: (Long) -> Unit,
    onCompare: (Long, Long) -> Unit
) {
    val runs by viewModel.runs.collectAsState()
    var search by rememberSaveable { mutableStateOf("") }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable { mutableStateOf(listOf<Long>()) }
    var renaming by rememberSaveable { mutableStateOf<Long?>(null) }
    var clearing by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val all = runs.orEmpty()
    val shown = remember(all, search) {
        val text = search.trim()
        all.filter { run -> listOf(run.title, run.referenceName, run.currentName).any { it.contains(text, ignoreCase = true) } }
    }
    // Deleted runs must not stay selected.
    val selected = picked.filter { id -> all.any { it.id == id } }

    fun delete(run: SavedRun) = scope.launch {
        val removed = viewModel.delete(run.id) ?: return@launch
        snackbar.currentSnackbarData?.dismiss()
        val answer = snackbar.showSnackbar("Deleted ${run.title}", actionLabel = "Undo", duration = SnackbarDuration.Long)
        if (answer == SnackbarResult.ActionPerformed) viewModel.restore(removed)
    }

    Box(Modifier.fillMaxSize()) {
        Page("History", action = {
            if (all.isNotEmpty()) IconButton(onClick = { clearing = true }) { Icon(Icons.Default.DeleteSweep, "Delete all runs") }
        }) {
            if (runs != null && all.isEmpty()) item {
                Panel {
                    Heading("No saved runs yet")
                    Note("Each comparison of your own files is saved here with its scores. CSV contents are never saved.")
                }
            }
            if (all.isNotEmpty()) item {
                SearchField(search, { search = it }, "Search name or file")
                if (all.size >= 2) {
                    Spacer(Modifier.height(8.dp))
                    if (!selecting) OutlinedButton(onClick = { selecting = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Compare two runs")
                    } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = selected.size == 2, onClick = {
                            // Always read a comparison from the older run to the newer one.
                            val (older, newer) = all.filter { it.id in selected }.sortedWith(compareBy({ it.createdAt }, { it.id }))
                            selecting = false
                            picked = emptyList()
                            onCompare(older.id, newer.id)
                        }, modifier = Modifier.weight(1f)) {
                            Text(if (selected.size == 2) "Compare" else "Choose ${2 - selected.size} more")
                        }
                        TextButton(onClick = { selecting = false; picked = emptyList() }) { Text("Cancel") }
                    }
                }
            }
            if (all.isNotEmpty() && shown.isEmpty()) item { Note("No runs match this search.") }
            itemsIndexed(shown, key = { _, run -> run.id }) { place, run ->
                val isPicked = run.id in selected
                RunCard(
                    run, selecting, isPicked, Modifier.animateItem().enter(place),
                    onClick = {
                        if (!selecting) onOpen(run.id)
                        else if (isPicked) picked = selected - run.id
                        else if (selected.size < 2) picked = selected + run.id
                    },
                    onRename = { renaming = run.id },
                    onPin = { viewModel.setPinned(run.id, !run.pinned) },
                    onDelete = { delete(run) }
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = LocalBarSpace.current))
    }

    all.firstOrNull { it.id == renaming }?.let { run ->
        RenameDialog(run, onSave = { viewModel.rename(run.id, it); renaming = null }, onClose = { renaming = null })
    }
    if (clearing) AlertDialog(
        onDismissRequest = { clearing = false },
        title = { Text("Delete all runs?") },
        text = { Text("This deletes ${all.size} saved runs, including pinned ones. It cannot be undone.") },
        confirmButton = { TextButton(onClick = { viewModel.deleteAll(); clearing = false }) { Text("Delete all", color = palette.error) } },
        dismissButton = { TextButton(onClick = { clearing = false }) { Text("Cancel") } }
    )
}

@Composable
private fun RunCard(
    run: SavedRun,
    selecting: Boolean,
    picked: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    Panel(onClick, modifier, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (selecting) Checkbox(picked, onCheckedChange = null, Modifier.semantics { contentDescription = "Select ${run.title}" })
            RunRing(run)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (run.pinned) Icon(Icons.Default.PushPin, "Pinned", Modifier.padding(end = 6.dp).size(16.dp), tint = palette.primary)
                    Text(run.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
                }
                val small = MaterialTheme.typography.bodySmall
                Text("${run.referenceName} → ${run.currentName}", color = palette.onSurfaceVariant, style = small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${run.driftedFeatures} of ${run.totalFeatures} drifted", color = palette.onSurfaceVariant, style = small)
                Text(dateTime(run.createdAt), color = palette.onSurfaceVariant, style = small)
            }
            if (!selecting) Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Options for ${run.title}", tint = palette.onSurfaceVariant) }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; onRename() })
                    DropdownMenuItem(text = { Text(if (run.pinned) "Unpin" else "Pin to top") }, onClick = { menu = false; onPin() })
                    DropdownMenuItem(text = { Text("Delete", color = palette.error) }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

@Composable
internal fun RunFacts(run: SavedRun) {
    Note("${run.referenceName}  →  ${run.currentName}")
    Note(dateTime(run.createdAt))
    Metric("Drifted", "${run.driftedFeatures} / ${run.totalFeatures}")
}

@Composable
private fun RenameDialog(run: SavedRun, onSave: (String) -> Unit, onClose: () -> Unit) {
    var name by rememberSaveable(run.id) { mutableStateOf(run.name) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Rename run") },
        text = {
            OutlinedTextField(name, { name = it.take(RoomHistoryRepository.MAX_NAME) }, singleLine = true,
                label = { Text("Name") }, placeholder = { Text("Run ${run.id}") })
        },
        confirmButton = { TextButton(onClick = { onSave(name) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}
