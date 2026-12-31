package com.datadrift.data.engine

import com.datadrift.data.util.parseCsvRows
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class PhaseOneTest {
    private fun csv(s: String) = parseCsvRows(s.reader())
    private fun invalid(block: () -> Unit) = assertThrows(IllegalArgumentException::class.java) { block() }

    @Test fun packagedDemoHasOneHighFeature() {
        fun sample(name: String) = java.io.File("src/main/assets/demo/$name.csv").reader().use { parseCsvRows(it) }
        val result = detectDrift(sample("reference"), sample("current"))
        assertEquals(mapOf("age" to "No Drift", "segment" to "No Drift", "price" to "High"),
            result.associate { it.feature to it.severity })
    }

    @Test fun mismatchIdentifiesBothSides() {
        val ex = invalid { detectDrift(csv("id,price\n1,10"), csv("id,cost\n2,20")) }
        assertTrue(ex.message!!.contains("Only in Reference — price"))
        assertTrue(ex.message!!.contains("Only in Current — cost"))
    }

    @Test fun headersCanBeReordered() {
        val result = detectDrift(csv("id,price\n1,10"), csv("price,id\n10,1"))
        assertTrue(result.all { it.severity == "No Drift" })
    }

    @Test fun constantAndExtremeValues() {
        val a = List(20) { 10.0 }
        assertEquals(0.0, calculatePsiNumeric(a, a), 0.0)
        for (v in listOf(0.0, 100.0)) assertTrue(calculatePsiNumeric(a, listOf(v)) > 0.5)
        val b = listOf(0.0, 1.0, 2.0, 3.0)
        assertTrue(calculatePsiNumeric(b, listOf(0.0, 1.0, 2.0, 4.0)) > 0.5)
    }

    @Test fun repeatedCutsAndTies() {
        val a = listOf(1.0, 1.0, 2.0, 2.0)
        val b = listOf(1.0, 2.0, 2.0, 2.0)
        assertEquals(0.25, ksTwoSample(a, b).first, 1e-12)
        assertEquals(0.0, calculatePsiNumeric(a, a + a), 1e-12)
        assertEquals(ksTwoSample(a, b), ksTwoSample(b, a))
    }

    @Test fun exactSmallTail() {
        val (d, p) = ksTwoSample(listOf(1.0, 2.0), listOf(3.0, 4.0))
        assertEquals(1.0, d, 0.0)
        assertEquals(1.0 / 3, p, 1e-12)
    }

    @Test fun smallShiftAndLargeInput() {
        val a = List(100_000) { it.toDouble() }
        val b = a.map { it + 1.0 }
        val (d, p) = ksTwoSample(a, b)
        assertEquals(0.00001, d, 1e-12)
        assertTrue(p > 0.99)
        assertTrue(calculatePsiNumeric(a, b) < 0.01)
    }

    @Test fun categoryChangeAndThresholds() {
        assertTrue(calculatePsiCategorical(listOf("A","A"), listOf("A","B")) > 0.5)
        assertEquals(listOf("Low","Medium","High"), listOf(0.1, 0.2, 0.5).map(::getSeverity))
    }

    @Test fun rejectsBadInputs() {
        invalid { ksTwoSample(emptyList(), listOf(1.0)) }
        invalid { calculatePsiNumeric(listOf(Double.NaN), listOf(1.0)) }
        invalid { calculatePsiNumeric(listOf(1.0), listOf(1.0), 1) }
        invalid { detectDrift(csv("x\n1"), csv("z\n1")) }
    }

    @Test fun quotedCsvAndUnicode() {
        val row = csv("\uFEFF\"a,b\",c\r\n\"a\"\"b\nc\",हाय\r\n").single()
        assertEquals("a\"b\nc", row["a,b"])
        assertEquals("हाय", row["c"])
    }

    @Test fun malformedCsv() {
        for (s in listOf("", "x", "a,a\n1,2", "a,\n1,2", "x,y\n1", "a\n\"oops", "a\nx\"y", "x\n\"ok\"bad"))
            invalid { csv(s) }
    }

    @Test fun semicolonFilesExplainTheProblem() {
        for (s in listOf("a;b\n1;2", "a\tb\n1\t2")) assertTrue(invalid { csv(s) }.message!!.contains("semicolons or tabs"))
        assertEquals("1;2", csv("a,b\n1;2,3").single()["a"])
    }

    @Test fun progressCoversEachColumnAndCanStop() {
        val rows = csv("a,b,c\n1,2,3\n2,3,4")
        val seen = mutableListOf<Pair<Int, Int>>()
        detectDrift(rows, rows) { i, total -> seen += i to total }
        assertEquals(listOf(1 to 3, 2 to 3, 3 to 3), seen)
        assertThrows(IllegalStateException::class.java) { detectDrift(rows, rows) { i, _ -> check(i < 2) } }
    }

    @Test fun localeAndExclusions() {
        val old = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            val r = detectDrift(csv("x,y\n1,a\n2,b\nbad,a\n,a"), csv("y,x\na,3\nb,Infinity")).first()
            assertEquals(2, r.referenceExcluded)
            assertEquals(1, r.currentExcluded)
            assertTrue(r.ksPValue.toDouble() in 0.0..1.0)
            assertTrue(r.psi > 0.5)
            assertEquals("No Drift", r.severity)
        } finally { Locale.setDefault(old) }
    }
}
