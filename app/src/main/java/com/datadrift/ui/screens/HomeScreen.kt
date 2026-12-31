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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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

    val ref = selectedName(referenceUri)
    val cur = selectedName(currentUri)
    Page("DataDrift",action={
        Note("v"+BuildConfig.VERSION_NAME)
        IconButton(enabled=!isLoading,onClick=onNavigateToSettings) { Icon(Icons.Default.Settings,"Settings") }
    }) {
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF102340),Color(0xFF21345A)))).padding(20.dp)) {
                Text("Compare datasets",fontSize=25.sp,lineHeight=32.sp,fontWeight=FontWeight.Bold,color=Color.White)
                Text("Find shifts in numerical and categorical data.",color=Color(0xFFCFDCF3),style=MaterialTheme.typography.bodyMedium)
                Waves(Modifier.fillMaxWidth().height(76.dp).padding(vertical=6.dp))
                Row(verticalAlignment=Alignment.CenterVertically) {
                    FileKey("Reference",Color(0xFF5AA2F0),Color(0xFFCFDCF3))
                    Spacer(Modifier.weight(1f))
                    FileKey("Current",Color(0xFFE56AAE),Color(0xFFCFDCF3))
                }
            }
        }
        item {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("CSV files",Modifier.weight(1f),fontWeight=FontWeight.Bold)
                TextButton(enabled=!isLoading,onClick={viewModel.runSample(context)}) {
                    Icon(Icons.Default.PlayArrow,null)
                    Text("Run sample")
                }
            }
            FileCard("Reference",ref,"Choose baseline CSV",referenceTint,!isLoading) { refPicker.launch("*/*") }
            Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                TextButton(enabled=!isLoading && (ref!=null || cur!=null),onClick=viewModel::swapFiles) {
                    Icon(Icons.Default.SwapVert,null)
                    Text("Swap files")
                }
            }
            FileCard("Current",cur,"Choose recent CSV",currentTint,!isLoading) { curPicker.launch("*/*") }
        }
        item {
            val error = uiState as? DriftUiState.Error
            if(error!=null) {
                Text(error.message,Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(palette.errorContainer).padding(14.dp),color=palette.onErrorContainer)
                Spacer(Modifier.height(12.dp))
            }
            Button(enabled=ref!=null && cur!=null && !isLoading,onClick={ viewModel.runDetection(context) },
                modifier=Modifier.fillMaxWidth().heightIn(min=56.dp),shape=RoundedCornerShape(16.dp)) {
                Text(if(isLoading) "Analyzing…" else "Detect data drift")
            }
            if(isLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            Note("Use two UTF-8 CSVs with matching column names. Your files stay on this device.")
        }
    }
}

@Composable private fun FileCard(title:String,name:String?,hint:String,tint:Color,enabled:Boolean,pick:()->Unit) {
    Panel(if(enabled) pick else null) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Default.Description,null,Modifier.clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha=.12f)).padding(10.dp),tint=tint)
            Column(Modifier.weight(1f)) {
                Heading(title)
                Note(name ?: hint)
            }
            Icon(if(name==null) Icons.Default.Add else Icons.Default.CheckCircle,null,tint=tint)
        }
    }
}
