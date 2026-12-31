package com.datadrift.data.engine

import com.datadrift.data.alerts.AlertThreshold
import com.datadrift.data.util.parseCsvRows
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class PhaseTwoTest {
    private fun row(a:String,b:String) = detectDrift(
        a.split(",").map { mapOf("x" to it) }, b.split(",").map { mapOf("x" to it) }).single()
    @Test fun shift() {
        val r = row("10,10","100,100,100")
        assertEquals(90.0,r.wasserstein!!,1e-10)
        assertNull(r.jsBits)
        assertEquals(100.0,r.comparison[2].current,0.0)
    }
    @Test fun unequalAndTied() {
        assertEquals(2.5,row("0,10","0,0,0,10").wasserstein!!,1e-10)
        assertEquals(0.0,row("1,2","2,2,1,1").wasserstein!!,0.0)
    }
    @Test fun negativeValues() {
        assertEquals(3.0,row("-4,-2","0").wasserstein!!,1e-10)
    }
    @Test fun categories() {
        assertEquals(1.0,row("a,a","b").jsBits!!,1e-10)
        assertEquals(0.0,row("a,b","b,a").jsBits!!,1e-10)
        assertEquals(0.311278124459,row("a,b","a").jsBits!!,1e-10)
    }
    @Test fun customLimits() {
        val r = row("a,b","a").copy(psi=0.2,shiftSupported=true)
        assertEquals("Low",AlertThreshold(0.2,0.3,0.4).classify(r).severity)
        assertFalse(AlertThreshold(0.3,0.4,0.5).classify(r).driftDetected)
    }
    @Test fun missingValues() {
        val r = row("1,,2","3,bad")
        assertEquals(2,r.referenceCount)
        assertEquals(1,r.currentCount)
        assertEquals(1,r.currentExcluded)
    }
    @Test fun realDataWhenProvided() {
        val folder = System.getenv("BANK_CSV_DIR")
        org.junit.Assume.assumeTrue(!folder.isNullOrBlank())
        fun load(name:String) = File(folder,name+".csv").reader().use { parseCsvRows(it) }
        val a = load("reference")
        val b = load("current")
        assertEquals(5000,a.size)
        assertEquals(5000,b.size)
        val report = detectDrift(a,b)
        assertEquals(17,report.size)
        assertTrue(detectDrift(a,a).all { !it.driftDetected && (it.jsBits ?: it.wasserstein) == 0.0 })
        report.forEach { println("BANK ${it.feature} ${it.psi} ${it.severity} ${it.jsBits ?: it.wasserstein}") }
    }
}
