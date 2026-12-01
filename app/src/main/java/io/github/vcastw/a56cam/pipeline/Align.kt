package io.github.vcastw.a56cam.pipeline

import kotlin.math.abs
import kotlin.math.ceil

/**
 * Finds how far each part of a photo moved compared with the reference photo.
 *
 * Coarse-to-fine search on a brightness pyramid:
 * 1. one global shift at 1/16 size (catches big hand movement),
 * 2. one shift per tile at 1/4 size,
 * 3. a small final correction per tile at full size.
 *
 * The approach follows the published HDR+ burst paper (Hasinoff et al., 2016);
 * this implementation is our own and much simpler.
 */
class LumaPyramid(frame: YuvFrame) {
    val w0 = frame.width
    val h0 = frame.height
    val y0: ByteArray = frame.y
    val w1 = w0 / 4
    val h1 = h0 / 4
    val l1: IntArray = downsampleBytes(frame.y, w0, h0, 4)
    val w2 = w1 / 4
    val h2 = h1 / 4
    val l2: IntArray = downsampleInts(l1, w1, h1, 4)

    companion object {
        fun downsampleBytes(src: ByteArray, w: Int, h: Int, f: Int): IntArray {
            val ow = w / f
            val oh = h / f
            val out = IntArray(ow * oh)
            val area = f * f
            Parallel.forRange(oh) { from, to ->
                for (oy in from until to) {
                    for (ox in 0 until ow) {
                        var s = 0
                        val bx = ox * f
                        for (dy in 0 until f) {
                            val row = (oy * f + dy) * w + bx
                            for (dx in 0 until f) s += src[row + dx].u8()
                        }
                        out[oy * ow + ox] = s / area
                    }
                }
            }
            return out
        }

        fun downsampleInts(src: IntArray, w: Int, h: Int, f: Int): IntArray {
            val ow = maxOf(1, w / f)
            val oh = maxOf(1, h / f)
            val out = IntArray(ow * oh)
            for (oy in 0 until oh) for (ox in 0 until ow) {
                var s = 0
                var n = 0
                for (dy in 0 until f) for (dx in 0 until f) {
                    val x = ox * f + dx
                    val y = oy * f + dy
                    if (x < w && y < h) { s += src[y * w + x]; n++ }
                }
                out[oy * ow + ox] = if (n > 0) s / n else 0
            }
            return out
        }
    }
}

/** Per-tile shift (in full-size pixels) and how different the tile still looks after shifting. */
class TileAlignment(
    val tileSize: Int,
    val cols: Int,
    val rows: Int,
    val dx: IntArray,
    val dy: IntArray,
    /** Mean absolute brightness difference after alignment (0..255). */
    val distance: FloatArray,
)

object Aligner {
    const val TILE = 64
    private const val GLOBAL_RADIUS = 6 // at 1/16 size -> up to 96 px
    private const val TILE_RADIUS_L1 = 3 // at 1/4 size -> +-12 px around the global shift
    private const val REFINE_RADIUS = 2 // at full size

    fun align(ref: LumaPyramid, alt: LumaPyramid): TileAlignment {
        require(ref.w0 == alt.w0 && ref.h0 == alt.h0) { "frames must have the same size" }
        val (gx, gy) = globalShift(ref, alt)
        val cols = ceil(ref.w0 / TILE.toDouble()).toInt()
        val rows = ceil(ref.h0 / TILE.toDouble()).toInt()
        val dx = IntArray(cols * rows)
        val dy = IntArray(cols * rows)
        val dist = FloatArray(cols * rows)
        Parallel.forRange(rows) { from, to ->
            for (r in from until to) for (c in 0 until cols) {
                val i = r * cols + c
                // Level 1 (1/4 size): tile is TILE/4 wide.
                val t1 = TILE / 4
                var best = Long.MAX_VALUE
                var bx = gx * 4
                var by = gy * 4
                for (sy in -TILE_RADIUS_L1..TILE_RADIUS_L1) for (sx in -TILE_RADIUS_L1..TILE_RADIUS_L1) {
                    val cx = gx * 4 + sx
                    val cy = gy * 4 + sy
                    val s = sadInts(ref.l1, alt.l1, ref.w1, ref.h1, c * t1, r * t1, t1, cx, cy)
                    if (s < best) { best = s; bx = cx; by = cy }
                }
                // Full size refinement around the level 1 answer.
                var best0 = Long.MAX_VALUE
                var fx = bx * 4
                var fy = by * 4
                var bestCount = 1
                for (sy in -REFINE_RADIUS..REFINE_RADIUS) for (sx in -REFINE_RADIUS..REFINE_RADIUS) {
                    val cx = bx * 4 + sx
                    val cy = by * 4 + sy
                    val (s, n) = sadBytes(ref.y0, alt.y0, ref.w0, ref.h0, c * TILE, r * TILE, TILE, cx, cy)
                    if (s < best0) { best0 = s; fx = cx; fy = cy; bestCount = n }
                }
                dx[i] = fx
                dy[i] = fy
                dist[i] = best0.toFloat() / bestCount
            }
        }
        return TileAlignment(TILE, cols, rows, dx, dy, dist)
    }

    /** Best whole-picture shift at 1/16 size, in 1/16-size pixels. */
    internal fun globalShift(ref: LumaPyramid, alt: LumaPyramid): Pair<Int, Int> {
        val w = ref.w2
        val h = ref.h2
        val margin = GLOBAL_RADIUS
        if (w <= 2 * margin + 2 || h <= 2 * margin + 2) return 0 to 0
        var best = Long.MAX_VALUE
        var bx = 0
        var by = 0
        for (sy in -GLOBAL_RADIUS..GLOBAL_RADIUS) for (sx in -GLOBAL_RADIUS..GLOBAL_RADIUS) {
            var s = 0L
            for (y in margin until h - margin) {
                val ro = y * w
                val ao = (y + sy) * w + sx
                for (x in margin until w - margin) s += abs(ref.l2[ro + x] - alt.l2[ao + x])
            }
            if (s < best) { best = s; bx = sx; by = sy }
        }
        return bx to by
    }

    private fun sadInts(a: IntArray, b: IntArray, w: Int, h: Int, x0: Int, y0: Int, size: Int, ox: Int, oy: Int): Long {
        var s = 0L
        val x1 = minOf(x0 + size, w)
        val y1 = minOf(y0 + size, h)
        for (y in y0 until y1) {
            val by = clampInt(y + oy, 0, h - 1) * w
            val ay = y * w
            for (x in x0 until x1) s += abs(a[ay + x] - b[by + clampInt(x + ox, 0, w - 1)])
        }
        return s
    }

    /**
     * Sum of absolute differences on half of the pixels, in a checkerboard pattern
     * (so both even and odd columns and rows are seen and 1-pixel shifts are not ambiguous).
     * Returns the sum and the pixel count.
     */
    private fun sadBytes(a: ByteArray, b: ByteArray, w: Int, h: Int, x0: Int, y0: Int, size: Int, ox: Int, oy: Int): Pair<Long, Int> {
        var s = 0L
        var n = 0
        val x1 = minOf(x0 + size, w)
        val y1 = minOf(y0 + size, h)
        for (y in y0 until y1) {
            val by = clampInt(y + oy, 0, h - 1) * w
            val ay = y * w
            var x = x0 + ((y - y0) and 1)
            while (x < x1) {
                s += abs(a[ay + x].u8() - b[by + clampInt(x + ox, 0, w - 1)].u8())
                n++
                x += 2
            }
        }
        return s to maxOf(n, 1)
    }
}
