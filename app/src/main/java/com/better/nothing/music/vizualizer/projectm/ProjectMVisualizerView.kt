package com.better.nothing.music.vizualizer.projectm

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import java.io.File

class ProjectMVisualizerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : GLSurfaceView(context, attrs) {

    private val bridge = ProjectMBridge()
    private val renderer = ProjectMGlRenderer(
        bridge,
        File(context.filesDir, "projectm/textures").absolutePath,
    )

    init {
        setEGLContextClientVersion(3)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun loadPreset(presetPath: String) {
        renderer.loadPreset(presetPath)
    }

    fun loadPresetString(presetContent: String) {
        renderer.loadPresetString(presetContent)
    }

    fun onDestroy() {
        queueEvent { bridge.destroy() }
    }
}
