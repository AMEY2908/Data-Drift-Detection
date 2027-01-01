package com.datadrift.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datadrift.ui.theme.DisplayFont
import com.datadrift.ui.viewmodel.*


@Composable private fun Track(label:String,value:String,fraction:Float,c:Color) {
    Metric(label,value)
    Box(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(6.dp)).background(palette.surfaceVariant)) {
        val shown=reveal()
        Canvas(Modifier.fillMaxSize()) { drawRect(c,size=size.copy(width=size.width*fraction.coerceIn(0f,1f)*shown.value)) }
    }
}
@Composable fun ChartsScreen(viewModel:DriftViewModel,onBack:()->Unit) {
    val state=report(viewModel,onBack) ?: return
    val rows=state.results
    Page("Analytics",onBack) {
        item {
            Panel {
                Heading("Severity mix")
                Ring(levels.map { level -> rows.count { it.severity==level } to fill(level) },150.dp,16.dp,Modifier.align(Alignment.CenterHorizontally)) {
                    CountUp(state.summary.driftedFeatures,TextStyle(fontFamily=DisplayFont,fontWeight=FontWeight.Bold,fontSize=36.sp),palette.onSurface)
                    Note("of ${rows.size} drifted")
                }
                levels.forEach { level ->
                    val count=rows.count{it.severity==level}
                    if(count>0) Track(levelName(level),"$count / ${rows.size}",count.toFloat()/rows.size,fill(level))
                }
            }
        }
        item {
            Panel {
                Heading("Drift score by feature")
                Note("Top 10 · the larger PSI, from values or from missing data, after removing changes that chance explains")
                val ranked=rows.filter { it.driftScore>0 }.sortedByDescending { it.driftScore }.take(10)
                if(ranked.isEmpty()) Note("No feature changed more than chance explains.")
                val max=(ranked.firstOrNull()?.driftScore ?: 0.0).coerceAtLeast(1e-12)
                ranked.forEach { r ->
                    Track(r.feature,number(r.driftScore),(r.driftScore/max).toFloat(),fill(r.severity))
                    if(r.missingDrives) Note("From missing or invalid values")
                    val change=state.previousScores[r.feature]?.let { r.driftScore-it } ?: 0.0
                    if(kotlin.math.abs(change)>=0.0005) Note("Change since last run  "+(if(change>0) "+" else "")+number(change))
                }
            }
        }
        if(state.recentRuns.isNotEmpty()) item {
            Panel {
                Heading("Drift over time")
                Note("Share of features flagged in up to 10 saved runs with the same columns.")
                val recent=state.recentRuns
                if(recent.size>=2) {
                    val ink=palette.primary
                    val grid=palette.outlineVariant
                    Canvas(Modifier.fillMaxWidth().height(108.dp).padding(6.dp)) {
                        for(i in 0..2) drawLine(grid,Offset(0f,size.height*i/2),Offset(size.width,size.height*i/2))
                        val points=recent.mapIndexed { i,point ->
                            val rate=point.driftedFeatures.toFloat()/point.totalFeatures
                            Offset(size.width*i/(recent.size-1),size.height*(1f-rate))
                        }
                        points.zipWithNext().forEach { (a,b) -> drawLine(ink,a,b,2.dp.toPx()) }
                        points.forEach { drawCircle(ink,4.dp.toPx(),it) }
                    }
                }
                recent.forEach {
                    val f=it.driftedFeatures.toFloat()/it.totalFeatures
                    Track(it.title,"${kotlin.math.round(100*f).toInt()}%",f,palette.primary)
                }
            }
        }
    }
}
