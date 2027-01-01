package com.datadrift.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.datadrift.data.engine.headline
import com.datadrift.ui.theme.DisplayFont
import androidx.compose.ui.graphics.*
import com.datadrift.ui.viewmodel.*


@Composable fun DetailScreen(viewModel:DriftViewModel,featureIndex:Int,onBack:()->Unit) {
    val state=report(viewModel,onBack) ?: return
    val r=state.results.getOrNull(featureIndex) ?: return
    Page("Feature details",onBack) {
        item {
            Panel {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text(r.feature,Modifier.weight(1f,fill=false).travels("name-$featureIndex"),fontFamily=DisplayFont,
                        fontWeight=FontWeight.Bold,fontSize=26.sp,lineHeight=30.sp)
                    Badge(r.severity,Modifier.travels("badge-$featureIndex"))
                }
                Text(r.headline(),fontWeight=FontWeight.SemiBold)
                Note(r.reason)
                Row(Modifier.padding(vertical=4.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Tile("PSI",if(r.issue==null) brief(r.psi) else "—")
                    r.wasserstein?.let { Tile("W₁ distance",brief(it)) }
                    if(r.wasserstein!=null) Tile("KS p-value",r.ksPValue.toDoubleOrNull()?.let {brief(it)} ?: "—")
                    r.jsBits?.let { Tile("JS bits",brief(it)) }
                }
                if(r.issue!=null && r.driftDetected) Note(r.issue)
                if(r.wasserstein!=null) Note("W₁ measures distribution shift in the original units. Ties can affect the KS p-value.")
                if(r.jsBits!=null) Note("JS is 0 for identical proportions and 1 when the files share no categories.")
                if(r.missingDrives && r.driftDetected && r.issue==null && !r.shiftSupported)
                    Note("The PSI above covers valid values only. Chance alone could produce it, so it does not count toward the rating.")
                Note("Investigate sampling and data quality before changing your model.")
            }
        }
        if(!state.isSample) item {
            val points by remember(state,r.feature) { viewModel.trend(state,r.feature) }.collectAsState(initial=emptyList())
            Panel { Trend(points) }
        }
        r.distribution?.let { data ->
            item { HistogramChart(data) }
            item { CumulativeChart(data) }
            item { BoxChart(data) }
        }
        if(r.categories.isNotEmpty()) item { CategoryChart(r.categories) }
        if(r.psi>0.0) item { PsiBreakdown(r.psiBins,numeric=r.wasserstein!=null) }
        if(r.comparison.isNotEmpty()) item {
            Panel {
                Heading("Percentiles")
                Note("Nearest rank, from P10 to P90")
                r.comparison.forEach { p ->
                    HorizontalDivider()
                    Heading(p.label)
                    Metric("Reference",number(p.reference))
                    Metric("Current",number(p.current))
                }
            }
        }
        item {
            Panel {
                Heading("Data quality")
                Metric("Reference valid",r.referenceCount.toString())
                Metric("Current valid",r.currentCount.toString())
                Metric("Excluded (reference)",r.referenceExcluded.toString())
                Metric("Excluded (current)",r.currentExcluded.toString())
                if(r.referenceExcluded+r.currentExcluded>0) {
                    Metric("Missing-value PSI",number(r.missingPsi))
                    Note(if(r.missingSupported) "The share of missing or invalid values changed more than chance explains."
                        else "The share of missing or invalid values shows no supported change.")
                }
                if(r.lowConfidence) Note("Low confidence. With fewer than 100 values, only large changes can be detected.")
                state.enhancedResults.getOrNull(featureIndex)?.qualityIssues?.forEach { Note(it.message) }
            }
        }
    }
}
