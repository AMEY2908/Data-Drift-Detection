package com.datadrift.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.datadrift.data.alerts.AlertManager
import com.datadrift.data.alerts.AlertThreshold
import com.datadrift.data.alerts.DriftAlert
import com.datadrift.data.analysis.DataQualityIssue
import com.datadrift.data.analysis.FeatureStatistics
import com.datadrift.data.analysis.StatisticsCalculator
import com.datadrift.data.engine.detectDrift
import com.datadrift.data.model.DriftResult
import com.datadrift.data.model.DriftSummary
import com.datadrift.data.model.toSummary
import com.datadrift.data.util.parseCsv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// ──────────────────────────────────────────────────────────────────────────────
// Data Models
// ──────────────────────────────────────────────────────────────────────────────

/** Time-series snapshot of drift analysis */
data class HistoricalDriftPoint(
    val timestamp: Long,
    val psiByFeature: Map<String, Double>,
    val summaryData: DriftSummary,
    val label: String = "",
    val alerts: List<DriftAlert> = emptyList()
)

/** Enhanced drift result with statistics and quality info */
data class EnhancedDriftResult(
    val result: DriftResult,
    val statistics: FeatureStatistics? = null,
    val qualityIssues: List<DataQualityIssue> = emptyList()
)

/** UI State for comprehensive drift analysis */
sealed class DriftUiState {
    object Idle      : DriftUiState()
    object Loading   : DriftUiState()
    data class Success(
        val results : List<DriftResult>,
        val enhancedResults: List<EnhancedDriftResult> = emptyList(),
        val summary : DriftSummary,
        val history : List<HistoricalDriftPoint> = emptyList(),
        val alerts: List<DriftAlert> = emptyList(),
        val statistics: List<FeatureStatistics> = emptyList()
    )                : DriftUiState()
    data class Error(val message: String) : DriftUiState()
}

// ──────────────────────────────────────────────────────────────────────────────
// Main ViewModel - Complete Feature Integration
// ──────────────────────────────────────────────────────────────────────────────

class DriftViewModel : ViewModel() {

    // ── File URIs ────────────────────────────────────────────────────────────
    private val _referenceUri = MutableStateFlow<Uri?>(null)
    private val _currentUri   = MutableStateFlow<Uri?>(null)

    // ── UI State ─────────────────────────────────────────────────────────────
    private val _uiState      = MutableStateFlow<DriftUiState>(DriftUiState.Idle)
    private val _filterSeverity = MutableStateFlow("All")

    // ── History & Time-Series ────────────────────────────────────────────────
    private val _driftHistory = MutableStateFlow<List<HistoricalDriftPoint>>(emptyList())
    private val _maxHistorySize = 50  // Limit to prevent memory bloat

    // ── Alert Management ─────────────────────────────────────────────────────
    private val _alertManager = AlertManager()
    private val _activeAlerts = MutableStateFlow<List<DriftAlert>>(emptyList())
    private val _dismissedAlerts = MutableStateFlow<Set<String>>(emptySet())

    // ── Configuration ────────────────────────────────────────────────────────
    private val _alertThresholds = MutableStateFlow(AlertThreshold())
    private val _showDriftHistory = MutableStateFlow(false)
    private val _analysisLabel = MutableStateFlow<String>("")

    // ── Public State Flows ───────────────────────────────────────────────────

    /** Filtered results based on selected severity filter */
    val filteredResults: StateFlow<List<DriftResult>> = combine(
        _uiState, _filterSeverity
    ) { state, filter ->
        val results = (state as? DriftUiState.Success)?.results ?: emptyList()
        when (filter) {
            "All"      -> results
            "Drifted"  -> results.filter { it.driftDetected }
            "No Drift" -> results.filter { it.severity == "No Drift" }
            "Low"      -> results.filter { it.severity == "Low" }
            "Medium"   -> results.filter { it.severity == "Medium" }
            "High"     -> results.filter { it.severity == "High" }
            else       -> results
        }
    }.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    /** Non-dismissed alerts only */
    val visibleAlerts: StateFlow<List<DriftAlert>> = combine(
        _activeAlerts, _dismissedAlerts
    ) { alerts, dismissed ->
        alerts.filterNot { alert ->
            dismissed.contains("${alert.featureName}_${alert.severity}")
        }
    }.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val referenceUri   : StateFlow<Uri?>          = _referenceUri.asStateFlow()
    val currentUri     : StateFlow<Uri?>          = _currentUri.asStateFlow()
    val uiState        : StateFlow<DriftUiState>  = _uiState.asStateFlow()
    val filterSeverity : StateFlow<String>        = _filterSeverity.asStateFlow()
    val driftHistory   : StateFlow<List<HistoricalDriftPoint>> = _driftHistory.asStateFlow()
    val activeAlerts   : StateFlow<List<DriftAlert>> = _activeAlerts.asStateFlow()
    val alertThresholds: StateFlow<AlertThreshold> = _alertThresholds.asStateFlow()
    val showDriftHistory: StateFlow<Boolean> = _showDriftHistory.asStateFlow()

