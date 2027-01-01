package com.datadrift.data.report

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.datadrift.data.engine.detectDrift
import com.datadrift.data.util.parseCsvRows
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class ReportTest {
    private fun rows(price: Int) = List(60) { mapOf("price" to "$price", "=SUM(A1),\"x\"" to "a", "empty" to "") }
    private val report = Report(detectDrift(rows(10), rows(100)), "jan.csv", "feb data (1).csv", 0, "1.0")
    private val files = ReportFiles(ApplicationProvider.getApplicationContext())

    @Test fun csvIsSafeAndReadsBack() {
        val table = parseCsvRows(csvReport(report).reader())
        assertEquals(3, table.size)
        val price = table.single { it["column"] == "price" }
        assertEquals("High", price["rating"])
        assertEquals(90.0, price.getValue("wasserstein").toDouble(), 1e-9)
        assertEquals("price rose from a median of 10 to 100.", price["summary"])
        // Spreadsheets must show this name instead of running it.
        assertTrue(table.any { it["column"] == "'=SUM(A1),\"x\"" })
        assertEquals("", table.single { it["column"] == "empty" }["psi"])
    }

    /** Robolectric cannot write PDF files, so this draws the same pages on bitmaps. */
    @Test fun longReportsFlowOntoMorePages() {
        fun many(value: Int) = List(60) { (1..80).associate { "column $it" to "$value" } }
        for ((results, expected) in listOf(report.results to 1..2, detectDrift(many(1), many(2)) to 4..8)) {
            val pdf = PdfReport(ApplicationProvider.getApplicationContext(), report.copy(results = results))
            assertTrue("${pdf.pageCount} pages", pdf.pageCount in expected)
            repeat(pdf.pageCount) { page ->
                val bitmap = Bitmap.createBitmap(PdfReport.WIDTH, PdfReport.HEIGHT, Bitmap.Config.ARGB_8888)
                pdf.draw(Canvas(bitmap), page)
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                assertTrue("page $page is empty", pixels.count { it != 0 } > 500)
            }
        }
    }

    @Test fun fileNamesAreSafe() {
        assertEquals("datadrift-feb-data-1.pdf", ReportFiles.fileName(report, ReportFormat.PDF))
        assertEquals("datadrift-report.csv", ReportFiles.fileName(report.copy(currentName = "???.csv"), ReportFormat.CSV))
    }
}
