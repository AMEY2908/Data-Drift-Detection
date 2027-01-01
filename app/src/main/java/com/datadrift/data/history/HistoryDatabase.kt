package com.datadrift.data.history

import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverters
import kotlinx.coroutines.flow.Flow

@Dao
abstract class HistoryDao {
    @Query("SELECT * FROM runs ORDER BY pinned DESC, createdAt DESC, id DESC")
    abstract fun runs(): Flow<List<SavedRun>>

    @Transaction
    @Query("SELECT * FROM runs WHERE id = :id")
    abstract fun run(id: Long): Flow<RunWithColumns?>

    @Transaction
    @Query("SELECT * FROM runs WHERE id = :id")
    abstract suspend fun find(id: Long): RunWithColumns?

    @Query("SELECT * FROM runs WHERE columnsKey = :key ORDER BY createdAt DESC, id DESC LIMIT :limit")
    abstract suspend fun recent(key: String, limit: Int): List<SavedRun>

    @Query(
        """SELECT * FROM (
            SELECT r.id AS runId, r.name AS name, r.createdAt AS createdAt, c.score AS score, c.severity AS severity
            FROM run_columns c JOIN runs r ON r.id = c.runId
            WHERE r.columnsKey = :key AND c.feature = :feature
            ORDER BY r.createdAt DESC, r.id DESC LIMIT :limit
        ) ORDER BY createdAt, runId"""
    )
    abstract fun trend(key: String, feature: String, limit: Int): Flow<List<TrendPoint>>

    @Insert
    protected abstract suspend fun insertRun(run: SavedRun): Long

    @Insert
    protected abstract suspend fun insertColumns(columns: List<SavedColumn>)

    @Query("DELETE FROM runs WHERE pinned = 0 AND id NOT IN (SELECT id FROM runs WHERE pinned = 0 ORDER BY createdAt DESC, id DESC LIMIT :keep)")
    protected abstract suspend fun prune(keep: Int)

    @Query("UPDATE runs SET name = :name WHERE id = :id")
    abstract suspend fun rename(id: Long, name: String)

    @Query("UPDATE runs SET pinned = :pinned WHERE id = :id")
    abstract suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("DELETE FROM runs WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Query("DELETE FROM runs")
    abstract suspend fun deleteAll()

    /** Stores a run and its columns together, then drops the oldest unpinned runs. */
    @Transaction
    open suspend fun add(saved: RunWithColumns, keep: Int): Long {
        val id = restore(saved)
        prune(keep)
        return id
    }

    /** Puts back a deleted run under its old id. */
    @Transaction
    open suspend fun restore(saved: RunWithColumns): Long {
        val id = insertRun(saved.run)
        insertColumns(saved.columns.map { it.copy(id = 0, runId = id) })
        return id
    }
}

@Database(
    entities = [SavedRun::class, SavedColumn::class, Profile::class],
    version = 2,
    // Version 2 adds profiles. Saved runs are kept.
    autoMigrations = [AutoMigration(from = 1, to = 2)]
)
@TypeConverters(ColumnSetupConverter::class)
abstract class HistoryDatabase : RoomDatabase() {
    abstract fun dao(): HistoryDao
    abstract fun profiles(): ProfileDao
}
