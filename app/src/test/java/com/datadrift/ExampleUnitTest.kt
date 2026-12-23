package com.datadrift

import com.datadrift.data.engine.detectDrift
import com.datadrift.data.util.parseCsvRows
import org.junit.Assert.assertEquals
import org.junit.Test

class SampleComparisonTest {
    @Test fun onlyPriceChangesBetweenSamples() {
        val reference = parseCsvRows("age,segment,price\n20,A,10\n25,A,10\n30,B,10\n35,B,10".reader())
        val current = reference.map { it + ("price" to "100") }
        val results = detectDrift(reference, current)
        assertEquals(listOf("price"), results.filter { it.driftDetected }.map { it.feature })
        assertEquals("High", results.single { it.feature == "price" }.severity)
        assertEquals(0, results.sumOf { it.referenceExcluded + it.currentExcluded })
    }
}
