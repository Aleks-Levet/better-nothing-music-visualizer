package com.better.nothing.music.vizualizer.ui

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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.better.nothing.music.vizualizer.BuildConfig
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.AudioScreen
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.FlashlightScreen
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.GlyphsScreen
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.HapticsScreen
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.HostSelectionSheet
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.SettingsScreen
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.VisualsScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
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
    private var pendingNavigationRequest by mutableStateOf<NavigationRequest?>(null)
    private var navigationRequestId by mutableIntStateOf(0)

    companion object {
        const val EXTRA_REQUEST_START = "request_start"
        const val EXTRA_OPEN_IDLE_BREATHING_SETTINGS = "open_idle_breathing_settings"
        private const val PREF_LAST_OPENED_VERSION_CODE = "last_opened_version_code"
        private const val STATE_SHOW_WELCOME_RIBBON = "show_welcome_ribbon"
        internal const val CHANGELOG_URL =
            "https://github.com/Aleks-Levet/better-nothing-music-visualizer/blob/main/CHANGELOG.md"
        var serviceStatic: AudioCaptureService? = null
        private var currentInstance: MainActivity? = null

        fun reapplyServiceSettings() {
            currentInstance?.applyServiceSettings()
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    private fun requestIdleBreathingSettingsNavigation() {
        navigationRequestId += 1
        pendingNavigationRequest = NavigationRequest(
            id = navigationRequestId,
            route = AppNavigationRoutes.IDLE_BREATHING_SETTINGS
        )
    }
    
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
        currentInstance = this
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
            requestIdleBreathingSettingsNavigation()
            intent.removeExtra(EXTRA_OPEN_IDLE_BREATHING_SETTINGS)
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
                gSansWeight = gSansWeight,
                gSansWidth = gSansWidth,
                gSansSlant = gSansSlant,
                gSansRounding = gSansRounding,
                customFontPath = customFontPath,
            ) {
                val navController = rememberNavController()
                val currentBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = currentBackStackEntry?.destination?.route
                val isShowingHostPicker by viewModel.isShowingHostPicker.collectAsStateWithLifecycle()
                val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
                val isFirstTime by viewModel.isFirstTime.collectAsStateWithLifecycle()
                var hasAutoOpenedWelcomeTour by remember { mutableStateOf(false) }

                LaunchedEffect(pendingNavigationRequest) {
                    val request = pendingNavigationRequest ?: return@LaunchedEffect
                    navController.navigate(request.route) {
                        popUpTo(AppNavigationRoutes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                    if (pendingNavigationRequest == request) {
                        pendingNavigationRequest = null
                    }
                }

                LaunchedEffect(currentRoute, isFirstTime, pendingNavigationRequest) {
                    if (
                        pendingNavigationRequest == null &&
                        isFirstTime &&
                        !hasAutoOpenedWelcomeTour &&
                        currentRoute == AppNavigationRoutes.HOME
                    ) {
                        hasAutoOpenedWelcomeTour = true
                        navController.navigate(AppNavigationRoutes.WELCOME_TOUR) {
                            launchSingleTop = true
                        }
                    }
                }

                val shouldIntercept = currentRoute == AppNavigationRoutes.HOME &&
                        (isShowingHostPicker || selectedTab != Tab.Audio)
                var backProgress by remember { mutableStateOf(0f) }
                val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600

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

                Box(modifier = Modifier.fillMaxSize()) {
                    val maxTabletBackdropBlur = 70.dp
                    val blurRadius by animateDpAsState(
                        targetValue = if (isTablet && currentRoute != AppNavigationRoutes.HOME) {
                            maxTabletBackdropBlur
                        } else {
                            0.dp
                        },
                        animationSpec = tween(360, easing = EaseOutCubic),
                        label = "tablet_backdrop_blur"
                    )
                    val blurProgress = (blurRadius.value / maxTabletBackdropBlur.value).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (blurRadius > 0.dp) {
                                    Modifier.blur(blurRadius)
                                } else {
                                    Modifier
                                }
                            )
                    ) {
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
                            backProgress = backProgress,
                            onNavigateToScreen = { route ->
                                navController.navigate(route) {
                                    launchSingleTop = true
                                }
                            }
                        )
                        if (blurRadius > 0.dp) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        MaterialTheme.colorScheme.scrim.copy(
                                            alpha = 0.46f * blurProgress
                                        )
                                    )
                            )
                        }
                    }

                    MainNavigationHost(
                        navController = navController,
                        viewModel = viewModel,
                        isTablet = isTablet
                    )

                    if (isShowingHostPicker) {
                        HostSelectionSheet(
                            viewModel = viewModel,
                            onDismiss = { viewModel.hideHostPicker() },
                            onHostSelected = { host ->
                                viewModel.connectToHost(host)
                                viewModel.hideHostPicker()
                                toggleVisualizer(forceStart = true)
                            }
                        )
                    }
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
            val audioService = it
            val gradients = viewModel.visualizerGradients.value
            if (viewModel.visualizerColorType.value == "album_art") {
                val encoded = getSharedPreferences("viz_prefs", MODE_PRIVATE)
                    .getString("album_art_gradient_colors", null)
                val colors = encoded?.split(",")?.mapNotNull { it.toIntOrNull() }
                val albumArtColors =
                    if (colors?.size == 3) colors.toIntArray()
                    else IntArray(3) { viewModel.overlayColor.value.toArgb() }
                audioService.setOverlayGradientColors(albumArtColors)
                audioService.setEdgeGradientColors(albumArtColors)
                audioService.setLensGradientColors(albumArtColors)
            } else {
                gradients.find { g -> g.id == viewModel.overlayGradientId.value }?.let { gradient ->
                    audioService.setOverlayGradientColors(gradient.colors.toIntArray())
                }
                gradients.find { g -> g.id == viewModel.edgeGradientId.value }?.let { gradient ->
                    audioService.setEdgeGradientColors(gradient.colors.toIntArray())
                }
                gradients.find { g -> g.id == viewModel.lensGradientId.value }?.let { gradient ->
                    audioService.setLensGradientColors(gradient.colors.toIntArray())
                }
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
            requestIdleBreathingSettingsNavigation()
            intent.removeExtra(EXTRA_OPEN_IDLE_BREATHING_SETTINGS)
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
        if (currentInstance === this) {
            currentInstance = null
        }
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

fun AudioDeviceInfo.isBluetoothOutput(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER || type == AudioDeviceInfo.TYPE_BLE_BROADCAST
        } else {
            type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
        }
    } else {
        type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
    }
}

