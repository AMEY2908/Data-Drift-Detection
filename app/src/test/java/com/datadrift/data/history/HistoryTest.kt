package com.datadrift.data.history

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.datadrift.data.engine.detectDrift
import com.datadrift.data.history.RunChange.Status
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class HistoryTest {
    private val database = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(), HistoryDatabase::class.java
    ).allowMainThreadQueries().build()
    private val dao = database.dao()
    private val history = RoomHistoryRepository(dao)

    @After fun close() = database.close()

    private fun run(time: Long, vararg scores: Pair<String, Double>) = RunWithColumns(
        SavedRun(createdAt = time, referenceName = "a.csv", currentName = "b.csv", columnsKey = columnsKey(scores.map { it.first }),
            totalFeatures = scores.size, driftedFeatures = 0, highDrift = 0),
        scores.mapIndexed { i, (name, score) -> SavedColumn(position = i, feature = name, type = "Numerical",
            severity = if (score >= 0.5) "High" else "No Drift", score = score, reason = "") }
    )

    @Test fun savesResultsWithoutValues() = runBlocking {
        val results = detectDrift(List(50) { mapOf("price" to "10") }, List(50) { mapOf("price" to "100") })
        val id = history.add(results.toSavedRun("old.csv", "new.csv", 5))
        val saved = history.find(id)!!
        assertEquals("Run $id", saved.run.title)
        assertEquals(1, saved.run.highDrift)
        assertEquals(results.single().driftScore, saved.columns.single().score, 0.0)
        assertEquals(results.single().reason, saved.columns.single().reason)
    }

    @Test fun pinnedRunsComeFirstAndSurvivePruning() = runBlocking {
        val first = history.add(run(1, "x" to 0.1))
        history.setPinned(first, true)
        repeat(4) { dao.add(run(2L + it, "x" to 0.1), keep = 2) }
        assertEquals(listOf(1L, 5L, 4L), history.runs.first().map { it.createdAt })
    }

    @Test fun deleteCanBeUndone() = runBlocking {
        val id = history.add(run(1, "x" to 0.1, "y" to 0.7))
        history.rename(id, "  January  ")
        val removed = history.delete(id)!!
        assertNull(history.find(id))
        assertTrue(history.trend(removed.run.columnsKey, "x").first().isEmpty())
        history.restore(removed)
        val back = history.find(id)!!
        assertEquals("January", back.run.title)
        assertEquals(listOf("x", "y"), back.columns.sortedBy { it.position }.map { it.feature })
    }

    @Test fun trendIgnoresOtherDatasets() = runBlocking {
        history.add(run(1, "x" to 0.1, "y" to 0.2))
        history.add(run(2, "x" to 9.0))
        history.add(run(3, "y" to 0.3, "x" to 0.6))
        val key = columnsKey(listOf("x", "y"))
        assertEquals(listOf(0.1, 0.6), history.trend(key, "x").first().map { it.score })
        assertEquals(listOf(1L, 3L), history.recent(key).map { it.createdAt })
    }

    @Test fun deleteAllRemovesColumnsToo() = runBlocking {
        val key = history.find(history.add(run(1, "x" to 0.1)))!!.run.columnsKey
        history.deleteAll()
        assertTrue(history.runs.first().isEmpty())
        assertTrue(history.trend(key, "x").first().isEmpty())
    }

    @Test fun columnNamesCannotCollide() {
        assertNotEquals(columnsKey(listOf("a,b")), columnsKey(listOf("a", "b")))
        assertEquals(columnsKey(listOf("a", "b")), columnsKey(listOf("b", "a")))
    }

    @Test fun comparesTwoRuns() {
        val older = run(1, "up" to 0.1, "down" to 0.9, "same" to 0.30, "gone" to 0.1).columns
        val newer = run(2, "up" to 0.6, "down" to 0.2, "same" to 0.35, "new" to 0.1).columns
        val changes = compareRuns(older, newer)
        assertEquals(mapOf("up" to Status.WORSE, "down" to Status.IMPROVED, "same" to Status.SAME,
            "new" to Status.ADDED, "gone" to Status.REMOVED), changes.associate { it.feature to it.status })
        assertEquals("up", changes.first().feature)
        assertEquals(0.5, changes.first().delta, 1e-12)
        val skipped = older.map { it.copy(severity = "Not compared") }
        assertTrue(compareRuns(skipped, older).all { it.status == Status.UNKNOWN })
    }
}
