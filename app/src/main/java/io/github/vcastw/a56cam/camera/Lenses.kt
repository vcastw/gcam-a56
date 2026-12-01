package io.github.vcastw.a56cam.camera

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager

/**
 * One button in the lens bar.
 * @param cameraId which camera to open
 * @param zoomRatio zoom to ask for on that camera (below 1 = the logical camera switches to the ultrawide)
 */
data class Lens(val cameraId: String, val label: String, val zoomRatio: Float, val front: Boolean)

object Lenses {
    /**
     * Builds the lens list. On Samsung phones the main back camera is usually a
     * "logical" camera that can switch to the ultrawide by itself when the zoom ratio
     * goes below 1, so we offer 0.6x / 1x / 2x on it, plus any other camera Android
     * lets us open directly.
     */
    fun discover(manager: CameraManager): List<Lens> {
        val back = mutableListOf<Lens>()
        val front = mutableListOf<Lens>()
        var mainFocal = 0f
        var mainId: String? = null

        val ids = runCatching { manager.cameraIdList.toList() }.getOrDefault(emptyList())
        for (id in ids) {
            val c = runCatching { manager.getCameraCharacteristics(id) }.getOrNull() ?: continue
            if (c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK && mainId == null) {
                mainId = id
                mainFocal = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: 0f
                val zoom = c.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)
                if (zoom != null && zoom.lower < 0.95f) {
                    back += Lens(id, "%.1fx".format(maxOf(zoom.lower, 0.5f)), maxOf(zoom.lower, 0.5f), false)
                }
                back += Lens(id, "1x", 1f, false)
                if (zoom != null && zoom.upper >= 2f) back += Lens(id, "2x", 2f, false)
            }
        }
        for (id in ids) {
            if (id == mainId) continue
            val c = runCatching { manager.getCameraCharacteristics(id) }.getOrNull() ?: continue
            when (c.get(CameraCharacteristics.LENS_FACING)) {
                CameraCharacteristics.LENS_FACING_FRONT -> if (front.isEmpty()) front += Lens(id, "Selfie", 1f, true)
                CameraCharacteristics.LENS_FACING_BACK -> {
                    val focal = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull() ?: 0f
                    val fixedFocus = (c.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 1f) == 0f
                    val label = when {
                        mainFocal > 0f && focal < mainFocal * 0.8f -> "UW"
                        fixedFocus -> "Macro"
                        else -> "Cam $id"
                    }
                    if (back.none { it.label == label }) back += Lens(id, label, 1f, false)
                }
            }
        }
        return back + front
    }
}
