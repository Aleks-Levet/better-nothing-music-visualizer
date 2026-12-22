package com.better.nothing.music.vizualizer.projectm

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

        // Feed 512-bin FFT data from MainActivity.serviceStatic latestRawFFT
        val rawFft = MainActivity.serviceStatic?.latestRawFFT
        if (rawFft != null && rawFft.size == 512) {
            bridge.feedFft512(rawFft)
        }

        bridge.renderFrame()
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
    }
}
