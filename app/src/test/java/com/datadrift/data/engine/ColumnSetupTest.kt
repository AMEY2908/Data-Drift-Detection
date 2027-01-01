package com.datadrift.data.engine

import com.datadrift.data.model.DriftResult
import com.datadrift.data.util.parseCsvRows
import org.junit.Assert.*
import org.junit.Test

class ColumnSetupTest {
    private fun csv(s: String) = parseCsvRows(s.reader())
    private fun compare(a: List<Any>, b: List<Any>): DriftResult =
        detectDrift(a.map { mapOf("x" to "$it") }, b.map { mapOf("x" to "$it") }).single()

    @Test fun skippedColumnsNeedNotMatch() {
        val a = csv("id,price\n1,10\n2,20")
        val b = csv("price,extra\n10,z\n20,z")
        val mismatch = assertThrows(HeaderMismatch::class.java) { detectDrift(a, b) }
        assertEquals(setOf("id", "extra"), mismatch.unmatched)
        assertEquals(1, mismatch.shared)
        assertEquals(listOf("price"), detectDrift(a, b, ColumnSetup(setOf("id", "extra"))).map { it.feature })
        val none = assertThrows(IllegalArgumentException::class.java) { detectDrift(a, a, ColumnSetup(setOf("id", "price"))) }
        assertTrue(none.message!!.contains("Every column is skipped"))
    }

    @Test fun chosenTypeReplacesTheDetectedOne() {
        val rows = csv("zip\n1\n2\n1\n2")
        assertEquals("Numerical", detectDrift(rows, rows).single().type)
        val result = detectDrift(rows, rows, ColumnSetup(types = mapOf("zip" to ColumnType.CATEGORY))).single()
        assertEquals("Categorical", result.type)
        assertEquals(2, result.categories.size)
        val text = csv("t\na\nb")
        assertEquals("No usable values in either file.",
            detectDrift(text, text, ColumnSetup(types = mapOf("t" to ColumnType.NUMBER))).single().issue)
    }

    @Test fun columnsAreDescribed() {
        val rows = List(30) { mapOf("id" to "${1000 + it}", "code" to "c$it", "price" to "${it * 1.37 + 0.5}", "group" to "g${it % 3}", "blank" to "") }
        val info = describeColumns(rows, rows.map { it - "group" + ("new" to "1") }).associateBy { it.name }
        assertEquals(setOf("id", "code"), info.values.filter { it.looksLikeId }.map { it.name }.toSet())
        assertEquals(ColumnType.NUMBER, info.getValue("price").detected)
        assertEquals(listOf("g0", "g1", "g2"), info.getValue("group").examples)
        assertNull(info.getValue("blank").detected)
        assertFalse(info.getValue("group").inCurrent)
        assertFalse(info.getValue("new").inReference)
    }

    @Test fun headlinesUsePlainWords() {
        assertEquals("x rose from a median of 10 to 100.", compare(List(30) { 10 }, List(30) { 100 }).headline())
        assertEquals("x stayed about the same.", compare(List(30) { it }, List(30) { it }).headline())
        val wide = compare(List(404) { it % 101 - 50 }, List(404) { (it % 101 - 50) * 4 })
        assertEquals("x kept a median near 0 but became more spread out.", wide.headline())
        assertEquals("Missing or invalid values in x rose from 0% to 50%.",
            compare(List(100) { it % 10 }, List(100) { if (it < 50) it % 10 else "" }).headline())
        assertEquals("x no longer has any usable values.", compare(List(50) { it }, List(50) { "" }).headline())
        val old = List(100) { if (it < 50) "a" else "b" }
        assertEquals("“c” is new in x, at 60% of values.", compare(old, List(100) { if (it < 60) "c" else old[it] }).headline())
        assertEquals("“a” in x rose from 50% to 90%.", compare(old, List(100) { if (it < 90) "a" else "b" }).headline())
    }
}
