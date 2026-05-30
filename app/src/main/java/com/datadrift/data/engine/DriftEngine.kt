package com.datadrift.data.engine

import android.R.attr.type
import com.datadrift.data.analysis.DataQualityIssue
import com.datadrift.data.analysis.FeatureStatistics
import com.datadrift.data.analysis.StatisticsCalculator
import com.datadrift.data.model.DriftResult
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

// ──────────────────────────────────────────────────────────────────────────────
// PSI  –  Numerical
// ──────────────────────────────────────────────────────────────────────────────
fun calculatePsiNumeric(expected: List<Double>, actual: List<Double>, bins: Int = 10): Double {
    if (expected.isEmpty() || actual.isEmpty()) return 0.0

    val sortedExpected = expected.sorted()
    val breakpoints = (0..bins).map { i ->
        val index = (i * (sortedExpected.size - 1) / bins).coerceIn(0, sortedExpected.lastIndex)
        sortedExpected[index]
    }

    var psi = 0.0
    for (i in 0 until breakpoints.lastIndex) {
        val lo = breakpoints[i]; val hi = breakpoints[i + 1]
        var expCount = expected.count { it >= lo && it < hi }.toDouble() / expected.size
        var actCount = actual.count  { it >= lo && it < hi }.toDouble() / actual.size
        if (expCount == 0.0) expCount = 0.0001
        if (actCount == 0.0) actCount = 0.0001
        psi += (expCount - actCount) * ln(expCount / actCount)
    }
    return psi
}

// ──────────────────────────────────────────────────────────────────────────────
// PSI  –  Categorical
// ──────────────────────────────────────────────────────────────────────────────
fun calculatePsiCategorical(expected: List<String>, actual: List<String>): Double {
    if (expected.isEmpty() || actual.isEmpty()) return 0.0

    val expCounts = expected.groupBy { it }.mapValues { it.value.size.toDouble() / expected.size }
    val actCounts = actual.groupBy  { it }.mapValues { it.value.size.toDouble() / actual.size  }
    val allCats   = expCounts.keys + actCounts.keys

    return allCats.sumOf { cat ->
        val exp = expCounts.getOrDefault(cat, 0.0001)
        val act = actCounts.getOrDefault(cat, 0.0001)
        (exp - act) * ln(exp / act)
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// KS Statistic (two-sample)
// ──────────────────────────────────────────────────────────────────────────────
fun ksTwoSample(ref: List<Double>, cur: List<Double>): Pair<Double, Double> {
    val sortedRef = ref.sorted(); val sortedCur = cur.sorted()
    val n1 = sortedRef.size.toDouble(); val n2 = sortedCur.size.toDouble()
    val combined = (ref + cur).sorted()

    var maxDiff = 0.0
    for (x in combined) {
        val cdf1 = sortedRef.count { it <= x } / n1
        val cdf2 = sortedCur.count { it <= x } / n2
        maxDiff  = maxOf(maxDiff, abs(cdf1 - cdf2))
    }

    // Approximate p-value via Kolmogorov distribution
    val en    = sqrt((n1 * n2) / (n1 + n2))
    val lambda = (en + 0.12 + 0.11 / en) * maxDiff
    val pValue = 2.0 * (1..100).sumOf { j ->
        val sign = if (j % 2 == 0) 1.0 else -1.0
        sign * Math.exp(-2.0 * j * j * lambda * lambda)
    }.coerceIn(0.0, 1.0)

    return Pair(maxDiff, pValue)
}

// ──────────────────────────────────────────────────────────────────────────────
// Severity
// ──────────────────────────────────────────────────────────────────────────────
fun getSeverity(psi: Double): String = when {
    psi < 0.1 -> "No Drift"
    psi < 0.2 -> "Low"
    psi < 0.5 -> "Medium"
    else      -> "High"
}

// ──────────────────────────────────────────────────────────────────────────────
// Main detect function
// ──────────────────────────────────────────────────────────────────────────────
fun detectDrift(
    referenceRows: List<Map<String, String>>,
    currentRows  : List<Map<String, String>>
): List<DriftResult> {
    if (referenceRows.isEmpty() || currentRows.isEmpty()) return emptyList()

    val columns = referenceRows.first().keys

    return columns.mapNotNull { col ->
        // Try numerical first
        val refNum = referenceRows.mapNotNull { it[col]?.toDoubleOrNull() }
        val curNum = currentRows.mapNotNull  { it[col]?.toDoubleOrNull() }

        if (refNum.size >= referenceRows.size / 2) {
            // Numerical
            val psi = calculatePsiNumeric(refNum, curNum)
            val (_, pValue) = ksTwoSample(refNum, curNum)
            val severity = getSeverity(psi)
            DriftResult(
                feature       = col,
                type          = "Numerical",
                ksPValue      = "%.5f".format(pValue),
                psi           = "%.4f".format(psi).toDouble(),
                severity      = severity,
                driftDetected = severity != "No Drift"
            )
        } else {
            // Categorical
            val refCat = referenceRows.mapNotNull { it[col]?.takeIf { v -> v.isNotBlank() } }
            val curCat = currentRows.mapNotNull  { it[col]?.takeIf { v -> v.isNotBlank() } }
            if (refCat.isEmpty() || curCat.isEmpty()) return@mapNotNull null

            val psi = calculatePsiCategorical(refCat, curCat)
            val severity = getSeverity(psi)
            DriftResult(
                feature       = col,
                type          = "Categorical",
                ksPValue      = "NA",
                psi           = "%.4f".format(psi).toDouble(),
                severity      = severity,
                driftDetected = severity != "No Drift"
            )

        }

    }
}
