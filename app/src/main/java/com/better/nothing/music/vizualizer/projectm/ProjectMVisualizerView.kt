package com.better.nothing.music.vizualizer.projectm

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import java.io.File
import kotlin.math.roundToInt

class ProjectMVisualizerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    initialRenderResolution: ProjectMSettings.RenderResolution = ProjectMSettings.DEFAULT_RENDER_RESOLUTION,
    initialFrameRate: ProjectMSettings.RenderFrameRate = ProjectMSettings.DEFAULT_RENDER_FRAME_RATE,
    startPaused: Boolean = false,
) : GLSurfaceView(context, attrs) {

    var renderResolution: ProjectMSettings.RenderResolution = initialRenderResolution
        set(value) {
            if (field != value) {
                field = value
                updateFixedSize()
            }
        }

    var renderFrameRate: ProjectMSettings.RenderFrameRate = initialFrameRate
        set(value) {
            if (field != value) {
                field = value
                queueEvent { renderer.setFrameRate(value) }
            }
        }

    private val bridge = ProjectMBridge()
    private val renderer = ProjectMGlRenderer(
        bridge,
        File(context.filesDir, "projectm/textures").absolutePath,
        initialFrameRate,
    )

    init {
        setEGLContextClientVersion(3)
        setRenderer(renderer)
        renderMode = if (startPaused) RENDERMODE_WHEN_DIRTY else RENDERMODE_CONTINUOUSLY
    }

    fun startRendering() {
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    private fun updateFixedSize() {
        if (width > 0 && height > 0) {
            holder.setFixedSize(
                (width * renderResolution.scale).roundToInt().coerceAtLeast(1),
                (height * renderResolution.scale).roundToInt().coerceAtLeast(1),
            )
        }
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        updateFixedSize()
    }

    fun loadPreset(presetPath: String, smoothTransition: Boolean = true) {
        renderer.loadPreset(presetPath, smoothTransition)
    }

    fun loadPresetString(presetContent: String, smoothTransition: Boolean = true) {
        renderer.loadPresetString(presetContent, smoothTransition)
    }

    fun setOnSilenceStateChangedListener(listener: ((Boolean) -> Unit)?) {
        renderer.onSilenceStateChanged = listener
    }

    fun setOnKeepScreenOnSilenceStateChangedListener(listener: ((Boolean) -> Unit)?) {
        renderer.onKeepScreenOnSilenceStateChanged = listener
    }

    fun touchDown(pointerId: Int, x: Float, y: Float, pressure: Int) {
        queueEvent { renderer.touchDown(pointerId, x, y, pressure) }
    }

    fun touchMove(pointerId: Int, x: Float, y: Float, pressure: Int) {
        queueEvent { renderer.touchMove(pointerId, x, y, pressure) }
    }

    fun touchUp(pointerId: Int) {
        queueEvent { renderer.touchUp(pointerId) }
    }

    fun touchCancel() {
        queueEvent { renderer.touchCancel() }
    }

    fun onDestroy() {
        queueEvent { bridge.destroy() }
    }
}
