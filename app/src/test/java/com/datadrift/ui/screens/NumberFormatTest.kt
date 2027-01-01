package com.datadrift.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class NumberFormatTest {
    @Test fun tilesNeverNeedAnExponentThatCouldBeCutOff() {
        assertEquals(listOf("0", "<0.001", "0.341", "11.17", "107.4", "1,092", "102,127"),
            listOf(0.0, 3.36e-141, 0.3414, 11.1668, 107.392, 1092.47, 102127.0).map(::brief))
    }
}
