package io.github.vcastw.a56cam.pipeline

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt
import kotlin.random.Random

class PipelineTest {

    private val w = 512
    private val h = 384

    /** A clean test scene: smooth gradients plus some sharp blocks (gives the aligner something to lock on). */
    private fun cleanScene(): FloatArray = FloatArray(w * h) { i ->
        val x = i % w
        val y = i / w
        var v = 60f + 100f * x / w + 40f * y / h
        if ((x / 40 + y / 40) % 2 == 0) v += 35f
        if (x in 200..260 && y in 100..180) v = 230f
        v
    }

    /** Takes the clean scene, shifts it by (sx, sy) and adds Gaussian noise. */
    private fun shot(scene: FloatArray, sx: Int, sy: Int, sigma: Float, rnd: Random): YuvFrame {
        val f = YuvFrame(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val ox = clampInt(x - sx, 0, w - 1)
            val oy = clampInt(y - sy, 0, h - 1)
            f.y[y * w + x] = clampByte(scene[oy * w + ox] + gaussian(rnd) * sigma)
        }
        for (i in f.u.indices) {
            f.u[i] = clampByte(128f + gaussian(rnd) * sigma)
            f.v[i] = clampByte(128f + gaussian(rnd) * sigma)
        }
        return f
    }

    private fun gaussian(r: Random): Float {
        // Box-Muller
        val u1 = r.nextDouble().coerceAtLeast(1e-12)
        val u2 = r.nextDouble()
        return (sqrt(-2.0 * kotlin.math.ln(u1)) * kotlin.math.cos(2 * Math.PI * u2)).toFloat()
    }

    private fun rmsError(f: YuvFrame, scene: FloatArray, margin: Int = 24): Double {
        var s = 0.0
        var n = 0
        for (y in margin until h - margin) for (x in margin until w - margin) {
            val d = f.y[y * w + x].u8() - scene[y * w + x]
            s += d * d
            n++
        }
        return sqrt(s / n)
    }

    @Test
    fun alignerFindsAKnownShift() {
        val scene = cleanScene()
        val rnd = Random(1)
        val ref = shot(scene, 0, 0, 2f, rnd)
        val alt = shot(scene, 7, -5, 2f, rnd)
        val al = Aligner.align(LumaPyramid(ref), LumaPyramid(alt))
        // A tile in the middle of the picture must have found the shift.
        val mid = (al.rows / 2) * al.cols + al.cols / 2
        assertEquals(7, al.dx[mid])
        assertEquals(-5, al.dy[mid])
    }

    @Test
    fun noiseEstimateIsCloseToTheTruth() {
        val f = shot(cleanScene(), 0, 0, 6f, Random(2))
        val est = BurstMerger.estimateNoise(f)
        assertTrue("estimate was $est", est in 4.5f..8.5f)
    }

    @Test
    fun mergingABurstRemovesNoise() {
        val scene = cleanScene()
        val rnd = Random(3)
        val sigma = 8f
        val ref = shot(scene, 0, 0, sigma, rnd)
        val single = rmsError(ref, scene)
        val merger = BurstMerger(ref, Params())
        val shifts = listOf(3 to 1, -2 to 4, 5 to -3, 0 to 2, -4 to -1, 1 to -4, 6 to 3)
        for ((sx, sy) in shifts) merger.add(shot(scene, sx, sy, sigma, rnd))
        val merged = merger.result()
        val after = rmsError(merged, scene)
        // 8 photos: ideal noise drop is sqrt(8) ~ 2.8x. Ask for at least 2x.
        assertTrue("single=$single merged=$after", after < single / 2)
    }

    @Test
    fun movingObjectDoesNotLeaveAGhost() {
        val scene = cleanScene()
        val rnd = Random(4)
        val ref = shot(scene, 0, 0, 3f, rnd)
        val merger = BurstMerger(ref, Params())
        repeat(5) {
            val alt = shot(scene, 0, 0, 3f, rnd)
            // A bright "object" that is only in the other photos.
            for (y in 300..360) for (x in 380..470) alt.y[y * w + x] = 250.toByte()
            merger.add(alt)
        }
        val out = merger.result()
        // Inside the object area the result must stay close to the reference scene.
        var s = 0.0
        var n = 0
        for (y in 310..350) for (x in 390..460) { s += out.y[y * w + x].u8() - scene[y * w + x]; n++ }
        val meanError = s / n
        assertTrue("ghost strength $meanError", meanError < 25)
    }

    @Test
    fun finisherKeepsSizeAndBrightensShadows() {
        val f = YuvFrame(w, h)
        f.y.fill(40)
        f.u.fill(128.toByte())
        f.v.fill(128.toByte())
        val out = Finisher.finish(f, Params(shadows = 1f), noiseSigma = 2f, effectiveFrames = 8f)
        assertEquals(w, out.width)
        assertTrue(out.y[w * h / 2].u8() > 40)
    }

    @Test
    fun toneCurveIsMonotonicAndKeepsBlackAndWhite() {
        for (shadows in listOf(0f, 1f, 3f)) for (gamma in listOf(0.5f, 1f, 2f)) {
            val lut = Finisher.toneCurve(shadows, gamma)
            assertEquals(0, lut[0].u8())
            assertEquals(255, lut[255].u8())
            for (i in 1..255) assertTrue("shadows=$shadows gamma=$gamma at $i", lut[i].u8() >= lut[i - 1].u8())
        }
    }

    @Test
    fun rotateRoundTrips() {
        val f = shot(cleanScene(), 0, 0, 5f, Random(5))
        val back = Rotate.rotate(Rotate.rotate(f, 90), 270)
        assertTrue(f.y.contentEquals(back.y) && f.u.contentEquals(back.u) && f.v.contentEquals(back.v))
        val r90 = Rotate.rotate(f, 90)
        assertEquals(h, r90.width)
        // Top-left pixel moves to the top-right corner after a 90 degree turn.
        assertEquals(f.y[0], r90.y[r90.width - 1])
    }

    @Test
    fun nv21LayoutIsVuInterleaved() {
        val f = YuvFrame(4, 2)
        f.u[0] = 10; f.u[1] = 11; f.v[0] = 20; f.v[1] = 21
        val nv = f.toNv21()
        assertEquals(12, nv.size)
        assertEquals(20, nv[8].toInt()); assertEquals(10, nv[9].toInt())
        assertEquals(21, nv[10].toInt()); assertEquals(11, nv[11].toInt())
    }
}
