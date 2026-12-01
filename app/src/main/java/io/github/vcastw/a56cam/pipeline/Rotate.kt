package io.github.vcastw.a56cam.pipeline

/** Turns a picture by 0, 90, 180 or 270 degrees clockwise. */
object Rotate {
    fun rotate(src: YuvFrame, degrees: Int): YuvFrame {
        val d = ((degrees % 360) + 360) % 360
        if (d == 0) return src
        require(d % 90 == 0) { "only multiples of 90 degrees are supported" }
        val swap = d == 90 || d == 270
        val out = if (swap) YuvFrame(src.height, src.width) else YuvFrame(src.width, src.height)
        rotatePlane(src.y, src.width, src.height, out.y, d)
        rotatePlane(src.u, src.chromaWidth, src.chromaHeight, out.u, d)
        rotatePlane(src.v, src.chromaWidth, src.chromaHeight, out.v, d)
        return out
    }

    private fun rotatePlane(src: ByteArray, w: Int, h: Int, dst: ByteArray, d: Int) {
        Parallel.forRange(h) { from, to ->
            for (y in from until to) for (x in 0 until w) {
                val v = src[y * w + x]
                when (d) {
                    90 -> dst[x * h + (h - 1 - y)] = v
                    180 -> dst[(h - 1 - y) * w + (w - 1 - x)] = v
                    270 -> dst[(w - 1 - x) * h + y] = v
                }
            }
        }
    }
}
