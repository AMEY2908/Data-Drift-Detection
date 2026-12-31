package com.datadrift.data.model

/** Counts shown at the top of a report */
data class DriftSummary(
    val totalFeatures  : Int,
    val driftedFeatures: Int,
    val highDrift      : Int
)

fun List<DriftResult>.toSummary() = DriftSummary(
    totalFeatures   = size,
    driftedFeatures = count { it.driftDetected },
    highDrift       = count { it.severity == "High" }
)
