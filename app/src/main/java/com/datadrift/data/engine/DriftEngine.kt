package com.datadrift.data.engine

import com.datadrift.data.model.DriftResult
import kotlin.math.*
import kotlin.random.Random
import com.datadrift.data.model.ComparisonPoint
import com.datadrift.data.model.ShareBin

private fun sortedSample(values: List<Double>): DoubleArray {
    require(values.isNotEmpty() && values.all { it.isFinite() }) { "Expected a nonempty finite sample" }
    return values.toDoubleArray().apply { sort() }
}

// A small probability floor avoids log(0). Renormalize each distribution independently.
private fun psi(left: IntArray, right: IntArray): Double = psiParts(left, right).sum()

private fun psiParts(left: IntArray, right: IntArray): DoubleArray {
    fun probabilities(counts: IntArray): DoubleArray {
        val n = counts.sum().toDouble()
        val p = DoubleArray(counts.size) { max(counts[it] / n, 1e-4) }
        val total = p.sum()
        return DoubleArray(p.size) { p[it] / total }
    }
    val p = probabilities(left)
    val q = probabilities(right)
    return DoubleArray(p.size) { (p[it] - q[it]) * ln(p[it] / q[it]) }
}

fun calculatePsiNumeric(expected: List<Double>, actual: List<Double>, bins: Int = 10) =
    numericPsi(sortedSample(expected), sortedSample(actual), bins)

// Right-closed reference quantiles. Keep both out-of-range tails, even for a constant baseline.
private fun numericPsi(ref: DoubleArray, cur: DoubleArray, bins: Int): Double {
    val cuts = referenceCuts(ref, bins)
    return psi(binCounts(ref, cuts, ref.first()), binCounts(cur, cuts, ref.first()))
}

private fun referenceCuts(ref: DoubleArray, bins: Int): List<Double> {
    require(bins >= 2) { "At least two bins required" }
    val k = min(bins, ref.size)
    val cuts = mutableListOf<Double>()
    for (i in 1..k) {
        val value = ref[((i.toLong() * ref.size - 1) / k).toInt()]
        if (cuts.lastOrNull() != value) cuts.add(value)
    }
    return cuts
}

private fun binCounts(sample: DoubleArray, cuts: List<Double>, lowest: Double): IntArray {
    val count = IntArray(cuts.size + 2)
    var bin = 0
    for (value in sample) {
        while (bin < cuts.size && value > cuts[bin]) bin++
        count[if (value < lowest) 0 else bin + 1]++
    }
    return count
}

