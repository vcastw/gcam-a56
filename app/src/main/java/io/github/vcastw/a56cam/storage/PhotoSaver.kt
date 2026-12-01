package io.github.vcastw.a56cam.storage

import android.content.ContentValues
import android.content.Context
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import io.github.vcastw.a56cam.pipeline.YuvFrame
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Saves a photo as JPEG in Pictures/A56Cam through MediaStore.
 * Android lets an app add its own photos this way without any storage permission.
 */
object PhotoSaver {
    fun save(context: Context, frame: YuvFrame, quality: Int): Uri {
        val name = "A56_" + SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date()) + ".jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/A56Cam")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create the photo file")
        try {
            resolver.openOutputStream(uri)!!.use { out ->
                val ok = YuvImage(frame.toNv21(), ImageFormat.NV21, frame.width, frame.height, null)
                    .compressToJpeg(Rect(0, 0, frame.width, frame.height), quality, out)
                check(ok) { "JPEG encoding failed" }
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }
}
