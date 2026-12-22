package com.better.nothing.music.vizualizer.projectm

import android.os.SystemClock
import android.opengl.GLSurfaceView
import android.util.Log
import com.better.nothing.music.vizualizer.ui.MainActivity
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class ProjectMGlRenderer(
    private val bridge: ProjectMBridge,
    private val texturePath: String,
) : GLSurfaceView.Renderer {

    @Volatile private var currentPresetPath: String? = null
    @Volatile private var currentPresetContent: String? = null
    @Volatile private var pendingPresetPath: String? = null
    @Volatile private var pendingPresetContent: String? = null
    private var silenceStartedAtMs: Long? = null

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        Log.i(TAG, "GLES Surface created for libprojectM visualizer")
        bridge.destroy()
        bridge.create(texturePath)
        val presetPath = pendingPresetPath ?: currentPresetPath
        if (presetPath != null) {
            bridge.loadPreset(presetPath)
            currentPresetPath = presetPath
            currentPresetContent = null
            pendingPresetPath = null
            pendingPresetContent = null
        } else {
            (pendingPresetContent ?: currentPresetContent)?.let { content ->
                bridge.loadPresetString(content)
                currentPresetContent = content
                pendingPresetContent = null
            }
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        Log.i(TAG, "GLES Surface resized to ${width}x$height")
        bridge.resize(width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        pendingPresetPath?.let { path ->
            bridge.loadPreset(path)
            currentPresetPath = path
            pendingPresetPath = null
        }

        pendingPresetContent?.let { content ->
            bridge.loadPresetString(content)
            currentPresetContent = content
            pendingPresetContent = null
        }

        val rawFft = MainActivity.serviceStatic?.latestRawFFT
        val now = SystemClock.elapsedRealtime()
        val hasSignal = rawFft != null && rawFft.size == FFT_BIN_COUNT && rawFft.any { it > SILENCE_BIN_THRESHOLD }
        if (hasSignal) {
            silenceStartedAtMs = null
            bridge.feedFft512(rawFft!!)
        } else {
            val silentSince = silenceStartedAtMs ?: now.also { silenceStartedAtMs = it }
            if (now - silentSince >= SILENCE_DELAY_MS) {
                bridge.feedFft512(ZERO_FFT)
            } else if (rawFft != null && rawFft.size == FFT_BIN_COUNT) {
                bridge.feedFft512(rawFft)
            }
        }

        bridge.renderFrame()
    }

    fun touchDown(pointerId: Int, x: Float, y: Float, pressure: Int) {
        bridge.touchDown(pointerId, x, y, pressure, TOUCH_TYPE_RANDOM)
    }

    fun touchMove(pointerId: Int, x: Float, y: Float, pressure: Int) {
        bridge.touchMove(pointerId, x, y, pressure)
    }

    fun touchUp(pointerId: Int) {
        bridge.touchUp(pointerId)
    }

    fun touchCancel() {
        bridge.touchCancel()
    }

    fun loadPreset(presetPath: String) {
        currentPresetContent = null
        pendingPresetContent = null
        pendingPresetPath = presetPath
    }

    fun loadPresetString(presetContent: String) {
        currentPresetPath = null
        pendingPresetPath = null
        pendingPresetContent = presetContent
    }

    companion object {
        private const val TAG = "ProjectMGlRenderer"
        private const val FFT_BIN_COUNT = 512
        private const val SILENCE_BIN_THRESHOLD = 20
        private const val SILENCE_DELAY_MS = 4_000L
        private const val TOUCH_TYPE_RANDOM = 0
        private val ZERO_FFT = IntArray(FFT_BIN_COUNT)
    }
}
