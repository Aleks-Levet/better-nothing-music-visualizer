package com.better.nothing.music.vizualizer.ui

import android.annotation.SuppressLint
import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import com.better.nothing.music.vizualizer.ui.*
import com.better.nothing.music.vizualizer.ui.viewmodel.*
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.better.nothing.music.vizualizer.BuildConfig
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.model.DeviceProfile
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.AudioScreen
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.FlashlightScreen
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.GlyphsScreen
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.HapticsScreen
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.SettingsScreen
import com.better.nothing.music.vizualizer.ui.PrimaryScreens.VisualsScreen
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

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
    backProgress: Float = 0f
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
    val isFirstTime by viewModel.isFirstTime.collectAsStateWithLifecycle()
    val isShowingOverlayDisclaimer by viewModel.isShowingOverlayDisclaimer.collectAsStateWithLifecycle()
    val isShowingFlashlightDisclaimer by viewModel.isShowingFlashlightDisclaimer.collectAsStateWithLifecycle()

    val isShowingAbout by viewModel.isShowingAbout.collectAsStateWithLifecycle()
    val isShowingLicense by viewModel.isShowingLicense.collectAsStateWithLifecycle()
    val isShowingStats by viewModel.isShowingStats.collectAsStateWithLifecycle()
    val isShowingAppBlacklist by viewModel.isShowingAppBlacklist.collectAsStateWithLifecycle()
    val isShowingHostPicker by viewModel.isShowingHostPicker.collectAsStateWithLifecycle()
    val isAnyOverlayVisible = isShowingAbout || isShowingLicense || isShowingStats || isShowingAppBlacklist || isShowingHostPicker

    var predictiveBackInitialState by remember { mutableStateOf<Pair<Tab, Boolean>?>(null) }

    if (isFirstTime) {
        val fullText = stringResource(id = R.string.first_time_help_mssg)
        val parts = fullText.split("[info]")
        BnmvAlertDialog(
            onDismissRequest = { viewModel.dismissFirstTime() },
            title = stringResource(id = R.string.first_time_help_title),
            content = {
                if (parts.size > 1) {
                    val inlineContent = mapOf(
                        "info_icon" to InlineTextContent(
                            Placeholder(
                                width = 20.sp,
                                height = 20.sp,
                                placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    )
                    val annotatedString = buildAnnotatedString {
                        append(parts[0])
                        appendInlineContent("info_icon", "[info]")
                        append(parts[1])
                    }
                    Text(
                        text = annotatedString,
                        inlineContent = inlineContent,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    Text(
                        text = fullText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        )
    }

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
    val isTablet = config.smallestScreenWidthDp >= 600 && config.orientation == Configuration.ORIENTATION_LANDSCAPE

    val canAccessFlashlight by viewModel.canAccessFlashlight.collectAsStateWithLifecycle()

    val visibleTabs = remember(selectedDevice, glyphsEnabled, hapticsEnabled, visualsEnabled, edgeEnabled, lensEnabled, flashlightEnabled, onScreenVisualizersEnabled, isTablet, canAccessFlashlight) {
        var tabs = Tab.entries.toList()

        if (!isTablet) {
            if (selectedDevice == DeviceProfile.DEVICE_UNKNOWN || !glyphsEnabled) {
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
            if (selectedDevice == DeviceProfile.DEVICE_UNKNOWN) {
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

    // Handle predictive back pager animation
    LaunchedEffect(backProgress) {
        if (backProgress > 0f) {
            if (predictiveBackInitialState == null) {
                predictiveBackInitialState = selectedTab to isAnyOverlayVisible
            }
            val (startTab, startedWithOverlay) = predictiveBackInitialState!!
            if (!startedWithOverlay && startTab != Tab.Audio) {
                val currentIndex = visibleTabs.indexOf(startTab).coerceAtLeast(0)
                val targetIndex = 0
                val targetPageValue = currentIndex + (targetIndex - currentIndex) * backProgress
                val page = targetPageValue.roundToInt()
                val offset = targetPageValue - page
                pagerState.scrollToPage(page, offset)
            }
        } else {
            if (predictiveBackInitialState != null) {
                val (startTab, startedWithOverlay) = predictiveBackInitialState!!
                if (!startedWithOverlay && startTab != Tab.Audio) {
                    val target = visibleTabs.indexOf(selectedTab).coerceAtLeast(0)
                    pagerState.scrollToPage(target)
                }
                predictiveBackInitialState = null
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
                Column(modifier = Modifier.fillMaxWidth()) {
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
                        visible = appUpdateStatus is AppUpdateStatus.Available || appUpdateStatus is AppUpdateStatus.Downloading,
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
                        TabContent(tab, viewModel, isRunning, totalVisualizedTime, developerModeEnabled, glyphsEnabled, hapticsEnabled, flashlightEnabled, canAccessFlashlight, visualsEnabled, onOverlayPermissionRequest, onLaunchProjection, padding, isTablet = false)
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
        MainOverlays(
            viewModel = viewModel,
            selectedDevice = selectedDevice,
            isTablet = isTablet,
            visibleTabCount = visibleTabs.size,
            backProgress = backProgress
        )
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
                broadcastEnabled = viewModel.broadcastEnabled.collectAsStateWithLifecycle().value,
                onBroadcastEnabledChanged = { viewModel.setBroadcastEnabled(it) },
                onOverlayPermissionRequest = onOverlayPermissionRequest,
                connectedClients = connectedClients,
                developerModeEnabled = developerModeEnabled,
                isGlyphAvailable = selectedDevice != DeviceProfile.DEVICE_UNKNOWN,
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
            val idlePattern by viewModel.idlePattern.collectAsStateWithLifecycle()

            SettingsScreen(
                viewModel = viewModel,
                idleBreathingEnabled = idleBreathingEnabled,
                onIdleBreathingEnabledChanged = {
                    viewModel.setIdleBreathingEnabled(
                        it
                    )
                },
                idlePattern = idlePattern,
                onIdlePatternChanged = { viewModel.setIdlePattern(it) },
                padding = padding,
                isTablet = isTablet
            )
        }
    }
}
