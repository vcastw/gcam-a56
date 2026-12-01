package io.github.vcastw.a56cam.pipeline

/**
 * One picture in planar YUV 4:2:0 ("I420") layout.
 *
 * - [y] holds brightness, one byte per pixel (width x height).
 * - [u] and [v] hold color, one byte per 2x2 block of pixels.
 *
 * Width and height are always even.
 */
class YuvFrame(
    val width: Int,
    val height: Int,
    val y: ByteArray = ByteArray(width * height),
    val u: ByteArray = ByteArray((width / 2) * (height / 2)),
    val v: ByteArray = ByteArray((width / 2) * (height / 2)),
) {
    init {
        require(width > 0 && height > 0 && width % 2 == 0 && height % 2 == 0) {
            "width and height must be positive and even, got ${width}x$height"
        }
        require(y.size == width * height) { "y plane size mismatch" }
        require(u.size == (width / 2) * (height / 2) && v.size == u.size) { "chroma plane size mismatch" }
    }

    val chromaWidth: Int get() = width / 2
    val chromaHeight: Int get() = height / 2

    /** Brightness at (x, y) as 0..255. */
    fun luma(x: Int, yy: Int): Int = y[yy * width + x].toInt() and 0xFF

    /** Interleaved V/U layout used by android.graphics.YuvImage (NV21). */
    fun toNv21(): ByteArray {
        val out = ByteArray(width * height * 3 / 2)
        System.arraycopy(y, 0, out, 0, y.size)
        var o = y.size
        for (i in u.indices) {
            out[o++] = v[i]
            out[o++] = u[i]
        }
        return out
    }

    fun copy(): YuvFrame = YuvFrame(width, height, y.copyOf(), u.copyOf(), v.copyOf())
}

internal fun Byte.u8(): Int = toInt() and 0xFF

internal fun clampByte(value: Float): Byte {
    val r = (value + 0.5f).toInt()
    return (if (r < 0) 0 else if (r > 255) 255 else r).toByte()
}

internal fun clampInt(value: Int, lo: Int, hi: Int): Int = if (value < lo) lo else if (value > hi) hi else value
