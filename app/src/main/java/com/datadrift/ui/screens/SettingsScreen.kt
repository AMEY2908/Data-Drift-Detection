package com.datadrift.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp
import com.datadrift.ui.viewmodel.*
import com.datadrift.ui.theme.LocalAppearance


import com.datadrift.data.alerts.AlertThreshold
import kotlin.math.roundToInt

@Composable fun SettingsScreen(currentThresholds:AlertThreshold,onThresholdsChanged:(AlertThreshold)->Unit,onBack:()->Unit) {
    val appearance=LocalAppearance.current
    val saveDraft = androidx.compose.runtime.saveable.listSaver<AlertThreshold,Any>(
        save = { listOf(it.lowThreshold,it.mediumThreshold,it.highThreshold,it.enableNotifications,
            it.notifyOnLow,it.notifyOnMedium,it.notifyOnHigh) },
        restore = { AlertThreshold(it[0] as Double,it[1] as Double,it[2] as Double,it[3] as Boolean,
            it[4] as Boolean,it[5] as Boolean,it[6] as Boolean) }
    )
    var draft by rememberSaveable(stateSaver=saveDraft) { mutableStateOf(currentThresholds) }
    Page("Settings",onBack) {
        item {
            Panel {
                Heading("Appearance")
                listOf("System","Light","Dark").forEach { mode ->
                    Row(Modifier.fillMaxWidth().clickable { appearance.select(mode) }.heightIn(min=48.dp),
                        verticalAlignment=Alignment.CenterVertically) {
                        RadioButton(appearance.mode==mode,onClick=null)
                        Spacer(Modifier.width(12.dp))
                        Text(mode)
                    }
                }
            }
        }
        item {
            Panel {
                Heading("PSI thresholds")
                Note("Saved thresholds apply to future comparisons. Keep Low below Medium and Medium below High.")
                Limit("Low",draft.lowThreshold) { draft=draft.copy(lowThreshold=it) }
                Limit("Medium",draft.mediumThreshold) { draft=draft.copy(mediumThreshold=it) }
                Limit("High",draft.highThreshold) { draft=draft.copy(highThreshold=it) }
            }
        }
        item {
            Panel {
                Heading("In-app alerts")
                Toggle("Show alerts",draft.enableNotifications) { draft=draft.copy(enableNotifications=it) }
                if(draft.enableNotifications) {
                    Toggle("Low",draft.notifyOnLow) { draft=draft.copy(notifyOnLow=it) }
                    Toggle("Medium",draft.notifyOnMedium) { draft=draft.copy(notifyOnMedium=it) }
                    Toggle("High",draft.notifyOnHigh) { draft=draft.copy(notifyOnHigh=it) }
                }
            }
        }
        item {
            val valid=draft.lowThreshold<draft.mediumThreshold && draft.mediumThreshold<draft.highThreshold
            if(!valid) Text("Each threshold must be higher than the previous one.",color=palette.error)
            Button(onClick={ onThresholdsChanged(draft); onBack() },enabled=valid,modifier=Modifier.fillMaxWidth()) { Text("Save analysis settings") }
            TextButton(onClick={draft=AlertThreshold()}) { Text("Restore default thresholds and alerts") }
        }
    }
}
@Composable private fun Limit(label:String,x:Double,change:(Double)->Unit) {
    Metric(label,number(x))
    Slider(value=(x*100).toFloat(),onValueChange={change(it.roundToInt()/100.0)},valueRange=1f..100f,steps=98)
}
@Composable private fun Toggle(label:String,value:Boolean,change:(Boolean)->Unit) {
    Row(verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f))
        Switch(value,change)
    }
}
