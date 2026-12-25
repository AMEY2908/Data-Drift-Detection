package com.datadrift.data.engine

import com.datadrift.data.model.DriftResult
import kotlin.math.*
import com.datadrift.data.model.ComparisonPoint

private fun sortedSample(values: List<Double>): DoubleArray {
    require(values.isNotEmpty() && values.all { it.isFinite() }) { "Expected a nonempty finite sample" }
    return values.toDoubleArray().apply { sort() }
}

// A small probability floor avoids log(0). Renormalize each distribution independently.
private fun psi(left: IntArray, right: IntArray): Double {
    fun probabilities(counts: IntArray): DoubleArray {
        val n = counts.sum().toDouble()
        val p = DoubleArray(counts.size) { max(counts[it] / n, 1e-4) }
        val total = p.sum()
        return DoubleArray(p.size) { p[it] / total }
    }
    val p = probabilities(left)
    val q = probabilities(right)
    return p.indices.sumOf { (p[it] - q[it]) * ln(p[it] / q[it]) }
}

fun calculatePsiNumeric(expected: List<Double>, actual: List<Double>, bins: Int = 10) =
    numericPsi(sortedSample(expected), sortedSample(actual), bins)

// Right-closed reference quantiles. Keep both out-of-range tails, even for a constant baseline.
private fun numericPsi(ref: DoubleArray, cur: DoubleArray, bins: Int): Double {
    require(bins >= 2) { "At least two bins required" }
    val k = min(bins, ref.size)
    val cuts = mutableListOf<Double>()
    for (i in 1..k) {
        val value = ref[((i.toLong() * ref.size - 1) / k).toInt()]
        if (cuts.lastOrNull() != value) cuts.add(value)
    }
    fun counts(sample: DoubleArray): IntArray {
        val count = IntArray(cuts.size + 2)
        var bin = 0
        for (value in sample) {
            while (bin < cuts.size && value > cuts[bin]) bin++
            count[if (value < ref.first()) 0 else bin + 1]++
        }
        return count
    }
    return psi(counts(ref), counts(cur))
}

fun calculatePsiCategorical(expected: List<String>, actual: List<String>): Double {
    require(expected.isNotEmpty() && actual.isNotEmpty()) { "Empty category sample" }
    val a = expected.groupingBy { it }.eachCount()
    val b = actual.groupingBy { it }.eachCount()
    val labels = (a.keys + b.keys).toList()
    return psi(IntArray(labels.size) { a[labels[it]] ?: 0 }, IntArray(labels.size) { b[labels[it]] ?: 0 })
}

fun ksTwoSample(ref: List<Double>, cur: List<Double>) = ksSorted(sortedSample(ref), sortedSample(cur))

// Advance both empirical CDFs past a tie before comparing. Integer gaps avoid boundary rounding.
private fun ksSorted(a: DoubleArray, b: DoubleArray): Pair<Double, Double> {
    val n = a.size
    val m = b.size
    var i = 0
    var j = 0
    var gap = 0L
    while (i < n && j < m) {
        val x = min(a[i], b[j])
        while (i < n && a[i] <= x) i++
        while (j < m && b[j] <= x) j++
        gap = max(gap, abs(i.toLong() * m - j.toLong() * n))
    }
    // Once one sample is exhausted the remaining gap can only decrease.
    val product = n.toLong() * m
    val d = gap.toDouble() / product
    val p = when {
        gap == 0L -> 1.0
        product <= 100_000L -> exactTail(n, m, gap)
        else -> limitingTail(d * sqrt(product.toDouble() / (n.toDouble() + m)))
    }
    return d to p.coerceIn(0.0, 1.0)
}

// Continuous-null probability of having touched the boundary along a random label path.
private fun exactTail(n: Int, m: Int, gap: Long): Double {
    val dp = DoubleArray(m + 1)
    for (i in 0..n) for (j in 0..m) {
        if (i == 0 && j == 0) continue
        dp[j] = if (abs(i.toLong() * m - j.toLong() * n) >= gap) 1.0
        else (i * dp[j] + j * (if (j == 0) 0.0 else dp[j - 1])) / (i + j)
    }
    return dp[m]
}

private fun limitingTail(z: Double): Double {
    // Complementary theta series avoids cancellation at small z.
    if (z < 0.82) {
        val scale = PI * PI / (8 * z * z)
        return 1 - sqrt(2 * PI) / z * (1..6).sumOf { exp(-scale * (2 * it - 1) * (2 * it - 1)) }
    }
    return 2 * (1..12).sumOf { (if (it % 2 == 1) 1.0 else -1.0) * exp(-2.0 * it * it * z * z) }
}

