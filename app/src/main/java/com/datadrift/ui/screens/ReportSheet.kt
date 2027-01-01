package com.datadrift.ui.screens

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.datadrift.data.engine.headline
import com.datadrift.data.report.Report
import com.datadrift.data.report.ReportFiles
import com.datadrift.data.report.ReportFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun plainText(report: Report) = buildString {
    appendLine("DataDrift ${report.appVersion}" + if (report.isSample) " • Sample" else "")
    appendLine("${report.referenceName} → ${report.currentName}")
    appendLine("${report.drifted} of ${report.results.size} columns drifted")
    report.results.filter { it.driftDetected }.forEach { appendLine("• ${levelName(it.severity)}: ${it.headline()}") }
}

/** Share or save the open result as PDF, CSV or text. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReportSheet(report: Report, onMessage: (String) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val files = remember { ReportFiles(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    fun work(failure: String, task: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                task()
                onClose()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onMessage(failure)
                onClose()
            }
        }
    }
    fun save(format: ReportFormat, target: Uri?) {
        if (target != null) work("The report could not be saved.") {
            withContext(Dispatchers.IO) { files.save(report, format, target) }
            onMessage("${format.label} saved.")
        }
    }
    fun send(intent: Intent) = context.startActivity(Intent.createChooser(intent, "Share report"))
    fun share(format: ReportFormat) = work("The report could not be shared.") {
        val uri = withContext(Dispatchers.IO) { files.forSharing(report, format) }
        send(shareIntent(context, uri, format))
    }

    val savers = ReportFormat.entries.associateWith { format ->
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(format.mime)) { save(format, it) }
    }
    ModalBottomSheet(onDismissRequest = onClose, containerColor = palette.surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Heading("Share or save")
            Note("Reports contain file names, column names, category names and summary numbers. Check them before sharing.")
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            ReportFormat.entries.forEach { format ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(format.label, fontWeight = FontWeight.Bold)
                        Text(if (format == ReportFormat.PDF) "Summary, table and charts" else "One row per column", color = palette.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(enabled = !busy, onClick = {
                        try {
                            savers.getValue(format).launch(ReportFiles.fileName(report, format))
                        } catch (_: ActivityNotFoundException) {
                            onMessage("This phone has no app for saving files.")
                        }
                    }) { Text("Save") }
                    FilledTonalButton(enabled = !busy, onClick = { share(format) }) { Text("Share") }
                }
            }
            TextButton(enabled = !busy, onClick = {
                send(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, plainText(report)))
                onClose()
            }) { Text("Share as text") }
        }
    }
}

private fun shareIntent(context: Context, uri: Uri, format: ReportFormat) = Intent(Intent.ACTION_SEND).apply {
    type = format.mime
    putExtra(Intent.EXTRA_STREAM, uri)
    // The clip carries the read permission to the app that the user picks.
    clipData = ClipData.newUri(context.contentResolver, format.label, uri)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
