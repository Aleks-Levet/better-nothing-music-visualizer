package com.better.nothing.music.vizualizer.projectm

import android.content.Intent
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.PixelCopy
import android.view.View
import android.view.WindowManager
import java.io.FileOutputStream
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.ui.MainViewModel
import com.better.nothing.music.vizualizer.ui.TrampolineActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

class ProjectMFullscreenActivity : ComponentActivity() {

    private lateinit var presetManager: ProjectMPresetManager
    private lateinit var projectMSettings: ProjectMSettings

    private var presetFiles: List<File> = emptyList()
    private var currentPresetIndex = 0
    private var currentPresetFile: File? = null
    private var activePresetFilter: ProjectMSettings.PresetFilter? = null

    // Compose State exposed to UI
    private val _uiState = mutableStateOf(FullscreenUiState())
    val uiState: State<FullscreenUiState> = _uiState

    // References to GL view for method calls
    private var visualizerViewRef: ProjectMVisualizerView? = null
    private var isCurrentlySilent5Sec = false
    private var isCurrentlySilent10Min = false

    private fun updateKeepScreenOn(isSilent10Min: Boolean = isCurrentlySilent10Min) {
        isCurrentlySilent10Min = isSilent10Min
        val shouldKeepOn = projectMSettings.keepScreenOn && !isSilent10Min
        if (shouldKeepOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        visualizerViewRef?.keepScreenOn = shouldKeepOn
    }

    private fun updateScreenBrightness() {
        val shouldForceMax = projectMSettings.maxScreenBrightness &&
            !(projectMSettings.releaseBrightnessWhenSilent && isCurrentlySilent5Sec)
        window.attributes = window.attributes.apply {
            screenBrightness = if (shouldForceMax) {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
            } else {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
    }

    private val sensorManager by lazy { getSystemService(SENSOR_SERVICE) as SensorManager }
    private val gravity = FloatArray(3)
    private var hasGravityEstimate = false
    private var lastShakeAtMs = 0L
    private var activityResumed = false
    private var isFromNetworkSync = false

    private val osdHandler = Handler(Looper.getMainLooper())
    private val pillFadeOutRunnable = Runnable { hidePill() }
    private val fullOsdFadeOutRunnable = Runnable { hideFullOsd() }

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
        presetFiles = getSwitchablePresets()

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                FullscreenVisualizerScreen(
                    uiState = _uiState.value,
                    onVisualizerCreated = { view ->
                        visualizerViewRef = view
                        view.renderResolution = projectMSettings.renderResolution
                        view.setOnSilenceStateChangedListener { isSilent5Sec ->
                            isCurrentlySilent5Sec = isSilent5Sec
                            updateScreenBrightness()
                        }
                        view.setOnKeepScreenOnSilenceStateChangedListener { isSilent10Min ->
                            updateKeepScreenOn(isSilent10Min)
                        }
                        updateKeepScreenOn()
                        checkAndLoadInitialPresets()
                    },
                    onTap = {
                        toggleFullOsd()
                    },
                    onSwipeLeft = {
                        switchPreset(1)
                    },
                    onSwipeRight = {
                        switchPreset(-1)
                    },
                    onSwipeUp = {
                        toggleCurrentFavorite()
                    },
                    onSwipeDown = {
                        finish()
                    }
                )
            }
        }
    }

