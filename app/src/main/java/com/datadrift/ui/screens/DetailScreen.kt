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
                Metric("PSI",number(r.psi))
                if(r.wasserstein!=null) {
                    Metric("Wasserstein W₁",number(r.wasserstein))
                    Metric("KS p-value",r.ksPValue.toDoubleOrNull()?.let {number(it)} ?: "—")
                    Note("W₁ measures distribution shift in the original units. Ties can affect the KS p-value.")
                } else {
                    Metric("Jensen–Shannon",number(r.jsBits ?: 0.0)+" bits")
                    Note("Zero means identical proportions. One bit means the groups share no categories.")
                }
                Note("PSI determines severity. Investigate sampling and data quality before changing your model.")
            }
        }
        item {
            Panel {
                val numeric=r.wasserstein!=null
                Heading(if(numeric) "Percentiles" else "Largest changes")
                Note(if(numeric) "Nearest rank, from P10 to P90" else "Share of valid values · up to five categories")
                r.comparison.forEach { p ->
                    HorizontalDivider()
                    Heading(p.label)
                    fun fmt(n:Double)=if(numeric) number(n) else number(100*n)+"%"
                    Metric("Reference",fmt(p.reference),palette.primary)
                    Metric("Current",fmt(p.current),palette.secondary)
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
                if(minOf(r.referenceCount,r.currentCount)<30) Note("Small sample. Treat the scores as exploratory.")
                state.enhancedResults.getOrNull(featureIndex)?.qualityIssues?.forEach { Note(it.message) }
            }
        }
    }
}
