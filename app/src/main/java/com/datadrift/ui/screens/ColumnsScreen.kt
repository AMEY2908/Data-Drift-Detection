package com.datadrift.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.datadrift.data.engine.ColumnInfo
import com.datadrift.data.engine.ColumnSetup
import com.datadrift.data.engine.ColumnType
import com.datadrift.ui.viewmodel.ColumnsState
import com.datadrift.ui.viewmodel.DriftViewModel

/** Lets the user leave columns out and correct a detected type before comparing. */
@Composable
fun ColumnsScreen(viewModel: DriftViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { viewModel.loadColumns(context) }
    val state by viewModel.columns.collectAsState()
    val setup by viewModel.setup.collectAsState()
    val profile by viewModel.profile.collectAsState()
    Page("Columns", onBack) {
        when (val now = state) {
            ColumnsState.Loading -> item {
                Panel {
                    Text("Reading columns", fontWeight = FontWeight.Bold)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            is ColumnsState.Error -> item { Panel { Heading("Could not read the files"); Note(now.message) } }
            is ColumnsState.Ready -> {
                val columns = now.columns
                item {
                    Panel {
                        val used = columns.count { it.name !in setup.skipped }
                        Heading("$used of ${columns.size} columns included")
                        Note(profile?.let { "Changes are saved in the profile “${it.name}”." }
                            ?: "Changes last until you close the app. Save a profile on the Compare tab to keep them.")
                        val single = columns.filter { !it.inBoth && it.name !in setup.skipped }
                        val ids = columns.filter { it.inBoth && it.looksLikeId && it.name !in setup.skipped }
                        fun skip(names: List<ColumnInfo>) = viewModel.changeSetup(setup.copy(skipped = setup.skipped + names.map { it.name }))
                        if (single.isNotEmpty()) FilledTonalButton(onClick = { skip(single) }, Modifier.fillMaxWidth()) {
                            Text("Skip ${single.size} missing from one file")
                        }
                        if (ids.isNotEmpty()) FilledTonalButton(onClick = { skip(ids) }, Modifier.fillMaxWidth()) {
                            Text(if (ids.size == 1) "Skip 1 likely ID column" else "Skip ${ids.size} likely ID columns")
                        }
                        if (setup != ColumnSetup()) TextButton(onClick = { viewModel.changeSetup(ColumnSetup()) }) { Text("Reset all") }
                    }
                }
                items(columns, key = { it.name }) { column -> ColumnCard(column, setup, viewModel::changeSetup) }
            }
        }
    }
}

@Composable
private fun ColumnCard(column: ColumnInfo, setup: ColumnSetup, onChange: (ColumnSetup) -> Unit) {
    val used = column.name !in setup.skipped
    fun toggle() = onChange(setup.copy(skipped = if (used) setup.skipped + column.name else setup.skipped - column.name))
    Panel(::toggle, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Checkbox(used, onCheckedChange = null, Modifier.semantics { contentDescription = "Include ${column.name}" })
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(column.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (used) palette.onSurface else palette.onSurfaceVariant)
                val small = MaterialTheme.typography.bodySmall
                Text(if (column.examples.isEmpty()) "No values" else column.examples.joinToString(" · "), maxLines = 1,
                    overflow = TextOverflow.Ellipsis, color = palette.onSurfaceVariant, style = small)
                val warning = when {
                    !column.inCurrent -> "Only in Reference"
                    !column.inReference -> "Only in Current"
                    column.looksLikeId -> "Looks like an ID"
                    else -> null
                }
                if (warning != null) Text(warning, color = tone("Medium"), fontWeight = FontWeight.Bold, style = small)
            }
            if (used && column.inBoth) TypeMenu(column, setup, onChange)
        }
    }
}

@Composable
private fun TypeMenu(column: ColumnInfo, setup: ColumnSetup, onChange: (ColumnSetup) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val chosen = setup.types[column.name]
    Box {
        TextButton(onClick = { open = true }, contentPadding = PaddingValues(start = 10.dp, end = 4.dp),
            modifier = Modifier.semantics { contentDescription = "Type of ${column.name}" }) {
            Text((chosen ?: column.detected)?.label ?: "Auto", fontWeight = if (chosen == null) FontWeight.SemiBold else FontWeight.ExtraBold)
            Icon(Icons.Default.ArrowDropDown, null)
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Auto" + (column.detected?.let { " (${it.label})" } ?: "")) },
                onClick = { open = false; onChange(setup.copy(types = setup.types - column.name)) })
            ColumnType.entries.forEach { type ->
                DropdownMenuItem(text = { Text(type.label) },
                    onClick = { open = false; onChange(setup.copy(types = setup.types + (column.name to type))) })
            }
        }
    }
}
