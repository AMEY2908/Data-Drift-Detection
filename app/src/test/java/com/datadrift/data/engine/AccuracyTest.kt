package com.datadrift.data.engine

import com.datadrift.data.alerts.AlertThreshold
import com.datadrift.data.model.DriftResult
import java.util.Random
import org.junit.Assert.*
import org.junit.Test

class AccuracyTest {
    private fun compare(a: List<Any>, b: List<Any>): DriftResult =
        detectDrift(a.map { mapOf("x" to "$it") }, b.map { mapOf("x" to "$it") }).single()

    private fun flagged(size: Int, shift: Double): Int {
        val random = Random(size.toLong())
        return (1..300).count {
            compare(List(size) { random.nextGaussian() }, List(size) { random.nextGaussian() + shift }).driftDetected
        }
    }

    // 300 trials at a true 5% rate stay below 27 more than 99% of the time.
    @Test fun smallUnchangedFilesRarelyFlag() {
        for (size in listOf(30, 50, 100, 200)) {
            val count = flagged(size, 0.0)
            assertTrue("n=$size flagged $count of 300", count < 27)
        }
    }

    @Test fun largeShiftsAreCaught() {
        assertTrue(flagged(100, 1.0) >= 270)
    }

    @Test fun uniqueLabelsAreNotDrift() {
        val r = compare(List(200) { "ref$it" }, List(200) { "cur$it" })
        assertTrue(r.psi > 0.5)
        assertFalse(r.driftDetected)
    }

    @Test fun missingValuesDrift() {
        val r = compare(List(100) { it % 10 }, List(100) { if (it < 10) it else "" })
        assertEquals(0.0, r.psi, 1e-12)
        assertTrue(r.missingSupported)
        assertEquals("High", r.severity)
        assertEquals("High", AlertThreshold().classify(r).severity)
    }

    @Test fun stableMissingValuesAreQuiet() {
        val values = List(100) { if (it % 4 == 0) "" else it }
        assertEquals("No Drift", compare(values, values).severity)
    }

    @Test fun numbersReplacedByText() {
        val r = compare(List(50) { it }, List(50) { "n/a" })
        assertEquals("High", r.severity)
        assertEquals("No usable values in Current.", r.issue)
    }

    @Test fun badColumnsKeepTheReport() {
        fun rows(price: Int) = List(50) { mapOf("blank" to "", "huge" to if (price == 10) "-1.7e308" else "1.7e308", "price" to "$price") }
        val report = detectDrift(rows(10), rows(100)).associateBy { it.feature }
        assertEquals("Not compared", report.getValue("blank").severity)
        assertFalse(report.getValue("blank").driftDetected)
        assertEquals("Not compared", report.getValue("huge").severity)
        assertEquals("High", report.getValue("price").severity)
        assertEquals(3, report.size)
    }

    @Test fun resultsAreRepeatable() {
        val random = Random(5)
        val a = List(80) { random.nextGaussian() }
        val b = List(80) { random.nextGaussian() + 0.4 }
        assertEquals(compare(a, b), compare(a, b))
    }
}
