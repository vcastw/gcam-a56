package io.github.vcastw.a56cam.camera

import android.annotation.SuppressLint
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.util.Size
import android.view.Surface
import io.github.vcastw.a56cam.pipeline.YuvFrame
import java.util.concurrent.Executor
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicInteger

/**
 * Opens one camera, shows the preview and takes bursts of full-size YUV photos.
 * All camera calls happen on one background thread.
 */
class CameraController(private val manager: CameraManager) {

    interface BurstSink {
        /** Called on the camera thread for every photo of the burst, in order. */
        fun onFrame(frame: YuvFrame, index: Int)

        /** Called once when the burst is over. [received] can be lower than asked if photos were dropped. */
        fun onBurstDone(received: Int)

        fun onError(message: String)
    }

    private val thread = HandlerThread("camera").apply { start() }
    private val handler = Handler(thread.looper)
    private val executor = Executor { handler.post(it) }

    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    private var previewSurface: Surface? = null
    private var lens: Lens? = null

    @Volatile var lastIso: Int = 100
        private set
    @Volatile var sensorOrientation: Int = 90
        private set
    @Volatile var captureSize: Size = Size(0, 0)
        private set

    private var noiseModeForBurst = CameraMetadata.NOISE_REDUCTION_MODE_FAST

    /** Frames being copied/processed; limits memory use if processing is slower than the camera. */
    val inFlight = Semaphore(3)

    fun previewSizeFor(cameraId: String): Size {
        val map = manager.getCameraCharacteristics(cameraId)
            .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: return Size(1440, 1080)
        val sizes = map.getOutputSizes(SurfaceTexture::class.java) ?: return Size(1440, 1080)
        return sizes.filter { it.width * 3 == it.height * 4 && it.width <= 1920 }
            .maxByOrNull { it.width * it.height } ?: sizes.first()
    }

    private fun burstSizeFor(c: CameraCharacteristics): Size {
        val map = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!!
        val sizes = map.getOutputSizes(ImageFormat.YUV_420_888)
        // About 12 MP (the A56 main camera's normal photo size). Bigger is too slow to merge.
        val fourThree = sizes.filter { it.width * 3 == it.height * 4 && it.width * it.height <= 13_000_000 }
        return fourThree.maxByOrNull { it.width * it.height }
            ?: sizes.filter { it.width * it.height <= 13_000_000 }.maxByOrNull { it.width * it.height }
            ?: sizes.first()
    }

