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
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.logic.settings.ThemeManager
import com.better.nothing.music.vizualizer.ui.MainViewModel
import com.better.nothing.music.vizualizer.ui.BetterVizTheme
import com.better.nothing.music.vizualizer.ui.BnmvAlertDialog
import com.better.nothing.music.vizualizer.ui.TrampolineActivity
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    private lateinit var swipeHintView: TextView
    private lateinit var presetManager: ProjectMPresetManager
    private lateinit var projectMSettings: ProjectMSettings

    private var presetFiles: List<File> = emptyList()
    private var currentPresetIndex = 0
    private var currentPresetFile: File? = null
    private var activePresetFilter: ProjectMSettings.PresetFilter? = null
    private var longPressActive = false
    private val sensorManager by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }
    private val gravity = FloatArray(3)
    private var hasGravityEstimate = false
    private var lastShakeAtMs = 0L
    private var activityResumed = false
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
        val showFlickerWarning = !projectMSettings.hasSeenFlickerWarning

        val rootLayout = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        visualizerView = ProjectMVisualizerView(
            this,
            renderResolution = projectMSettings.renderResolution,
            startPaused = showFlickerWarning,
        ).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            if (showFlickerWarning) visibility = View.INVISIBLE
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

        swipeHintView = TextView(this).apply {
            text = getString(R.string.milkdrop_swipe_preset_hint)
            contentDescription = text
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = android.view.Gravity.CENTER
            setPadding(20.dp, 12.dp, 20.dp, 12.dp)
            background = GradientDrawable().apply {
                setColor(0x99000000.toInt())
                cornerRadius = 24.dp.toFloat()
            }
            isClickable = false
            isFocusable = false
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL
            ).apply {
                bottomMargin = 72.dp
            }
        }
        rootLayout.addView(swipeHintView)

        setContentView(rootLayout)

        showFlickerWarningDialogIfNeeded(rootLayout)
        checkAndLoadPresets(loadingContainer)
    }

    private fun showFlickerWarningDialogIfNeeded(rootLayout: FrameLayout) {
        if (projectMSettings.hasSeenFlickerWarning) return

        val themeManager = ThemeManager(this)
        lateinit var dialogHost: ComposeView
        dialogHost = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                BetterVizTheme(
                    themeName = themeManager.selectedTheme.value,
                    fontName = themeManager.selectedFont.value,
                ) {
                    FlickerWarningDialog {
                        projectMSettings.hasSeenFlickerWarning = true
                        rootLayout.removeView(dialogHost)
                        visualizerView.visibility = View.VISIBLE
                        visualizerView.startRendering()
                    }
                }
            }
        }
        rootLayout.addView(
            dialogHost,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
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
                val vibrantPreset = presetFiles.firstOrNull { file ->
                    val path = file.absolutePath.lowercase()
                    (path.contains("fractal") || path.contains("geometric") || path.contains("hypnotic") || path.contains("supernova") || path.contains("dancer")) &&
                        !path.contains("black") && !path.contains("transition")
                } ?: presetFiles.firstOrNull { !it.name.startsWith("!") } ?: presetFiles.first()

                currentPresetIndex = presetFiles.indexOf(vibrantPreset).coerceAtLeast(0)
                currentPresetFile = vibrantPreset
                visualizerView.loadPreset(vibrantPreset.absolutePath)
                showSwipePresetHintIfNeeded()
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
        return presetManager.filterPresets(switchablePresets, projectMSettings.presetFilter)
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
        swipeHintView.visibility = View.GONE
        if (presetFiles.isEmpty()) {
            presetFiles = getSwitchablePresets()
        }
        if (presetFiles.isEmpty()) return

        currentPresetIndex = (currentPresetIndex + direction + presetFiles.size) % presetFiles.size
        displayPreset(presetFiles[currentPresetIndex])
    }

    private fun showSwipePresetHintIfNeeded() {
        if (!projectMSettings.hasSeenSwipePresetHint && presetFiles.size > 1) {
            swipeHintView.visibility = View.VISIBLE
            projectMSettings.hasSeenSwipePresetHint = true
        }
    }

    private fun switchToRandomPreset(showFeedback: Boolean = true) {
        if (presetFiles.isEmpty()) {
            presetFiles = getSwitchablePresets()
        }
        if (presetFiles.size < 2) return

        val currentIndex = currentPresetIndex.coerceIn(presetFiles.indices)
        val randomOffset = Random.nextInt(presetFiles.size - 1)
        currentPresetIndex = if (randomOffset >= currentIndex) randomOffset + 1 else randomOffset
        displayPreset(presetFiles[currentPresetIndex], showFeedback)
    }

    private fun displayPreset(preset: File, showFeedback: Boolean = true) {
        currentPresetFile = preset
        visualizerView.loadPreset(preset.absolutePath)
        if (showFeedback) {
            visualizerView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            Toast.makeText(this, preset.nameWithoutExtension, Toast.LENGTH_SHORT).show()
        }
        scheduleAutoSwitch()
    }

    private fun toggleCurrentFavorite() {
        val preset = currentPresetFile
        if (preset == null) {
            Toast.makeText(this, getString(R.string.milkdrop_no_preset_favorite), Toast.LENGTH_SHORT).show()
            return
        }

        val isFavorite = presetManager.toggleFavorite(preset)
        val status = getString(
            if (isFavorite) R.string.milkdrop_added_to_favorites
            else R.string.milkdrop_removed_from_favorites
        )
        visualizerView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        Toast.makeText(
            this,
            getString(R.string.milkdrop_favorite_status_format, status, preset.nameWithoutExtension),
            Toast.LENGTH_SHORT
        ).show()
        refreshPresetsForFilter()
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
        if (acceleration >= SHAKE_THRESHOLD && now - lastShakeAtMs >= SHAKE_COOLDOWN_MS) {
            lastShakeAtMs = now
            switchToRandomPreset()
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
        visualizerView.keepScreenOn = projectMSettings.keepScreenOn
        window.attributes = window.attributes.apply {
            screenBrightness = if (projectMSettings.maxScreenBrightness) {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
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
        MainViewModel.instance?.setFullscreenActive(false)
        activityResumed = false
        autoSwitchHandler.removeCallbacks(autoSwitchRunnable)
        sensorManager.unregisterListener(shakeSensorListener)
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
    }

    override fun onDestroy() {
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
    }

    private val Int.dp: Int
        get() = (this * resources.displayMetrics.density).toInt()
}

@Composable
private fun FlickerWarningDialog(onConfirm: () -> Unit) {
    var secondsRemaining by remember { mutableIntStateOf(FLICKER_WARNING_SECONDS) }

    LaunchedEffect(Unit) {
        repeat(FLICKER_WARNING_SECONDS) {
            delay(1_000L)
            secondsRemaining--
        }
    }

    BnmvAlertDialog(
        onDismissRequest = {},
        title = stringResource(R.string.fullscreen_flicker_warning_title),
        bodyText = stringResource(R.string.fullscreen_flicker_warning_message),
        confirmButtonText = if (secondsRemaining > 0) {
            stringResource(R.string.fullscreen_flicker_warning_button_wait, secondsRemaining)
        } else {
            stringResource(R.string.fullscreen_flicker_warning_button_dismiss)
        },
        onConfirm = onConfirm,
        onDismiss = {},
        confirmEnabled = secondsRemaining == 0,
        showDismissButton = false,
    )
}

private const val FLICKER_WARNING_SECONDS = 5
