package io.github.vcastw.a56cam.pipeline

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Mixes a burst of photos into one cleaner photo, one photo at a time, so only the
 * reference photo and the current photo need to be in memory.
 *
 * Each tile of each new photo gets a weight: 1 when it matches the reference
 * (only noise differs), close to 0 when something moved (to avoid "ghosts").
 * Weights and shifts are blended smoothly between tile centers so no tile edges show.
 */
class BurstMerger(private val ref: YuvFrame, params: Params) {
    private val robustness = params.sanitized().mergeRobustness
    private val w = ref.width
    private val h = ref.height
    private val cw = ref.chromaWidth
    private val ch = ref.chromaHeight
    private val refPyramid = LumaPyramid(ref)

    /** Estimated brightness noise of a single photo (0..255 scale). */
    val noiseSigma: Float = estimateNoise(ref)

    private val ySum = FloatArray(w * h) { ref.y[it].u8().toFloat() }
    private val uSum = FloatArray(cw * ch) { ref.u[it].u8().toFloat() }
    private val vSum = FloatArray(cw * ch) { ref.v[it].u8().toFloat() }

    private val tile = Aligner.TILE
    private val cols = (w + tile - 1) / tile
    private val rows = (h + tile - 1) / tile
    private val weightSum = FloatArray(cols * rows) { 1f }

    var framesMerged: Int = 1
        private set

    /** Sum of all weights divided by tile count: how many photos were really used, on average. */
    val effectiveFrames: Float get() = weightSum.average().toFloat()

    fun add(alt: YuvFrame) {
        require(alt.width == w && alt.height == h) { "all photos in a burst must have the same size" }
        val al = Aligner.align(refPyramid, LumaPyramid(alt))
        val weights = tileWeights(al)
        for (i in weights.indices) weightSum[i] += weights[i]

        val lumaGrid = Grid(w, h, tile)
        Parallel.forRange(h) { from, to ->
            for (y in from until to) {
                val ry = lumaGrid.rowAt(y)
                val rowOut = y * w
                for (x in 0 until w) {
                    val cx = lumaGrid.colAt(x)
                    val wt = lumaGrid.interp(weights, cols, cx, ry)
                    if (wt <= 0.001f) continue
                    val sx = clampInt(x + lumaGrid.interpShift(al.dx, cols, cx, ry), 0, w - 1)
                    val sy = clampInt(y + lumaGrid.interpShift(al.dy, cols, cx, ry), 0, h - 1)
                    ySum[rowOut + x] += wt * alt.y[sy * w + sx].u8()
                }
            }
        }

        val chromaGrid = Grid(cw, ch, tile / 2)
        Parallel.forRange(ch) { from, to ->
            for (y in from until to) {
                val ry = chromaGrid.rowAt(y)
                val rowOut = y * cw
                for (x in 0 until cw) {
                    val cx = chromaGrid.colAt(x)
                    val wt = chromaGrid.interp(weights, cols, cx, ry)
                    if (wt <= 0.001f) continue
                    val sx = clampInt(x + (chromaGrid.interpShiftF(al.dx, cols, cx, ry) / 2f).roundToInt(), 0, cw - 1)
                    val sy = clampInt(y + (chromaGrid.interpShiftF(al.dy, cols, cx, ry) / 2f).roundToInt(), 0, ch - 1)
                    val src = sy * cw + sx
                    uSum[rowOut + x] += wt * alt.u[src].u8()
                    vSum[rowOut + x] += wt * alt.v[src].u8()
                }
            }
        }
        framesMerged++
    }

    /** The merged photo (before denoise, tone and sharpening). */
    fun result(): YuvFrame {
        val out = YuvFrame(w, h)
        val lumaGrid = Grid(w, h, tile)
        Parallel.forRange(h) { from, to ->
            for (y in from until to) {
                val ry = lumaGrid.rowAt(y)
                for (x in 0 until w) {
                    val ws = lumaGrid.interp(weightSum, cols, lumaGrid.colAt(x), ry)
                    out.y[y * w + x] = clampByte(ySum[y * w + x] / ws)
                }
            }
        }
        val chromaGrid = Grid(cw, ch, tile / 2)
        Parallel.forRange(ch) { from, to ->
            for (y in from until to) {
                val ry = chromaGrid.rowAt(y)
                for (x in 0 until cw) {
                    val ws = chromaGrid.interp(weightSum, cols, chromaGrid.colAt(x), ry)
                    out.u[y * cw + x] = clampByte(uSum[y * cw + x] / ws)
                    out.v[y * cw + x] = clampByte(vSum[y * cw + x] / ws)
                }
            }
        }
        return out
    }

