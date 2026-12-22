package com.better.nothing.music.vizualizer.projectm

import android.os.Bundle
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

class ProjectMFullscreenActivity : ComponentActivity() {

    private lateinit var visualizerView: ProjectMVisualizerView
    private lateinit var progressBar: ProgressBar
    private lateinit var statusText: TextView
    private lateinit var presetManager: ProjectMPresetManager

    private var presetFiles: List<File> = emptyList()
    private var currentPresetIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Immersive full-screen window flags
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        )

        presetManager = ProjectMPresetManager(this)

        // Preload available presets immediately if already downloaded
        presetFiles = presetManager.getAvailablePresets().sortedBy { it.absolutePath }

        val rootLayout = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        visualizerView = ProjectMVisualizerView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float,
            ): Boolean {
                if (e1 == null) return false
                val diffX = e2.x - e1.x
                val diffY = e2.y - e1.y
                if (abs(diffX) > abs(diffY)) {
                    if (abs(diffX) > 60 && abs(velocityX) > 80) {
                        if (diffX > 0) {
                            // Swipe Right -> Previous Preset
                            switchPreset(-1)
                        } else {
                            // Swipe Left -> Next Preset
                            switchPreset(1)
                        }
                        return true
                    }
                } else {
                    if (diffY > 100 && abs(velocityY) > 100) {
                        // Swipe Down -> Exit
                        finish()
                        return true
                    }
                }
                return false
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                // Double tap -> Exit
                finish()
                return true
            }
        })

        visualizerView.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true
        }

        rootLayout.addView(visualizerView)

        // Status text & progress bar for downloading presets if needed
        val loadingContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.CENTER
            )
            visibility = View.GONE
        }

        progressBar = ProgressBar(this).apply {
            isIndeterminate = false
            max = 100
        }
        loadingContainer.addView(progressBar)

        statusText = TextView(this).apply {
            setTextColor(android.graphics.Color.WHITE)
            textSize = 14f
            setPadding(0, 16, 0, 0)
            text = "Downloading Milkdrop preset pack..."
        }
        loadingContainer.addView(statusText)
        rootLayout.addView(loadingContainer)

        setContentView(rootLayout)

        checkAndLoadPresets(loadingContainer)
    }

    private fun checkAndLoadPresets(loadingContainer: View) {
        lifecycleScope.launch {
            if (!presetManager.hasPresets()) {
                withContext(Dispatchers.Main) {
                    loadingContainer.visibility = View.VISIBLE
                }
                val result = presetManager.downloadPresetPack { progress ->
                    lifecycleScope.launch(Dispatchers.Main) {
                        progressBar.progress = progress
                        statusText.text = "Downloading Milkdrop preset pack ($progress%)..."
                    }
                }
                withContext(Dispatchers.Main) {
                    loadingContainer.visibility = View.GONE
                }
                if (result.isFailure) {
                    withContext(Dispatchers.Main) {
                        loadFallbackPreset()
                    }
                    return@launch
                }
            }

            presetFiles = presetManager.getAvailablePresets().sortedBy { it.absolutePath }
            if (presetFiles.isNotEmpty()) {
                val vibrantPreset = presetFiles.firstOrNull { file ->
                    val path = file.absolutePath.lowercase()
                    (path.contains("fractal") || path.contains("geometric") || path.contains("hypnotic") || path.contains("supernova") || path.contains("dancer")) &&
                        !path.contains("black") && !path.contains("transition")
                } ?: presetFiles.firstOrNull { !it.name.startsWith("!") } ?: presetFiles.first()

                currentPresetIndex = presetFiles.indexOf(vibrantPreset).coerceAtLeast(0)
                visualizerView.loadPreset(vibrantPreset.absolutePath)
            } else {
                loadFallbackPreset()
            }
        }
    }

    private fun switchPreset(direction: Int) {
        if (presetFiles.isEmpty()) {
            presetFiles = presetManager.getAvailablePresets().sortedBy { it.absolutePath }
        }
        if (presetFiles.isEmpty()) return

        currentPresetIndex = (currentPresetIndex + direction + presetFiles.size) % presetFiles.size
        val nextPreset = presetFiles[currentPresetIndex]
        visualizerView.loadPreset(nextPreset.absolutePath)
        visualizerView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)

        // Show toast with preset name
        Toast.makeText(this, nextPreset.nameWithoutExtension, Toast.LENGTH_SHORT).show()
    }

    private fun loadFallbackPreset() {
        val defaultPreset = """
            [preset00]
            fRating=5.0
            zoom=1.02
            rot=0.01
            warp=1.0
            wave_r=0.8
            wave_g=0.3
            wave_b=0.9
            per_frame_1=rot=rot+0.02*sin(time);
            per_frame_2=zoom=zoom+0.01*cos(time*0.7);
        """.trimIndent()
        visualizerView.loadPresetString(defaultPreset)
    }

    override fun onDestroy() {
        visualizerView.onDestroy()
        super.onDestroy()
    }
}
