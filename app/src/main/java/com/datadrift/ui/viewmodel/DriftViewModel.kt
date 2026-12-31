package com.datadrift.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.datadrift.data.alerts.AlertManager
import com.datadrift.data.alerts.AlertThreshold
import com.datadrift.data.alerts.DriftAlert
import com.datadrift.data.analysis.DataQualityIssue
import com.datadrift.data.analysis.FeatureStatistics
import com.datadrift.data.analysis.StatisticsCalculator
import com.datadrift.data.engine.detectDrift
import com.datadrift.data.history.HistoryRepository
import com.datadrift.data.history.SavedRun
import com.datadrift.data.history.TrendPoint
import com.datadrift.data.history.columnsKey
import com.datadrift.data.history.toSavedRun
import com.datadrift.data.model.DriftResult
import com.datadrift.data.model.DriftSummary
import com.datadrift.data.model.toSummary
import com.datadrift.data.util.describeFile
import com.datadrift.data.util.parseCsv
import com.datadrift.data.util.parseCsvRows
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Drift result with Reference statistics and quality warnings */
data class EnhancedDriftResult(
    val result: DriftResult,
    val statistics: FeatureStatistics? = null,
    val qualityIssues: List<DataQualityIssue> = emptyList()
)

sealed class DriftUiState {
    object Idle : DriftUiState()
    /** [progress] is null while the amount of work is unknown. */
    data class Loading(val step: String, val progress: Float? = null) : DriftUiState()
    data class Success(
        val results: List<DriftResult>,
        val enhancedResults: List<EnhancedDriftResult> = emptyList(),
        val summary: DriftSummary,
        /** Saved runs with the same columns, oldest first, ending with this one. */
        val recentRuns: List<SavedRun> = emptyList(),
        /** Scores from the run before this one, by feature. */
        val previousScores: Map<String, Double> = emptyMap(),
        val isSample: Boolean = false,
        /** Id in history, or null for samples and runs that could not be saved. */
        val savedId: Long? = null
    ) : DriftUiState()
    data class Error(val message: String) : DriftUiState()
}

/** Parsed input for one comparison. */
private class Inputs(
    val reference: List<Map<String, String>>,
    val current: List<Map<String, String>>,
    val referenceName: String,
    val currentName: String
)

@HiltViewModel
class DriftViewModel @Inject constructor(private val history: HistoryRepository) : ViewModel() {

    private val _referenceUri = MutableStateFlow<Uri?>(null)
    private val _currentUri = MutableStateFlow<Uri?>(null)
    private val _uiState = MutableStateFlow<DriftUiState>(DriftUiState.Idle)
    private val alertManager = AlertManager()
    private val activeAlerts = MutableStateFlow<List<DriftAlert>>(emptyList())
    private val dismissedAlerts = MutableStateFlow<Set<String>>(emptySet())
    private val _alertThresholds = MutableStateFlow(AlertThreshold())

    val referenceUri: StateFlow<Uri?> = _referenceUri.asStateFlow()
    val currentUri: StateFlow<Uri?> = _currentUri.asStateFlow()
    val uiState: StateFlow<DriftUiState> = _uiState.asStateFlow()
    val alertThresholds: StateFlow<AlertThreshold> = _alertThresholds.asStateFlow()

