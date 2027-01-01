package com.datadrift.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.datadrift.data.history.Profile

/** Choose, save or delete a profile. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileSheet(
    profiles: List<Profile>,
    active: Profile?,
    onUse: (Profile?) -> Unit,
    onSave: (String) -> Unit,
    onDelete: (Profile) -> Unit,
    onClose: () -> Unit
) {
    var naming by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = palette.surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Heading("Profiles")
            Note("A profile remembers thresholds and column choices for one kind of data.")
            ProfileRow("Default", "Thresholds from Settings, every column", active == null, { onUse(null); onClose() })
            profiles.forEach { profile ->
                val skipped = profile.setup.skipped.size
                ProfileRow(profile.name, "Low ${number(profile.low).dropLast(1)} · Medium ${number(profile.medium).dropLast(1)} · High ${number(profile.high).dropLast(1)}" +
                    if (skipped > 0) " · $skipped skipped" else "", active?.id == profile.id, { onUse(profile); onClose() }, { onDelete(profile) })
            }
            FilledTonalButton(onClick = { naming = true }, Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text("Save current setup as a profile", fontWeight = FontWeight.Bold)
            }
        }
    }
    if (naming) NameDialog(profiles, onSave = { naming = false; onSave(it); onClose() }, onClose = { naming = false })
}

@Composable
private fun ProfileRow(name: String, detail: String, selected: Boolean, onUse: () -> Unit, onDelete: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).selectable(selected, role = Role.RadioButton, onClick = onUse).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            RadioButton(selected, onClick = null)
            Column(Modifier.weight(1f)) {
                Text(name, fontWeight = FontWeight.Bold)
                Text(detail, color = palette.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Delete profile $name", tint = palette.onSurfaceVariant) }
    }
}

@Composable
private fun NameDialog(profiles: List<Profile>, onSave: (String) -> Unit, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val clean = name.trim()
    val taken = clean.equals("Default", ignoreCase = true) || profiles.any { it.name.equals(clean, ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("New profile") },
        text = {
            OutlinedTextField(name, { name = it.take(Profile.MAX_NAME) }, singleLine = true, label = { Text("Name") }, isError = taken,
                supportingText = { Text(if (taken) "This name is already used." else "For example, Bank data") })
        },
        confirmButton = { TextButton(onClick = { onSave(clean) }, enabled = clean.isNotEmpty() && !taken) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}
