package io.github.vcastw.a56cam.pipeline

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * The last steps after merging: clean the leftover grain, sharpen edges,
 * brighten shadows, apply the brightness curve and set color strength.
 */
object Finisher {

    /**
     * @param noiseSigma noise of one photo, from [BurstMerger.noiseSigma]
     * @param effectiveFrames how many photos were really mixed (noise drops by its square root)
     */
    fun finish(input: YuvFrame, params: Params, noiseSigma: Float, effectiveFrames: Float): YuvFrame {
        val p = params.sanitized()
        val residual = noiseSigma / sqrt(max(effectiveFrames, 1f))
        val out = input.copy()
        if (p.lumaDenoise > 0f) bilateralLuma(out, rangeSigma = max(0.5f, 2.5f * p.lumaDenoise * residual))
        if (p.chromaDenoise > 0f) {
            val radius = (p.chromaDenoise * 2f).roundToInt().coerceIn(0, 8)
            if (radius > 0) {
                boxBlur(out.u, out.chromaWidth, out.chromaHeight, radius)
                boxBlur(out.v, out.chromaWidth, out.chromaHeight, radius)
            }
        }
        if (p.sharpen > 0f) sharpen(out, amount = 0.6f * p.sharpen, threshold = 1.5f * residual)
        applyToneCurve(out, toneCurve(p.shadows, p.gamma))
        if (p.saturation != 1f) applySaturation(out, p.saturation)
        return out
    }

    /** 3x3 edge-preserving smoothing: neighbours that look very different are ignored. */
    internal fun bilateralLuma(f: YuvFrame, rangeSigma: Float) {
        val w = f.width
        val h = f.height
        val src = f.y.copyOf()
        val rangeLut = FloatArray(256) { d -> exp(-(d * d) / (2f * rangeSigma * rangeSigma)) }
        val spatial = floatArrayOf(1f, 2f, 1f, 2f, 4f, 2f, 1f, 2f, 1f)
        Parallel.forRange(h) { from, to ->
            for (y in from until to) for (x in 0 until w) {
                val c = src[y * w + x].u8()
                var sum = 0f
                var wsum = 0f
                var k = 0
                for (dy in -1..1) {
                    val yy = clampInt(y + dy, 0, h - 1) * w
                    for (dx in -1..1) {
                        val v = src[yy + clampInt(x + dx, 0, w - 1)].u8()
                        val wt = spatial[k++] * rangeLut[abs(v - c)]
                        sum += wt * v
                        wsum += wt
                    }
                }
                f.y[y * w + x] = clampByte(sum / wsum)
            }
        }
    }

    /** Separable box blur, used on color planes (the eye is less sensitive to color detail). */
    internal fun boxBlur(plane: ByteArray, w: Int, h: Int, radius: Int) {
        val tmp = FloatArray(w * h)
        val n = 2 * radius + 1
        Parallel.forRange(h) { from, to ->
            for (y in from until to) {
                val row = y * w
                for (x in 0 until w) {
                    var s = 0
                    for (k in -radius..radius) s += plane[row + clampInt(x + k, 0, w - 1)].u8()
                    tmp[row + x] = s.toFloat() / n
                }
            }
        }
        Parallel.forRange(w) { from, to ->
            for (x in from until to) for (y in 0 until h) {
                var s = 0f
                for (k in -radius..radius) s += tmp[clampInt(y + k, 0, h - 1) * w + x]
                plane[y * w + x] = clampByte(s / n)
            }
        }
    }

    /** Unsharp mask with a soft threshold so leftover grain is not sharpened. */
    internal fun sharpen(f: YuvFrame, amount: Float, threshold: Float) {
        val w = f.width
        val h = f.height
        val src = f.y.copyOf()
        Parallel.forRange(h) { from, to ->
            for (y in from until to) for (x in 0 until w) {
                var s = 0
                for (dy in -1..1) {
                    val yy = clampInt(y + dy, 0, h - 1) * w
                    for (dx in -1..1) s += src[yy + clampInt(x + dx, 0, w - 1)].u8()
                }
                val c = src[y * w + x].u8()
                val detail = c - s / 9f
                val kept = sign(detail) * max(0f, abs(detail) - threshold)
                f.y[y * w + x] = clampByte(c + amount * kept)
            }
        }
    }

    /**
     * Brightness curve as a 256-entry table.
     * Shadows: adds a lift that is largest around 1/3 brightness and zero at black and white.
     * Gamma: above 1 brightens mid-tones.
     */
    fun toneCurve(shadows: Float, gamma: Float): ByteArray {
        val lift = 0.12f * shadows * 27f / 4f // peak boost = 0.12 * shadows at x = 1/3
        return ByteArray(256) { i ->
            val x = i / 255f
            val x1 = (x + lift * x * (1 - x) * (1 - x)).coerceIn(0f, 1f)
            val x2 = x1.pow(1f / gamma)
            clampByte(x2 * 255f)
        }
    }

    internal fun applyToneCurve(f: YuvFrame, lut: ByteArray) {
        val y = f.y
        Parallel.forRange(y.size) { from, to ->
            for (i in from until to) y[i] = lut[y[i].u8()]
        }
    }

    internal fun applySaturation(f: YuvFrame, saturation: Float) {
        Parallel.forRange(f.u.size) { from, to ->
            for (i in from until to) {
                f.u[i] = clampByte(128f + (f.u[i].u8() - 128) * saturation)
                f.v[i] = clampByte(128f + (f.v[i].u8() - 128) * saturation)
            }
        }
    }
}
