package com.datadrift.data.history

import android.content.Context
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

interface HistoryRepository {
    val runs: Flow<List<SavedRun>>
    fun run(id: Long): Flow<RunWithColumns?>
    fun trend(columnsKey: String, feature: String): Flow<List<TrendPoint>>
    suspend fun find(id: Long): RunWithColumns?

    /** Newest runs with the same columns, oldest first. */
    suspend fun recent(columnsKey: String): List<SavedRun>
    suspend fun add(run: RunWithColumns): Long
    suspend fun rename(id: Long, name: String)
    suspend fun setPinned(id: Long, pinned: Boolean)

    /** Removes a run and returns it so that the deletion can be undone. */
    suspend fun delete(id: Long): RunWithColumns?
    suspend fun restore(run: RunWithColumns)
    suspend fun deleteAll()
}

class RoomHistoryRepository @Inject constructor(private val dao: HistoryDao) : HistoryRepository {
    override val runs = dao.runs()
    override fun run(id: Long) = dao.run(id)
    override fun trend(columnsKey: String, feature: String) = dao.trend(columnsKey, feature, TREND_RUNS)
    override suspend fun find(id: Long) = dao.find(id)
    override suspend fun recent(columnsKey: String) = dao.recent(columnsKey, RECENT_RUNS).reversed()
    override suspend fun add(run: RunWithColumns) = dao.add(run, MAX_UNPINNED_RUNS)
    override suspend fun rename(id: Long, name: String) = dao.rename(id, name.trim().take(MAX_NAME))
    override suspend fun setPinned(id: Long, pinned: Boolean) = dao.setPinned(id, pinned)
    override suspend fun delete(id: Long): RunWithColumns? = dao.find(id)?.also { dao.delete(id) }
    override suspend fun restore(run: RunWithColumns) { dao.restore(run) }
    override suspend fun deleteAll() = dao.deleteAll()

    companion object {
        const val MAX_UNPINNED_RUNS = 200
        const val MAX_NAME = 60
        private const val RECENT_RUNS = 10
        private const val TREND_RUNS = 20
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class HistoryModule {
    @Binds
    abstract fun repository(impl: RoomHistoryRepository): HistoryRepository

    companion object {
        @Provides
        @Singleton
        fun database(@ApplicationContext context: Context): HistoryDatabase =
            Room.databaseBuilder(context, HistoryDatabase::class.java, "history.db").build()

        @Provides
        fun dao(database: HistoryDatabase): HistoryDao = database.dao()

        @Provides
        fun profiles(database: HistoryDatabase): ProfileDao = database.profiles()
    }
}