fun AudioDeviceInfo.isWiredOutput(): Boolean {
    return type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || type == AudioDeviceInfo.TYPE_WIRED_HEADSET || type == AudioDeviceInfo.TYPE_USB_HEADSET
}

fun AudioDeviceInfo.toAudioRoute(): AudioRoute {
    val name = if (type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) MainViewModel.instance?.ctx?.getString(R.string.internal_speaker) ?: "Internal Speaker" else productName.toString()
    return AudioRoute(type.toString() + "_" + name, name)
}

@SuppressLint("FrequentlyChangingValue")
@Composable
internal fun BetterVizApp(
    viewModel: MainViewModel,
    onToggleVisualizer: () -> Unit,
    onOverlayPermissionRequest: () -> Unit,
    onLaunchProjection: () -> Unit = {},
    showWelcomeRibbon: Boolean,
    onChangelogClick: () -> Unit,
    onWelcomeDismiss: () -> Unit,
    backProgress: Float = 0f,
    onNavigateToScreen: (String) -> Unit
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isRunning by viewModel.runningState.collectAsStateWithLifecycle()
    val visualizerStartCount by viewModel.visualizerStartCount.collectAsStateWithLifecycle()
    val totalVisualizedTime by viewModel.totalVisualizedTime.collectAsStateWithLifecycle()
    val selectedDevice by viewModel.selectedDevice.collectAsStateWithLifecycle()
    val developerModeEnabled by viewModel.developerModeEnabled.collectAsStateWithLifecycle()

    val glyphsEnabled by viewModel.glyphsEnabled.collectAsStateWithLifecycle()
    val hapticsEnabled by viewModel.hapticMotorEnabled.collectAsStateWithLifecycle()
    val visualsEnabled by viewModel.overlayEnabled.collectAsStateWithLifecycle()
    val edgeEnabled by viewModel.edgeVisualizerEnabled.collectAsStateWithLifecycle()
    val lensEnabled by viewModel.lensVisualizerEnabled.collectAsStateWithLifecycle()
    val flashlightEnabled by viewModel.flashlightEnabled.collectAsStateWithLifecycle()
    val onScreenVisualizersEnabled by viewModel.onScreenVisualizersEnabled.collectAsStateWithLifecycle()
    val isShowingOverlayDisclaimer by viewModel.isShowingOverlayDisclaimer.collectAsStateWithLifecycle()
    val isShowingFlashlightDisclaimer by viewModel.isShowingFlashlightDisclaimer.collectAsStateWithLifecycle()

    if (isShowingOverlayDisclaimer) {
        BnmvAlertDialog(
            onDismissRequest = { viewModel.dismissOverlayDisclaimer() },
            title = stringResource(id = R.string.overlay_disclaimer_title),
            bodyText = stringResource(id = R.string.overlay_disclaimer_message)
        )
    }

    if (isShowingFlashlightDisclaimer) {
        BnmvAlertDialog(
            onDismissRequest = { viewModel.dismissFlashlightDisclaimer() },
            title = stringResource(id = R.string.flashlight_disclaimer_title),
            bodyText = stringResource(id = R.string.flashlight_disclaimer_text)
        )
    }

    val config = LocalConfiguration.current
    val isTablet = config.smallestScreenWidthDp >= 600 && config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    val canAccessFlashlight by viewModel.canAccessFlashlight.collectAsStateWithLifecycle()

    val visibleTabs = remember(selectedDevice, glyphsEnabled, hapticsEnabled, visualsEnabled, edgeEnabled, lensEnabled, flashlightEnabled, onScreenVisualizersEnabled, isTablet, canAccessFlashlight) {
        var tabs = Tab.entries.toList()

        if (!isTablet) {
            if (selectedDevice == com.better.nothing.music.vizualizer.model.DeviceProfile.DEVICE_UNKNOWN || !glyphsEnabled) {
                tabs = tabs.filter { it != Tab.Glyphs }
            }
            if (!viewModel.hasHapticMotor || !hapticsEnabled) {
                tabs = tabs.filter { it != Tab.Haptics }
            }
            if (!canAccessFlashlight || !flashlightEnabled) {
                tabs = tabs.filter { it != Tab.Flashlight }
            }
        } else {
            // On tablet, we show supported features even if disabled (placeholders)
            if (selectedDevice == com.better.nothing.music.vizualizer.model.DeviceProfile.DEVICE_UNKNOWN) {
                tabs = tabs.filter { it != Tab.Glyphs }
            }
            if (!viewModel.hasHapticMotor) {
                tabs = tabs.filter { it != Tab.Haptics }
            }
            if (!canAccessFlashlight) {
                tabs = tabs.filter { it != Tab.Flashlight }
            }
        }

        if (!onScreenVisualizersEnabled) {
            tabs = tabs.filter { it != Tab.Visuals }
        }
        tabs
    }

    val pagerState = rememberPagerState(initialPage = visibleTabs.indexOf(selectedTab).coerceAtLeast(0)) { visibleTabs.size }
    var isProgrammaticScroll by remember { mutableStateOf(false) }

    var predictiveBackInitialTab by remember { mutableStateOf<Tab?>(null) }

    // Handle predictive back pager animation
    LaunchedEffect(backProgress) {
        if (backProgress > 0f) {
            if (predictiveBackInitialTab == null) {
                predictiveBackInitialTab = selectedTab
            }
            val startTab = predictiveBackInitialTab ?: selectedTab
            if (startTab != Tab.Audio) {
                val currentIndex = visibleTabs.indexOf(startTab).coerceAtLeast(0)
                val targetIndex = 0
                val targetPageValue = currentIndex + (targetIndex - currentIndex) * backProgress
                val page = targetPageValue.roundToInt()
                val offset = targetPageValue - page
                pagerState.scrollToPage(page, offset)
            }
        } else {
            if (predictiveBackInitialTab != null) {
                val startTab = predictiveBackInitialTab
                if (startTab != Tab.Audio) {
                    val target = visibleTabs.indexOf(selectedTab).coerceAtLeast(0)
                    pagerState.scrollToPage(target)
                }
                predictiveBackInitialTab = null
            }
        }
    }

    // Sync pager when selectedTab changes (e.g. from bottom bar)
    LaunchedEffect(selectedTab, visibleTabs) {
        if (selectedTab !in visibleTabs) {
            val fallback = visibleTabs.firstOrNull() ?: Tab.Audio
            viewModel.selectTab(fallback, recordHistory = false)
            return@LaunchedEffect
        }
        val target = visibleTabs.indexOf(selectedTab).coerceAtLeast(0)
        if (pagerState.currentPage != target) {
            isProgrammaticScroll = true
            try {
                if (backProgress > 0f) {
                    pagerState.scrollToPage(target)
                } else {
                    pagerState.animateScrollToPage(target)
                }
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    // Sync selectedTab when pager is scrolled by user
    LaunchedEffect(pagerState, visibleTabs) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            if (!isProgrammaticScroll && backProgress == 0f) {
                val swipedTab = visibleTabs.getOrNull(page)
                if (swipedTab != null && swipedTab != selectedTab && selectedTab in visibleTabs) {
                    viewModel.selectTab(swipedTab, recordHistory = false)
                }
            }
        }
    }

    // CRITICAL: Handle dynamic tab visibility changes to prevent jumping to Settings
    LaunchedEffect(visibleTabs) {
        if (selectedTab !in visibleTabs) {
            val fallback = visibleTabs.firstOrNull() ?: Tab.Audio
            viewModel.selectTab(fallback, recordHistory = false)
        } else {
            val targetIndex = visibleTabs.indexOf(selectedTab).coerceAtLeast(0)
            if (pagerState.currentPage != targetIndex) {
                isProgrammaticScroll = true
                try {
                    pagerState.scrollToPage(targetIndex)
                } finally {
                    isProgrammaticScroll = false
                }
            }
        }
    }

    val tabletTabWidth by viewModel.tabletTabWidth.collectAsStateWithLifecycle()
    val appUpdateStatus by viewModel.appUpdateStatus.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    var fabCenter by remember { mutableStateOf<Offset?>(null) }
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }

    var contentPadding by remember { mutableStateOf(PaddingValues(0.dp)) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { overlayOrigin = it.positionInRoot() }
    ) {
        Scaffold(
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isTablet) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                ) {
                    AnimatedVisibility(
                        visible = showWelcomeRibbon,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        AppUpdateRibbon(
                            content = AppRibbonContent.Welcome(
                                versionName = BuildConfig.VERSION_NAME,
                                onChangelogClick = onChangelogClick,
                                onDismiss = onWelcomeDismiss
                            )
                        )
                    }

                    AnimatedVisibility(
                        visible = appUpdateStatus is MainViewModel.AppUpdateStatus.Available || appUpdateStatus is MainViewModel.AppUpdateStatus.Downloading,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        AppUpdateRibbon(
                            content = AppRibbonContent.Update(
                                status = appUpdateStatus,
                                onUpdateClick = { status ->
                                    if (status.apkUrl != null) {
                                        viewModel.downloadAndInstallUpdate(status.apkUrl, status.version)
                                    } else {
                                        uriHandler.openUri(status.url)
                                    }
                                }
                            )
                        )
                    }

                    if (!isTablet) {
                        NativeBottomBar(
                            selectedTab = selectedTab,
                            visibleTabs = visibleTabs,
                            onTabSelected = { viewModel.selectTab(it) }
                        )
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            modifier = Modifier.fillMaxSize(),
            content = { padding ->
            contentPadding = padding
            if (isTablet) {
                val scrollState = rememberScrollState()

                // 1. Only enable horizontal scrolling if tabletTabWidth is specified
                val rowModifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .then(
                        if (tabletTabWidth > 0) {
                            Modifier
                                .horizontalScroll(scrollState)
                                .pointerInput(scrollState) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(
                                            requireUnconsumed = false,
                                            pass = PointerEventPass.Final
                                        )
                                        if (down.type != PointerType.Mouse || down.isConsumed) {
                                            return@awaitEachGesture
                                        }

                                        var previousX = down.position.x
                                        var dragging = false
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Final)
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) break
                                            if (change.isConsumed) break

                                            val deltaX = change.position.x - previousX
                                            previousX = change.position.x
                                            if (!dragging) {
                                                val deltaY = change.position.y - down.position.y
                                                if (kotlin.math.abs(deltaY) > viewConfiguration.touchSlop &&
                                                    kotlin.math.abs(deltaY) > kotlin.math.abs(change.position.x - down.position.x)
                                                ) {
                                                    break
                                                }
                                                if (kotlin.math.abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) {
                                                    dragging = true
                                                }
                                            }
                                            if (dragging) {
                                                scrollState.dispatchRawDelta(-deltaX)
                                            }
                                        }
                                    }
                                }
                        } else {
                            Modifier
                        }
                    )

                Row(modifier = rowModifier) {
                    visibleTabs.forEachIndexed { index, tab ->
                        key(tab) {
                            val isTabEnabled = when (tab) {
                                Tab.Glyphs -> glyphsEnabled
                                Tab.Haptics -> hapticsEnabled
                                Tab.Flashlight -> flashlightEnabled
                                else -> true
                            }

                            // 2. Use weight when tabletTabWidth <= 0 so all tabs share the screen space
                            val tabModifier =  Modifier.width(tabletTabWidth.dp)

                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .animateContentSize(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                            stiffness = Spring.StiffnessLow
                                        )
                                    )
                            ) {
                                if (isTabEnabled) {
                                    Box(
                                        modifier = tabModifier
                                    ) {
                                    TabContent(
                                        tab = tab,
                                        viewModel = viewModel,
                                        isRunning = isRunning,
                                        totalVisualizedTime = totalVisualizedTime,
                                        developerModeEnabled = developerModeEnabled,
                                        glyphsEnabled = glyphsEnabled,
                                        hapticsEnabled = hapticsEnabled,
                                        flashlightEnabled = flashlightEnabled,
                                        hasFlashlightAccess = canAccessFlashlight,
                                        visualsEnabled = visualsEnabled,
                                        onOverlayPermissionRequest = onOverlayPermissionRequest,
                                        onLaunchProjection = onLaunchProjection,
                                        onNavigateToScreen = onNavigateToScreen,
                                        padding = PaddingValues(0.dp),
                                        isTablet = true
                                    )}
                                } else {
                                    DisabledFeaturePlaceholder(tab)
                                }
                            }
                        }

                        if (index < visibleTabs.size - 1) {
                            VerticalDivider(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(horizontal = 12.dp),
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                        }
                    }
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = visibleTabs.size,
                    userScrollEnabled = true,
                    key = { page -> if (page < visibleTabs.size) visibleTabs[page].name else page }
                ) { page ->
                    if (page >= visibleTabs.size) return@HorizontalPager
                    val tab = visibleTabs[page]
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                                val absOffset = pageOffset.coerceIn(-1f, 1f).let { kotlin.math.abs(it) }
                                val fraction = 1f - absOffset

                                val scale = 0.9f + (1f - 0.9f) * fraction
                                scaleX = scale
                                scaleY = scale
                                alpha = fraction

                                val maxRotation = 3f
                                val rotationAmount = maxRotation * (1f - fraction)

                                rotationZ = if (pageOffset > 0) -rotationAmount else rotationAmount
                            }
                    ) {
                        TabContent(
                            tab = tab,
                            viewModel = viewModel,
                            isRunning = isRunning,
                            totalVisualizedTime = totalVisualizedTime,
                            developerModeEnabled = developerModeEnabled,
                            glyphsEnabled = glyphsEnabled,
                            hapticsEnabled = hapticsEnabled,
                            flashlightEnabled = flashlightEnabled,
                            hasFlashlightAccess = canAccessFlashlight,
                            visualsEnabled = visualsEnabled,
                            onOverlayPermissionRequest = onOverlayPermissionRequest,
                            onLaunchProjection = onLaunchProjection,
                            onNavigateToScreen = onNavigateToScreen,
                            padding = padding,
                            isTablet = false
                        )
                    }
                }
            }
            }
        )
        VisualizerStartEffect(
            animationKey = visualizerStartCount,
            fabCenter = fabCenter,
            overlayOrigin = overlayOrigin,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            contentAlignment = Alignment.BottomEnd
        ) {
            StartStopButton(
                running = isRunning,
                onClick = onToggleVisualizer,
                modifier = Modifier
                    .padding(16.dp)
                    .onGloballyPositioned {
                        fabCenter = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f)
                    },
            )
        }
    }
}