    internal fun tileWeights(al: TileAlignment): FloatArray {
        // Two photos of the same scene differ by noise only: sigma * sqrt(2).
        // For Gaussian noise the expected mean absolute difference is ~0.8 of that.
        val sigmaDiff = max(noiseSigma * sqrt(2f), 0.5f)
        val expected = 0.8f * sigmaDiff
        val scale = robustness * sigmaDiff
        return FloatArray(al.distance.size) { i ->
            val excess = max(0f, al.distance[i] - expected)
            val r = excess / scale
            1f / (1f + r * r)
        }
    }

    /** Bilinear interpolation between tile centers. */
    private class Grid(size: Int, sizeY: Int, private val tile: Int) {
        private val half = tile / 2f
        private val maxCol = (size + tile - 1) / tile - 1
        private val maxRow = (sizeY + tile - 1) / tile - 1

        // Packed: index of left/top tile and fraction toward the next one.
        fun colAt(x: Int): Float = clampF((x - half) / tile, 0f, maxCol.toFloat())
        fun rowAt(y: Int): Float = clampF((y - half) / tile, 0f, maxRow.toFloat())

        fun interp(values: FloatArray, cols: Int, cx: Float, ry: Float): Float {
            val c0 = floor(cx).toInt()
            val r0 = floor(ry).toInt()
            val c1 = minOf(c0 + 1, maxCol)
            val r1 = minOf(r0 + 1, maxRow)
            val ax = cx - c0
            val ay = ry - r0
            val top = values[r0 * cols + c0] * (1 - ax) + values[r0 * cols + c1] * ax
            val bot = values[r1 * cols + c0] * (1 - ax) + values[r1 * cols + c1] * ax
            return top * (1 - ay) + bot * ay
        }

        fun interpShiftF(values: IntArray, cols: Int, cx: Float, ry: Float): Float {
            val c0 = floor(cx).toInt()
            val r0 = floor(ry).toInt()
            val c1 = minOf(c0 + 1, maxCol)
            val r1 = minOf(r0 + 1, maxRow)
            val ax = cx - c0
            val ay = ry - r0
            val top = values[r0 * cols + c0] * (1 - ax) + values[r0 * cols + c1] * ax
            val bot = values[r1 * cols + c0] * (1 - ax) + values[r1 * cols + c1] * ax
            return top * (1 - ay) + bot * ay
        }

        fun interpShift(values: IntArray, cols: Int, cx: Float, ry: Float): Int =
            interpShiftF(values, cols, cx, ry).roundToInt()

        private fun clampF(v: Float, lo: Float, hi: Float) = if (v < lo) lo else if (v > hi) hi else v
    }

    companion object {
        /**
         * Robust noise estimate: the median of differences between horizontal
         * neighbours, measured on flat-ish areas. Edges barely move the median.
         */
        fun estimateNoise(frame: YuvFrame): Float {
            val hist = IntArray(256)
            val w = frame.width
            var y = 2
            while (y < frame.height - 2) {
                val row = y * w
                var x = 2
                while (x < w - 2) {
                    val d = kotlin.math.abs(frame.y[row + x].u8() - frame.y[row + x + 1].u8())
                    hist[d]++
                    x += 3
                }
                y += 3
            }
            val total = hist.sum()
            if (total == 0) return 1f
            var acc = 0
            var median = 0
            for (i in hist.indices) {
                acc += hist[i]
                if (acc * 2 >= total) { median = i; break }
            }
            // For Gaussian noise: median(|a-b|) = 0.6745 * sigma * sqrt(2).
            return max(median / (0.6745f * sqrt(2f)), 0.5f)
        }
    }
}
