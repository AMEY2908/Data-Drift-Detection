package com.datadrift

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.datadrift.ui.viewmodel.DriftUiState
import com.datadrift.ui.viewmodel.DriftViewModel
import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Uses the whole app with its real database, the way a person would. Only the file picker is replaced. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
class AppFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val model get() = ViewModelProvider(rule.activity)[DriftViewModel::class.java]

    @Before fun setUp() = TestFiles.install()

    private fun waitFor(text: String) =
        rule.waitUntil(20_000) { rule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
    /** Database changes reach the screen a moment after the tap. */
    private fun waitForIcon(description: String, present: Boolean) =
        rule.waitUntil(10_000) { rule.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty() == present }
    private fun tap(text: String) { waitFor(text); rule.onAllNodesWithText(text).onFirst().performClick(); rule.waitForIdle() }
    private fun scrollTo(text: String) { rule.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText(text)) }
    private fun back() { rule.onNodeWithContentDescription("Back").performClick(); rule.waitForIdle() }
    private fun choose(reference: Uri, current: Uri) {
        rule.runOnUiThread { model.setReferenceUri(reference); model.setCurrentUri(current) }
        rule.waitForIdle()
    }
    private fun compare(reference: Int, current: Int) {
        waitFor("See what changed")
        choose(TestFiles.orders("january.csv", reference), TestFiles.orders("february.csv", current))
        scrollTo("Detect drift")
        tap("Detect drift")
        waitFor("What changed")
    }

    @Test fun compareThenReadTheDetails() {
        waitFor("See what changed")
        rule.onNodeWithText("Detect drift").assertIsNotEnabled()
        compare(10, 90)
        waitFor("price rose from a median of 14 to 94.")
        // Scroll past the row, or the bottom bar would cover it.
        scrollTo("zip")
        tap("price")
        waitFor("Feature details")
        scrollTo("Distribution")
        scrollTo("Percentiles")
        back()
        scrollTo("View analytics")
        tap("View analytics")
        waitFor("Drift score by feature")
    }

    @Test fun historyKeepsPinsDeletesAndCompares() {
        compare(10, 10)
        back()
        compare(10, 90)
        tap("History")
        waitFor("january.csv → february.csv")
        rule.onNodeWithContentDescription("Options for Run 1").performClick()
        tap("Pin to top")
        waitForIcon("Pinned", present = true)

        rule.onNodeWithContentDescription("Options for Run 2").performClick()
        tap("Delete")
        waitFor("Deleted Run 2")
        waitForIcon("Options for Run 2", present = false)
        tap("Undo")
        waitForIcon("Options for Run 2", present = true)

        tap("Compare two runs")
        tap("Run 1")
        tap("Run 2")
        rule.onAllNodesWithText("Compare").onFirst().performClick()
        waitFor("Got worse")
        back()
        tap("Run 2")
        waitFor("Saved scores only")
    }

    @Test fun columnsThatDoNotMatchCanBeFixed() {
        waitFor("See what changed")
        choose(TestFiles.orders("january.csv", 10, "region"), TestFiles.orders("february.csv", 90, "store"))
        tap("Detect drift")
        tap("Skip 2 columns and compare")
        waitFor("What changed")
        tap("Compare")
        scrollTo("Columns")
        tap("Columns")
        waitFor("3 of 5 columns included")
        tap("Skip 1 likely ID column")
        waitFor("2 of 5 columns included")
        scrollTo("zip")
        rule.onNodeWithContentDescription("Type of zip").performClick()
        tap("Category")
        back()
        tap("Detect drift")
        waitFor("What changed")
        val results = (model.uiState.value as DriftUiState.Success).results
        assertEquals(mapOf("price" to "Numerical", "zip" to "Categorical"), results.associate { it.feature to it.type })
    }

    @Test fun aReportCanBeShared() {
        // FileProvider only recognizes "/" in paths, so it finds no shared folder when tests run on Windows.
        assumeTrue("Needs a system with / paths", File.separatorChar == '/')
        compare(10, 90)
        rule.onNodeWithContentDescription("Share or save a report").performClick()
        waitFor("CSV table")
        // The second Share button belongs to the CSV table.
        rule.onAllNodesWithText("Share")[1].performClick()
        val activity = shadowOf(rule.activity)
        rule.waitUntil(10_000) { activity.peekNextStartedActivity() != null }
        @Suppress("DEPRECATION")
        val sent = activity.nextStartedActivity.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals("text/csv", sent.type)
        assertNotEquals(0, sent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val report = rule.activity.contentResolver.openInputStream(sent.clipData!!.getItemAt(0).uri)!!.reader().readText()
        assertTrue(report.contains("price,Numerical,High"))
    }

    @Test fun tappingBackQuicklyStaysOnHome() {
        waitFor("See what changed")
        tap("Sample")
        waitFor("Sample results")
        rule.mainClock.autoAdvance = false
        repeat(3) { rule.onAllNodesWithContentDescription("Back").fetchSemanticsNodes().firstOrNull()?.let {
            rule.onAllNodesWithContentDescription("Back").onFirst().performClick()
        } }
        rule.mainClock.autoAdvance = true
        waitFor("See what changed")
    }
}
