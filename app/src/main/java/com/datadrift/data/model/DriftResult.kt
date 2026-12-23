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
    val currentExcluded: Int = 0
)
