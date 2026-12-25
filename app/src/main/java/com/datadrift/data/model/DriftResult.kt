package com.datadrift.data.model

/** One row in the drift report */
data class DriftResult(
    val feature      : String,
    val type         : String,   // "Numerical" | "Categorical"
    val ksPValue     : String,   // numeric string or "NA"
    val psi          : Double,
    val severity     : String,   // "No Drift" | "Low" | "Medium" | "High"
    val driftDetected: Boolean,
    val referenceExcluded: Int = 0,
    val currentExcluded: Int = 0,
    val wasserstein: Double? = null,
    val jsBits: Double? = null,
    val referenceCount: Int = 0,
    val currentCount: Int = 0,
    val comparison: List<ComparisonPoint> = emptyList()
)

data class ComparisonPoint(val label: String, val reference: Double, val current: Double)
