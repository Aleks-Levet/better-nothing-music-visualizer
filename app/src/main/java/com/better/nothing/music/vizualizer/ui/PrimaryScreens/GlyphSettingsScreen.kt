package com.better.nothing.music.vizualizer.ui.PrimaryScreens

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.better.nothing.music.vizualizer.ui.ActuatorSettingsLayout
import com.better.nothing.music.vizualizer.ui.BnmvAlertDialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import com.better.nothing.music.vizualizer.ui.ScreenTitle
import com.better.nothing.music.vizualizer.ui.GlyphPreview
import com.better.nothing.music.vizualizer.ui.BodyText
import com.better.nothing.music.vizualizer.ui.ExpressiveSlider
import com.better.nothing.music.vizualizer.ui.CardHeader
import com.better.nothing.music.vizualizer.ui.ExpressiveCard
import com.better.nothing.music.vizualizer.ui.ExpressiveSplitButton
import com.better.nothing.music.vizualizer.ui.ExpressiveSwitch
import com.better.nothing.music.vizualizer.ui.LocalAppSpacing
import com.better.nothing.music.vizualizer.ui.IndicatorPill
import com.better.nothing.music.vizualizer.ui.ShowMoreSlidersSubCard
import kotlin.math.pow


import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.better.nothing.music.vizualizer.ui.NTypeFontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds


