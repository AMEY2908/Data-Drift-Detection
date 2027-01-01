package com.datadrift.data.model

import kotlin.math.roundToInt

/** One row in the drift report */
data class DriftResult(
    val feature      : String,
    val type         : String,   // "Numerical" | "Categorical"
    val ksPValue     : String,   // numeric string or "NA"
    val psi          : Double,
    val severity     : String,   // "No Drift" | "Low" | "Medium" | "High" | "Not compared"
    val driftDetected: Boolean,
    val referenceExcluded: Int = 0,
    val currentExcluded: Int = 0,
    val wasserstein: Double? = null,
    val jsBits: Double? = null,
    val referenceCount: Int = 0,
    val currentCount: Int = 0,
    /** Percentiles of a numerical column. */
    val comparison: List<ComparisonPoint> = emptyList(),
    /** False when random row shuffles often produce a PSI this large. */
    val shiftSupported: Boolean = true,
    /** PSI of the usable and excluded shares. Tracks changes in missing or invalid values. */
    val missingPsi: Double = 0.0,
    val missingSupported: Boolean = false,
    /** Why the values could not be compared, or null when they were. */
    val issue: String? = null,
    /** Chart data for a numerical column. */
    val distribution: Distribution? = null,
    /** Category shares, largest change first. */
    val categories: List<ShareBin> = emptyList(),
    /** What each range or category adds to [psi]. */
    val psiBins: List<ShareBin> = emptyList()
) {
    /** Largest change that chance does not explain. Drives severity. */
    val driftScore: Double
        get() = maxOf(if (shiftSupported) psi else 0.0, if (missingSupported) missingPsi else 0.0)

    /** True when missing or invalid values, rather than shifted values, set the severity. */
    val missingDrives: Boolean
        get() = missingSupported && missingPsi >= (if (shiftSupported) psi else 0.0)

    /** Share of all rows whose value is blank or invalid. */
    val referenceMissing: Double get() = missingShare(referenceExcluded, referenceCount)
    val currentMissing: Double get() = missingShare(currentExcluded, currentCount)

    private fun missingShare(excluded: Int, usable: Int) = if (excluded == 0) 0.0 else excluded.toDouble() / (excluded + usable)

    /** One sentence that explains the severity. */
    val reason: String
        get() {
            fun percent(share: Double) = "${(100 * share).roundToInt()}%"
            return when {
                driftDetected && missingDrives -> {
                    "$severity because missing or invalid values went from ${percent(referenceMissing)} to ${percent(currentMissing)}."
                }
                driftDetected -> "$severity because the values shifted more than chance explains."
                issue != null -> issue
                psi > 0.0 && !shiftSupported -> "Any change is within what chance alone can produce at this sample size."
                else -> "The change is below your Low threshold."
            }
        }

    val lowConfidence: Boolean get() = minOf(referenceCount, currentCount) < MIN_CONFIDENT_ROWS

    fun graded(low: Double, medium: Double, high: Double): DriftResult {
        val level = when {
            driftScore >= high -> "High"
            driftScore >= medium -> "Medium"
            driftScore >= low -> "Low"
            issue != null -> "Not compared"
            else -> "No Drift"
        }
        return copy(severity = level, driftDetected = driftScore >= low)
    }

    companion object {
        const val MIN_CONFIDENT_ROWS = 100
    }
}

data class ComparisonPoint(val label: String, val reference: Double, val current: Double)
