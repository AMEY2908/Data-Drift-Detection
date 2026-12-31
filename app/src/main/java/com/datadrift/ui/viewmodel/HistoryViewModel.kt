package com.datadrift.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.datadrift.data.history.HistoryRepository
import com.datadrift.data.history.RunWithColumns
import com.datadrift.data.history.SavedRun
import com.datadrift.data.history.TrendPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HistoryViewModel @Inject constructor(private val history: HistoryRepository) : ViewModel() {
    /** Null until the first read finishes, so the screen does not flash an empty state. */
    val runs: StateFlow<List<SavedRun>?> =
        history.runs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun run(id: Long): Flow<RunWithColumns?> = history.run(id)

    fun trend(run: SavedRun, feature: String): Flow<List<TrendPoint>> = history.trend(run.columnsKey, feature)

    fun rename(id: Long, name: String) { viewModelScope.launch { history.rename(id, name) } }

    fun setPinned(id: Long, pinned: Boolean) { viewModelScope.launch { history.setPinned(id, pinned) } }

    suspend fun delete(id: Long): RunWithColumns? = history.delete(id)

    fun restore(run: RunWithColumns) { viewModelScope.launch { history.restore(run) } }

    fun deleteAll() { viewModelScope.launch { history.deleteAll() } }
}
