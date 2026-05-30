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

/**
 * One point on the drift trend chart.
 * [label] is the run label (e.g. "Run 1").
 * [driftedShare] is the fraction of features that drifted in that run (0–1).
 */
data class DriftTrendPoint(
    val label       : String,
    val driftedShare: Float
)

/**
 * A feature ranked by current PSI severity.
 * [deltaPsi] is the change from the previous analysis run:
 *   positive = drift got worse, negative = improved, 0.0 = no history yet.
 */
data class TopDriftingFeature(
    val feature : String,
    val psi     : Double,
    val deltaPsi: Double
)

fun List<DriftResult>.toSummary() = DriftSummary(
    totalFeatures   = size,
    driftedFeatures = count { it.driftDetected },
    highDrift       = count { it.severity == "High" },
    overallDrift    = any  { it.driftDetected }
)


fun historicalTrend(history: List<HistoricalDriftPoint>): List<DriftTrendPoint> =
    history.map { point ->
        val share = if (point.summaryData.totalFeatures > 0)
            point.summaryData.driftedFeatures.toFloat() / point.summaryData.totalFeatures
        else 0f
        DriftTrendPoint(
            label        = point.label,
            driftedShare = share.coerceIn(0f, 1f)
        )
    }


fun List<DriftResult>.toTopDriftingFeatures(
    limit              : Int = 5,
    previousPsiByFeature: Map<String, Double> = emptyMap()
): List<TopDriftingFeature> =
    sortedByDescending { it.psi }
        .take(limit)
        .map { result ->
            val prevPsi   = previousPsiByFeature[result.feature]
            val deltaPsi  = if (prevPsi != null) result.psi - prevPsi else 0.0
            TopDriftingFeature(
                feature  = result.feature,
                psi      = result.psi,
                deltaPsi = deltaPsi
            )
        }

// Placeholder kept for callers that may reference this type by name.
// HistoricalDriftPoint lives in DriftViewModel; we reference it here via
// the typealias below so DriftModels stays free of ViewModel imports.
typealias HistoricalDriftPoint = com.datadrift.ui.viewmodel.HistoricalDriftPoint
