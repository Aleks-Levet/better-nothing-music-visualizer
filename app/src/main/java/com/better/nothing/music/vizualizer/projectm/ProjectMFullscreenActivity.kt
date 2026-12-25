package com.better.nothing.music.vizualizer.projectm

import com.better.nothing.music.vizualizer.R
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.content.Intent
import androidx.core.content.res.ResourcesCompat
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.ui.MainViewModel
import com.better.nothing.music.vizualizer.ui.TrampolineActivity
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

class ProjectMFullscreenActivity : ComponentActivity() {

    private lateinit var visualizerView: ProjectMVisualizerView
    private lateinit var progressBar: ProgressBar
    private lateinit var statusText: TextView
    private lateinit var osdContainer: View
    private lateinit var osdPresetTitle: TextView
    private lateinit var osdPresetCategory: TextView
    private lateinit var osdFavoriteBadge: TextView
    private lateinit var presetManager: ProjectMPresetManager
    private lateinit var projectMSettings: ProjectMSettings

    private var presetFiles: List<File> = emptyList()
    private var currentPresetIndex = 0
    private var currentPresetFile: File? = null
    private var activePresetFilter: ProjectMSettings.PresetFilter? = null
    private var longPressActive = false
    private val osdHandler = Handler(Looper.getMainLooper())
    private val fadeOutRunnable = Runnable { hideOsd() }
    private val sensorManager by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }
    private val gravity = FloatArray(3)
    private var hasGravityEstimate = false
    private var lastShakeAtMs = 0L
    private var activityResumed = false
    private var isFromNetworkSync = false
    private val autoSwitchHandler = Handler(Looper.getMainLooper())
    private val autoSwitchRunnable = Runnable {
        if (activityResumed) {
            switchToRandomPreset(showFeedback = false)
        }
    }

    private val shakeSensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
            handleAccelerometer(event)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!AudioCaptureService.isRunning()) {
            val startIntent = Intent(this, TrampolineActivity::class.java).apply {
                putExtra(AudioCaptureService.EXTRA_START_SOURCE, "viz_started_fullscreen_activity")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(startIntent)
        }

        // Immersive full-screen window flags
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        )

        presetManager = ProjectMPresetManager(this)
        projectMSettings = ProjectMSettings(this)
        activePresetFilter = projectMSettings.presetFilter

        // Preload available presets immediately if already downloaded
        presetFiles = getSwitchablePresets()

        val rootLayout = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        visualizerView = ProjectMVisualizerView(
            this,
            renderResolution = projectMSettings.renderResolution,
        ).apply {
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
                    } else if (diffY < -100 && abs(velocityY) > 100) {
                        toggleCurrentFavorite()
                        return true
                    }
                }
                return false
            }

            override fun onLongPress(e: MotionEvent) {
                longPressActive = true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                // Double tap -> Exit
                finish()
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                toggleOsd()
                return true
            }
        })

        visualizerView.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                longPressActive = false
            }
            if (!longPressActive) {
                gestureDetector.onTouchEvent(event)
            }
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    val index = event.actionIndex
                    visualizerView.touchDown(
                        event.getPointerId(index),
                        event.getX(index) / visualizerView.width.coerceAtLeast(1),
                        1f - event.getY(index) / visualizerView.height.coerceAtLeast(1),
                        (event.getPressure(index) * 255).toInt(),
                    )
                }
                MotionEvent.ACTION_MOVE -> {
                    for (index in 0 until event.pointerCount) {
                        visualizerView.touchMove(
                            event.getPointerId(index),
                            event.getX(index) / visualizerView.width.coerceAtLeast(1),
                            1f - event.getY(index) / visualizerView.height.coerceAtLeast(1),
                            (event.getPressure(index) * 255).toInt(),
                        )
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
                    visualizerView.touchUp(event.getPointerId(event.actionIndex))
                MotionEvent.ACTION_CANCEL -> visualizerView.touchCancel()
            }
            if (event.actionMasked == MotionEvent.ACTION_UP ||
                event.actionMasked == MotionEvent.ACTION_CANCEL
            ) {
                longPressActive = false
            }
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
            text = getString(R.string.milkdrop_downloading_presets)
        }
        loadingContainer.addView(statusText)
        rootLayout.addView(loadingContainer)

        // On-Screen Display (OSD) layout explaining gestures & showing preset info
        val osdView = layoutInflater.inflate(R.layout.osd_fullscreen_visualizer, rootLayout, false)
        osdContainer = osdView.findViewById(R.id.osdContainer)
        osdPresetTitle = osdView.findViewById(R.id.osdPresetTitle)
        osdPresetCategory = osdView.findViewById(R.id.osdPresetCategory)
        osdFavoriteBadge = osdView.findViewById(R.id.osdFavoriteBadge)
        try {
            val font = ResourcesCompat.getFont(this, R.font.ndot57)
            if (font != null) {
                osdPresetTitle.typeface = font
                osdPresetCategory.typeface = font
            }
        } catch (_: Exception) {
            // Fall back to default typeface
        }
        rootLayout.addView(osdView)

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
                        statusText.text = getString(R.string.milkdrop_downloading_presets_progress, progress)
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

            presetFiles = getSwitchablePresets()
            if (presetFiles.isNotEmpty()) {
                val savedPath = projectMSettings.lastPresetPath
                val savedPreset = savedPath?.let { path ->
                    presetFiles.find { file ->
                        file.absolutePath == path || file.absolutePath.endsWith(path) || file.name.equals(File(path).name, ignoreCase = true)
                    }
                }
                val vibrantPreset = savedPreset ?: presetFiles.firstOrNull { file ->
                    val path = file.absolutePath.lowercase()
                    (path.contains("fractal") || path.contains("geometric") || path.contains("hypnotic") || path.contains("supernova") || path.contains("dancer")) &&
                        !path.contains("black") && !path.contains("transition")
                } ?: presetFiles.firstOrNull { !it.name.startsWith("!") } ?: presetFiles.first()

                currentPresetIndex = presetFiles.indexOf(vibrantPreset).coerceAtLeast(0)
                currentPresetFile = vibrantPreset
                projectMSettings.lastPresetPath = vibrantPreset.absolutePath
                visualizerView.loadPreset(vibrantPreset.absolutePath)
                updateOsdAndShow()
                scheduleAutoSwitch()
            } else {
                loadFallbackPreset()
            }
        }
    }

    private fun getSwitchablePresets(): List<File> {
        val switchablePresets = presetManager.getAvailablePresets()
            .filterNot { preset ->
                preset.relativeTo(presetManager.presetsDir).path
                    .substringBefore(File.separatorChar)
                    .equals(TRANSITION_PRESET_CATEGORY, ignoreCase = true)
            }
            .sortedBy { it.absolutePath }
        return presetManager.filterPresets(switchablePresets, projectMSettings.presetFilter, projectMSettings)
    }

    private fun refreshPresetsForFilter() {
        val currentPreset = currentPresetFile
        presetFiles = getSwitchablePresets()
        val currentIndex = currentPreset?.let(presetFiles::indexOf) ?: -1
        if (currentIndex >= 0) {
            currentPresetIndex = currentIndex
        } else if (presetFiles.isNotEmpty()) {
            currentPresetIndex = 0
            displayPreset(presetFiles[currentPresetIndex], showFeedback = false)
        } else {
            currentPresetIndex = 0
            loadFallbackPreset()
        }
    }

    private fun switchPreset(direction: Int) {
        if (presetFiles.isEmpty()) {
            presetFiles = getSwitchablePresets()
        }
        if (presetFiles.isEmpty()) return

        currentPresetIndex = (currentPresetIndex + direction + presetFiles.size) % presetFiles.size
        displayPreset(presetFiles[currentPresetIndex], showFeedback = true, smoothTransition = false)
    }

    private fun switchToRandomPreset(showFeedback: Boolean = true, smoothTransition: Boolean = false) {
        if (presetFiles.isEmpty()) {
            presetFiles = getSwitchablePresets()
        }
        if (presetFiles.size < 2) return

        val currentIndex = currentPresetIndex.coerceIn(presetFiles.indices)
        val randomOffset = Random.nextInt(presetFiles.size - 1)
        currentPresetIndex = if (randomOffset >= currentIndex) randomOffset + 1 else randomOffset
        displayPreset(presetFiles[currentPresetIndex], showFeedback, smoothTransition)
    }

    private fun displayPreset(preset: File, showFeedback: Boolean = true, smoothTransition: Boolean = false) {
        currentPresetFile = preset
        projectMSettings.lastPresetPath = preset.absolutePath
        visualizerView.loadPreset(preset.absolutePath, smoothTransition)
        if (!isFromNetworkSync && projectMSettings.syncPresetsOverUdp) {
            val relativePath = try {
                preset.relativeTo(presetManager.presetsDir).path
            } catch (_: Exception) {
                preset.name
            }
            AudioCaptureService.sInstance?.udpSync?.sendPresetSync(relativePath)
        }
        if (showFeedback) {
            visualizerView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        updateOsdAndShow()
        scheduleAutoSwitch()
    }

    private fun handleNetworkPresetSync(presetName: String) {
        if (!projectMSettings.syncPresetsOverUdp) return
        val targetFile = presetManager.getPresetFile(presetName)
        if (targetFile != null && targetFile != currentPresetFile) {
            isFromNetworkSync = true
            val index = presetFiles.indexOf(targetFile)
            if (index >= 0) {
                currentPresetIndex = index
            }
            displayPreset(targetFile, showFeedback = true, smoothTransition = true)
            isFromNetworkSync = false
        }
    }

    private fun toggleCurrentFavorite() {
        val preset = currentPresetFile
        if (preset == null) {
            Toast.makeText(this, getString(R.string.milkdrop_no_preset_favorite), Toast.LENGTH_SHORT).show()
            return
        }

        presetManager.toggleFavorite(preset)
        visualizerView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        refreshPresetsForFilter()
        updateOsdAndShow()
    }

    private fun updateOsdAndShow() {
        val preset = currentPresetFile
        if (preset != null) {
            osdPresetTitle.text = preset.nameWithoutExtension
            val category = presetManager.getCategoryForPreset(preset)
            osdPresetCategory.text = category
            osdPresetCategory.visibility = View.VISIBLE
            val isFav = presetManager.isFavorite(preset)
            osdFavoriteBadge.visibility = if (isFav) View.VISIBLE else View.GONE
        } else {
            osdPresetTitle.text = getString(R.string.full_screen_visualizer)
            osdPresetCategory.visibility = View.GONE
            osdFavoriteBadge.visibility = View.GONE
        }
        showOsd()
    }

    private fun showOsd() {
        osdHandler.removeCallbacks(fadeOutRunnable)
        osdContainer.animate().cancel()

        if (osdContainer.visibility != View.VISIBLE || osdContainer.alpha < 1f) {
            osdContainer.visibility = View.VISIBLE
            osdContainer.alpha = 0f
            osdContainer.animate()
                .alpha(1f)
                .setDuration(250)
                .start()
        }

        osdHandler.postDelayed(fadeOutRunnable, OSD_AUTO_HIDE_DELAY_MS)
    }

    private fun hideOsd() {
        osdHandler.removeCallbacks(fadeOutRunnable)
        osdContainer.animate().cancel()
        osdContainer.animate()
            .alpha(0f)
            .setDuration(300)
            .withEndAction {
                osdContainer.visibility = View.GONE
            }
            .start()
    }

    private fun toggleOsd() {
        if (osdContainer.visibility == View.VISIBLE && osdContainer.alpha > 0.5f) {
            hideOsd()
        } else {
            updateOsdAndShow()
        }
    }

    private fun handleAccelerometer(event: SensorEvent) {
        val values = event.values
        if (!hasGravityEstimate) {
            for (axis in gravity.indices) gravity[axis] = values[axis]
            hasGravityEstimate = true
            return
        }

        val linearX = values[0] - gravity[0]
        val linearY = values[1] - gravity[1]
        val linearZ = values[2] - gravity[2]
        val acceleration = sqrt(linearX * linearX + linearY * linearY + linearZ * linearZ)

        for (axis in gravity.indices) {
            gravity[axis] = GRAVITY_FILTER_ALPHA * gravity[axis] +
                (1f - GRAVITY_FILTER_ALPHA) * values[axis]
        }

        val now = SystemClock.elapsedRealtime()
        if (projectMSettings.shakeToSwitchPresets && acceleration >= SHAKE_THRESHOLD && now - lastShakeAtMs >= SHAKE_COOLDOWN_MS) {
            lastShakeAtMs = now
            switchToRandomPreset(showFeedback = true, smoothTransition = false)
        }
    }

    override fun onResume() {
        super.onResume()
        MainViewModel.instance?.setFullscreenActive(true)
        activityResumed = true
        hasGravityEstimate = false
        val presetFilter = projectMSettings.presetFilter
        if (presetFilter != activePresetFilter) {
            activePresetFilter = presetFilter
            refreshPresetsForFilter()
        }
        if (projectMSettings.syncPresetsOverUdp) {
            AudioCaptureService.sInstance?.udpSync?.startPresetSyncListener { presetName ->
                lifecycleScope.launch(Dispatchers.Main) {
                    handleNetworkPresetSync(presetName)
                }
            }
        }
        visualizerView.keepScreenOn = projectMSettings.keepScreenOn
        window.attributes = window.attributes.apply {
            screenBrightness = if (projectMSettings.maxScreenBrightness) {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
        if (presetFiles.isNotEmpty() && currentPresetFile != null) {
            updateOsdAndShow()
        }
        scheduleAutoSwitch()
        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensor == null) {
            Log.w(TAG, "Accelerometer unavailable; shake-to-switch is disabled")
        } else if (!sensorManager.registerListener(
                shakeSensorListener,
                sensor,
                SensorManager.SENSOR_DELAY_GAME,
            )
        ) {
            Log.w(TAG, "Could not register accelerometer listener")
        }
    }

    override fun onPause() {
        osdHandler.removeCallbacks(fadeOutRunnable)
        MainViewModel.instance?.setFullscreenActive(false)
        activityResumed = false
        autoSwitchHandler.removeCallbacks(autoSwitchRunnable)
        sensorManager.unregisterListener(shakeSensorListener)
        AudioCaptureService.sInstance?.udpSync?.stopPresetSyncListener()
        hasGravityEstimate = false
        visualizerView.keepScreenOn = false
        window.attributes = window.attributes.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        super.onPause()
    }

    private fun scheduleAutoSwitch() {
        autoSwitchHandler.removeCallbacks(autoSwitchRunnable)
        if (!activityResumed || !projectMSettings.autoSwitchPresets || presetFiles.size < 2) return

        autoSwitchHandler.postDelayed(
            autoSwitchRunnable,
            projectMSettings.autoSwitchDurationSeconds * 1_000L,
        )
    }

    private fun loadFallbackPreset() {
        currentPresetFile = null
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
        updateOsdAndShow()
    }

    override fun onDestroy() {
        osdHandler.removeCallbacks(fadeOutRunnable)
        MainViewModel.instance?.setFullscreenActive(false)
        visualizerView.onDestroy()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ProjectMFullscreen"
        private const val TRANSITION_PRESET_CATEGORY = "! Transition"
        private const val GRAVITY_FILTER_ALPHA = 0.8f
        private const val SHAKE_THRESHOLD = 12f
        private const val SHAKE_COOLDOWN_MS = 1_200L
        private const val OSD_AUTO_HIDE_DELAY_MS = 3_000L
    }
}
