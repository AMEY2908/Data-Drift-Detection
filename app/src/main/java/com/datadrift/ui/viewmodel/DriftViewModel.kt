package com.datadrift.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

sealed class DriftUiState {
    object Idle      : DriftUiState()
    object Loading   : DriftUiState()
    data class Success(
        val results : List<DriftResult>,
        val summary : DriftSummary
    )                : DriftUiState()
    data class Error(val message: String) : DriftUiState()
}

class DriftViewModel : ViewModel() {

    private val _referenceUri = MutableStateFlow<Uri?>(null)
    private val _currentUri   = MutableStateFlow<Uri?>(null)
    private val _uiState      = MutableStateFlow<DriftUiState>(DriftUiState.Idle)
    private val _filterSeverity = MutableStateFlow("All")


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
    val referenceUri   : StateFlow<Uri?>          = _referenceUri.asStateFlow()
    val currentUri     : StateFlow<Uri?>          = _currentUri.asStateFlow()
    val uiState        : StateFlow<DriftUiState>  = _uiState.asStateFlow()
    val filterSeverity : StateFlow<String>        = _filterSeverity.asStateFlow()

    fun setReferenceUri(uri: Uri?) { _referenceUri.value = uri }
    fun setCurrentUri  (uri: Uri?) { _currentUri.value   = uri }
    fun setFilter      (f: String) { _filterSeverity.value = f }

    fun runDetection(context: Context) {
        val refUri = _referenceUri.value ?: return
        val curUri = _currentUri.value   ?: return

        viewModelScope.launch {
            _uiState.value = DriftUiState.Loading
            try {
                val (results, summary) = withContext(Dispatchers.IO) {
                    val refRows = parseCsv(context, refUri)
                    val curRows = parseCsv(context, curUri)
                    val r = detectDrift(refRows, curRows)
                    Pair(r, r.toSummary())
                }
                _uiState.value = DriftUiState.Success(results, summary)
            } catch (e: Exception) {
                _uiState.value = DriftUiState.Error(e.message ?: "Unknown error")
            }
        }
    }

    fun reset() {
        _referenceUri.value = null
        _currentUri.value   = null
        _uiState.value      = DriftUiState.Idle
        _filterSeverity.value = "All"
    }

    /** Filtered results based on selected severity chip */

}
