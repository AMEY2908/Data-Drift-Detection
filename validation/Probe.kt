import com.datadrift.data.engine.*
import kotlin.random.Random
import kotlin.system.measureNanoTime

fun main(args: Array<String>) {
    if (args.firstOrNull() == "bench") {
        for (size in listOf(1000, 10000, 100000)) {
            val rng = Random(123)
            val a = List(size) { rng.nextDouble() }
            val b = List(size) { rng.nextDouble() + 0.01 }
            fun run() = calculatePsiNumeric(a,b) + ksTwoSample(a,b).first
            repeat(3) { check(run().isFinite()) }
            val times = List(7) { measureNanoTime { check(run().isFinite()) } / 1e6 }.sorted()
            println("$size,${times[3]}")
        }
        return
    }
    generateSequence(::readLine).forEach { line ->
        val (a,b) = line.split('|').map { part -> part.split(',').map(String::toDouble) }
        val (d,p) = ksTwoSample(a,b)
        println("$d,$p,${calculatePsiNumeric(a,b)},${calculatePsiCategorical(a.map { it.toString() }, b.map { it.toString() })}")
    }
}
