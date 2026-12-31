package com.datadrift.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.*
import com.datadrift.ui.viewmodel.*


@Composable fun DetailScreen(viewModel:DriftViewModel,featureIndex:Int,onBack:()->Unit) {
    val state=report(viewModel,onBack) ?: return
    val r=state.results.getOrNull(featureIndex) ?: return
    Page("Feature details",onBack) {
        item {
            Panel {
                Heading(r.feature)
                Metric(r.type,r.severity,tone(r.severity))
                Text(r.reason)
                Metric("PSI",r.score())
                if(r.issue!=null && r.driftDetected) Note(r.issue)
                if(r.wasserstein!=null) {
                    Metric("Wasserstein W₁",number(r.wasserstein))
                    Metric("KS p-value",r.ksPValue.toDoubleOrNull()?.let {number(it)} ?: "—")
                    Note("W₁ measures distribution shift in the original units. Ties can affect the KS p-value.")
                } else if(r.jsBits!=null) {
                    Metric("Jensen–Shannon",number(r.jsBits)+" bits")
                    Note("Zero means identical proportions. One bit means the groups share no categories.")
                }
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
