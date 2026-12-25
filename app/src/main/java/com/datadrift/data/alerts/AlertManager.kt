package com.datadrift.data.alerts

import com.datadrift.data.model.DriftResult

data class AlertThreshold(
    val lowThreshold: Double = 0.1,
    val mediumThreshold: Double = 0.2,
    val highThreshold: Double = 0.5,
    val enableNotifications: Boolean = true,
    val notifyOnLow: Boolean = false,
    val notifyOnMedium: Boolean = true,
    val notifyOnHigh: Boolean = true
) {
    fun classify(row: DriftResult): DriftResult {
        require(lowThreshold > 0 && lowThreshold < mediumThreshold && mediumThreshold < highThreshold)
        val level = when {
            row.psi >= highThreshold -> "High"
            row.psi >= mediumThreshold -> "Medium"
            row.psi >= lowThreshold -> "Low"
            else -> "No Drift"
        }
        return row.copy(severity = level, driftDetected = level != "No Drift")
    }
}

data class DriftAlert(
    val featureName: String,
    val currentPsi: Double,
    val severity: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isNew: Boolean = true
)

class AlertManager(private var thresholds: AlertThreshold = AlertThreshold()) {

    private val _alerts = mutableListOf<DriftAlert>()

    fun updateThresholds(new: AlertThreshold) {
        thresholds = new
    }

    fun getThresholds(): AlertThreshold = thresholds

    fun checkForAlerts(results: List<DriftResult>): List<DriftAlert> {
        _alerts.clear()

        results.forEach { result ->
            if (!result.driftDetected) return@forEach

            val shouldAlert = when (result.severity) {
                "Low"    -> thresholds.notifyOnLow
                "Medium" -> thresholds.notifyOnMedium
                "High"   -> thresholds.notifyOnHigh
                else     -> false
            }

            if (shouldAlert && thresholds.enableNotifications) {
                val alert = DriftAlert(
                    featureName = result.feature,
                    currentPsi = result.psi,
                    severity = result.severity,
                    message = generateAlertMessage(result)
                )
                _alerts.add(alert)
            }
        }
        return _alerts.toList()
    }

    fun getAlerts(): List<DriftAlert> = _alerts.toList()

    fun clearAlerts() {
        _alerts.clear()
    }

    private fun generateAlertMessage(result: DriftResult): String {
        return when (result.severity) {
            "Low" -> "Low drift in '${result.feature}' (PSI: ${String.format("%.4f", result.psi)}). Monitor closely."
            "Medium" -> "Moderate drift detected in '${result.feature}'. Investigation recommended."
            "High" -> "CRITICAL: Severe drift in '${result.feature}'! Model retraining advised."
            else -> "Drift check: '${result.feature}' status: ${result.severity}"
        }
    }
}
