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
import androidx.compose.ui.unit.dp
import com.datadrift.ui.viewmodel.*


@Composable private fun Track(label:String,value:String,fraction:Float,c:Color) {
    Metric(label,value)
    Box(Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(6.dp)).background(palette.surfaceVariant)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f,1f)).background(c))
    }
}
@Composable fun ChartsScreen(viewModel:DriftViewModel,onBack:()->Unit) {
    val state=report(viewModel,onBack) ?: return
    val rows=state.results
    val previous=state.history.dropLast(1).lastOrNull()
    Page("Analytics",onBack) {
        item {
            Panel {
                Heading("Severity mix")
                val levels=listOf("High","Medium","Low","No Drift")
                val shades=levels.map { tone(it) }
                val counts=levels.map { level -> rows.count { it.severity == level } }
                Box(Modifier.align(Alignment.CenterHorizontally).size(150.dp),contentAlignment=Alignment.Center) {
                    Canvas(Modifier.fillMaxSize().padding(12.dp)) {
                        var start=-90f
                        counts.forEachIndexed { i,count ->
                            val angle=360f*count/rows.size
                            if(count>0) drawArc(shades[i],start,angle,false,
                                style=androidx.compose.ui.graphics.drawscope.Stroke(16.dp.toPx()))
                            start+=angle
                        }
                    }
                    Column(horizontalAlignment=Alignment.CenterHorizontally) {
                        Heading("${state.summary.driftedFeatures} / ${rows.size}")
                        Note("Drifted")
                    }
                }
                levels.forEach { level ->
                    val count=rows.count{it.severity==level}
                    Track(level,"$count / ${rows.size}",count.toFloat()/rows.size,tone(level))
                }
            }
        }
        item {
            Panel {
                Heading("PSI by feature")
                Note("Top 10 · bars scaled to the highest score")
                val max=rows.maxOf {it.psi}.coerceAtLeast(1e-12)
                rows.take(10).forEach { r ->
                    Track(r.feature,number(r.psi),(r.psi/max).toFloat(),tone(r.severity))
                    previous?.psiByFeature?.get(r.feature)?.let { Note("Change since last run  "+number(r.psi-it)) }
                }
            }
        }
        if(!state.isSample) item {
            Panel {
                Heading("Drift over time")
                Note("Share of features flagged in the last 10 uploads. Compare runs with similar inputs.")
                val recent=state.history.takeLast(10)
                if(recent.size>=2) {
                    val ink=palette.primary
                    val grid=palette.outlineVariant
                    Canvas(Modifier.fillMaxWidth().height(108.dp).padding(6.dp)) {
                        for(i in 0..2) drawLine(grid,Offset(0f,size.height*i/2),Offset(size.width,size.height*i/2))
                        val points=recent.mapIndexed { i,point ->
                            val rate=point.summaryData.driftedFeatures.toFloat()/point.summaryData.totalFeatures
                            Offset(size.width*i/(recent.size-1),size.height*(1f-rate))
                        }
                        points.zipWithNext().forEach { (a,b) -> drawLine(ink,a,b,2.dp.toPx()) }
                        points.forEach { drawCircle(ink,4.dp.toPx(),it) }
                    }
                }
                recent.forEach {
                    val f=it.summaryData.driftedFeatures.toFloat()/it.summaryData.totalFeatures
                    Track(it.label,"${kotlin.math.round(100*f).toInt()}%",f,palette.primary)
                }
            }
        }
    }
}
