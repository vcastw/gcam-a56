package io.github.vcastw.a56cam.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.OrientationEventListener
import android.view.TextureView
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import io.github.vcastw.a56cam.R
import io.github.vcastw.a56cam.camera.CameraController
import io.github.vcastw.a56cam.camera.Lens
import io.github.vcastw.a56cam.camera.Lenses
import io.github.vcastw.a56cam.pipeline.BurstMerger
import io.github.vcastw.a56cam.pipeline.Finisher
import io.github.vcastw.a56cam.pipeline.Params
import io.github.vcastw.a56cam.pipeline.Rotate
import io.github.vcastw.a56cam.pipeline.YuvFrame
import io.github.vcastw.a56cam.storage.PhotoSaver
import java.util.concurrent.Executors

class CameraActivity : Activity() {

    private lateinit var preview: TextureView
    private lateinit var status: TextView
    private lateinit var shutter: Button
    private lateinit var lensBar: LinearLayout

    private lateinit var camera: CameraController
    private var lenses: List<Lens> = emptyList()
    private var currentLens = 0
    private var deviceDegrees = 0
    private var busy = false

    private val main = Handler(Looper.getMainLooper())
    private val processing = Executors.newSingleThreadExecutor { r -> Thread(r, "merge").apply { priority = Thread.MAX_PRIORITY } }

    private val orientation by lazy {
        object : OrientationEventListener(this) {
            override fun onOrientationChanged(o: Int) {
                if (o != ORIENTATION_UNKNOWN) deviceDegrees = ((o + 45) / 90 * 90) % 360
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_camera)
        preview = findViewById(R.id.preview)
        status = findViewById(R.id.status)
        shutter = findViewById(R.id.shutter)
        lensBar = findViewById(R.id.lens_bar)
        findViewById<View>(R.id.settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        shutter.setOnClickListener { takePhoto() }

        val manager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        camera = CameraController(manager)
        lenses = Lenses.discover(manager)
        buildLensBar()
    }

    override fun onResume() {
        super.onResume()
        orientation.enable()
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), REQ_CAMERA)
            return
        }
        startWhenTextureReady()
    }

    override fun onPause() {
        orientation.disable()
        camera.close()
        super.onPause()
    }

    override fun onDestroy() {
        camera.shutdown()
        processing.shutdown()
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_CAMERA) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startWhenTextureReady()
            else status.text = getString(R.string.need_camera)
        }
    }

    private fun startWhenTextureReady() {
        if (preview.isAvailable) {
            openLens()
        } else {
            preview.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) = openLens()
                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                override fun onSurfaceTextureDestroyed(st: SurfaceTexture) = true
                override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
            }
        }
    }

    private fun buildLensBar() {
        lensBar.removeAllViews()
        lenses.forEachIndexed { i, lens ->
            lensBar.addView(Button(this).apply {
                text = lens.label
                isSelected = i == currentLens
                alpha = if (i == currentLens) 1f else 0.6f
                setOnClickListener {
                    if (busy || i == currentLens) return@setOnClickListener
                    currentLens = i
                    buildLensBar()
                    openLens()
                }
            })
        }
    }

    private fun openLens() {
        val lens = lenses.getOrNull(currentLens)
        val texture = preview.surfaceTexture
        if (lens == null || texture == null) {
            status.text = getString(R.string.no_camera)
            return
        }
        camera.open(lens, texture,
            onReady = { main.post { status.text = "" } },
            onError = { msg -> main.post { status.text = msg } })
    }

    private fun takePhoto() {
        if (busy) return
        val lens = lenses.getOrNull(currentLens) ?: return
        busy = true
        shutter.isEnabled = false
        val params = Knobs.load(this)
        val count = params.burstSizeFor(camera.lastIso)
        val night = count == params.nightFrames && camera.lastIso >= params.nightIsoThreshold
        status.text = if (night) getString(R.string.hold_still_night, count) else getString(R.string.hold_still)
        val started = SystemClock.elapsedRealtime()
        val rotation = if (lens.front) (camera.sensorOrientation - deviceDegrees + 360) % 360
        else (camera.sensorOrientation + deviceDegrees) % 360

        var merger: BurstMerger? = null
        camera.takeBurst(count, params.phoneNoiseReduction, object : CameraController.BurstSink {
            override fun onFrame(frame: YuvFrame, index: Int) {
                processing.execute {
                    try {
                        val m = merger
                        if (m == null) merger = BurstMerger(frame, params) else m.add(frame)
                    } finally {
                        camera.inFlight.release()
                    }
                }
            }

            override fun onBurstDone(received: Int) {
                main.post { status.text = getString(R.string.processing) }
                processing.execute { finishPhoto(merger, params, rotation, started) }
            }

            override fun onError(message: String) {
                main.post { status.text = message; done() }
            }
        })
    }

    private fun finishPhoto(merger: BurstMerger?, params: Params, rotation: Int, started: Long) {
        try {
            if (merger == null) {
                main.post { status.text = getString(R.string.no_frames); done() }
                return
            }
            val merged = merger.result()
            val finished = Finisher.finish(merged, params, merger.noiseSigma, merger.effectiveFrames)
            val upright = Rotate.rotate(finished, rotation)
            PhotoSaver.save(this, upright, params.jpegQuality)
            val secs = (SystemClock.elapsedRealtime() - started) / 1000.0
            main.post {
                status.text = getString(R.string.saved, merger.framesMerged, secs)
                done()
            }
        } catch (e: OutOfMemoryError) {
            main.post { status.text = getString(R.string.out_of_memory); done() }
        } catch (e: Exception) {
            main.post { status.text = "Error: ${e.message}"; done() }
        }
    }

    private fun done() {
        busy = false
        shutter.isEnabled = true
    }

    companion object {
        private const val REQ_CAMERA = 1
    }
}
