import com.datadrift.data.engine.detectDrift
import java.util.Random
import kotlin.math.exp
import kotlin.system.measureTimeMillis

/** Generated file pairs with a known answer. Prints how often each rule flags drift. */
private typealias Source = (Random) -> Any

fun main(args: Array<String>) {
    val trials = args.firstOrNull()?.toInt() ?: 1000
    val sizes = listOf(30, 50, 100, 200, 500, 1000, 5000)
    fun pick(vararg shares: Double): Source = { r ->
        var left = r.nextDouble()
        "ABCDE"[shares.indexOfFirst { left -= it; left < 0 }.coerceAtLeast(0)]
    }
    val normal: Source = { it.nextGaussian() }
    val even = pick(.2, .2, .2, .2, .2)
    val cases = listOf(
        Triple("Unchanged normal", normal, normal),
        Triple("Unchanged skewed", { r: Random -> exp(r.nextGaussian()) }, { r: Random -> exp(r.nextGaussian()) }),
        Triple("Unchanged counts 0-4", { r: Random -> r.nextInt(5) }, { r: Random -> r.nextInt(5) }),
        Triple("Unchanged categories", even, even),
        Triple("Unchanged 10% blank", { r: Random -> if (r.nextInt(10) == 0) "" else r.nextGaussian() },
            { r: Random -> if (r.nextInt(10) == 0) "" else r.nextGaussian() }),
        Triple("Mean +1 SD", normal, { r: Random -> r.nextGaussian() + 1 }),
        Triple("Mean +0.5 SD", normal, { r: Random -> r.nextGaussian() + .5 }),
        Triple("Spread x2", normal, { r: Random -> r.nextGaussian() * 2 }),
        Triple("Category 20% to 50%", even, pick(.5, .125, .125, .125, .125)),
        Triple("Blank 0% to 20%", normal, { r: Random -> if (r.nextInt(5) == 0) "" else r.nextGaussian() })
    )
    println("| Case | Rule | " + sizes.joinToString(" | ") + " |")
    println("|---|---|" + "---:|".repeat(sizes.size))
    for ((name, reference, current) in cases) {
        val old = mutableListOf<String>()
        val new = mutableListOf<String>()
        for (size in sizes) {
            val random = Random(1000L + size)
            fun rows(source: Source) = List(size) { mapOf("x" to source(random).toString()) }
            val results = List(trials) { detectDrift(rows(reference), rows(current)).single() }
            fun percent(count: Int) = "%.1f%%".format(java.util.Locale.US, 100.0 * count / trials)
            old += percent(results.count { it.psi >= 0.1 })
            new += percent(results.count { it.driftDetected })
        }
        println("| $name | PSI only | " + old.joinToString(" | ") + " |")
        println("| | Current | " + new.joinToString(" | ") + " |")
    }
    // Largest accepted input: 100,000 rows by 3 columns in each file.
    val random = Random(9)
    fun big(shift: Double) = List(100_000) {
        mapOf("a" to "${random.nextGaussian() + shift}", "b" to "${random.nextGaussian() + shift}", "c" to "${random.nextInt(5)}")
    }
    val a = big(0.0); val b = big(1.0)
    println("\nLargest input: ${List(3) { measureTimeMillis { detectDrift(a, b) } }.sorted()[1]} ms")
}
