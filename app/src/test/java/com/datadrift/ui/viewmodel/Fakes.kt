package com.datadrift.ui.viewmodel

import com.datadrift.data.history.HistoryRepository
import com.datadrift.data.history.Profile
import com.datadrift.data.history.ProfileDao
import com.datadrift.data.history.RunWithColumns
import com.datadrift.data.history.SavedRun
import com.datadrift.data.history.TrendPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** History kept in memory, so view model tests need no database. */
class FakeHistory : HistoryRepository {
    val saved = MutableStateFlow<List<RunWithColumns>>(emptyList())
    var failOnAdd = false
    private var nextId = 1L

    override val runs: Flow<List<SavedRun>> = saved.map { all -> all.map { it.run } }
    override fun run(id: Long) = saved.map { all -> all.find { it.run.id == id } }
    override fun trend(columnsKey: String, feature: String): Flow<List<TrendPoint>> = flowOf(emptyList())
    override suspend fun find(id: Long) = saved.value.find { it.run.id == id }
    override suspend fun recent(columnsKey: String) = saved.value.map { it.run }.filter { it.columnsKey == columnsKey }
    override suspend fun add(run: RunWithColumns): Long {
        check(!failOnAdd) { "disk is full" }
        val id = nextId++
        saved.value += run.copy(run = run.run.copy(id = id))
        return id
    }
    override suspend fun rename(id: Long, name: String) = change(id) { it.copy(name = name) }
    override suspend fun setPinned(id: Long, pinned: Boolean) = change(id) { it.copy(pinned = pinned) }
    override suspend fun delete(id: Long) = find(id)?.also { run -> saved.value -= run }
    override suspend fun restore(run: RunWithColumns) { saved.value += run }
    override suspend fun deleteAll() { saved.value = emptyList() }

    private fun change(id: Long, edit: (SavedRun) -> SavedRun) {
        saved.value = saved.value.map { if (it.run.id == id) it.copy(run = edit(it.run)) else it }
    }
}

class FakeProfiles : ProfileDao {
    val saved = MutableStateFlow<List<Profile>>(emptyList())
    override fun all() = saved
    override suspend fun find(id: Long) = saved.value.find { it.id == id }
    override suspend fun add(profile: Profile): Long {
        val id = (saved.value.maxOfOrNull { it.id } ?: 0) + 1
        saved.value += profile.copy(id = id)
        return id
    }
    override suspend fun update(profile: Profile) { saved.value = saved.value.map { if (it.id == profile.id) profile else it } }
    override suspend fun delete(id: Long) { saved.value = saved.value.filterNot { it.id == id } }
}