    /** Alerts that the user has not dismissed */
    val visibleAlerts: StateFlow<List<DriftAlert>> = combine(activeAlerts, dismissedAlerts) { alerts, dismissed ->
        alerts.filterNot { alertKey(it.featureName, it.severity) in dismissed }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Set once the opening has started, so it plays only on a fresh start. */
    var opened = false

    // ── File selection ───────────────────────────────────────────────────────

    fun setReferenceUri(uri: Uri?) {
        if (uri == null || _uiState.value is DriftUiState.Loading) return
        _referenceUri.value = uri
        _uiState.value = DriftUiState.Idle
    }

    fun setCurrentUri(uri: Uri?) {
        if (uri == null || _uiState.value is DriftUiState.Loading) return
        _currentUri.value = uri
        _uiState.value = DriftUiState.Idle
    }

    fun swapFiles() {
        if (_uiState.value is DriftUiState.Loading) return
        val previous = _referenceUri.value
        _referenceUri.value = _currentUri.value
        _currentUri.value = previous
        _uiState.value = DriftUiState.Idle
    }

    // Consume once so pressing Back from Results leaves the user on Home.
    private var pendingResults = false
    fun takeResultsNavigation(): Boolean {
        if (!pendingResults || _uiState.value !is DriftUiState.Success) return false
        pendingResults = false
        return true
    }

    // ── Alerts ───────────────────────────────────────────────────────────────

    private fun alertKey(feature: String, severity: String) = "${feature}_$severity"

    fun dismissAlert(featureName: String, severity: String) {
        dismissedAlerts.value += alertKey(featureName, severity)
    }

    fun updateAlertThresholds(thresholds: AlertThreshold) {
        _alertThresholds.value = thresholds
        alertManager.updateThresholds(thresholds)
        (_uiState.value as? DriftUiState.Success)?.let { showAlerts(it.results) }
    }

    private fun showAlerts(results: List<DriftResult>) {
        activeAlerts.value = alertManager.checkForAlerts(results)
        dismissedAlerts.value = emptySet()
    }

    // ── Analysis ─────────────────────────────────────────────────────────────

    private var job: Job? = null

    fun runDetection(context: Context) {
        val refUri = _referenceUri.value ?: return
        val curUri = _currentUri.value ?: return
        val app = context.applicationContext
        analyze(isSample = false) {
            fun read(uri: Uri, role: String) = try {
                parseCsv(app, uri)
            } catch (e: IllegalArgumentException) {
                throw IllegalArgumentException("$role CSV — ${e.message}", e)
            }
            Inputs(read(refUri, "Reference"), read(curUri, "Current"), describeFile(app, refUri).name, describeFile(app, curUri).name)
        }
    }

    fun runSample(context: Context) {
        val assets = context.applicationContext.assets
        analyze(isSample = true) {
            fun read(name: String) =
                assets.open("demo/$name").bufferedReader(Charsets.UTF_8).use { parseCsvRows(it) }
            Inputs(read("reference.csv"), read("current.csv"), "reference.csv", "current.csv")
        }
    }

    private fun analyze(isSample: Boolean, readInputs: () -> Inputs) {
        if (_uiState.value is DriftUiState.Loading) return
        pendingResults = false
        _uiState.value = DriftUiState.Loading("Reading files")
        job = viewModelScope.launch {
            try {
                val inputs = withContext(Dispatchers.IO) { readInputs() }
                val limits = _alertThresholds.value
                val enhanced = withContext(Dispatchers.Default) {
                    detectDrift(inputs.reference, inputs.current) { column, total ->
                        ensureActive()
                        _uiState.update {
                            // A cancelled run must not bring the progress bar back.
                            if (it is DriftUiState.Loading) DriftUiState.Loading("Checking column $column of $total", (column - 1f) / total) else it
                        }
                    }.map { limits.classify(it) }
                        .sortedWith(
                            compareByDescending<DriftResult> { it.driftDetected }
                                .thenByDescending { it.issue != null }
                                .thenByDescending { it.driftScore }
                                .thenByDescending { it.psi }
                        )
                        .map { withStatistics(it, inputs.reference) }
                }
                val results = enhanced.map { it.result }
                showAlerts(results)
                val success = DriftUiState.Success(results, enhanced, results.toSummary(), isSample = isSample)
                val complete = if (isSample) success else save(success, inputs)
                pendingResults = true
                _uiState.value = complete
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = DriftUiState.Error(e.message ?: "Unknown error occurred")
            }
        }
    }

    fun cancelAnalysis() {
        if (_uiState.value !is DriftUiState.Loading) return
        job?.cancel()
        _uiState.value = DriftUiState.Idle
    }

    private fun withStatistics(result: DriftResult, rows: List<Map<String, String>>): EnhancedDriftResult {
        val values = rows.mapNotNull { row -> row[result.feature]?.takeIf { it.isNotBlank() } }
        val statistics = if (result.type == "Numerical") {
            StatisticsCalculator.calculateNumericalStats(values.mapNotNull { v -> v.toDoubleOrNull()?.takeIf { it.isFinite() } })
        } else {
            StatisticsCalculator.calculateCategoricalStats(values)
        }?.copy(
            featureName = result.feature,
            totalRecords = rows.size,
            missingCount = result.referenceExcluded,
            missingPercent = 100.0 * result.referenceExcluded / rows.size
        )
        return EnhancedDriftResult(result, statistics, statistics?.let(StatisticsCalculator::detectQualityIssues).orEmpty())
    }

    /** A storage problem must not hide a finished analysis, so it only leaves [DriftUiState.Success.savedId] empty. */
    private suspend fun save(state: DriftUiState.Success, inputs: Inputs): DriftUiState.Success = try {
        val run = state.results.toSavedRun(inputs.referenceName, inputs.currentName, System.currentTimeMillis())
        val id = history.add(run)
        val recent = history.recent(run.run.columnsKey)
        val previous = recent.lastOrNull { it.id != id }?.let { history.find(it.id) }
        state.copy(
            recentRuns = recent,
            previousScores = previous?.columns.orEmpty().associate { it.feature to it.score },
            savedId = id
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("DataDrift", "Could not save this run", e)
        state
    }

    /** Saved scores of [feature] across runs with the same columns as the open result. */
    fun trend(state: DriftUiState.Success, feature: String): Flow<List<TrendPoint>> =
        history.trend(columnsKey(state.results.map { it.feature }), feature)
}