// The same bins that numericPsi scores, with a label and a contribution for each.
private fun numericPsiBins(ref: DoubleArray, cur: DoubleArray): List<ShareBin> {
    val lowest = ref.first()
    val cuts = referenceCuts(ref, 10)
    val left = binCounts(ref, cuts, lowest)
    val right = binCounts(cur, cuts, lowest)
    val parts = psiParts(left, right)
    return parts.indices.map { i ->
        val label = when (i) {
            0 -> "Below ${tidy(lowest)}"
            parts.lastIndex -> "Above ${tidy(cuts.last())}"
            1 -> if (cuts[0] == lowest) tidy(lowest) else "${tidy(lowest)} to ${tidy(cuts[0])}"
            else -> "${tidy(cuts[i - 2])} to ${tidy(cuts[i - 1])}"
        }
        ShareBin(label, left[i] / ref.size.toDouble(), right[i] / cur.size.toDouble(), parts[i])
    }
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

/** The files do not have the same columns. [unmatched] names those found in only one of them. */
class HeaderMismatch(message: String, val unmatched: Set<String>, val shared: Int) : IllegalArgumentException(message)

fun detectDrift(
    referenceRows: List<Map<String, String>>,
    currentRows: List<Map<String, String>>,
    setup: ColumnSetup = ColumnSetup(),
    /** Called before each column with its number and the total. May throw to stop the analysis. */
    onColumn: (Int, Int) -> Unit = { _, _ -> }
): List<DriftResult> {
    if (referenceRows.isEmpty() || currentRows.isEmpty()) return emptyList()
    val header = referenceRows.first().keys
    val currentHeader = currentRows.first().keys
    require(header.isNotEmpty()) { "Reference CSV has no columns." }
    // Skipped columns do not have to exist in both files.
    val columns = header - setup.skipped
    val currentColumns = currentHeader - setup.skipped
    require(columns.isNotEmpty() || currentColumns.isNotEmpty()) { "Every column is skipped. Choose at least one to compare." }
    if (columns != currentColumns) {
        fun describe(names: Set<String>) = names.joinToString(limit = 4) {
            val clean = it.replace('\n', ' ').replace('\r', ' ')
            if (clean.length > 36) clean.take(35) + "…" else clean
        }
        val missing = columns - currentColumns
        val extra = currentColumns - columns
        val message = buildString {
            append("Some columns are in only one file.")
            if (missing.isNotEmpty()) append("\nOnly in Reference — " + describe(missing))
            if (extra.isNotEmpty()) append("\nOnly in Current — " + describe(extra))
            append("\nCheck spelling and capitalization, or compare without these columns.")
        }
        throw HeaderMismatch(message, missing + extra, shared = (columns intersect currentColumns).size)
    }
    require(referenceRows.all { it.keys == header } && currentRows.all { it.keys == currentHeader }) {
        "A data row has different columns from its header."
    }
    return columns.mapIndexed { i, name ->
        onColumn(i + 1, columns.size)
        compareColumn(name, referenceRows, currentRows, setup.types[name])
    }
}

private fun compareColumn(
    name: String,
    referenceRows: List<Map<String, String>>,
    currentRows: List<Map<String, String>>,
    chosenType: ColumnType?
): DriftResult {
    fun values(rows: List<Map<String, String>>) =
        rows.mapNotNull { it.getValue(name).trim().takeIf(String::isNotEmpty) }
    val ref = values(referenceRows)
    val cur = values(currentRows)
    // Fall back to Current for the type when Reference is blank.
    val typeSource = ref.ifEmpty { cur }
    val numeric = typeSource.isNotEmpty() && (chosenType ?: detectType(typeSource)) == ColumnType.NUMBER
    val a = if (numeric) ref.numbers().toDoubleArray().apply { sort() } else null
    val b = if (numeric) cur.numbers().toDoubleArray().apply { sort() } else null
    val refCount = a?.size ?: ref.size
    val curCount = b?.size ?: cur.size

    // The usable share is a second, two-category comparison. Split the 5% budget when it runs.
    val usable = intArrayOf(refCount, referenceRows.size - refCount)
    val usableNow = intArrayOf(curCount, currentRows.size - curCount)
    val hasMissing = usable[1] + usableNow[1] > 0
    val alpha = if (hasMissing) 0.025 else 0.05
    val missingPsi = if (hasMissing) psi(usable, usableNow) else 0.0
    val missingSupported = hasMissing && categoriesExceedChance(usable, usableNow, missingPsi, alpha)

    val base = DriftResult(
        feature = name,
        type = when { typeSource.isEmpty() -> "Empty"; numeric -> "Numerical"; else -> "Categorical" },
        ksPValue = "NA", psi = 0.0, severity = "No Drift", driftDetected = false,
        referenceExcluded = usable[1], currentExcluded = usableNow[1],
        referenceCount = refCount, currentCount = curCount,
        shiftSupported = false, missingPsi = missingPsi, missingSupported = missingSupported
    )
    val issue = when {
        refCount == 0 && curCount == 0 -> "No usable values in either file."
        refCount == 0 -> "No usable values in Reference."
        curCount == 0 -> "No usable values in Current."
        else -> null
    }
    val result = if (issue != null) base.copy(issue = issue) else try {
        if (a != null && b != null) compareNumbers(base, a, b, alpha) else compareCategories(base, ref, cur, alpha)
    } catch (e: IllegalArgumentException) {
        // One unusable column must not discard the rest of the report.
        base.copy(issue = e.message ?: "This column could not be compared.")
    }
    return result.graded(0.1, 0.2, 0.5)
}

private fun compareNumbers(base: DriftResult, a: DoubleArray, b: DoubleArray, alpha: Double): DriftResult {
    val score = numericPsi(a, b, 10)
    return base.copy(
        ksPValue = ksSorted(a, b).second.toString(),
        psi = score,
        wasserstein = earthDistance(a, b),
        comparison = listOf(10, 25, 50, 75, 90).map { ComparisonPoint("P$it", a.nearestRank(it), b.nearestRank(it)) },
        shiftSupported = numbersExceedChance(a, b, score, alpha),
        distribution = distribution(a, b),
        psiBins = numericPsiBins(a, b)
    )
}

private fun compareCategories(base: DriftResult, ref: List<String>, cur: List<String>, alpha: Double): DriftResult {
    val a = ref.groupingBy { it }.eachCount()
    val b = cur.groupingBy { it }.eachCount()
    val labels = (a.keys + b.keys).toList()
    val left = IntArray(labels.size) { a[labels[it]] ?: 0 }
    val right = IntArray(labels.size) { b[labels[it]] ?: 0 }
    val parts = psiParts(left, right)
    val score = parts.sum()
    val shares = labels.indices.map {
        ShareBin(labels[it], left[it] / ref.size.toDouble(), right[it] / cur.size.toDouble(), parts[it])
    }
    val divergence = shares.sumOf {
        val mid = (it.reference + it.current) / 2
        fun term(x: Double) = if (x == 0.0) 0.0 else x * log2(x / mid)
        (term(it.reference) + term(it.current)) / 2
    }.coerceIn(0.0, 1.0)
    return base.copy(
        psi = score,
        jsBits = divergence,
        shiftSupported = categoriesExceedChance(left, right, score, alpha),
        categories = shares.withOther(8) { abs(it.current - it.reference) },
        psiBins = shares.withOther(8) { it.psi }
    )
}

/**
 * Seeded permutation test. If both files came from one source, any split of the pooled rows is
 * equally likely, so a real shift should beat nearly every random split. Stops once the answer is clear.
 */
private fun exceedsChance(observed: Double, alpha: Double, shuffledPsi: (Random) -> Double): Boolean {
    if (observed <= 0.0) return false
    val rounds = 999
    val allowed = (alpha * (rounds + 1)).roundToInt() - 1
    val target = observed - 1e-9 * max(1.0, observed)
    val random = Random(42)
    var hits = 0
    for (round in 1..rounds) {
        if (shuffledPsi(random) >= target && ++hits > allowed) return false
        if (round == 199 && hits == 0) return true
    }
    return true
}

private fun numbersExceedChance(a: DoubleArray, b: DoubleArray, observed: Double, alpha: Double): Boolean {
    val pool = (a + b).apply { sort() }
    val left = DoubleArray(a.size)
    val right = DoubleArray(b.size)
    return exceedsChance(observed, alpha) { random ->
        // Selection sampling walks the sorted pool, so both halves stay sorted.
        var i = 0
        for (k in pool.indices) {
            if (random.nextInt(pool.size - k) < left.size - i) left[i++] = pool[k] else right[k - i] = pool[k]
        }
        numericPsi(left, right, 10)
    }
}

private fun categoriesExceedChance(a: IntArray, b: IntArray, observed: Double, alpha: Double): Boolean {
    val leftSize = a.sum()
    val poolSize = leftSize + b.sum()
    return exceedsChance(observed, alpha) { random ->
        val left = IntArray(a.size)
        var seen = 0
        var taken = 0
        for (label in a.indices) repeat(a[label] + b[label]) {
            if (random.nextInt(poolSize - seen++) < leftSize - taken) { taken++; left[label]++ }
        }
        psi(left, IntArray(a.size) { a[it] + b[it] - left[it] })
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