@Composable
private fun TabContent(
    tab: Tab,
    viewModel: MainViewModel,
    isRunning: Boolean,
    totalVisualizedTime: Long,
    developerModeEnabled: Boolean,
    glyphsEnabled: Boolean,
    hapticsEnabled: Boolean,
    flashlightEnabled: Boolean,
    hasFlashlightAccess: Boolean,
    visualsEnabled: Boolean,
    onOverlayPermissionRequest: () -> Unit,
    onLaunchProjection: () -> Unit,
    onNavigateToScreen: (String) -> Unit,
    padding: PaddingValues,
    isTablet: Boolean = false
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    var hasBeenVisible by remember { mutableStateOf(false) }
    
    // Immediately show if it's the current tab, otherwise defer slightly to keep startup fast
    if (selectedTab == tab) {
        hasBeenVisible = true
    }

    LaunchedEffect(Unit) {
        if (!hasBeenVisible) {
            // Tiny delay for non-active tabs to let the main UI render first
            delay(100.milliseconds)
            hasBeenVisible = true
        }
    }

    if (!hasBeenVisible) {
        // Show a lightweight placeholder or empty box during the first few ms of startup
        Box(modifier = Modifier.fillMaxSize().padding(padding))
        return
    }

    val selectedDevice by viewModel.selectedDevice.collectAsStateWithLifecycle()
    when (tab) {
        Tab.Audio -> {
            val latencyMs by viewModel.latencyMs.collectAsStateWithLifecycle()
            val latencyPresets by viewModel.latencyPresets.collectAsStateWithLifecycle()
            val autoDeviceEnabled by viewModel.autoDeviceMemorize.collectAsStateWithLifecycle()
            val fftRaw by viewModel.fftState.collectAsStateWithLifecycle()
            val captureSource by viewModel.captureSource.collectAsStateWithLifecycle()
            val selectedHost by viewModel.selectedHost.collectAsStateWithLifecycle()

            val connectedClients by viewModel.connectedClients.collectAsStateWithLifecycle()

            val displayDeviceName = if (captureSource == AudioCaptureService.CaptureSource.NETWORK) {
                selectedHost?.model ?: stringResource(R.string.help_source_network_title)
            } else {
                MainActivity.serviceStatic?.getActiveAudioRouteName() ?: stringResource(R.string.audio_route_none)
            }

            AudioScreen(
                isRunning = isRunning,
                sessionDuration = totalVisualizedTime,
                latencyMs = latencyMs,
                onLatencyChanged = { viewModel.setLatencyMs(it) },
                latencyPresets = latencyPresets,
                onLatencyPresetsChanged = { viewModel.updateLatencyPresets(it) },
                autoDeviceEnabled = autoDeviceEnabled,
                onAutoDeviceToggle = { viewModel.setAutoDeviceMemorize(it) },
                connectedDeviceName = displayDeviceName,
                viewModel = viewModel,
                fftRaw = fftRaw,
                captureSource = captureSource,
                onCaptureSourceChanged = { source ->
                    val wasRunning = isRunning
                    viewModel.setCaptureSource(source)
                    if (source == AudioCaptureService.CaptureSource.INTERNAL && wasRunning) {
                        onLaunchProjection()
                    }
                },
                glyphsEnabled = glyphsEnabled,
                onGlyphsEnabledChanged = { viewModel.setGlyphsEnabled(it) },
                hapticsEnabled = hapticsEnabled,
                onHapticsEnabledChanged = { viewModel.setHapticMotorEnabled(it) },
                flashlightEnabled = flashlightEnabled,
                onFlashlightEnabledChanged = { viewModel.setFlashlightEnabled(it) },
                onOpenProjectMSettings = {
                    onNavigateToScreen(AppNavigationRoutes.PROJECTM_SETTINGS)
                },
                broadcastEnabled = viewModel.broadcastEnabled.collectAsStateWithLifecycle().value,
                onBroadcastEnabledChanged = { viewModel.setBroadcastEnabled(it) },
                onOverlayPermissionRequest = onOverlayPermissionRequest,
                connectedClients = connectedClients,
                developerModeEnabled = developerModeEnabled,
                isGlyphAvailable = selectedDevice != com.better.nothing.music.vizualizer.model.DeviceProfile.DEVICE_UNKNOWN,
                hasHapticMotor = viewModel.hasHapticMotor,
                hasFlashlight = hasFlashlightAccess,
                padding = padding
            )
        }
        Tab.Glyphs -> {
            val gammaValue by viewModel.gammaValue.collectAsStateWithLifecycle()
            val thresholdValue by viewModel.glyphThreshold.collectAsStateWithLifecycle()
            val speedValue by viewModel.glyphDecaySpeed.collectAsStateWithLifecycle()
            val maxBrightness by viewModel.maxBrightness.collectAsStateWithLifecycle()
            val presets by viewModel.presetInfos.collectAsStateWithLifecycle()
            val selectedPreset by viewModel.selectedPreset.collectAsStateWithLifecycle()

            GlyphsScreen(
                gammaValue = gammaValue,
                onGammaChanged = {
                    viewModel.setGammaValue(it); viewModel.persistGamma(
                    it
                )
                },
                thresholdValue = thresholdValue,
                onThresholdChanged = { viewModel.setGlyphThreshold(it) },
                speedValue = speedValue,
                onSpeedChanged = { viewModel.setGlyphDecaySpeed(it) },
                maxBrightness = maxBrightness,
                onMaxBrightnessChanged = { viewModel.setMaxBrightness(it) },
                presets = presets,
                selectedPreset = selectedPreset,
                onPresetSelected = { viewModel.setSelectedPreset(it) },
                isRunning = isRunning,
                selectedDevice = selectedDevice,
                developerModeEnabled = developerModeEnabled,
                viewModel = viewModel,
                padding = padding
            )
        }
        Tab.Visuals -> {
            VisualsScreen(
                viewModel = viewModel,
                overlayEnabled = visualsEnabled,
                onOverlayEnabledChanged = { viewModel.setOverlayEnabled(it) },
                onOverlayPermissionRequest = { onOverlayPermissionRequest() },
                onOpenAppBlacklist = { onNavigateToScreen(AppNavigationRoutes.APP_BLACKLIST) },
                padding = padding
            )
        }
        Tab.Haptics -> {
            val hapticMotorEnabled by viewModel.hapticMotorEnabled.collectAsStateWithLifecycle()
            val hapticMode by viewModel.hapticMode.collectAsStateWithLifecycle()
            val hapticFreqMin by viewModel.hapticFreqMin.collectAsStateWithLifecycle()
            val hapticFreqMax by viewModel.hapticFreqMax.collectAsStateWithLifecycle()
            val hapticMultiplier by viewModel.hapticMultiplier.collectAsStateWithLifecycle()
            val hapticAudioGain by viewModel.hapticAudioGain.collectAsStateWithLifecycle()
            val hapticGamma by viewModel.hapticGamma.collectAsStateWithLifecycle()
            val hapticBeatSensitivity by viewModel.hapticBeatSensitivity.collectAsStateWithLifecycle()
            val hapticBeatGamma by viewModel.hapticBeatGamma.collectAsStateWithLifecycle()

            HapticsScreen(
                viewModel = viewModel,
                hapticMotorEnabled = hapticMotorEnabled,
                onHapticMotorEnabledChanged = {
                    viewModel.setHapticMotorEnabled(
                        it
                    )
                },
                hapticMode = hapticMode,
                onHapticModeChanged = { viewModel.setHapticMode(it) },
                hapticBeatEngineMode = viewModel.hapticBeatEngineMode.collectAsStateWithLifecycle().value,
                onHapticBeatEngineModeChanged = { viewModel.setHapticBeatEngineMode(it) },
                hapticPulseDurationMs = viewModel.hapticPulseDurationMs.collectAsStateWithLifecycle().value,
                onHapticPulseDurationMsChanged = { viewModel.setHapticPulseDurationMs(it) },
                hasAmplitudeControl = viewModel.hasAmplitudeControl,
                hapticFreqMin = hapticFreqMin,
                hapticFreqMax = hapticFreqMax,
                onHapticFreqRangeChanged = { min, max ->
                    viewModel.setHapticFreqRange(
                        min,
                        max
                    )
                },
                hapticMultiplier = hapticMultiplier,
                onHapticMultiplierChanged = { viewModel.setHapticMultiplier(it) },
                hapticAudioGain = hapticAudioGain,
                onHapticAudioGainChanged = { viewModel.setHapticAudioGain(it) },
                hapticGamma = hapticGamma,
                onHapticGammaChanged = { viewModel.setHapticGamma(it) },
                hapticBeatSensitivity = hapticBeatSensitivity,
                onHapticBeatSensitivityChanged = {
                    viewModel.setHapticBeatSensitivity(
                        it
                    )
                },
                hapticBeatGamma = hapticBeatGamma,
                onHapticBeatGammaChanged = { viewModel.setHapticBeatGamma(it) },
                hapticAmplitudeFlow = viewModel.hapticAmplitude,
                hapticMotorIntensityFlow = viewModel.hapticMotorIntensity,
                isBeatDetectedFlow = viewModel.isBeatDetected,
                padding = padding
            )
        }
        Tab.Flashlight -> {
            val flashlightEnabledInternal by viewModel.flashlightEnabled.collectAsStateWithLifecycle()
            val flashlightMode by viewModel.flashlightMode.collectAsStateWithLifecycle()
            val flashlightFreqMin by viewModel.flashlightFreqMin.collectAsStateWithLifecycle()
            val flashlightFreqMax by viewModel.flashlightFreqMax.collectAsStateWithLifecycle()
            val flashlightThreshold by viewModel.flashlightThreshold.collectAsStateWithLifecycle()
            val flashlightBeatSensitivity by viewModel.flashlightBeatSensitivity.collectAsStateWithLifecycle()
            val flashlightBeatGamma by viewModel.flashlightBeatGamma.collectAsStateWithLifecycle()
            val flashlightIntensityLevels by viewModel.flashlightIntensityLevels.collectAsStateWithLifecycle()
            val flashlightMaxIntensity by viewModel.flashlightMaxIntensity.collectAsStateWithLifecycle()
            val flashlightLevel by viewModel.flashlightLevel.collectAsStateWithLifecycle()

            FlashlightScreen(
                flashlightEnabled = flashlightEnabledInternal,
                onFlashlightEnabledChanged = { viewModel.setFlashlightEnabled(it) },
                flashlightMode = flashlightMode,
                onFlashlightModeChanged = { viewModel.setFlashlightMode(it) },
                flashlightBeatEngineMode = viewModel.flashlightBeatEngineMode.collectAsStateWithLifecycle().value,
                onFlashlightBeatEngineModeChanged = { viewModel.setFlashlightBeatEngineMode(it) },
                flashlightPulseDurationMs = viewModel.flashlightPulseDurationMs.collectAsStateWithLifecycle().value,
                onFlashlightPulseDurationMsChanged = { viewModel.setFlashlightPulseDurationMs(it) },
                flashlightFreqMin = flashlightFreqMin,
                flashlightFreqMax = flashlightFreqMax,
                onFlashlightFreqRangeChanged = { min, max ->
                    viewModel.setFlashlightFreqRange(
                        min,
                        max
                    )
                },
                flashlightThreshold = flashlightThreshold,
                onFlashlightThresholdChanged = {
                    viewModel.setFlashlightThreshold(
                        it
                    )
                },
                flashlightBeatSensitivity = flashlightBeatSensitivity,
                onFlashlightBeatSensitivityChanged = {
                    viewModel.setFlashlightBeatSensitivity(
                        it
                    )
                },
                flashlightBeatGamma = flashlightBeatGamma,
                onFlashlightBeatGammaChanged = { viewModel.setFlashlightBeatGamma(it) },
                flashlightIntensityLevels = flashlightIntensityLevels,
                flashlightMaxIntensity = flashlightMaxIntensity,
                onFlashlightMaxIntensityChanged = { viewModel.setFlashlightMaxIntensity(it) },
                flashlightCurrentLevel = flashlightLevel,
                flashlightAmplitudeFlow = viewModel.flashlightAmplitude,
                flashlightMotorIntensityFlow = viewModel.flashlightMotorIntensity,
                isBeatDetectedFlow = viewModel.isFlashlightBeatDetected,
                padding = padding
            )
        }
        Tab.Settings -> {
            val idleBreathingEnabled by viewModel.idleBreathingEnabled.collectAsStateWithLifecycle()

            SettingsScreen(
                viewModel = viewModel,
                idleBreathingEnabled = idleBreathingEnabled,
                onIdleBreathingEnabledChanged = {
                    viewModel.setIdleBreathingEnabled(
                        it
                    )
                },
                onOpenStats = { onNavigateToScreen(AppNavigationRoutes.STATS) },
                onOpenIdleBreathingSettings = {
                    onNavigateToScreen(AppNavigationRoutes.IDLE_BREATHING_SETTINGS)
                },
                onOpenFullscreenVisualizerSettings = {
                    onNavigateToScreen(AppNavigationRoutes.PROJECTM_SETTINGS)
                },
                onOpenAbout = { onNavigateToScreen(AppNavigationRoutes.ABOUT) },
                padding = padding,
                isTablet = isTablet
            )
        }
    }
}
