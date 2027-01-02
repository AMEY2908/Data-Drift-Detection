package com.datadrift.ui.viewmodel

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.datadrift.TestFiles
import com.datadrift.data.alerts.AlertThreshold
import com.datadrift.data.engine.ColumnSetup
import com.datadrift.data.engine.ColumnType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DriftViewModelTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val history = FakeHistory()
    private val profiles = FakeProfiles()
    private lateinit var model: DriftViewModel

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        TestFiles.install()
        model = DriftViewModel(history, profiles)
    }
    @After fun tearDown() = Dispatchers.resetMain()

    private suspend fun finished() = withTimeout(20_000) { model.uiState.first { it !is DriftUiState.Loading && it !is DriftUiState.Idle } }
    private suspend fun compare(reference: Int, current: Int): DriftUiState.Success {
        model.setReferenceUri(TestFiles.orders("old.csv", reference))
        model.setCurrentUri(TestFiles.orders("new.csv", current))
        model.runDetection(context)
        return finished() as DriftUiState.Success
    }

    @Test fun aComparisonIsSavedWithItsFileNames() = runBlocking {
        val state = compare(10, 90)
        val run = history.saved.value.single().run
        assertEquals(run.id, state.savedId)
        assertEquals("old.csv" to "new.csv", run.referenceName to run.currentName)
        assertTrue(state.results.first { it.feature == "price" }.driftDetected)
        assertTrue(model.takeResultsNavigation())
        // Going back to Home must not open the results again.
        assertFalse(model.takeResultsNavigation())
    }

    @Test fun scoresAreComparedWithThePreviousRun() = runBlocking {
        assertTrue(compare(10, 90).previousScores.isEmpty())
        val second = compare(10, 10)
        assertTrue(second.previousScores.getValue("price") > 0.5)
        assertEquals(2, second.recentRuns.size)
    }

    @Test fun resultsSurviveAStorageFailure() = runBlocking {
        history.failOnAdd = true
        val state = compare(10, 90)
        assertNull(state.savedId)
        assertEquals(4, state.results.size)
    }

    @Test fun theSampleIgnoresPersonalChoicesAndIsNotSaved() = runBlocking {
        model.changeSetup(ColumnSetup(skipped = setOf("price")))
        model.runSample(context)
        val state = finished() as DriftUiState.Success
        assertTrue(state.isSample)
        assertEquals(listOf("price"), state.results.filter { it.driftDetected }.map { it.feature })
        assertTrue(history.saved.value.isEmpty())
    }

    @Test fun errorsNameTheFile() = runBlocking {
        model.setReferenceUri(TestFiles.orders("old.csv", 10))
        model.setCurrentUri(TestFiles.csv("bad.csv", "a;b\n1;2"))
        model.runDetection(context)
        val error = finished() as DriftUiState.Error
        assertTrue(error.message, error.message.startsWith("Current CSV"))
        assertTrue(error.unmatched.isEmpty())
    }

    @Test fun unmatchedColumnsCanBeSkippedInOneStep() = runBlocking {
        model.setReferenceUri(TestFiles.orders("old.csv", 10, lastColumn = "region"))
        model.setCurrentUri(TestFiles.orders("new.csv", 90, lastColumn = "store"))
        model.runDetection(context)
        assertEquals(setOf("region", "store"), (finished() as DriftUiState.Error).unmatched)
        model.skipUnmatched(context)
        val state = finished() as DriftUiState.Success
        assertEquals(setOf("order_id", "price", "zip"), state.results.map { it.feature }.toSet())
    }

    @Test fun cancellingSavesNothing() = runBlocking {
        model.setReferenceUri(TestFiles.orders("old.csv", 10))
        model.setCurrentUri(TestFiles.orders("new.csv", 90))
        model.runDetection(context)
        model.cancelAnalysis()
        Thread.sleep(500)
        assertEquals(DriftUiState.Idle, model.uiState.value)
        assertTrue(history.saved.value.isEmpty())
    }

    @Test fun profilesKeepTheirOwnThresholdsAndColumns() = runBlocking {
        model.start(AlertThreshold(), profileId = 0)
        model.changeSetup(ColumnSetup(setOf("order_id"), mapOf("zip" to ColumnType.CATEGORY)))
        model.saveProfile("  Shop  ")
        assertEquals("Shop", model.profile.value?.name)

        val defaults = model.changeThresholds(AlertThreshold(0.3, 0.6, 0.9, notifyOnLow = true))
        assertEquals(0.1, defaults.lowThreshold, 0.0)
        assertTrue("alert switches are shared", defaults.notifyOnLow)
        assertEquals(0.3, profiles.saved.value.single().low, 0.0)

        model.use(null)
        assertEquals(0.1, model.alertThresholds.value.lowThreshold, 0.0)
        assertEquals(ColumnSetup(), model.setup.value)

        model.use(profiles.saved.value.single())
        assertEquals(0.3, model.alertThresholds.value.lowThreshold, 0.0)
        val state = compare(10, 90)
        assertEquals("Categorical", state.results.single { it.feature == "zip" }.type)
        assertTrue(state.results.none { it.feature == "order_id" })

        model.deleteProfile(model.profile.value!!)
        assertNull(model.profile.value)
        assertTrue(profiles.saved.value.isEmpty())
    }

    @Test fun theLastProfileIsRestored() = runBlocking {
        model.saveProfile("Shop")
        val restarted = DriftViewModel(history, profiles)
        restarted.start(AlertThreshold(), profileId = 1)
        assertEquals("Shop", restarted.profile.value?.name)
    }

    @Test fun dismissedAlertsStayHiddenUntilTheNextRun() = runBlocking {
        suspend fun visible(count: Int) = withTimeout(5_000) { model.visibleAlerts.first { it.size == count } }
        compare(10, 90)
        val alerts = visible(2)
        model.dismissAlert(alerts.first().featureName, alerts.first().severity)
        visible(1)
        compare(10, 90)
        visible(2)
        Unit
    }
}
