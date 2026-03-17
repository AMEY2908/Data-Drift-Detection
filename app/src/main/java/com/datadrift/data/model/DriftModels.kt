package com.datadrift.data.model

/** One row in the drift report */
data class DriftResult(
    val feature      : String,
    val type         : String,   // "Numerical" | "Categorical"
    val ksPValue     : String,   // numeric string or "NA"
    val psi          : Double,
    val severity     : String,   // "No Drift" | "Low" | "Medium" | "High"
    val driftDetected: Boolean
)

/** Summary stats derived from the report list */
data class DriftSummary(
    val totalFeatures  : Int,
    val driftedFeatures: Int,
    val highDrift      : Int,
    val overallDrift   : Boolean
)

fun List<DriftResult>.toSummary() = DriftSummary(
    totalFeatures   = size,
    driftedFeatures = count { it.driftDetected },
    highDrift       = count { it.severity == "High" },
    overallDrift    = any  { it.driftDetected }
)
