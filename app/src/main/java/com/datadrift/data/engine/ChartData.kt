package com.datadrift.data.engine

import com.datadrift.data.model.BoxStats
import com.datadrift.data.model.CurvePoint
import com.datadrift.data.model.Distribution
import com.datadrift.data.model.ShareBin
import java.math.BigDecimal
import java.math.MathContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.log2

private const val MAX_SINGLE_VALUES = 12
private const val CURVE_STEPS = 80

/** Short label: four significant digits, or two decimals and separators from 1,000 up. */
internal fun tidy(value: Double): String {
    if (value == 0.0) return "0"
    val size = abs(value)
    if (size >= 1e7 || size < 1e-3) return String.format(Locale.US, "%.2e", value)
    if (size >= 1000) return String.format(Locale.US, "%,.2f", value).trimEnd('0').trimEnd('.')
    return BigDecimal(value).round(MathContext(4)).stripTrailingZeros().toPlainString()
}

internal fun DoubleArray.nearestRank(percent: Int) = this[(percent.toLong() * size - 1).div(100).toInt()]

/** Both samples must be sorted and nonempty. Returns null when the range is too wide to draw. */
internal fun distribution(a: DoubleArray, b: DoubleArray): Distribution? {
    val pool = (a + b).apply { sort() }
    if (!(pool.last() - pool.first()).isFinite()) return null

    val values = LinkedHashSet<Double>()
    for (x in pool) if (values.size <= MAX_SINGLE_VALUES) values.add(x)
    val discrete = values.size <= MAX_SINGLE_VALUES

    // A few extreme values would squash every other bar, so fold them into the end bins.
    val q1 = pool.nearestRank(25)
    val q3 = pool.nearestRank(75)
    val reach = 3 * (q3 - q1)
    val low = if (discrete || reach == 0.0) pool.first() else maxOf(pool.first(), q1 - reach)
    val high = if (discrete || reach == 0.0) pool.last() else minOf(pool.last(), q3 + reach)
    val clipped = low > pool.first() || high < pool.last()

    val bins = if (discrete) {
        values.map { value ->
            ShareBin(tidy(value), a.count { it == value } / a.size.toDouble(), b.count { it == value } / b.size.toDouble())
        }
    } else {
        val count = (ceil(log2(minOf(a.size, b.size).toDouble())).toInt() + 1).coerceIn(6, 20)
        val width = (high - low) / count
        fun counts(sample: DoubleArray) = IntArray(count).also { bin ->
            for (x in sample) bin[((x - low) / width).toInt().coerceIn(0, count - 1)]++
        }
        val left = counts(a)
        val right = counts(b)
        List(count) { i ->
            val from = tidy(low + i * width)
            val to = tidy(if (i == count - 1) high else low + (i + 1) * width)
            val label = when {
                i == 0 && low > pool.first() -> "Below $to"
                i == count - 1 && high < pool.last() -> "$from or more"
                else -> "$from to $to"
            }
            ShareBin(label, left[i] / a.size.toDouble(), right[i] / b.size.toDouble())
        }
    }

    val curve = List(CURVE_STEPS + 1) { step ->
        val x = if (step == CURVE_STEPS) high else low + (high - low) * step / CURVE_STEPS
        CurvePoint(x, a.shareUpTo(x), b.shareUpTo(x))
    }
    val gap = pool.asSequence().distinct().map { CurvePoint(it, a.shareUpTo(it), b.shareUpTo(it)) }
        .maxByOrNull { abs(it.reference - it.current) }!!
    return Distribution(low, high, bins, discrete, clipped, curve, gap, boxStats(a), boxStats(b))
}

private fun DoubleArray.shareUpTo(x: Double): Double {
    var from = 0
    var to = size
    while (from < to) {
        val mid = (from + to) ushr 1
        if (this[mid] <= x) from = mid + 1 else to = mid
    }
    return from / size.toDouble()
}

private fun boxStats(sorted: DoubleArray): BoxStats {
    val q1 = sorted.nearestRank(25)
    val q3 = sorted.nearestRank(75)
    val fence = 1.5 * (q3 - q1)
    val inside = sorted.filter { it >= q1 - fence && it <= q3 + fence }
    return BoxStats(inside.first(), q1, sorted.nearestRank(50), q3, inside.last(), sorted.size - inside.size)
}

/** Keeps the largest rows by [weight] and folds the rest into one "Other" row. */
internal fun List<ShareBin>.withOther(limit: Int, weight: (ShareBin) -> Double): List<ShareBin> {
    val ranked = sortedByDescending(weight)
    if (size <= limit) return ranked
    val rest = ranked.drop(limit - 1)
    return ranked.take(limit - 1) +
        ShareBin("Other (${rest.size})", rest.sumOf { it.reference }, rest.sumOf { it.current }, rest.sumOf { it.psi })
}
