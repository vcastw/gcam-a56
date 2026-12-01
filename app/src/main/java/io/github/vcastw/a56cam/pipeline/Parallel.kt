package io.github.vcastw.a56cam.pipeline

import java.util.stream.IntStream

/** Splits [0, count) into bands and runs [body] on all CPU cores. */
internal object Parallel {
    private val bands: Int = (Runtime.getRuntime().availableProcessors() * 4).coerceAtLeast(1)

    fun forRange(count: Int, body: (from: Int, to: Int) -> Unit) {
        if (count <= 0) return
        val n = minOf(bands, count)
        IntStream.range(0, n).parallel().forEach { b ->
            val from = (count.toLong() * b / n).toInt()
            val to = (count.toLong() * (b + 1) / n).toInt()
            if (from < to) body(from, to)
        }
    }
}
