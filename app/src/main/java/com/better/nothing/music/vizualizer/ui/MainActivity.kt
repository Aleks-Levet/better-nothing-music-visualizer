package com.better.nothing.music.vizualizer.ui

import com.better.nothing.music.vizualizer.ui.viewmodel.*

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.PredictiveBackHandler
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.better.nothing.music.vizualizer.BuildConfig
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.logic.isBluetoothOutput
import com.better.nothing.music.vizualizer.logic.isWiredOutput
import com.better.nothing.music.vizualizer.logic.toAudioRoute

import com.better.nothing.music.vizualizer.model.AudioRouteInfo
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.HostSelectionSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()

    private val audioManager by lazy {
        getSystemService(AUDIO_SERVICE) as AudioManager
    }

    private var service: AudioCaptureService? = null
    private var bound = false
    private var pendingResultCode = 0
    private var pendingData: Intent? = null
    private var pendingVisualizerStart = false
    private var showWelcomeRibbon by mutableStateOf(false)

    companion object {
        const val EXTRA_REQUEST_START = "request_start"
        const val EXTRA_OPEN_IDLE_BREATHING_SETTINGS = "open_idle_breathing_settings"
        private const val PREF_LAST_OPENED_VERSION_CODE = "last_opened_version_code"
        private const val STATE_SHOW_WELCOME_RIBBON = "show_welcome_ribbon"
        internal const val CHANGELOG_URL =
            "https://github.com/Aleks-Levet/better-nothing-music-visualizer/blob/main/CHANGELOG.md"
        var serviceStatic: AudioCaptureService? = null
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    
    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refreshConnectedAudioRoute()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            refreshConnectedAudioRoute()
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val localBinder = binder as AudioCaptureService.LocalBinder
            service = localBinder.service
            serviceStatic = service
            bound = true

            service?.setAppInForeground(true)
            applyServiceSettings()

            lifecycleScope.launch {
                service?.isRunningFlow()?.collect { viewModel.setRunning(it) }
            }
            lifecycleScope.launch {
                service?.hapticEnabledFlow()?.collect { viewModel.setHapticMotorEnabled(it, fromService = true) }
            }
            lifecycleScope.launch {
                service?.flashlightEnabledFlow()?.collect { viewModel.setFlashlightEnabled(it, fromService = true) }
            }
            lifecycleScope.launch {
                service?.glyphsEnabledFlow()?.collect { viewModel.setGlyphsEnabled(it, fromService = true) }
            }
            lifecycleScope.launch {
                service?.broadcastEnabledFlow()?.collect { viewModel.setBroadcastEnabled(it, fromService = true) }
            }
            lifecycleScope.launch {
                service?.overlayEnabledFlow()?.collect { viewModel.setOverlayEnabled(it, fromService = true) }
            }
            lifecycleScope.launch {
                service?.edgeEnabledFlow()?.collect { viewModel.setEdgeVisualizerEnabled(it, fromService = true) }
            }
            lifecycleScope.launch {
                service?.lensEnabledFlow()?.collect { viewModel.setLensVisualizerEnabled(it, fromService = true) }
            }

            if (pendingVisualizerStart) {
                val isTrampoline = intent.getBooleanExtra(EXTRA_REQUEST_START, false)
                if (pendingData != null) {
                    service?.startCapture(pendingResultCode, pendingData!!)
                    pendingData = null
                    pendingResultCode = 0
                    if (isTrampoline) finish()
                } else {
                    if (isTrampoline) {
                        toggleVisualizer()
                    } else {
                        service?.startVisualizer()
                    }
                }
                pendingVisualizerStart = false
            }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
            serviceStatic = null
            bound = false
        }
    }

    private val projectionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            deliverProjectionToken(result.resultCode, result.data!!)
        } else {
            if (intent.getBooleanExtra(EXTRA_REQUEST_START, false)) {
                AudioCaptureService.requestTileRefresh(this)
                finish()
            }
        }
    }

    private val audioPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) {
            toggleVisualizer()
        } else {
            Toast.makeText(this, getString(R.string.audio_permission_required), Toast.LENGTH_SHORT).show()
            if (intent.getBooleanExtra(EXTRA_REQUEST_START, false)) {
                AudioCaptureService.requestTileRefresh(this)
                finish()
            }
        }
    }

    private val localNetworkPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) {
            toggleVisualizer()
        } else {
            Toast.makeText(this, getString(R.string.local_network_permission_required), Toast.LENGTH_SHORT).show()
            if (intent.getBooleanExtra(EXTRA_REQUEST_START, false)) {
                AudioCaptureService.requestTileRefresh(this)
                finish()
            }
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        // Proceed regardless of whether permission was granted or denied
        toggleVisualizer(skipNotificationCheck = true)
    }

    private val overlayPermissionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Settings.canDrawOverlays(this)) {
            // If they granted it, enable the master switch
            viewModel.setOnScreenVisualizersEnabled(true, this) {}
        } else {
            Toast.makeText(this, getString(R.string.overlay_permission_denied), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val isTrampoline = intent.getBooleanExtra(EXTRA_REQUEST_START, false)
        if (!isTrampoline) {
            installSplashScreen()
        }
        if (isTrampoline) {
            setTheme(R.style.Theme_Transparent)
            if (Build.VERSION.SDK_INT >= 34) {
                overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }
        }
        super.onCreate(savedInstanceState)
        if (!isTrampoline) {
            showWelcomeRibbon = savedInstanceState?.getBoolean(STATE_SHOW_WELCOME_RIBBON)
                ?: run {
                    val prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE)
                    val previousVersionCode = prefs.getInt(PREF_LAST_OPENED_VERSION_CODE, -1)
                    prefs.edit()
                        .putInt(PREF_LAST_OPENED_VERSION_CODE, BuildConfig.VERSION_CODE)
                        .apply()
                    previousVersionCode != BuildConfig.VERSION_CODE
                }
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_IDLE_BREATHING_SETTINGS, false)) {
            viewModel.openIdleBreathingSettings()
        }
        
        if (isTrampoline) {
            pendingVisualizerStart = true
            // If we are already running and requested to start, it's a toggle to stop
            if (AudioCaptureService.isRunning()) {
                val intentStop = AudioCaptureService.createStopIntent(this)
                startService(intentStop)
                finish()
                return
            }
        }


        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )

        val intentService = Intent(this, AudioCaptureService::class.java)
        bindService(intentService, serviceConnection, BIND_AUTO_CREATE)

        audioManager.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)

        setContent {
            if (isTrampoline) return@setContent

            val selectedTheme by viewModel.selectedTheme.collectAsStateWithLifecycle()
            val selectedFont by viewModel.selectedFont.collectAsStateWithLifecycle()
            val m3eEnabled by viewModel.m3eEnabled.collectAsStateWithLifecycle()
            val musicThemeColor by viewModel.musicThemeColor.collectAsStateWithLifecycle()
            val isRunning by viewModel.runningState.collectAsStateWithLifecycle()
            val customFontPath by viewModel.customFontPath.collectAsStateWithLifecycle()

            val gSansWeight by viewModel.googleSansWeight.collectAsStateWithLifecycle()
            val gSansWidth by viewModel.googleSansWidth.collectAsStateWithLifecycle()
            val gSansSlant by viewModel.googleSansSlant.collectAsStateWithLifecycle()
            val gSansRounding by viewModel.googleSansRounding.collectAsStateWithLifecycle()

            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            LaunchedEffect(isRunning, lifecycleOwner) {
                if (isRunning) {
                    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        while (true) {
                            val s = service ?: serviceStatic
                            if (s != null) {
                                val lightState = s.currentLightState
                                if (lightState != null && lightState.isNotEmpty()) {
                                    viewModel.setVisualizerState(lightState.copyOf())
                                }
                                val raw = s.latestRawFFT
                                if (raw != null) {
                                    viewModel.setFftData(raw)
                                }
                                viewModel.syncIntensities(
                                    AudioCaptureService.hapticRawPeakFlow().value,
                                    AudioCaptureService.hapticMotorIntensityFlow().value,
                                    AudioCaptureService.flashlightRawPeakFlow().value,
                                    AudioCaptureService.flashlightMotorIntensityFlow().value,
                                    AudioCaptureService.phone3aLiteMotorIntensityFlow().value,
                                    AudioCaptureService.hapticBeatFlow().value,
                                    AudioCaptureService.flashlightBeatFlow().value
                                )
                            }
                            delay(16.milliseconds)
                        }
                    }
                } else {
                    viewModel.setFftStateEmpty()
                    viewModel.setVisualizerState(floatArrayOf())
                }
            }

            BetterVizTheme(
                themeName = selectedTheme,
                fontName = selectedFont,
                m3eEnabled = m3eEnabled,
                musicPrimaryColor = musicThemeColor,
                gSansWeight = gSansWeight,
                gSansWidth = gSansWidth,
                gSansSlant = gSansSlant,
                gSansRounding = gSansRounding,
                customFontPath = customFontPath,
            ) {
                val isShowingAbout by viewModel.isShowingAbout.collectAsStateWithLifecycle()
                val isShowingLicense by viewModel.isShowingLicense.collectAsStateWithLifecycle()
                val isShowingStats by viewModel.isShowingStats.collectAsStateWithLifecycle()
                val isShowingAppBlacklist by viewModel.isShowingAppBlacklist.collectAsStateWithLifecycle()
                val isShowingHostPicker by viewModel.isShowingHostPicker.collectAsStateWithLifecycle()
                val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()

                val shouldIntercept by remember {
                    derivedStateOf { isShowingAbout || isShowingLicense || isShowingStats || isShowingAppBlacklist || isShowingHostPicker || selectedTab != Tab.Audio }
                }

                var backProgress by remember { mutableStateOf(0f) }

                PredictiveBackHandler(enabled = shouldIntercept) { progress ->
                    backProgress = 0f
                    try {
                        progress.collect { backEvent ->
                            backProgress = backEvent.progress
                        }
                        // If we get here, the gesture was completed
                        viewModel.navigateBack()
                        
                        // Smoothly finish the slide out animation
                        if (backProgress > 0f) {
                            animate(
                                initialValue = backProgress,
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 500, easing = EaseOutCubic)
                            ) { value, _ ->
                                backProgress = value
                            }
                            // Keep it off-screen for a moment to let AnimatedVisibility finish its fade out
                            delay(200.milliseconds)
                        }
                    } catch (_: Exception) {
                        // Gesture canceled
                        if (backProgress > 0f) {
                            animate(
                                initialValue = backProgress,
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 400, easing = EaseOutCubic)
                            ) { value, _ ->
                                backProgress = value
                            }
                        }
                    } finally {
                        backProgress = 0f
                    }
                }

                    BetterVizApp(
                        viewModel = viewModel,
                        onToggleVisualizer = { toggleVisualizer() },
                        onOverlayPermissionRequest = {
                            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:$packageName".toUri())
                            overlayPermissionLauncher.launch(intent)
                        },
                        onLaunchProjection = { launchProjection() },
                        showWelcomeRibbon = showWelcomeRibbon,
                        onChangelogClick = {
                            showWelcomeRibbon = false
                            startActivity(Intent(Intent.ACTION_VIEW, CHANGELOG_URL.toUri()))
                        },
                        onWelcomeDismiss = {
                            showWelcomeRibbon = false
                        },
                        backProgress = backProgress
                    )

                if (isShowingHostPicker) {
                    HostSelectionSheet(
                        viewModel = viewModel,
                        onDismiss = { viewModel.hideHostPicker() },
                        onHostSelected = { host ->
                            viewModel.connectToHost(host)
                            viewModel.hideHostPicker()
                            // Also start the visualizer after selection
                            toggleVisualizer(forceStart = true)
                        }
                    )
                }

            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_SHOW_WELCOME_RIBBON, showWelcomeRibbon)
        super.onSaveInstanceState(outState)
    }

    private fun toggleVisualizer(forceStart: Boolean = false, skipNotificationCheck: Boolean = false) {
        val s = service ?: return
        val isTrampoline = intent.getBooleanExtra(EXTRA_REQUEST_START, false)
        val startSourceExtra = intent.getStringExtra(AudioCaptureService.EXTRA_START_SOURCE)
        val effectiveStartSource = startSourceExtra ?: "viz_started_in_app"

        if (s.isVisualizerRunning && !forceStart) {
            s.stopVisualizer()
            if (isTrampoline) finish()
        } else {
            // Check for notification permission on Android 13+ if not skipped
            if (!skipNotificationCheck && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    return
                }
            }

            val source = if (isTrampoline) {
                val prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE)
                val saved = prefs.getString(
                    "capture_source",
                    AudioCaptureService.defaultCaptureSource(this).name
                )
                try {
                    AudioCaptureService.CaptureSource.valueOf(
                        saved ?: AudioCaptureService.defaultCaptureSource(this).name
                    )
                } catch (_: Exception) {
                    AudioCaptureService.defaultCaptureSource(this)
                }
            } else {
                viewModel.captureSource.value
            }

            when (source) {
                AudioCaptureService.CaptureSource.INTERNAL -> {
                    val startIntent = Intent(this, AudioCaptureService::class.java).apply {
                        action = AudioCaptureService.ACTION_START
                        putExtra(AudioCaptureService.EXTRA_START_SOURCE, effectiveStartSource)
                    }
                    startForegroundService(startIntent)
                    launchProjection()
                }

                AudioCaptureService.CaptureSource.MIC -> {
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        val startIntent = Intent(this, AudioCaptureService::class.java).apply {
                            action = AudioCaptureService.ACTION_START
                            putExtra(AudioCaptureService.EXTRA_START_SOURCE, effectiveStartSource)
                        }
                        startForegroundService(startIntent)
                        s.startVisualizer()
                        if (isTrampoline) finish()
                    } else {
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
                AudioCaptureService.CaptureSource.VIZUALIZER -> {
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        val startIntent = Intent(this, AudioCaptureService::class.java).apply {
                            action = AudioCaptureService.ACTION_START
                            putExtra(AudioCaptureService.EXTRA_START_SOURCE, effectiveStartSource)
                        }
                        startForegroundService(startIntent)
                        s.startVisualizer()
                        if (isTrampoline) finish()
                    } else {
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                AudioCaptureService.CaptureSource.NETWORK -> {
                    if (Build.VERSION.SDK_INT >= 37 && checkSelfPermission("android.permission.ACCESS_LOCAL_NETWORK") != PackageManager.PERMISSION_GRANTED) {
                        localNetworkPermissionLauncher.launch("android.permission.ACCESS_LOCAL_NETWORK")
                        return
                    }
                    if (!isTrampoline && !forceStart) {
                        viewModel.showHostPicker()
                    } else {
                        val startIntent = Intent(this, AudioCaptureService::class.java).apply {
                            action = AudioCaptureService.ACTION_START
                            putExtra(AudioCaptureService.EXTRA_START_SOURCE, effectiveStartSource)
                        }
                        startForegroundService(startIntent)
                        s.startVisualizer()
                        if (isTrampoline) finish()
                    }
                }

                AudioCaptureService.CaptureSource.ROOT -> {
                    val startIntent = Intent(this, AudioCaptureService::class.java).apply {
                        action = AudioCaptureService.ACTION_START
                        putExtra(AudioCaptureService.EXTRA_START_SOURCE, effectiveStartSource)
                    }

                    startForegroundService(startIntent)
                    s.startVisualizer()

                    if (isTrampoline) finish()
                }
            }
        }
    }

    private fun launchProjection() {
        val projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    private fun deliverProjectionToken(resultCode: Int, data: Intent) {
        val s = service
        if (s != null) {
            s.startCapture(resultCode, data)
            if (intent.getBooleanExtra(EXTRA_REQUEST_START, false)) {
                finish()
            }
        } else {
            pendingResultCode = resultCode
            pendingData = data
            pendingVisualizerStart = true

            val intent = Intent(this, AudioCaptureService::class.java)
            bindService(intent, serviceConnection, BIND_AUTO_CREATE)
        }
    }

    private fun applyServiceSettings() {
        service?.let {
            it.setDevice(viewModel.selectedDevice.value)
            it.setCaptureSource(viewModel.captureSource.value)
            it.setLatencyMs(viewModel.latencyMs.value)
            it.setGamma(viewModel.gammaValue.value)
            it.setSpectrumGain(viewModel.spectrumGain.value)
            it.setHighQualityAnalysis(viewModel.highQualityAnalysis.value)
            it.setSourceHqBackgroundNoise(AudioCaptureService.CaptureSource.INTERNAL, viewModel.hqBackgroundNoiseInternal.value)
            it.setSourceHqBackgroundNoise(AudioCaptureService.CaptureSource.MIC, viewModel.hqBackgroundNoiseMic.value)
            it.setSourceHqBackgroundNoise(AudioCaptureService.CaptureSource.ROOT, viewModel.hqBackgroundNoiseRoot.value)
            it.setSourceHqBackgroundNoise(AudioCaptureService.CaptureSource.VIZUALIZER, viewModel.hqBackgroundNoiseVizualizer.value)
            it.setSourceHqPunchiness(AudioCaptureService.CaptureSource.INTERNAL, viewModel.hqPunchinessInternal.value)
            it.setSourceHqPunchiness(AudioCaptureService.CaptureSource.MIC, viewModel.hqPunchinessMic.value)
            it.setSourceHqPunchiness(AudioCaptureService.CaptureSource.ROOT, viewModel.hqPunchinessRoot.value)
            it.setSourceHqPunchiness(AudioCaptureService.CaptureSource.VIZUALIZER, viewModel.hqPunchinessVizualizer.value)
            it.setSourceSensitivity(AudioCaptureService.CaptureSource.INTERNAL, viewModel.sensitivityInternal.value)
            it.setSourceSensitivity(AudioCaptureService.CaptureSource.MIC, viewModel.sensitivityMic.value)
            it.setSourceSensitivity(AudioCaptureService.CaptureSource.ROOT, viewModel.sensitivityRoot.value)
            it.setSourceSensitivity(AudioCaptureService.CaptureSource.VIZUALIZER, viewModel.sensitivityVizualizer.value)
            it.setMaxBrightness(if (viewModel.glyphsEnabled.value) viewModel.maxBrightness.value else 0)
            it.setSelectedPreset(viewModel.selectedPreset.value)
            it.setHapticMotorEnabled(viewModel.hapticMotorEnabled.value)
            it.setHapticMode(viewModel.hapticMode.value)
            it.setHapticBeatEngineMode(viewModel.hapticBeatEngineMode.value)
            it.setHapticPulseDurationMs(viewModel.hapticPulseDurationMs.value)
            it.setHapticFreqRange(viewModel.hapticFreqMin.value, viewModel.hapticFreqMax.value)
            it.setHapticMultiplier(viewModel.hapticMultiplier.value)
            it.setHapticAudioGain(viewModel.hapticAudioGain.value)
            it.setHapticGamma(viewModel.hapticGamma.value)
            it.setHapticBeatSensitivity(viewModel.hapticBeatSensitivity.value)
            it.setHapticBeatGamma(viewModel.hapticBeatGamma.value)

            it.setFlashlightEnabled(viewModel.flashlightEnabled.value)
            it.setFlashlightMode(viewModel.flashlightMode.value)
            it.setFlashlightBeatEngineMode(viewModel.flashlightBeatEngineMode.value)
            it.setFlashlightPulseDurationMs(viewModel.flashlightPulseDurationMs.value)
            it.setFlashlightFreqRange(viewModel.flashlightFreqMin.value, viewModel.flashlightFreqMax.value)
            it.setFlashlightThreshold(viewModel.flashlightThreshold.value)
            it.setFlashlightBeatSensitivity(viewModel.flashlightBeatSensitivity.value)
            it.setFlashlightSpeedMs(viewModel.flashlightSpeedMs.value)
            it.setFlashlightMaxIntensity(viewModel.flashlightMaxIntensity.value)
            it.setFlashlightBeatGamma(viewModel.flashlightBeatGamma.value)
            it.setFlashlightSpoofLevels(viewModel.spoofFlashlightLevels.value)
            viewModel.setFlashlightIntensityLevels(it.flashlightIntensityLevels)
            it.setIdleBreathingEnabled(viewModel.idleBreathingEnabled.value)
            it.setIdlePattern(viewModel.idlePattern.value)
            it.setIdleBrightness(viewModel.idleBrightness.value)
            it.setIdleBackgroundBrightness(viewModel.idleBackgroundBrightness.value)
            it.setLensVisualizerEnabled(viewModel.onScreenVisualizersEnabled.value && viewModel.lensVisualizerEnabled.value)
            it.setLensVisualizerRadius(viewModel.lensVisualizerRadius.value)
            it.setLensVisualizerWidth(viewModel.lensVisualizerWidth.value)
            it.setLensVisualizerX(viewModel.lensVisualizerX.value)
            it.setLensVisualizerY(viewModel.lensVisualizerY.value)
            it.setLensVisualizerBarWidth(viewModel.lensVisualizerBarWidth.value)
            it.setLensVisualizerMaxHeight(viewModel.lensVisualizerMaxHeight.value)
            it.setLensVisualizerBarCount(viewModel.lensVisualizerBarCount.value)
            it.setLensVisualizerSensitivity(viewModel.lensVisualizerSensitivity.value)
            it.setLensGlowBlurRadius(viewModel.lensGlowBlurRadius.value)
            it.setLensGlowSmooth(viewModel.lensGlowSmooth.value)
            it.setLensColor(viewModel.lensColor.value.toArgb())
            it.setLensStyle(viewModel.lensStyle.value)
            it.setLensOpacity(viewModel.lensOpacity.value)
            
            it.setOverlayEnabled(viewModel.onScreenVisualizersEnabled.value && viewModel.overlayEnabled.value)
            it.setOverlayTopEnabled(viewModel.overlayTopEnabled.value)
            it.setOverlayBottomEnabled(viewModel.overlayBottomEnabled.value)
            it.setOverlayWidth(viewModel.overlayWidth.value)
            it.setEmulateHdrOpacity(viewModel.emulateHdrOpacity.value)
            it.setOverlayHeight(viewModel.overlayHeight.value)
            it.setOverlayHeightBottom(viewModel.overlayHeightBottom.value)
            it.setOverlayYOffset(viewModel.overlayYOffset.value)
            it.setOverlaySensitivity(viewModel.overlaySensitivity.value)
            it.setOverlaySensitivityBottom(viewModel.overlaySensitivityBottom.value)
            it.setOverlayGlowBlurRadius(viewModel.overlayGlowBlurRadius.value)
            it.setOverlayGlowSmooth(viewModel.overlayGlowSmooth.value)
            it.setOverlayColor(viewModel.overlayColor.value.toArgb())
            it.setOverlayStyle(viewModel.overlayStyle.value)
            it.setOverlayOpacity(viewModel.overlayOpacity.value)
            it.setOverlayAppBlacklist(viewModel.overlayAppBlacklist.value)
            
            it.setEdgeVisualizerEnabled(viewModel.onScreenVisualizersEnabled.value && viewModel.edgeVisualizerEnabled.value)
            it.setEdgeThickness(viewModel.edgeThickness.value)
            it.setEdgeSensitivity(viewModel.edgeSensitivity.value)
            it.setEdgeGlowBlurRadius(viewModel.edgeGlowBlurRadius.value)
            it.setEdgeGlowSmooth(viewModel.edgeGlowSmooth.value)
            it.setEdgeBarCounts(viewModel.edgeBarCountHoriz.value, viewModel.edgeBarCountVert.value)
            it.setEdgeCornerRadius(viewModel.edgeCornerRadius.value)
            it.setEdgeColor(viewModel.edgeColor.value.toArgb())
            it.setEdgeTopEnabled(viewModel.edgeTopEnabled.value)
            it.setEdgeBottomEnabled(viewModel.edgeBottomEnabled.value)
            it.setEdgeStyle(viewModel.edgeStyle.value)
            it.setEdgeOpacity(viewModel.edgeOpacity.value)
            it.setRoundedBarsEnabled(viewModel.roundedBarsEnabled.value)

            it.setVisualizerColorType(viewModel.visualizerColorType.value)
            val activeGrad = viewModel.visualizerGradients.value.find { g -> g.id == viewModel.activeGradientId.value }
            if (activeGrad != null) {
                it.setActiveGradientColors(activeGrad.colors.toIntArray())
            }
            it.setGradientSpinToBeat(viewModel.gradientSpinToBeat.value)
            it.setGradientSmoothness(viewModel.gradientSmoothness.value)
        }
    }

    private fun refreshConnectedAudioRoute() {
        val route = resolvePreferredAudioRoute()
        if (route != null) {
            serviceStatic?.setAudioRoute(route)
            if (viewModel.autoDeviceMemorize.value) {
                viewModel.reloadLatencyForCurrentRoute()
            }
        }
    }

    private fun resolvePreferredAudioRoute(): AudioRoute? {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        var preferred: AudioDeviceInfo? = null
        for (device in outputs) {
            if (device.isBluetoothOutput()) {
                preferred = device
                break
            }
        }
        if (preferred == null) {
            for (device in outputs) {
                if (device.isWiredOutput()) {
                    preferred = device
                    break
                }
            }
        }
        if (preferred == null) {
            for (device in outputs) {
                if (device.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                    preferred = device
                    break
                }
            }
        }
        return preferred?.toAudioRoute()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_IDLE_BREATHING_SETTINGS, false)) {
            viewModel.openIdleBreathingSettings()
        }
        if (intent.getBooleanExtra(EXTRA_REQUEST_START, false)) {
            if (bound) {
                toggleVisualizer()
            } else {
                pendingVisualizerStart = true
            }
        }
    }

    override fun onStart() {
        super.onStart()
        service?.setAppInForeground(true)
    }

    override fun onStop() {
        super.onStop()
        service?.setAppInForeground(false)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unbindService(serviceConnection)
        } catch (_: Exception) {}
        try {
            audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        } catch (_: Exception) {}
    }

    override fun finish() {
        super.finish()
        if (intent.getBooleanExtra(EXTRA_REQUEST_START, false)) {
            if (Build.VERSION.SDK_INT >= 34) {
                overrideActivityTransition(android.app.Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
            } else {
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }
        }
    }
}