    private fun checkAndLoadInitialPresets() {
        lifecycleScope.launch {
            if (!presetManager.hasPresets()) {
                withContext(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = true,
                        downloadProgress = 0,
                        statusMessage = getString(R.string.milkdrop_downloading_presets)
                    )
                }
                val result = presetManager.downloadPresetPack { progress ->
                    lifecycleScope.launch(Dispatchers.Main) {
                        _uiState.value = _uiState.value.copy(
                            downloadProgress = progress,
                            statusMessage = getString(R.string.milkdrop_downloading_presets_progress, progress)
                        )
                    }
                }
                withContext(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(isLoading = false)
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
                visualizerViewRef?.loadPreset(vibrantPreset.absolutePath)
                showPresetPill(vibrantPreset)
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
        visualizerViewRef?.loadPreset(preset.absolutePath, smoothTransition)
        if (!isFromNetworkSync && projectMSettings.syncPresetsOverUdp) {
            val relativePath = try {
                preset.relativeTo(presetManager.presetsDir).path
            } catch (_: Exception) {
                preset.name
            }
            AudioCaptureService.sInstance?.udpSync?.sendPresetSync(relativePath)
        }
        if (showFeedback) {
            visualizerViewRef?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        showPresetPill(preset)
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
            android.widget.Toast.makeText(this, getString(R.string.milkdrop_no_preset_favorite), android.widget.Toast.LENGTH_SHORT).show()
            return
        }

        val isNowFavorite = presetManager.toggleFavorite(preset)
        if (isNowFavorite) {
            captureFrameAndSaveThumbnail(preset)
        }

        visualizerViewRef?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        refreshPresetsForFilter()
        showPresetPill(preset)
    }

    private fun captureFrameAndSaveThumbnail(presetFile: File) {
        val view = visualizerViewRef ?: return
        val width = view.width
        val height = view.height
        if (width <= 0 || height <= 0) return

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        PixelCopy.request(
            view,
            bitmap,
            { copyResult ->
                if (copyResult == PixelCopy.SUCCESS) {
                    lifecycleScope.launch(Dispatchers.IO) {
                        try {
                            val minDim = minOf(bitmap.width, bitmap.height)
                            val startX = (bitmap.width - minDim) / 2
                            val startY = (bitmap.height - minDim) / 2
                            val croppedBitmap = Bitmap.createBitmap(bitmap, startX, startY, minDim, minDim)
                            val scaledBitmap = Bitmap.createScaledBitmap(croppedBitmap, 500, 500, true)

                            val thumbnailFile = presetManager.getThumbnailFile(presetFile)
                            thumbnailFile.parentFile?.mkdirs()
                            FileOutputStream(thumbnailFile).use { out ->
                                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 75, out)
                            }

                            if (croppedBitmap != bitmap) croppedBitmap.recycle()
                            scaledBitmap.recycle()
                            bitmap.recycle()
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to save favorite preset thumbnail", e)
                        }
                    }
                } else {
                    bitmap.recycle()
                    Log.w(TAG, "PixelCopy frame capture failed with result code: $copyResult")
                }
            },
            Handler(Looper.getMainLooper())
        )
    }

    private fun showPresetPill(preset: File) {
        osdHandler.removeCallbacks(pillFadeOutRunnable)
        osdHandler.removeCallbacks(fullOsdFadeOutRunnable)

        val title = preset.nameWithoutExtension
        val category = presetManager.getCategoryForPreset(preset)
        val isFav = presetManager.isFavorite(preset)

        _uiState.value = _uiState.value.copy(
            pillTitle = title,
            pillCategory = presetManager.getCategoryLabel(category),
            pillIsFavorite = isFav,
            showPill = true,
            showFullOsd = false
        )

        osdHandler.postDelayed(pillFadeOutRunnable, PILL_AUTO_HIDE_DELAY_MS)
    }

    private fun hidePill() {
        _uiState.value = _uiState.value.copy(showPill = false)
    }

    private fun showFullOsd() {
        osdHandler.removeCallbacks(pillFadeOutRunnable)
        osdHandler.removeCallbacks(fullOsdFadeOutRunnable)

        val preset = currentPresetFile
        val title = preset?.nameWithoutExtension ?: getString(R.string.full_screen_visualizer)
        val category = preset?.let { presetManager.getCategoryForPreset(it) } ?: ""
        val isFav = preset?.let { presetManager.isFavorite(it) } ?: false
        val isShakeEnabled = projectMSettings.shakeToSwitchPresets

        _uiState.value = _uiState.value.copy(
            showPill = false,
            showFullOsd = true,
            fullOsdTitle = title,
            fullOsdCategory = presetManager.getCategoryLabel(category),
            fullOsdIsFavorite = isFav,
            isShakeEnabled = isShakeEnabled
        )

        osdHandler.postDelayed(fullOsdFadeOutRunnable, FULL_OSD_AUTO_HIDE_DELAY_MS)
    }

    private fun hideFullOsd() {
        _uiState.value = _uiState.value.copy(showFullOsd = false)
    }

    private fun toggleFullOsd() {
        if (_uiState.value.showFullOsd) {
            hideFullOsd()
        } else {
            showFullOsd()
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
        visualizerViewRef?.renderResolution = projectMSettings.renderResolution
        updateKeepScreenOn()
        updateScreenBrightness()
        if (presetFiles.isNotEmpty() && currentPresetFile != null) {
            showPresetPill(currentPresetFile!!)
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
        osdHandler.removeCallbacks(pillFadeOutRunnable)
        osdHandler.removeCallbacks(fullOsdFadeOutRunnable)
        MainViewModel.instance?.setFullscreenActive(false)
        activityResumed = false
        autoSwitchHandler.removeCallbacks(autoSwitchRunnable)
        sensorManager.unregisterListener(shakeSensorListener)
        AudioCaptureService.sInstance?.udpSync?.stopPresetSyncListener()
        hasGravityEstimate = false
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        visualizerViewRef?.keepScreenOn = false
        window.attributes = window.attributes.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        super.onPause()
    }

    private fun scheduleAutoSwitch() {
        autoSwitchHandler.removeCallbacks(autoSwitchRunnable)
        val isSlave = AudioCaptureService.sInstance?.isSlaveDevice() ?: false
        if (!activityResumed || !projectMSettings.autoSwitchPresets || presetFiles.size < 2 || isSlave) return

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
        visualizerViewRef?.loadPresetString(defaultPreset)
        _uiState.value = _uiState.value.copy(
            pillTitle = getString(R.string.full_screen_visualizer),
            pillCategory = "",
            pillIsFavorite = false,
            showPill = true
        )
        osdHandler.postDelayed(pillFadeOutRunnable, PILL_AUTO_HIDE_DELAY_MS)
    }

    override fun onDestroy() {
        osdHandler.removeCallbacks(pillFadeOutRunnable)
        osdHandler.removeCallbacks(fullOsdFadeOutRunnable)
        MainViewModel.instance?.setFullscreenActive(false)
        visualizerViewRef?.onDestroy()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (event?.repeatCount ?: 0 > 0) return true
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                switchPreset(1)
                true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                switchPreset(-1)
                true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                toggleCurrentFavorite()
                true
            }
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_ESCAPE -> {
                finish()
                true
            }
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_BUTTON_A -> {
                toggleFullOsd()
                true
            }
            KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_PAGE_DOWN,
            KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                switchPreset(1)
                true
            }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            KeyEvent.KEYCODE_PAGE_UP,
            KeyEvent.KEYCODE_CHANNEL_UP -> {
                switchPreset(-1)
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_ESCAPE,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_MEDIA_NEXT,
            KeyEvent.KEYCODE_PAGE_DOWN,
            KeyEvent.KEYCODE_CHANNEL_DOWN,
            KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            KeyEvent.KEYCODE_PAGE_UP,
            KeyEvent.KEYCODE_CHANNEL_UP -> true
            else -> super.onKeyUp(keyCode, event)
        }
    }

    companion object {
        private const val TAG = "ProjectMFullscreen"
        private const val TRANSITION_PRESET_CATEGORY = "! Transition"
        private const val GRAVITY_FILTER_ALPHA = 0.8f
        private const val SHAKE_THRESHOLD = 12f
        private const val SHAKE_COOLDOWN_MS = 1_200L
        private const val PILL_AUTO_HIDE_DELAY_MS = 2_500L
        private const val FULL_OSD_AUTO_HIDE_DELAY_MS = 5_000L
    }
}

data class FullscreenUiState(
    val isLoading: Boolean = false,
    val downloadProgress: Int = 0,
    val statusMessage: String = "",
    val showPill: Boolean = false,
    val pillTitle: String = "",
    val pillCategory: String = "",
    val pillIsFavorite: Boolean = false,
    val showFullOsd: Boolean = false,
    val fullOsdTitle: String = "",
    val fullOsdCategory: String = "",
    val fullOsdIsFavorite: Boolean = false,
    val isShakeEnabled: Boolean = false,
)

@Composable
fun FullscreenVisualizerScreen(
    uiState: FullscreenUiState,
    onVisualizerCreated: (ProjectMVisualizerView) -> Unit,
    onTap: () -> Unit,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit,
    onSwipeUp: () -> Unit,
    onSwipeDown: () -> Unit,
) {
    val context = LocalContext.current
    val ndotFont = remember {
        try {
            ResourcesCompat.getFont(context, R.font.ndot57)?.let { FontFamily(it) }
        } catch (_: Exception) {
            null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() }
                )
            }
            .pointerInput(Unit) {
                var totalDragX = 0f
                var totalDragY = 0f
                detectDragGestures(
                    onDragStart = {
                        totalDragX = 0f
                        totalDragY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        totalDragX += dragAmount.x
                        totalDragY += dragAmount.y
                    },
                    onDragEnd = {
                        if (abs(totalDragX) > abs(totalDragY)) {
                            if (abs(totalDragX) > 60) {
                                if (totalDragX > 0) {
                                    onSwipeRight() // Previous preset
                                } else {
                                    onSwipeLeft() // Next preset
                                }
                            }
                        } else {
                            if (abs(totalDragY) > 80) {
                                if (totalDragY > 0) {
                                    onSwipeDown() // Exit activity
                                } else {
                                    onSwipeUp() // Toggle favorite
                                }
                            }
                        }
                    }
                )
            }
    ) {
        // 1. OpenGL Visualizer Surface View
        AndroidView(
            factory = { ctx ->
                ProjectMVisualizerView(ctx).apply {
                    onVisualizerCreated(this)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Loading State (Preset download progress)
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(24.dp)
                ) {
                    CircularProgressIndicator(
                        progress = { uiState.downloadProgress / 100f },
                        modifier = Modifier.size(64.dp),
                        color = Color.White,
                        trackColor = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = uiState.statusMessage,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontFamily = ndotFont
                    )
                }
            }
        }

        // 3. Minimal Preset Feedback Pill (Shown on preset change or favorite toggle)
        AnimatedVisibility(
            visible = uiState.showPill && !uiState.showFullOsd,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 36.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Black.copy(alpha = 0.75f),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .widthIn(max = 620.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = uiState.pillTitle,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = ndotFont,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (uiState.pillCategory.isNotBlank()) {
                                Text(
                                    text = uiState.pillCategory,
                                    color = Color.LightGray,
                                    fontSize = 11.sp,
                                    fontFamily = ndotFont,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (uiState.pillIsFavorite) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF332B00),
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp
                            ) {
                                Text(
                                    text = "★",
                                    color = Color(0xFFFFD700),
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Full OSD Gesture Guide & Preset Info Card (Shown on Single Tap)
        AnimatedVisibility(
            visible = uiState.showFullOsd,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.75f),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                    // Header: Preset Info
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.fullOsdTitle,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = ndotFont,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (uiState.fullOsdCategory.isNotBlank()) {
                                Text(
                                    text = uiState.fullOsdCategory,
                                    color = Color.LightGray,
                                    fontSize = 13.sp,
                                    fontFamily = ndotFont,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (uiState.fullOsdIsFavorite) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF332B00)
                            ) {
                                Text(
                                    text = "★ ${stringResource(R.string.osd_favorite)}",
                                    color = Color(0xFFFFD700),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.15f))

                    // Gesture Hints
                    Text(
                        text = stringResource(R.string.osd_gestures_controls),
                        color = Color.Gray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GestureItem(badge = stringResource(R.string.osd_swipe_lr), title = stringResource(R.string.osd_switch_preset), desc = stringResource(R.string.osd_browse_presets_desc))
                        GestureItem(badge = stringResource(R.string.osd_swipe_up), title = stringResource(R.string.osd_favorite_preset), desc = stringResource(R.string.osd_favorite_preset_desc))
                        GestureItem(badge = stringResource(R.string.osd_swipe_down), title = stringResource(R.string.osd_exit_visualizer), desc = stringResource(R.string.osd_return_main_screen))
                        GestureItem(badge = stringResource(R.string.osd_double_tap), title = stringResource(R.string.osd_also_exit), desc = stringResource(R.string.osd_same_as_swipe_down))
                        GestureItem(badge = stringResource(R.string.osd_remote_keyboard), title = stringResource(R.string.osd_remote_keyboard_title), desc = stringResource(R.string.osd_remote_keyboard_desc))
                        if (uiState.isShakeEnabled) {
                            GestureItem(badge = stringResource(R.string.osd_shake), title = stringResource(R.string.osd_randomize), desc = stringResource(R.string.osd_jump_random_preset))
                        }
                    }
                }
              }
            }
        }
    }
}

@Composable
fun GestureItem(badge: String, title: String, desc: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.DarkGray.copy(alpha = 0.6f),
            modifier = Modifier.width(90.dp)
        ) {
            Text(
                text = badge,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.padding(vertical = 4.dp, horizontal = 6.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = desc,
                color = Color.LightGray,
                fontSize = 11.sp
            )
        }
    }
}
