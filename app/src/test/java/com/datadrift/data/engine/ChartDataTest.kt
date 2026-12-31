package com.datadrift.data.engine

import com.datadrift.data.model.DriftResult
import java.util.Random
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class ChartDataTest {
    private fun compare(a: List<Any>, b: List<Any>): DriftResult =
        detectDrift(a.map { mapOf("x" to "$it") }, b.map { mapOf("x" to "$it") }).single()

    private val random = Random(4)
    private val shifted = compare(List(400) { random.nextGaussian() }, List(300) { random.nextGaussian() + 1 })

    @Test fun sharesAddUpToOne() {
        for (bins in listOf(shifted.distribution!!.bins, shifted.psiBins)) {
            assertEquals(1.0, bins.sumOf { it.reference }, 1e-9)
            assertEquals(1.0, bins.sumOf { it.current }, 1e-9)
        }
    }

    @Test fun psiPartsAddUpToTheScore() {
        assertEquals(shifted.psi, shifted.psiBins.sumOf { it.psi }, 1e-9)
        val many = compare(List(300) { "c${it % 20}" }, List(300) { "c${it % 13}" })
        assertEquals(8, many.psiBins.size)
        assertEquals("Other (13)", many.psiBins.last().label)
        assertEquals(many.psi, many.psiBins.sumOf { it.psi }, 1e-9)
        assertEquals(1.0, many.categories.sumOf { it.current }, 1e-9)
    }

    @Test fun curveMatchesTheKsDistance() {
        val a = List(120) { random.nextGaussian() }
        val b = List(90) { random.nextGaussian() * 2 }
        val d = compare(a, b).distribution!!
        assertEquals(ksTwoSample(a, b).first, abs(d.gap.reference - d.gap.current), 1e-12)
        assertTrue(d.curve.zipWithNext().all { (x, y) -> x.reference <= y.reference && x.current <= y.current })
        assertTrue(compare(List(20) { 1 }, List(20) { 1 }).distribution!!.curve.all { it.reference == 1.0 })
    }

    @Test fun repeatedValuesGetOneBarEach() {
        val d = compare(listOf(10, 10, 20), listOf(10, 100)).distribution!!
        assertTrue(d.discrete)
        assertEquals(listOf("10", "20", "100"), d.bins.map { it.label })
        assertEquals(listOf(0.5, 0.0, 0.5), d.bins.map { it.current })
    }

    @Test fun extremeValuesDoNotSquashTheChart() {
        val values = List(200) { it }
        val d = compare(values + 1_000_000, values).distribution!!
        assertTrue(d.clipped)
        assertTrue(d.high < 1000)
        assertTrue(d.bins.last().label.endsWith("or more"))
        assertEquals(1.0, d.bins.sumOf { it.reference }, 1e-9)
        assertEquals(1, d.referenceBox.outliers)
        assertEquals(199.0, d.referenceBox.whiskerHigh, 0.0)
    }

    @Test fun boxQuartiles() {
        val box = compare(List(100) { it + 1 }, List(100) { it + 1 }).distribution!!.currentBox
        assertEquals(listOf(1.0, 25.0, 50.0, 75.0, 100.0),
            listOf(box.whiskerLow, box.q1, box.median, box.q3, box.whiskerHigh))
    }

    @Test fun reasonNamesTheCause() {
        assertTrue(shifted.reason.contains("values shifted"))
        val missing = compare(List(100) { it % 10 }, List(100) { if (it < 50) it % 10 else "" })
        assertEquals("High because missing or invalid values went from 0% to 50%.", missing.reason)
        assertTrue(compare(listOf("", ""), listOf("")).reason.startsWith("No usable values"))
    }

    @Test fun labelsAreShort() {
        assertEquals(listOf("0", "12.35", "-0.5", "102,127", "1,000.5", "1.50e+08"),
            listOf(0.0, 12.3456, -0.5, 102127.0, 1000.5, 1.5e8).map(::tidy))
    }
}
