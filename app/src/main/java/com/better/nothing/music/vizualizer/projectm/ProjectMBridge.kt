package com.better.nothing.music.vizualizer.projectm

import android.util.Log

class ProjectMBridge {
    private var nativeHandle: Long = 0
    private var nativeLibraryLoaded = false

    init {
        try {
            System.loadLibrary("projectm-jni")
            nativeLibraryLoaded = true
        } catch (_: UnsatisfiedLinkError) {
            try {
                System.loadLibrary("projectm-jnid")
                nativeLibraryLoaded = true
            } catch (e: UnsatisfiedLinkError) {
                Log.e(TAG, "Failed to load projectm-jni or projectm-jnid native library", e)
            }
        }
    }

    val isInitialized: Boolean
        get() = nativeHandle != 0L

    fun create(texturePath: String) {
        if (!nativeLibraryLoaded) {
            return
        }
        nativeHandle = nativeCreate(texturePath)
        if (nativeHandle == 0L) {
            Log.e(TAG, "Failed to initialize libprojectM")
        } else {
            Log.i(TAG, "libprojectM initialized successfully")
        }
    }

    fun resize(width: Int, height: Int) {
        if (nativeHandle != 0L) {
            nativeResize(nativeHandle, width, height)
        }
    }

    fun feedFft512(fftBins: IntArray) {
        if (nativeHandle != 0L && fftBins.size == 512) {
            nativeFeedFft512(nativeHandle, fftBins)
        }
    }

    fun touchDown(pointerId: Int, x: Float, y: Float, pressure: Int, touchType: Int) {
        if (nativeHandle != 0L) {
            nativeTouchDown(nativeHandle, pointerId, x, y, pressure, touchType)
        }
    }

    fun touchMove(pointerId: Int, x: Float, y: Float, pressure: Int) {
        if (nativeHandle != 0L) {
            nativeTouchMove(nativeHandle, pointerId, x, y, pressure)
        }
    }

    fun touchUp(pointerId: Int) {
        if (nativeHandle != 0L) {
            nativeTouchUp(nativeHandle, pointerId)
        }
    }

    fun touchCancel() {
        if (nativeHandle != 0L) {
            nativeTouchCancel(nativeHandle)
        }
    }

    fun loadPreset(presetPath: String) {
        if (nativeHandle != 0L) {
            nativeLoadPreset(nativeHandle, presetPath)
        }
    }

    fun loadPresetString(presetContent: String) {
        if (nativeHandle != 0L) {
            nativeLoadPresetString(nativeHandle, presetContent)
        }
    }

    fun renderFrame() {
        if (nativeHandle != 0L) {
            nativeRenderFrame(nativeHandle)
        }
    }

    fun setFps(fps: Int) {
        if (nativeHandle != 0L && fps > 0) {
            nativeSetFps(nativeHandle, fps)
        }
    }

    fun destroy() {
        if (nativeHandle != 0L) {
            nativeDestroy(nativeHandle)
            nativeHandle = 0L
            Log.i(TAG, "ProjectMBridge native engine destroyed")
        }
    }

    private external fun nativeCreate(texturePath: String): Long
    private external fun nativeDestroy(handle: Long)
    private external fun nativeResize(handle: Long, width: Int, height: Int)
    private external fun nativeFeedFft512(handle: Long, fftArray: IntArray)
    private external fun nativeTouchDown(handle: Long, pointerId: Int, x: Float, y: Float, pressure: Int, touchType: Int)
    private external fun nativeTouchMove(handle: Long, pointerId: Int, x: Float, y: Float, pressure: Int)
    private external fun nativeTouchUp(handle: Long, pointerId: Int)
    private external fun nativeTouchCancel(handle: Long)
    private external fun nativeLoadPreset(handle: Long, presetPath: String)
    private external fun nativeLoadPresetString(handle: Long, presetContent: String)
    private external fun nativeSetFps(handle: Long, fps: Int)
    private external fun nativeRenderFrame(handle: Long)

    companion object {
        private const val TAG = "ProjectMBridge"
    }
}