    @SuppressLint("MissingPermission") // the activity checks the camera permission first
    fun open(lens: Lens, texture: SurfaceTexture, onReady: () -> Unit, onError: (String) -> Unit) {
        handler.post {
            closeInternal()
            this.lens = lens
            val c = manager.getCameraCharacteristics(lens.cameraId)
            sensorOrientation = c.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
            val nrModes = c.get(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES) ?: intArrayOf()
            noiseModeForBurst = when {
                CameraMetadata.NOISE_REDUCTION_MODE_MINIMAL in nrModes -> CameraMetadata.NOISE_REDUCTION_MODE_MINIMAL
                CameraMetadata.NOISE_REDUCTION_MODE_OFF in nrModes -> CameraMetadata.NOISE_REDUCTION_MODE_OFF
                else -> CameraMetadata.NOISE_REDUCTION_MODE_FAST
            }
            val preview = previewSizeFor(lens.cameraId)
            texture.setDefaultBufferSize(preview.width, preview.height)
            val surface = Surface(texture)
            previewSurface = surface
            captureSize = burstSizeFor(c)
            val r = ImageReader.newInstance(captureSize.width, captureSize.height, ImageFormat.YUV_420_888, 5)
            reader = r
            try {
                manager.openCamera(lens.cameraId, executor, object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        device = camera
                        val outputs = listOf(OutputConfiguration(surface), OutputConfiguration(r.surface))
                        camera.createCaptureSession(
                            SessionConfiguration(SessionConfiguration.SESSION_REGULAR, outputs, executor,
                                object : CameraCaptureSession.StateCallback() {
                                    override fun onConfigured(s: CameraCaptureSession) {
                                        session = s
                                        startPreview(locked = false)
                                        onReady()
                                    }

                                    override fun onConfigureFailed(s: CameraCaptureSession) =
                                        onError("Could not start the camera session")
                                })
                        )
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close()
                        device = null
                    }

                    override fun onError(camera: CameraDevice, error: Int) {
                        camera.close()
                        device = null
                        onError("Camera error $error")
                    }
                })
            } catch (e: Exception) {
                onError("Could not open the camera: ${e.message}")
            }
        }
    }

    private val resultListener = object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(s: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
            result.get(CaptureResult.SENSOR_SENSITIVITY)?.let { lastIso = it }
        }
    }

    private fun startPreview(locked: Boolean) {
        val d = device ?: return
        val s = session ?: return
        val surface = previewSurface ?: return
        val b = d.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
        b.addTarget(surface)
        b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
        b.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
        b.set(CaptureRequest.CONTROL_AE_LOCK, locked)
        b.set(CaptureRequest.CONTROL_AWB_LOCK, locked)
        b.set(CaptureRequest.CONTROL_ZOOM_RATIO, lens?.zoomRatio ?: 1f)
        runCatching { s.setRepeatingRequest(b.build(), resultListener, handler) }
            .onFailure { Log.w(TAG, "preview failed", it) }
    }

    /**
     * Takes [count] photos as fast as possible with exposure and white balance locked,
     * so every photo of the burst looks the same apart from noise and hand shake.
     */
    fun takeBurst(count: Int, phoneNoiseReduction: Boolean, sink: BurstSink) {
        handler.post {
            val d = device
            val s = session
            val r = reader
            if (d == null || s == null || r == null) {
                sink.onError("Camera is not ready")
                return@post
            }
            startPreview(locked = true)
            val received = AtomicInteger(0)
            val delivered = AtomicInteger(0)
            var finished = false
            fun finish() {
                if (finished) return
                finished = true
                r.setOnImageAvailableListener(null, null)
                startPreview(locked = false)
                sink.onBurstDone(delivered.get())
            }
            val timeout = Runnable { finish() }

            r.setOnImageAvailableListener({ rd ->
                val image = runCatching { rd.acquireNextImage() }.getOrNull() ?: return@setOnImageAvailableListener
                try {
                    val index = received.getAndIncrement()
                    if (!finished && inFlight.tryAcquire()) {
                        sink.onFrame(ImageCopy.toFrame(image), index)
                        delivered.incrementAndGet()
                    }
                } finally {
                    image.close()
                }
                if (received.get() >= count) {
                    handler.removeCallbacks(timeout)
                    finish()
                }
            }, handler)

            // Give auto-exposure a moment to lock before the burst starts.
            handler.postDelayed({
                try {
                    val b = d.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
                    b.addTarget(r.surface)
                    b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                    b.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                    b.set(CaptureRequest.CONTROL_AE_LOCK, true)
                    b.set(CaptureRequest.CONTROL_AWB_LOCK, true)
                    b.set(CaptureRequest.CONTROL_ZOOM_RATIO, lens?.zoomRatio ?: 1f)
                    // Our merge removes noise better than a per-photo filter, and keeps more detail.
                    b.set(CaptureRequest.NOISE_REDUCTION_MODE,
                        if (phoneNoiseReduction) CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY else noiseModeForBurst)
                    b.set(CaptureRequest.EDGE_MODE, CaptureRequest.EDGE_MODE_OFF)
                    val req = b.build()
                    s.captureBurst(List(count) { req }, null, handler)
                    handler.postDelayed(timeout, 2_000L + count * 600L)
                } catch (e: Exception) {
                    finish()
                    sink.onError("Burst failed: ${e.message}")
                }
            }, 250)
        }
    }

    private fun closeInternal() {
        runCatching { session?.close() }
        runCatching { device?.close() }
        runCatching { reader?.close() }
        runCatching { previewSurface?.release() }
        session = null
        device = null
        reader = null
        previewSurface = null
    }

    fun close() = handler.post { closeInternal() }

    fun shutdown() {
        handler.post { closeInternal() }
        thread.quitSafely()
    }

    companion object {
        private const val TAG = "A56Cam"
    }
}
