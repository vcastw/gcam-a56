package io.github.vcastw.a56cam.camera

import android.media.Image
import io.github.vcastw.a56cam.pipeline.YuvFrame

/** Copies a camera [Image] (YUV_420_888, any row/pixel stride) into our [YuvFrame]. */
object ImageCopy {
    fun toFrame(image: Image): YuvFrame {
        val w = image.width and 1.inv()
        val h = image.height and 1.inv()
        val f = YuvFrame(w, h)
        val planes = image.planes
        copyPlane(planes[0], w, h, f.y)
        copyPlane(planes[1], w / 2, h / 2, f.u)
        copyPlane(planes[2], w / 2, h / 2, f.v)
        return f
    }

    private fun copyPlane(plane: Image.Plane, w: Int, h: Int, dst: ByteArray) {
        val buf = plane.buffer
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        if (pixelStride == 1) {
            for (y in 0 until h) {
                buf.position(y * rowStride)
                buf.get(dst, y * w, w)
            }
        } else {
            val row = ByteArray(rowStride)
            for (y in 0 until h) {
                val start = y * rowStride
                val len = minOf(rowStride, buf.limit() - start)
                buf.position(start)
                buf.get(row, 0, len)
                val o = y * w
                for (x in 0 until w) dst[o + x] = row[x * pixelStride]
            }
        }
        buf.rewind()
    }
}