fun getSeverity(psi: Double): String = when {
    psi < 0.1 -> "No Drift"
    psi < 0.2 -> "Low"
    psi < 0.5 -> "Medium"
    else -> "High"
}

private fun List<String>.numbers() = mapNotNull { it.toDoubleOrNull()?.takeIf(Double::isFinite) }

fun detectDrift(
    referenceRows: List<Map<String, String>>,
    currentRows: List<Map<String, String>>
): List<DriftResult> {
    if (referenceRows.isEmpty() || currentRows.isEmpty()) return emptyList()
    val columns = referenceRows.first().keys
    val currentColumns = currentRows.first().keys
    require(columns.isNotEmpty()) { "Reference CSV has no columns." }
    require(columns == currentColumns) {
        fun describe(names: Set<String>) = names.joinToString(limit = 4) {
            val clean = it.replace('\n', ' ').replace('\r', ' ')
            if (clean.length > 36) clean.take(35) + "…" else clean
        }
        val missing = columns - currentColumns
        val extra = currentColumns - columns
        buildString {
            append("CSV headers differ.")
            if (missing.isNotEmpty()) append("\nOnly in Reference — " + describe(missing))
            if (extra.isNotEmpty()) append("\nOnly in Current — " + describe(extra))
            append("\nSelect a matching pair or check spelling and capitalization.")
        }
    }
    require(referenceRows.all { it.keys == columns } && currentRows.all { it.keys == columns }) {
        "A data row has different columns from its header."
    }
    return columns.map { name ->
        fun values(rows: List<Map<String, String>>) =
            rows.mapNotNull { it.getValue(name).trim().takeIf(String::isNotEmpty) }
        val ref = values(referenceRows)
        val cur = values(currentRows)
        val error = "Column '$name' needs usable values in both files."
        require(ref.isNotEmpty() && cur.isNotEmpty()) { error }
        val numbers = ref.numbers()
        val numeric = numbers.size * 2 >= ref.size
        val score: Double
        var p = "NA"
        var distance: Double? = null
        var divergence: Double? = null
        val points: List<ComparisonPoint>
        var refCount = ref.size
        var curCount = cur.size
        if (numeric) {
            val other = cur.numbers()
            require(other.isNotEmpty()) { error }
            val a = sortedSample(numbers)
            val b = sortedSample(other)
            score = numericPsi(a, b, 10)
            p = ksSorted(a, b).second.toString()
            distance = earthDistance(a,b)
            points = listOf(10,25,50,75,90).map { percent ->
                fun DoubleArray.quantile() = this[(percent.toLong()*size-1).div(100).toInt()]
                ComparisonPoint("P$percent",a.quantile(),b.quantile())
            }
            refCount = a.size
            curCount = b.size
        } else {
            score = calculatePsiCategorical(ref, cur)
            val a = ref.groupingBy { it }.eachCount()
            val b = cur.groupingBy { it }.eachCount()
            val shares = (a.keys + b.keys).map {
                ComparisonPoint(it, (a[it] ?: 0)/ref.size.toDouble(), (b[it] ?: 0)/cur.size.toDouble())
            }
            divergence = shares.sumOf {
                val mid = (it.reference + it.current)/2
                fun term(x: Double) = if (x == 0.0) 0.0 else x * log2(x/mid)
                (term(it.reference) + term(it.current))/2
            }.coerceIn(0.0,1.0)
            points = shares.sortedByDescending { abs(it.current-it.reference) }.take(5)
        }
        val severity = getSeverity(score)
        DriftResult(name, if (numeric) "Numerical" else "Categorical", p, score, severity,
            severity != "No Drift", referenceRows.size - refCount, currentRows.size - curCount,
            distance, divergence, refCount, curCount, points)
    }
}

// Integral of the absolute empirical CDF difference between successive observations.
private fun earthDistance(a: DoubleArray, b: DoubleArray): Double {
    var i = 0
    var j = 0
    var last = min(a.first(), b.first())
    var area = 0.0
    while (i < a.size || j < b.size) {
        val x = min(a.getOrElse(i) { Double.POSITIVE_INFINITY }, b.getOrElse(j) { Double.POSITIVE_INFINITY })
        val weight = abs(i.toLong()*b.size - j.toLong()*a.size).toDouble() / a.size / b.size
        val gap = x-last
        area += if (gap.isFinite()) weight*gap else x*weight-last*weight
        while (i<a.size && a[i]==x) i++
        while (j<b.size && b[j]==x) j++
        last = x
    }
    require(area.isFinite()) { "Numerical distance exceeds range. Rescale this column." }
    return area
}