    // ──────────────────────────────────────────────────────────────────────────
    // File Selection Methods
    // ──────────────────────────────────────────────────────────────────────────

    fun setReferenceUri(uri: Uri?) {
        _referenceUri.value = uri
    }

    fun setCurrentUri(uri: Uri?) {
        _currentUri.value = uri
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Filtering Methods
    // ──────────────────────────────────────────────────────────────────────────

    fun setFilter(filter: String) {
        _filterSeverity.value = filter
    }

    fun setShowHistory(show: Boolean) {
        _showDriftHistory.value = show
    }

    fun dismissAlert(featureName: String, severity: String) {
        val key = "${featureName}_${severity}"
        _dismissedAlerts.value = _dismissedAlerts.value + key
    }

    fun clearDismissedAlerts() {
        _dismissedAlerts.value = emptySet()
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Alert Threshold Management
    // ──────────────────────────────────────────────────────────────────────────

    fun updateAlertThresholds(thresholds: AlertThreshold) {
        _alertThresholds.value = thresholds
        _alertManager.updateThresholds(thresholds)

        // Recalculate alerts with new thresholds
        val currentState = _uiState.value as? DriftUiState.Success
        if (currentState != null) {
            val newAlerts = _alertManager.checkForAlerts(currentState.results)
            _activeAlerts.value = newAlerts
            clearDismissedAlerts()
        }
    }

    fun getAlertThresholds(): AlertThreshold = _alertThresholds.value

    // ──────────────────────────────────────────────────────────────────────────
    // Main Drift Detection
    // ──────────────────────────────────────────────────────────────────────────

    fun runDetection(context: Context, label: String = "") {
        val refUri = _referenceUri.value ?: return
        val curUri = _currentUri.value   ?: return

        viewModelScope.launch {
            _uiState.value = DriftUiState.Loading
            try {
                val (results, summary, enhancedResults, statistics) = withContext(Dispatchers.IO) {
                    val refRows = parseCsv(context, refUri)
                    val curRows = parseCsv(context, curUri)

                    // Detect drift
                    val driftResults = detectDrift(refRows, curRows)
                    val driftSummary = driftResults.toSummary()

                    // Calculate statistics for each feature
                    val stats = driftResults.mapNotNull { result ->
                        if (result.type == "Numerical") {
                            val refNum = refRows.mapNotNull { row ->
                                row[result.feature]?.toDoubleOrNull()
                            }
                            StatisticsCalculator.calculateNumericalStats(refNum)
                                ?.copy(featureName = result.feature)
                        } else {
                            val refCat = refRows.mapNotNull { row ->
                                row[result.feature]?.takeIf { it.isNotBlank() }
                            }
                            StatisticsCalculator.calculateCategoricalStats(refCat)
                                ?.copy(featureName = result.feature)
                        }
                    }

                    // Create enhanced results with stats and quality issues
                    val enhanced = driftResults.mapIndexed { idx, result ->
                        val stat = stats.getOrNull(idx)
                        val issues = if (stat != null) {
                            StatisticsCalculator.detectQualityIssues(stat)
                        } else {
                            emptyList()
                        }
                        EnhancedDriftResult(
                            result = result,
                            statistics = stat,
                            qualityIssues = issues
                        )
                    }

                    Tuple4(driftResults, driftSummary, enhanced, stats)
                }

                // Generate alerts
                val alerts = _alertManager.checkForAlerts(results)
                _activeAlerts.value = alerts
                clearDismissedAlerts()

                // Create history point
                val finalLabel = label.ifEmpty { "Run ${_driftHistory.value.size + 1}" }
                val psiMap = results.associate { it.feature to it.psi }
                val historyPoint = HistoricalDriftPoint(
                    timestamp = System.currentTimeMillis(),
                    psiByFeature = psiMap,
                    summaryData = summary,
                    label = finalLabel,
                    alerts = alerts
                )

                // Add to history (with size limit)
                val updatedHistory = (_driftHistory.value + historyPoint).takeLast(_maxHistorySize)
                _driftHistory.value = updatedHistory

                // Update UI state
                _uiState.value = DriftUiState.Success(
                    results = results,
                    enhancedResults = enhancedResults,
                    summary = summary,
                    history = updatedHistory,
                    alerts = alerts,
                    statistics = statistics
                )

                _filterSeverity.value = "All"
            } catch (e: Exception) {
                _uiState.value = DriftUiState.Error(e.message ?: "Unknown error occurred")
            }
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // History Management
    // ──────────────────────────────────────────────────────────────────────────

    fun clearHistory() {
        _driftHistory.value = emptyList()
        _uiState.value = DriftUiState.Idle
        _activeAlerts.value = emptyList()
        clearDismissedAlerts()
    }

    fun getHistoryPoint(index: Int): HistoricalDriftPoint? {
        return _driftHistory.value.getOrNull(index)
    }

    fun getHistorySize(): Int = _driftHistory.value.size

    fun exportHistoryAsCSV(): String {
        val header = "timestamp,label,total_features,drifted_features,high_severity_count\n"
        val rows = _driftHistory.value.map { point ->
            "${point.timestamp},${point.label},${point.summaryData.totalFeatures},${point.summaryData.driftedFeatures},${point.summaryData.highDrift}"
        }
        return header + rows.joinToString("\n")
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Reset Methods
    // ──────────────────────────────────────────────────────────────────────────

    fun reset() {
        _referenceUri.value = null
        _currentUri.value   = null
        _uiState.value      = DriftUiState.Idle
        _filterSeverity.value = "All"
        _activeAlerts.value = emptyList()
        _dismissedAlerts.value = emptySet()
        _showDriftHistory.value = false
        _analysisLabel.value = ""
    }

    fun resetToIdle() {
        reset()
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Helper Methods
    // ──────────────────────────────────────────────────────────────────────────

    fun isAnalysisValid(): Boolean {
        return _referenceUri.value != null && _currentUri.value != null
    }

    fun getLastAnalysisTime(): Long? {
        return (_uiState.value as? DriftUiState.Success)?.history?.lastOrNull()?.timestamp
    }

    fun getAlertCount(): Int = _activeAlerts.value.size

    fun getVisibleAlertCount(): Int = visibleAlerts.value.size

    fun hasHighSeverityAlerts(): Boolean {
        return _activeAlerts.value.any { it.severity == "High" }
    }

    fun getHighSeverityAlerts(): List<DriftAlert> {
        return _activeAlerts.value.filter { it.severity == "High" }
    }

    fun getMediumSeverityAlerts(): List<DriftAlert> {
        return _activeAlerts.value.filter { it.severity == "Medium" }
    }

    fun getLowSeverityAlerts(): List<DriftAlert> {
        return _activeAlerts.value.filter { it.severity == "Low" }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Statistics Access
    // ──────────────────────────────────────────────────────────────────────────

    fun getStatisticsForFeature(featureName: String): FeatureStatistics? {
        val state = _uiState.value as? DriftUiState.Success ?: return null
        return state.statistics.find { it.featureName == featureName }
    }

    fun getQualityIssuesForFeature(featureName: String): List<DataQualityIssue> {
        val state = _uiState.value as? DriftUiState.Success ?: return emptyList()
        return state.enhancedResults
            .find { it.result.feature == featureName }
            ?.qualityIssues ?: emptyList()
    }

    fun getAllQualityIssues(): List<DataQualityIssue> {
        val state = _uiState.value as? DriftUiState.Success ?: return emptyList()
        return state.enhancedResults.flatMap { it.qualityIssues }
    }

    fun getOverallDataQualityScore(): Double {
        val state = _uiState.value as? DriftUiState.Success ?: return 100.0
        return if (state.statistics.isEmpty()) {
            100.0
        } else {
            state.statistics.map { it.dataQualityScore }.average()
        }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// Helper Data Class for Multiple Returns
// ──────────────────────────────────────────────────────────────────────────────

data class Tuple4<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