@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun GlyphsScreen(
    gammaValue: Float,
    onGammaChanged: (Float) -> Unit,
    thresholdValue: Float,
    onThresholdChanged: (Float) -> Unit,
    speedValue: Float,
    onSpeedChanged: (Float) -> Unit,
    maxBrightness: Int,
    onMaxBrightnessChanged: (Int) -> Unit,
    presets: List<AudioCaptureService.PresetInfo>,
    selectedPreset: String,
    onPresetSelected: (String) -> Unit,
    isRunning: Boolean,
    selectedDevice: Int,
    developerModeEnabled: Boolean = false,
    viewModel: com.better.nothing.music.vizualizer.ui.MainViewModel,
    padding: PaddingValues = androidx.compose.foundation.layout.PaddingValues(),
) {
    val mainScrollState = rememberScrollState()
    val context = LocalContext.current
    val configStatus by viewModel.configUpdateStatus.collectAsStateWithLifecycle()
    val configVersion by viewModel.configVersion.collectAsStateWithLifecycle()
    val remoteVersion by viewModel.remoteConfigVersion.collectAsStateWithLifecycle()

    var showEasterEggPopup by remember { mutableStateOf(false) }

    if (showEasterEggPopup) {
        BnmvAlertDialog(
            onDismissRequest = { showEasterEggPopup = false },
            title = stringResource(R.string.easter_egg_glyph_popup_title),
            onDismiss = { showEasterEggPopup = false },
            onConfirm = { showEasterEggPopup = false },
            content = {
                var isImageLoading by remember { mutableStateOf(true) }
                Box(
                    modifier = Modifier
                        .sizeIn(maxWidth = 400.dp, maxHeight = 400.dp)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = "https://github.com/Aleks-Levet/better-nothing-music-visualizer/blob/main/Docs/app-icon-by-burgerkingfootlettuce-novolume-dev.jpg?raw=true",
                        contentDescription = stringResource(R.string.easter_egg_image),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onLoading = { isImageLoading = true },
                        onSuccess = { isImageLoading = false },
                        onError = { isImageLoading = false }
                    )
                    if (isImageLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(48.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 4.dp
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.easter_egg_glyph_popup_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = stringResource(R.string.easter_egg_glyph_popup_quote),
                    style = TextStyle(
                        fontFamily = NTypeFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 28.sp
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    if (selectedDevice == com.better.nothing.music.vizualizer.model.DeviceProfile.DEVICE_NP3ALITE) {
        val torchMode by viewModel.phone3aLiteMode.collectAsStateWithLifecycle()
        val beatEngineMode by viewModel.phone3aLiteBeatEngineMode.collectAsStateWithLifecycle()
        val pulseDurationMs by viewModel.phone3aLitePulseDurationMs.collectAsStateWithLifecycle()
        val freqMin by viewModel.phone3aLiteFreqMin.collectAsStateWithLifecycle()
        val freqMax by viewModel.phone3aLiteFreqMax.collectAsStateWithLifecycle()
        val threshold by viewModel.phone3aLiteThreshold.collectAsStateWithLifecycle()
        val beatSensitivity by viewModel.phone3aLiteBeatSensitivity.collectAsStateWithLifecycle()
        val beatGamma by viewModel.phone3aLiteBeatGamma.collectAsStateWithLifecycle()
        val visualizerState by viewModel.visualizerState.collectAsStateWithLifecycle()
        val isBeatDetected by viewModel.isBeatDetected.collectAsStateWithLifecycle()
        val rawDotIntensity = visualizerState.firstOrNull() ?: 0f
        val dotIntensity = if (torchMode == com.better.nothing.music.vizualizer.model.TorchMode.BEAT_DETECTION) {
            if (isBeatDetected) 1.0f else (rawDotIntensity * 0.2f)
        } else {
            rawDotIntensity
        }

        ActuatorSettingsLayout(
            title = stringResource(R.string.glyph_controls),
            onTitleClick = {
                viewModel.logEasterEggEvent("easter_egg_glyphs_go_brrr")
                showEasterEggPopup = true
            },
            intensityControl = {
                CardHeader(
                    title = stringResource(
                        R.string.flashlight_better_intensity_label,
                        maxBrightness
                    )
                )
                ExpressiveSlider(
                    value = maxBrightness.toFloat(),
                    onValueChange = { onMaxBrightnessChanged(it.toInt()) },
                    valueRange = 1f..4095f,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            freqTitle = stringResource(
                R.string.flashlight_frequency_label,
                freqMin.toInt(),
                freqMax.toInt()
            ),
            freqMin = freqMin,
            freqMax = freqMax,
            onFreqRangeChanged = { min, max -> viewModel.setPhone3aLiteFreqRange(min, max) },
            modeTitle = stringResource(R.string.flashlight_mode_label),
            modes = com.better.nothing.music.vizualizer.model.TorchMode.entries,
            selectedMode = torchMode,
            onModeSelected = { viewModel.setPhone3aLiteMode(it) },
            modeLabelProvider = { mode ->
                stringResource(
                    when (mode) {
                        com.better.nothing.music.vizualizer.model.TorchMode.AMPLITUDE -> R.string.flashlight_mode_amplitude
                        com.better.nothing.music.vizualizer.model.TorchMode.BEAT_DETECTION -> R.string.flashlight_mode_beat
                    }
                )
            },
            isBeatDetectionMode = (torchMode == com.better.nothing.music.vizualizer.model.TorchMode.BEAT_DETECTION),
            beatSensitivityTitle = stringResource(
                R.string.flashlight_beat_sensitivity_label,
                beatSensitivity
            ),
            beatSensitivity = beatSensitivity,
            onBeatSensitivityChanged = { viewModel.setPhone3aLiteBeatSensitivity(it) },
            amplitudeModeContent = {
                CardHeader(
                    title = stringResource(
                        R.string.flashlight_threshold_label,
                        threshold
                    )
                )
                ExpressiveSlider(
                    value = threshold,
                    onValueChange = { viewModel.setPhone3aLiteThreshold(it) },
                    valueRange = 0.05f..1.0f,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            hasMultipleIntensities = true,
            beatEngineMode = beatEngineMode,
            onBeatEngineModeChanged = { viewModel.setPhone3aLiteBeatEngineMode(it) },
            beatGammaTitle = stringResource(
                R.string.haptics_speed_label,
                beatGamma
            ),
            beatGamma = beatGamma,
            onBeatGammaChanged = { viewModel.setPhone3aLiteBeatGamma(it) },
            pulseDurationTitle = stringResource(
                R.string.haptics_duration_label,
                pulseDurationMs
            ),
            pulseDurationMs = pulseDurationMs,
            onPulseDurationMsChanged = { viewModel.setPhone3aLitePulseDurationMs(it) },
            monitorTitle = stringResource(R.string.flashlight_monitor_label),
            isBeatDetected = isBeatDetected,
            amplitude = dotIntensity,
            monitorVisualizer = {
                Box(
                    modifier = Modifier
                        .width(80.dp)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    val dotScale = 0.4f + (dotIntensity * 0.6f)
                    val dotAlpha = 0.2f + (dotIntensity * 0.8f)

                    Canvas(modifier = Modifier.size(120.dp)) {
                        val center = Offset(size.width / 2, size.height / 2)
                        val baseRadius = 15.dp.toPx() * dotScale

                        drawCircle(
                            color = Color.White,
                            center = center,
                            radius = baseRadius,
                            alpha = dotAlpha
                        )
                    }
                }
            },
            padding = padding
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(horizontal = LocalAppSpacing.current.edge)
            .verticalScroll(mainScrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        ScreenTitle(
            text = stringResource(R.string.glyph_controls),
            onClick = {
                viewModel.logEasterEggEvent("easter_egg_glyphs_go_brrr")
                showEasterEggPopup = true
            }
        )

        val DEFAULT_BR = 4095
        val lastNonZero = remember { mutableIntStateOf(if (maxBrightness > 0) maxBrightness else DEFAULT_BR) }
        androidx.compose.runtime.LaunchedEffect(maxBrightness) {
            if (maxBrightness > 0) lastNonZero.intValue = maxBrightness
        }

        val alternateGlyphVizEnabled by viewModel.alternateGlyphVizEnabled.collectAsStateWithLifecycle()

        BrightnessCard(
            maxBrightness = maxBrightness,
            enabled = true,
            lastNonZero = lastNonZero.intValue,
            onLastNonZeroChanged = { v -> lastNonZero.intValue = v },
            onMaxBrightnessChanged = onMaxBrightnessChanged,
            gammaValue = gammaValue,
            onGammaChanged = onGammaChanged,
            thresholdValue = thresholdValue,
            onThresholdChanged = onThresholdChanged,
            speedValue = speedValue,
            onSpeedChanged = onSpeedChanged,
            alternateGlyphVizEnabled = alternateGlyphVizEnabled,
            onAlternateGlyphVizChanged = { viewModel.setAlternateGlyphVizEnabled(it) },
            selectedDevice = selectedDevice
        )

        val isSlimDevice = selectedDevice == com.better.nothing.music.vizualizer.model.DeviceProfile.DEVICE_NP4A ||
                selectedDevice == com.better.nothing.music.vizualizer.model.DeviceProfile.DEVICE_NP4B

        val isMatrixDevice = selectedDevice == com.better.nothing.music.vizualizer.model.DeviceProfile.DEVICE_NP3 ||
                selectedDevice == com.better.nothing.music.vizualizer.model.DeviceProfile.DEVICE_NP4APRO

        var showPresetPreviews by rememberSaveable { mutableStateOf(false) }

        if (presets.isNotEmpty() || configVersion.contains(".simple")) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                ExpressiveCard(
                    modifier = Modifier
                        .weight(if (isSlimDevice) 0.72f else 1f)
                        .then(if (isSlimDevice && isRunning) Modifier.heightIn(min = 300.dp) else Modifier)
                ) {
                    CardHeader(
                        title = stringResource(
                            R.string.visualizer_presets
                        ),
                        trailingContent = {
                            if (isMatrixDevice && presets.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.preview),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    ExpressiveSwitch(
                                        checked = showPresetPreviews,
                                        onCheckedChange = { showPresetPreviews = it }
                                    )
                                }
                            }
                        }
                    )

                    if (presets.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        val vizStateState = viewModel.visualizerState.collectAsStateWithLifecycle()
                        val presetStates = remember { mutableStateOf<Map<String, FloatArray>>(emptyMap()) }
                        LaunchedEffect(showPresetPreviews, isMatrixDevice, presets, isRunning) {
                            if (showPresetPreviews && isMatrixDevice && isRunning) {
                                while (true) {
                                    val s = AudioCaptureService.sInstance
                                    if (s != null) {
                                        val map = mutableMapOf<String, FloatArray>()
                                        for (preset in presets) {
                                            val state = s.getLightStateForPreset(preset.key)
                                            map[preset.key] = state.copyOf()
                                        }
                                        presetStates.value = map
                                    }
                                    delay(16.milliseconds)
                                }
                            }
                        }

                        ExpressiveSplitButton(
                            items = presets,
                            selectedItem = presets.firstOrNull { it.key == selectedPreset }
                                ?: presets.first(),
                            onItemSelection = { preset -> onPresetSelected(preset.key) },
                            labelProvider = { preset -> preset.name },
                            modifier = Modifier.fillMaxWidth(),
                            maxButtonsPerRow = if (isSlimDevice) 2 else 3,
                            showPreview = showPresetPreviews && isMatrixDevice && isRunning,
                            previewContent = if (isMatrixDevice) {
                                { preset ->
                                    GlyphPreview(
                                        vizStateProvider = { presetStates.value[preset.key] ?: vizStateState.value },
                                        device = selectedDevice,
                                        enableClick = false,
                                        force60Fps = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(85.dp)
                                    )
                                }
                            } else {
                                null
                            }
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        AnimatedContent(
                            targetState = selectedPreset,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(200)) togetherWith fadeOut(animationSpec = tween(200)) using
                                        SizeTransform(
                                            clip = true,
                                            sizeAnimationSpec = { _, _ ->
                                                spring(
                                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                                    stiffness = Spring.StiffnessLow
                                                )
                                            }
                                        )
                            },
                            label = "PresetTransition",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                        ) { presetKey ->
                            val preset = remember(presetKey, presets) {
                                presets.firstOrNull { it.key == presetKey }
                                    ?: presets.firstOrNull { it.key == selectedPreset }
                                    ?: presets.firstOrNull()
                            }

                            Column {
                                if (preset != null && preset.description != preset.key) {
                                    Text(
                                        text = stringResource(R.string.preset_description),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )
                                }
                                Text(
                                    text = preset?.description ?: stringResource(R.string.glyph_no_config),
                                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp)
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (configVersion.contains(".simple")) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        stringResource(R.string.update_required),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        stringResource(R.string.download_full_config),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(isSlimDevice && isRunning) {
                    val vizStateState = viewModel.visualizerState.collectAsStateWithLifecycle()
                    GlyphPreview(
                        vizStateProvider = { vizStateState.value },
                        device = selectedDevice,
                        force60Fps = true,
                        modifier = Modifier
                            .width(60.dp)
                            .height(300.dp)
                    )
                }
            }
        }

        if (!isSlimDevice && isRunning) {
            val vizStateState = viewModel.visualizerState.collectAsStateWithLifecycle()
            val previewHeight = when (selectedDevice) {
                com.better.nothing.music.vizualizer.model.DeviceProfile.DEVICE_NP2 -> 530.dp
                com.better.nothing.music.vizualizer.model.DeviceProfile.DEVICE_NP3,
                com.better.nothing.music.vizualizer.model.DeviceProfile.DEVICE_NP4APRO -> 380.dp
                else -> 560.dp
            }
            GlyphPreview(
                vizStateProvider = { vizStateState.value },
                device = selectedDevice,
                force60Fps = true,
                modifier = Modifier
                    .width(380.dp)
                    .height(previewHeight)
                    .align(Alignment.CenterHorizontally)
            )
        }

        LaunchedEffect(Unit) {
            viewModel.checkRemoteConfigVersion()
        }

        LaunchedEffect(configStatus) {
            when (val status = configStatus) {
                is com.better.nothing.music.vizualizer.ui.MainViewModel.ConfigUpdateStatus.Success -> {
                    Toast.makeText(context, status.message, Toast.LENGTH_SHORT).show()
                    viewModel.resetConfigUpdateStatus()
                }
                is com.better.nothing.music.vizualizer.ui.MainViewModel.ConfigUpdateStatus.Error -> {
                    Toast.makeText(context, status.message, Toast.LENGTH_LONG).show()
                    viewModel.resetConfigUpdateStatus()
                }
                else -> {}
            }
        }

        val isUpdating = configStatus is com.better.nothing.music.vizualizer.ui.MainViewModel.ConfigUpdateStatus.Updating
        val isUpdateAvailable = remoteVersion != null && remoteVersion != "Unknown" && remoteVersion != configVersion

        val infiniteTransition = rememberInfiniteTransition(label = "configSpin")
        val syncRotation by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "syncRotation"
        )

        ExpressiveCard {
            CardHeader(
                title = stringResource(R.string.visualizer_configuration),
                trailingContent = {
                    Surface(
                        color = when {
                            isUpdating -> MaterialTheme.colorScheme.tertiaryContainer
                            isUpdateAvailable -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isUpdating) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .rotate(syncRotation)
                                )
                                Text(
                                    text = stringResource(R.string.update_checking),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            } else if (isUpdateAvailable) {
                                Icon(
                                    imageVector = Icons.Default.NewReleases,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.update_available_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(R.string.up_to_date),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            )

            BodyText(
                text = stringResource(R.string.config_description),
                size = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 19.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = when {
                                isUpdating -> MaterialTheme.colorScheme.tertiaryContainer
                                isUpdateAvailable -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.primaryContainer
                            },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = when {
                                        isUpdating -> Icons.Default.Sync
                                        isUpdateAvailable -> Icons.Default.NewReleases
                                        else -> Icons.Default.Tune
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        isUpdating -> MaterialTheme.colorScheme.onTertiaryContainer
                                        isUpdateAvailable -> MaterialTheme.colorScheme.onErrorContainer
                                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    modifier = Modifier
                                        .size(22.dp)
                                        .then(if (isUpdating) Modifier.rotate(syncRotation) else Modifier)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "zones.config",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when {
                                    isUpdating -> stringResource(R.string.update_checking)
                                    isUpdateAvailable -> stringResource(R.string.config_version_format, configVersion) + "  •  " + stringResource(R.string.latest_version_format, remoteVersion ?: "")
                                    else -> stringResource(R.string.config_version_format, configVersion)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isUpdateAvailable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isUpdateAvailable) FontWeight.Medium else FontWeight.Normal
                            )
                        }

                        if (!isUpdating && !isUpdateAvailable) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.up_to_date),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (isUpdating) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.tertiary,
                            trackColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val filePickerLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.GetContent()
            ) { uri ->
                uri?.let { viewModel.importZonesConfig(uri) }
            }

            ExpressiveSplitButton(
                primaryText = when {
                    isUpdating -> stringResource(R.string.update_checking)
                    isUpdateAvailable -> stringResource(R.string.update_now)
                    else -> stringResource(R.string.check_github)
                },
                primaryIcon = if (isUpdating) Icons.Default.Sync else Icons.Default.CloudDownload,
                onPrimaryClick = { viewModel.updateZonesConfig() },
                secondaryText = stringResource(R.string.local_config),
                secondaryIcon = Icons.Default.FolderOpen,
                onSecondaryClick = { filePickerLauncher.launch("*/*") },
                enabled = !isUpdating,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(85.dp))
    }
}

@Composable
fun BrightnessCard(
    maxBrightness: Int,
    enabled: Boolean,
    lastNonZero: Int,
    onLastNonZeroChanged: (Int) -> Unit,
    onMaxBrightnessChanged: (Int) -> Unit,
    gammaValue: Float,
    onGammaChanged: (Float) -> Unit,
    thresholdValue: Float,
    onThresholdChanged: (Float) -> Unit,
    speedValue: Float,
    onSpeedChanged: (Float) -> Unit,
    alternateGlyphVizEnabled: Boolean,
    onAlternateGlyphVizChanged: (Boolean) -> Unit,
    selectedDevice: Int
) {

    val MIN_BRIGHTNESS = 50
    val MAX_BRIGHTNESS = 6143

    var isMoreSlidersExpanded by rememberSaveable { mutableStateOf(false) }
    var isThresholdExpanded by rememberSaveable { mutableStateOf(false) }
    var isGammaExpanded by rememberSaveable { mutableStateOf(false) }
    var isSpeedExpanded by rememberSaveable { mutableStateOf(false) }

    // Quadratic mapping: slider position (0..1) -> value = min + (max-min) * pos^2
    fun linearToPos(linear: Int): Float {
        val clamped = linear.coerceIn(MIN_BRIGHTNESS, MAX_BRIGHTNESS)
        val ratio = (clamped - MIN_BRIGHTNESS).toFloat() / (MAX_BRIGHTNESS - MIN_BRIGHTNESS).toFloat()
        return kotlin.math.sqrt(ratio.coerceIn(0f, 1f))
    }

    fun posToLinear(pos: Float): Int {
        val p = pos.coerceIn(0f, 1f)
        val valf = MIN_BRIGHTNESS + (MAX_BRIGHTNESS - MIN_BRIGHTNESS) * (p * p)
        return kotlin.math.round(valf).toInt()
    }

    val posValue = remember(maxBrightness, lastNonZero) { linearToPos(if (maxBrightness > 0) maxBrightness else lastNonZero) }

    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        CardHeader(
            title = stringResource(R.string.glyph_brightness),
            trailingContent = {
                val currentVal = if (maxBrightness > 0) maxBrightness else lastNonZero
                // Scale percent relative to hardware max 4095, allowing it to go above 100%
                val percent = (currentVal * 100 / 4095)
                Text(
                    text = "$percent%",
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium,
                )
            })

        ExpressiveSlider(
            value = posValue,
            onValueChange = { newPos ->
                val newLinearValue = posToLinear(newPos)
                onLastNonZeroChanged(newLinearValue)
                if (enabled) onMaxBrightnessChanged(newLinearValue)
            },
            valueRange = 0f..1f,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(16.dp))

        ShowMoreSlidersSubCard(
            title = stringResource(R.string.show_more_sliders),
            isExpanded = isMoreSlidersExpanded,
            onToggle = { isMoreSlidersExpanded = !isMoreSlidersExpanded }
        ) {
            if (selectedDevice != com.better.nothing.music.vizualizer.model.DeviceProfile.DEVICE_UNKNOWN) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.alternate_glyph_viz),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    ExpressiveSwitch(
                        checked = alternateGlyphVizEnabled,
                        onCheckedChange = onAlternateGlyphVizChanged
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }

            ThresholdSlider(
                thresholdValue = thresholdValue,
                onThresholdChanged = onThresholdChanged,
                isExpanded = isThresholdExpanded,
                onToggleExpand = { isThresholdExpanded = !isThresholdExpanded }
            )

            GammaSlider(
                gammaValue = gammaValue,
                onGammaChanged = onGammaChanged,
                isExpanded = isGammaExpanded,
                onToggleExpand = { isGammaExpanded = !isGammaExpanded }
            )

            AnimatedVisibility(
                visible = isGammaExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GammaPreviewCard(gammaValue = gammaValue)
                        BodyText(
                            text = stringResource(R.string.gamma_description),
                            modifier = Modifier.weight(1f),
                            size = 14.sp,
                            lineHeight = 22.sp,
                        )
                    }
                }
            }

            SpeedSlider(
                speedValue = speedValue,
                onSpeedChanged = onSpeedChanged,
                isExpanded = isSpeedExpanded,
                onToggleExpand = { isSpeedExpanded = !isSpeedExpanded }
            )
        }
    }
}

@SuppressLint("DefaultLocale")
@Composable
fun GammaSlider(
    gammaValue: Float,
    onGammaChanged: (Float) -> Unit,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val view = LocalView.current
    CardHeader(
        title = stringResource(
            R.string.light_gamma
        ), trailingContent = {
            Text(
                text = String.format("%.1f", gammaValue),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                style = MaterialTheme.typography.bodyMedium,
            )
        })

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ExpressiveSlider(
            value = gammaValue,
            onValueChange = onGammaChanged,
            valueRange = 0.4f..4.5f,
            modifier = Modifier.weight(1f),
        )

        IconButton(onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onToggleExpand()
        }) {
            Icon(
                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.Info,
                contentDescription = stringResource(R.string.show_gamma_info),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
            )
        }
    }
}

@SuppressLint("DefaultLocale")
@Composable
fun ThresholdSlider(
    thresholdValue: Float,
    onThresholdChanged: (Float) -> Unit,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val view = LocalView.current
    CardHeader(
        title = stringResource(R.string.threshold_label),
        trailingContent = {
            Text(
                text = if (thresholdValue < 0.001f) stringResource(R.string.disabled) else String.format("%d%%", (thresholdValue * 100).toInt()),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                style = MaterialTheme.typography.bodyMedium,
            )
        })

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ExpressiveSlider(
            value = thresholdValue,
            onValueChange = onThresholdChanged,
            valueRange = 0f..1f,
            modifier = Modifier.weight(1f),
        )

        IconButton(onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onToggleExpand()
        }) {
            Icon(
                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
            )
        }
    }

    AnimatedVisibility(
        visible = isExpanded,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column {
            Spacer(modifier = Modifier.height(12.dp))
            BodyText(
                text = stringResource(R.string.threshold_description),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                size = 14.sp,
                lineHeight = 22.sp,
            )
        }
    }
}

@SuppressLint("DefaultLocale")
@Composable
fun SpeedSlider(
    speedValue: Float,
    onSpeedChanged: (Float) -> Unit,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val view = LocalView.current
    // Relative speed multiplier: default is 0.75f = 1.0x speed.
    // 0.5x speed (left), 6.0x speed (right)
    val currentMult = (0.75f / speedValue.coerceAtLeast(0.01f)).coerceIn(0.5f, 6.0f)

    CardHeader(
        title = stringResource(R.string.speed_label),
        trailingContent = {
            Text(
                text = String.format("%.2fx", currentMult),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                style = MaterialTheme.typography.bodyMedium,
            )
        })

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ExpressiveSlider(
            value = currentMult,
            onValueChange = { mult ->
                val newSpeed = 0.75f / mult
                onSpeedChanged(newSpeed)
            },
            valueRange = 0.5f..6.0f,
            modifier = Modifier.weight(1f),
        )

        IconButton(onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onToggleExpand()
        }) {
            Icon(
                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
            )
        }
    }

    AnimatedVisibility(
        visible = isExpanded,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column {
            Spacer(modifier = Modifier.height(12.dp))
            BodyText(
                text = stringResource(R.string.speed_description),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                size = 14.sp,
                lineHeight = 22.sp,
            )
        }
    }
}

@Composable
fun GammaPreviewCard(gammaValue: Float) {
    val animatedGamma by animateFloatAsState(
        targetValue  = gammaValue,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness    = Spring.StiffnessLow,
        ),
        label = "gamma_curve",
    )

    val curvePath = remember { Path() }

    val gridColor = MaterialTheme.colorScheme.outline
    val accent    = MaterialTheme.colorScheme.primary

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPureBlack = MaterialTheme.colorScheme.background == Color.Black

    val targetElevation = if (isPureBlack) 0.dp else if (isHovered) 18.dp else 1.dp
    val animatedElevation by animateDpAsState(
        targetValue = targetElevation,
        animationSpec = tween(300),
        label = "gammaPreviewCardElevation"
    )

    Card(
        shape    = MaterialTheme.shapes.large,
        colors   = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        elevation = CardDefaults.cardElevation(
            defaultElevation = animatedElevation,
            pressedElevation = animatedElevation,
            focusedElevation = animatedElevation,
            hoveredElevation = animatedElevation,
            draggedElevation = animatedElevation,
            disabledElevation = 0.dp
        ),
        modifier = Modifier.size(130.dp, 130.dp).hoverable(interactionSource),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
            val pad       = 8f
            val right  = size.width - pad
            val bottom = size.height - pad
            val w = right - pad
            val h = bottom - pad

            drawLine(gridColor, Offset(pad, bottom), Offset(right, bottom), strokeWidth = 4f, cap = StrokeCap.Round)
            drawLine(gridColor, Offset(pad, bottom), Offset(pad, pad),    strokeWidth = 4f, cap = StrokeCap.Round)

            val hStep = h / 4f
            val vStep = w / 4f
            repeat(3) { i ->
                drawLine(gridColor, Offset(pad,         bottom - hStep * (i + 1)), Offset(right, bottom - hStep * (i + 1)), strokeWidth = 1f)
                drawLine(gridColor, Offset(pad + vStep * (i + 1), bottom),         Offset(pad + vStep * (i + 1),
                    pad
                ),     strokeWidth = 1f)
            }

            curvePath.reset()
            curvePath.moveTo(pad, bottom)
            val steps = 50
            for (step in 1..steps) {
                val x = step / steps.toFloat()
                val y = x.pow(animatedGamma)
                curvePath.lineTo(pad + x * w, bottom - y * h)
            }
            drawPath(curvePath, accent, style = Stroke(width = 8f, cap = StrokeCap.Round))
        }
    }
}
