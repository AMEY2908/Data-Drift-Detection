package com.datadrift.data.engine

import org.junit.Assert.*
import org.junit.Test

class DriftEngineTest {

    // ── PSI Numeric ──────────────────────────────────────────────────────────

    @Test
    fun `psi numeric identical distributions returns near zero`() {
        val data = (1..100).map { it.toDouble() }
        val psi  = calculatePsiNumeric(data, data)
        assertTrue("PSI should be near 0 for identical data, got $psi", psi < 0.01)
    }

    @Test
    fun `psi numeric shifted distribution returns high psi`() {
        val reference = (1..200).map  { it.toDouble() }
        val current   = (500..700).map { it.toDouble() }
        val psi       = calculatePsiNumeric(reference, current)
        assertTrue("PSI should be high for very different distributions, got $psi", psi > 0.2)
    }

    // ── PSI Categorical ──────────────────────────────────────────────────────

    @Test
    fun `psi categorical identical returns near zero`() {
        val data = listOf("a", "b", "a", "c", "b", "a")
        val psi  = calculatePsiCategorical(data, data)
        assertTrue("PSI categorical identical should be near 0, got $psi", psi < 0.01)
    }

    @Test
    fun `psi categorical completely different returns high psi`() {
        val ref = listOf("a", "a", "a", "a", "a")
        val cur = listOf("b", "b", "b", "b", "b")
        val psi = calculatePsiCategorical(ref, cur)
        assertTrue("PSI should be high for completely different categories, got $psi", psi > 0.5)
    }

    // ── Severity ─────────────────────────────────────────────────────────────

    @Test
    fun `severity no drift for psi below 0_1`() = assertEquals("No Drift", getSeverity(0.05))

    @Test
    fun `severity low for psi between 0_1 and 0_2`() = assertEquals("Low", getSeverity(0.15))

    @Test
    fun `severity medium for psi between 0_2 and 0_5`() = assertEquals("Medium", getSeverity(0.35))

    @Test
    fun `severity high for psi above 0_5`() = assertEquals("High", getSeverity(0.8))

    // ── detectDrift end-to-end ───────────────────────────────────────────────

    @Test
    fun `detect drift returns results for all columns`() {
        val ref = listOf(
            mapOf("age" to "25", "balance" to "1000", "job" to "admin"),
            mapOf("age" to "30", "balance" to "2000", "job" to "tech"),
            mapOf("age" to "35", "balance" to "3000", "job" to "admin")
        )
        val cur = listOf(
            mapOf("age" to "25", "balance" to "1000", "job" to "admin"),
            mapOf("age" to "30", "balance" to "2000", "job" to "tech"),
            mapOf("age" to "35", "balance" to "3000", "job" to "admin")
        )
        val results = detectDrift(ref, cur)
        assertEquals(3, results.size)
        assertTrue(results.all { it.severity == "No Drift" })
    }

    @Test
    fun `detect drift catches numerical drift`() {
        val ref = (1..50).map  { mapOf("value" to it.toString()) }
        val cur = (200..250).map { mapOf("value" to it.toString()) }
        val results = detectDrift(ref, cur)
        assertEquals(1, results.size)
        assertTrue("Should detect drift", results.first().driftDetected)
    }

    @Test
    fun `detect drift empty inputs returns empty list`() {
        assertTrue(detectDrift(emptyList(), emptyList()).isEmpty())
    }

    // ── KS Test ──────────────────────────────────────────────────────────────

    @Test
    fun `ks test same distribution gives high p-value`() {
        val data = (1..50).map { it.toDouble() }
        val (_, pVal) = ksTwoSample(data, data)
        assertTrue("p-value should be high for identical distributions, got $pVal", pVal > 0.5)
    }

    @Test
    fun `ks test different distributions gives low p-value`() {
        val ref = (1..50).map   { it.toDouble() }
        val cur = (200..250).map { it.toDouble() }
        val (_, pVal) = ksTwoSample(ref, cur)
        assertTrue("p-value should be low for different distributions, got $pVal", pVal < 0.05)
    }
}
