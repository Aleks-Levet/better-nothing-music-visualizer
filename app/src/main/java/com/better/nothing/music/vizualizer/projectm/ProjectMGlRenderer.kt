package com.better.nothing.music.vizualizer.projectm

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.opengl.GLSurfaceView
import android.util.Log
import com.better.nothing.music.vizualizer.ui.MainActivity
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.roundToInt

class ProjectMGlRenderer(
    private val bridge: ProjectMBridge,
    private val texturePath: String,
    initialFrameRate: ProjectMSettings.RenderFrameRate,
) : GLSurfaceView.Renderer {

    @Volatile private var frameRate = initialFrameRate
    private var nextFrameDeadlineNs = 0L
    private var fpsSampleStartedAtNs = 0L
    private var fpsSampleFrameCount = 0
    private var lastReportedFps = 0
    @Volatile private var currentPresetPath: String? = null
    @Volatile private var currentPresetContent: String? = null
    @Volatile private var pendingPresetPath: String? = null
    @Volatile private var pendingPresetContent: String? = null
    @Volatile private var pendingSmoothTransition: Boolean = true
    private var silenceStartedAtMs: Long? = null
    private var keepScreenOnSilenceStartedAtMs: Long? = null
    @Volatile var onSilenceStateChanged: ((Boolean) -> Unit)? = null
    @Volatile var onKeepScreenOnSilenceStateChanged: ((Boolean) -> Unit)? = null
    private var isSilent5Sec = false
    private var isKeepScreenOnSilent10Min = false
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        Log.i(TAG, "GLES Surface created for libprojectM visualizer")
        bridge.destroy()
        bridge.create(texturePath)
        nextFrameDeadlineNs = 0L
        fpsSampleStartedAtNs = 0L
        fpsSampleFrameCount = 0
        lastReportedFps = 0
        bridge.setFps(frameRate.fps ?: INITIAL_AUTO_FPS)
        val presetPath = pendingPresetPath ?: currentPresetPath
        if (presetPath != null) {
            bridge.loadPreset(presetPath)
            currentPresetPath = presetPath
            currentPresetContent = null
            pendingPresetPath = null
            pendingPresetContent = null
            pendingSmoothTransition = true
        } else {
            (pendingPresetContent ?: currentPresetContent)?.let { content ->
                bridge.loadPresetString(content)
                currentPresetContent = content
                pendingPresetContent = null
                pendingSmoothTransition = true
            }
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        Log.i(TAG, "GLES Surface resized to ${width}x$height")
        bridge.resize(width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        val frameNowNs = SystemClock.elapsedRealtimeNanos()
        val selectedFps = frameRate.fps
        if (selectedFps != null) {
            val frameIntervalNs = NANOS_PER_SECOND / selectedFps
            if (nextFrameDeadlineNs != 0L && frameNowNs < nextFrameDeadlineNs) {
                return
            }
            if (nextFrameDeadlineNs == 0L) {
                nextFrameDeadlineNs = frameNowNs + frameIntervalNs
            } else {
                val missedIntervals = (frameNowNs - nextFrameDeadlineNs) / frameIntervalNs
                nextFrameDeadlineNs += (missedIntervals + 1) * frameIntervalNs
            }
        } else {
            nextFrameDeadlineNs = 0L
        }
        updateMeasuredFps(frameNowNs)

        pendingPresetPath?.let { path ->
            bridge.loadPreset(path)
            currentPresetPath = path
            pendingPresetPath = null
            pendingSmoothTransition = true
        }

        pendingPresetContent?.let { content ->
            bridge.loadPresetString(content)
            currentPresetContent = content
            pendingPresetContent = null
            pendingSmoothTransition = true
        }

        val rawFft = MainActivity.serviceStatic?.latestRawFFT
        val now = SystemClock.elapsedRealtime()
        val hasSignal = rawFft != null && rawFft.size == FFT_BIN_COUNT && rawFft.any { it > SILENCE_BIN_THRESHOLD }
        if (hasSignal) {
            silenceStartedAtMs = null
            keepScreenOnSilenceStartedAtMs = null
            bridge.feedFft512(rawFft!!)
            if (isSilent5Sec) {
                isSilent5Sec = false
                onSilenceStateChanged?.let { listener ->
                    mainHandler.post { listener(false) }
                }
            }
            if (isKeepScreenOnSilent10Min) {
                isKeepScreenOnSilent10Min = false
                onKeepScreenOnSilenceStateChanged?.let { listener ->
                    mainHandler.post { listener(false) }
                }
            }
        } else {
            val silentSince = silenceStartedAtMs ?: now.also { silenceStartedAtMs = it }
            val keepScreenOnSilentSince = keepScreenOnSilenceStartedAtMs ?: now.also { keepScreenOnSilenceStartedAtMs = it }
            val silenceDuration = now - silentSince
            val keepScreenOnSilenceDuration = now - keepScreenOnSilentSince

            if (silenceDuration >= SILENCE_DELAY_MS) {
                bridge.feedFft512(ZERO_FFT)
            } else if (rawFft != null && rawFft.size == FFT_BIN_COUNT) {
                bridge.feedFft512(rawFft)
            }

            if (!isSilent5Sec && silenceDuration >= SILENCE_RELEASE_BRIGHTNESS_DELAY_MS) {
                isSilent5Sec = true
                onSilenceStateChanged?.let { listener ->
                    mainHandler.post { listener(true) }
                }
            }

            if (!isKeepScreenOnSilent10Min && keepScreenOnSilenceDuration >= SILENCE_RELEASE_KEEP_SCREEN_ON_DELAY_MS) {
                isKeepScreenOnSilent10Min = true
                onKeepScreenOnSilenceStateChanged?.let { listener ->
                    mainHandler.post { listener(true) }
                }
            }
        }

        bridge.renderFrame()
    }

    fun setFrameRate(value: ProjectMSettings.RenderFrameRate) {
        frameRate = value
        nextFrameDeadlineNs = 0L
        fpsSampleStartedAtNs = 0L
        fpsSampleFrameCount = 0
        lastReportedFps = 0
        bridge.setFps(value.fps ?: INITIAL_AUTO_FPS)
    }

    private fun updateMeasuredFps(nowNs: Long) {
        if (fpsSampleStartedAtNs == 0L) {
            fpsSampleStartedAtNs = nowNs
            fpsSampleFrameCount = 0
            return
        }

        fpsSampleFrameCount++
        val elapsedNs = nowNs - fpsSampleStartedAtNs
        if (elapsedNs < FPS_SAMPLE_INTERVAL_NS) return

        val measuredFps = (fpsSampleFrameCount * NANOS_PER_SECOND.toDouble() / elapsedNs)
            .roundToInt()
            .coerceAtLeast(1)
        if (measuredFps != lastReportedFps) {
            bridge.setFps(measuredFps)
            lastReportedFps = measuredFps
        }
        fpsSampleStartedAtNs = nowNs
        fpsSampleFrameCount = 0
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

    fun loadPreset(presetPath: String, smoothTransition: Boolean = true) {
        currentPresetContent = null
        pendingPresetContent = null
        pendingPresetPath = presetPath
        pendingSmoothTransition = smoothTransition
    }

    fun loadPresetString(presetContent: String, smoothTransition: Boolean = true) {
        currentPresetPath = null
        pendingPresetPath = null
        pendingPresetContent = presetContent
        pendingSmoothTransition = smoothTransition
    }

    companion object {
        private const val TAG = "ProjectMGlRenderer"
        private const val FFT_BIN_COUNT = 512
        private const val SILENCE_BIN_THRESHOLD = 20
        private const val SILENCE_DELAY_MS = 4_000L
        private const val SILENCE_RELEASE_BRIGHTNESS_DELAY_MS = 5_000L
        private const val SILENCE_RELEASE_KEEP_SCREEN_ON_DELAY_MS = 600_000L
        private const val TOUCH_TYPE_RANDOM = 0
        private const val INITIAL_AUTO_FPS = 60
        private const val NANOS_PER_SECOND = 1_000_000_000L
        private const val FPS_SAMPLE_INTERVAL_NS = NANOS_PER_SECOND
        private val ZERO_FFT = IntArray(FFT_BIN_COUNT)
    }
}
