package com.better.nothing.music.vizualizer.ui.PrimaryScreens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.app.AppOpsManager
import android.widget.Toast
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.google.firebase.analytics.FirebaseAnalytics
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import kotlinx.coroutines.delay
import androidx.compose.material.icons.filled.Security
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import com.better.nothing.music.vizualizer.shizuku.ShizukuManager
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.logic.UdpNetworkSync
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.ui.BnmvAlertDialog
import com.better.nothing.music.vizualizer.ui.CompactOptionTile
import com.better.nothing.music.vizualizer.ui.OptionTile
import com.better.nothing.music.vizualizer.ui.ScreenTitle
import com.better.nothing.music.vizualizer.ui.screenTopInset
import com.better.nothing.music.vizualizer.ui.ExpressiveCard
import com.better.nothing.music.vizualizer.ui.ExpandableExpressiveCard
import com.better.nothing.music.vizualizer.ui.BodyText
import com.better.nothing.music.vizualizer.ui.CardHeader
import com.better.nothing.music.vizualizer.ui.ExpressiveSlider
import com.better.nothing.music.vizualizer.ui.FineTuneButton
import com.better.nothing.music.vizualizer.ui.ExpressiveSwitch
import com.better.nothing.music.vizualizer.ui.MicrophoneMode
import com.better.nothing.music.vizualizer.ui.ShowMoreSlidersSubCard
import com.better.nothing.music.vizualizer.ui.ExpressiveSplitButton
import com.better.nothing.music.vizualizer.ui.LocalAppSpacing
import com.better.nothing.music.vizualizer.ui.MainViewModel
import com.better.nothing.music.vizualizer.ui.LinkCard
import com.better.nothing.music.vizualizer.ui.IndicatorPill
import com.better.nothing.music.vizualizer.ui.TrampolineActivity
import com.better.nothing.music.vizualizer.projectm.ProjectMFullscreenActivity
import com.better.nothing.music.vizualizer.projectm.ProjectMSettings
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Tv
import java.util.Locale
import java.net.InetAddress
import kotlin.math.log10
import kotlin.math.pow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioScreen(
    viewModel: MainViewModel,
    isRunning: Boolean,
    sessionDuration: Long = 0L,
    latencyMs: Int,
    onLatencyChanged: (Int) -> Unit,
    latencyPresets: List<Int>,
    onLatencyPresetsChanged: (List<Int>) -> Unit,
    autoDeviceEnabled: Boolean,
    onAutoDeviceToggle: (Boolean) -> Unit,
    connectedDeviceName: String? = null,
    fftRaw: FloatArray = floatArrayOf(),
    captureSource: AudioCaptureService.CaptureSource = AudioCaptureService.CaptureSource.INTERNAL,
    onCaptureSourceChanged: (AudioCaptureService.CaptureSource) -> Unit = {},
    glyphsEnabled: Boolean = true,
    onGlyphsEnabledChanged: (Boolean) -> Unit = {},
    hapticsEnabled: Boolean = false,
    onHapticsEnabledChanged: (Boolean) -> Unit = {},
    flashlightEnabled: Boolean = false,
    onFlashlightEnabledChanged: (Boolean) -> Unit = {},
    broadcastEnabled: Boolean = false,
    onBroadcastEnabledChanged: (Boolean) -> Unit = {},
    onOverlayPermissionRequest: () -> Unit = {},
    onOpenProjectMSettings: () -> Unit,
    connectedClients: Map<InetAddress, Int?> = emptyMap(),
    developerModeEnabled: Boolean = false,
    isGlyphAvailable: Boolean = true,
    hasHapticMotor: Boolean = true,
    hasFlashlight: Boolean = true,
    padding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(),
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onAutoDeviceToggle(true)
        }
    }

    var pendingCaptureSource by rememberSaveable { mutableStateOf<AudioCaptureService.CaptureSource?>(null) }
    val recordAudioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        pendingCaptureSource?.let {
            if (isGranted) {
                onCaptureSourceChanged(it)
            }
            pendingCaptureSource = null
        }
    }

    val localNetworkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        pendingCaptureSource?.let {
            if (isGranted) {
                onCaptureSourceChanged(it)
                viewModel.showHostPicker()
            }
            pendingCaptureSource = null
        }
    }

    val broadcastNetworkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onBroadcastEnabledChanged(true)
        } else {
            Toast.makeText(context, R.string.local_network_permission_required, Toast.LENGTH_SHORT).show()
        }
    }

    val handleBroadcastToggle: (Boolean) -> Unit = { enabled ->
        if (!enabled || Build.VERSION.SDK_INT < 37 ||
            ContextCompat.checkSelfPermission(context, "android.permission.ACCESS_LOCAL_NETWORK") == PackageManager.PERMISSION_GRANTED
        ) {
            onBroadcastEnabledChanged(enabled)
        } else {
            broadcastNetworkLauncher.launch("android.permission.ACCESS_LOCAL_NETWORK")
        }
    }

    val handleAutoToggle: (Boolean) -> Unit = { setEnabled ->
        if (setEnabled) {
            val status = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_CONNECT
                )
            } else {
                PackageManager.PERMISSION_GRANTED
            }
            if (status == PackageManager.PERMISSION_GRANTED) {
                onAutoDeviceToggle(true)
            } else {
                permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
            }
        } else {
            onAutoDeviceToggle(false)
        }
    }

    var isTitleToggled by rememberSaveable { mutableStateOf(false) }
    val fullTitle = stringResource(R.string.audio_screen_title)
    val shortTitle = stringResource(R.string.app_name)

    val haptics = LocalHapticFeedback.current
    val view = LocalView.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .screenTopInset()
            .padding(horizontal = LocalAppSpacing.current.edge)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenTitle(
            text = if (isTitleToggled) shortTitle else fullTitle,
            onClick = {
                viewModel.logEasterEggEvent("easter_egg_bnmv_toast")
                Toast.makeText(context, R.string.toast_audio_title_tap, Toast.LENGTH_SHORT).show()
            },
            onLongPress = {
                viewModel.logEasterEggEvent("easter_egg_bnmv_long_press")
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                isTitleToggled = !isTitleToggled
            }
        )

        CaptureSourceCard(
            selectedSource = captureSource,
            onSourceSelected = { source ->
                if (source == AudioCaptureService.CaptureSource.MIC || source == AudioCaptureService.CaptureSource.VIZUALIZER) {
                    val status = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                    if (status == PackageManager.PERMISSION_GRANTED) {
                        onCaptureSourceChanged(source)
                    } else {
                        pendingCaptureSource = source
                        recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                } else if (source == AudioCaptureService.CaptureSource.NETWORK) {
                    if (Build.VERSION.SDK_INT >= 37) {
                        val status = ContextCompat.checkSelfPermission(context, "android.permission.ACCESS_LOCAL_NETWORK")
                        if (status == PackageManager.PERMISSION_GRANTED) {
                            onCaptureSourceChanged(source)
                            viewModel.showHostPicker()
                        } else {
                            pendingCaptureSource = source
                            localNetworkLauncher.launch("android.permission.ACCESS_LOCAL_NETWORK")
                        }
                    } else {
                        onCaptureSourceChanged(source)
                        viewModel.showHostPicker()
                    }
                } else {
                    onCaptureSourceChanged(source)
                }
            },
            networkDeviceName = if (captureSource == AudioCaptureService.CaptureSource.NETWORK) connectedDeviceName else null
        )

        OutputSelectionCard(
            glyphsEnabled = glyphsEnabled,
            onGlyphsToggle = onGlyphsEnabledChanged,
            hapticsEnabled = hapticsEnabled,
            onHapticsToggle = onHapticsEnabledChanged,
            flashlightEnabled = flashlightEnabled,
            onFlashlightToggle = onFlashlightEnabledChanged,
            overlaysEnabled = viewModel.onScreenVisualizersEnabled.collectAsState().value,
            onOverlaysToggle = {
                viewModel.setOnScreenVisualizersEnabled(it, context, onOverlayPermissionRequest)
            },
            isGlyphAvailable = isGlyphAvailable,
            hasHapticMotor = hasHapticMotor,
            hasFlashlight = hasFlashlight,
        )

        AnimatedVisibility(visible = captureSource != AudioCaptureService.CaptureSource.NETWORK || isRunning) {
            FFTSpectrumCard(
                fftRaw = fftRaw,
                isRunning = isRunning,
                captureSource = captureSource,
                sensitivity = viewModel.currentSourceSensitivity.collectAsStateWithLifecycle().value,
                onSensitivityChanged = { viewModel.setCurrentSourceSensitivity(it) },
                highQualityAnalysis = viewModel.highQualityAnalysis.collectAsStateWithLifecycle().value,
                onHighQualityAnalysisChanged = { viewModel.setHighQualityAnalysis(it) },
                hqBackgroundNoise = viewModel.currentSourceHqBackgroundNoise.collectAsStateWithLifecycle().value,
                onHqBackgroundNoiseChanged = { viewModel.setCurrentSourceHqBackgroundNoise(it) },
                hqPunchiness = viewModel.currentSourceHqPunchiness.collectAsStateWithLifecycle().value,
                onHqPunchinessChanged = { viewModel.setCurrentSourceHqPunchiness(it) },
                microphoneMode = viewModel.microphoneMode.collectAsStateWithLifecycle().value,
                onMicrophoneModeChanged = { viewModel.setMicrophoneMode(it) },
                latencyMs = latencyMs,
                onLatencyChanged = onLatencyChanged,
                latencyPresets = latencyPresets,
                onLatencyPresetsChanged = onLatencyPresetsChanged,
                autoDeviceEnabled = autoDeviceEnabled,
                onAutoDeviceToggle = handleAutoToggle,
                connectedDeviceName = connectedDeviceName,
                viewModel = viewModel
            )
        }

        var showFlickerWarningDialog by rememberSaveable { mutableStateOf(false) }
        val projectMSettings = remember { ProjectMSettings(context) }

        val launchVisualizer = {
            if (!AudioCaptureService.isRunning()) {
                val startIntent = Intent(context, TrampolineActivity::class.java).apply {
                    putExtra(AudioCaptureService.EXTRA_START_SOURCE, "viz_started_fullscreen_button")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(startIntent)
            }
            val intent = Intent(context, ProjectMFullscreenActivity::class.java)
            context.startActivity(intent)
        }

        val openProjectMVisualizer = {
            if (!projectMSettings.hasSeenFlickerWarning) {
                showFlickerWarningDialog = true
            } else {
                launchVisualizer()
            }
        }

        AnimatedVisibility(visible = isRunning) {
            LinkCard(
                title = stringResource(R.string.full_screen_visualizer),
                subtitle = stringResource(R.string.milkdrop_visualizer_subtitle),
                icon = Icons.Default.SurroundSound,
                onClick = openProjectMVisualizer,
                modifier = Modifier.fillMaxWidth(),
                trailingContent = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IndicatorPill(
                            isExpanded = false,
                            isLink = true,
                            onClick = onOpenProjectMSettings,
                            icon = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.milkdrop_visualizer_settings),
                        )
                        IndicatorPill(
                            isExpanded = false,
                            isLink = true,
                            onClick = openProjectMVisualizer,
                            contentDescription = null,
                        )
                    }
                }
            )
        }

        if (showFlickerWarningDialog) {
            FlickerWarningDialog(
                onGoBack = { showFlickerWarningDialog = false },
                onConfirm = {
                    projectMSettings.hasSeenFlickerWarning = true
                    showFlickerWarningDialog = false
                    launchVisualizer()
                }
            )
        }

        BroadcastCard(
            enabled = broadcastEnabled,
            onEnabledChanged = handleBroadcastToggle,
            connectedClients = connectedClients,
            isRunning = isRunning
        )

        Spacer(modifier = Modifier.height(90.dp))
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
fun HostSelectionSheet(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onHostSelected: (UdpNetworkSync.HostInfo) -> Unit
) {
    val hosts by viewModel.discoveredHosts.collectAsState()
    val isDiscovering by viewModel.isDiscovering.collectAsState()
    val sheetState = rememberModalBottomSheetState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle(modifier = Modifier.width(50.dp)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(R.string.connect_to_device),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (isDiscovering && hosts.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator()
                }
            } else if (hosts.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(stringResource(R.string.no_devices_found))
                    Button(onClick = { viewModel.startDiscovery() }) {
                        Text(stringResource(R.string.search_again))
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    hosts.forEach { host ->
                        ExpressiveCard(
                            modifier = Modifier.fillMaxWidth().clickable { onHostSelected(host) },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.PhoneAndroid, null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(host.name, fontWeight = FontWeight.Bold)
                                    Text("${host.model} • ${host.ip}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                if (isDiscovering) {
                    androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun OutputSelectionCard(
    glyphsEnabled: Boolean,
    onGlyphsToggle: (Boolean) -> Unit,
    hapticsEnabled: Boolean,
    onHapticsToggle: (Boolean) -> Unit,
    flashlightEnabled: Boolean,
    onFlashlightToggle: (Boolean) -> Unit,
    overlaysEnabled: Boolean,
    onOverlaysToggle: (Boolean) -> Unit,
    isGlyphAvailable: Boolean = true,
    hasHapticMotor: Boolean = true,
    hasFlashlight: Boolean = true
) {
    val context = LocalContext.current
    var isHelpExpanded by rememberSaveable { mutableStateOf(false) }

    val outputs = buildList {
        if (isGlyphAvailable) {
            add(Triple(stringResource(R.string.tab_glyphs), ImageVector.vectorResource(R.drawable.ic_nav_glyphs), Pair(glyphsEnabled, onGlyphsToggle)))
        }
        if (hasHapticMotor) {
            add(Triple(stringResource(R.string.tab_haptics), Icons.Default.Vibration, Pair(hapticsEnabled, onHapticsToggle)))
        }
        if (hasFlashlight) {
            add(Triple(stringResource(R.string.tab_flashlight), Icons.Default.FlashlightOn, Pair(flashlightEnabled, onFlashlightToggle)))
        }
        add(Triple(stringResource(R.string.overlays), Icons.Default.Layers, Pair(overlaysEnabled, onOverlaysToggle)))
    }

    if (outputs.size <= 1) {
        LaunchedEffect(Unit) {
            outputs.firstOrNull()?.let { (_, _, statePair) ->
                val (isEnabled, onToggle) = statePair
                if (!isEnabled) {
                    onToggle(true)
                }
            }
        }
        return
    }

    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        topPadding = 8.dp
    ) {
        CardHeader(
            title = stringResource(R.string.output_selection),
            centerTitle = true,
            trailingContent = {
                IconButton(
                    onClick = { isHelpExpanded = !isHelpExpanded },
                    modifier = Modifier.offset(x = 8.dp)
                ) {
                    Icon(
                        imageVector = if (isHelpExpanded) Icons.Default.ExpandLess else Icons.Default.Info,
                        contentDescription = stringResource(R.string.help_show),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                    )
                }
            }
        )

        AnimatedVisibility(
            visible = isHelpExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.padding(bottom = 16.dp)) {
                BodyText(
                    text = stringResource(R.string.help_output_intro),
                    size = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (isGlyphAvailable) HelpItem(stringResource(R.string.help_output_glyphs_title), stringResource(R.string.help_output_glyphs_desc))
                if (hasHapticMotor) HelpItem(stringResource(R.string.help_output_haptics_title), stringResource(R.string.help_output_haptics_desc))
                if (hasFlashlight) HelpItem(stringResource(R.string.help_output_flash_title), stringResource(R.string.help_output_flash_desc))
                HelpItem(stringResource(R.string.help_output_overlays_title), stringResource(R.string.help_output_overlays_desc))
            }
        }

        if (outputs.size == 2) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                maxItemsInEachRow = 2,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                outputs.forEach { (label, icon, statePair) ->
                    val (isEnabled, onToggle) = statePair
                    OptionTile(
                        label = label,
                        icon = icon,
                        isSelected = isEnabled,
                        enabled = true,
                        onClick = { onToggle(!isEnabled) },
                        modifier = Modifier.height(64.dp),
                        maxLines = 2
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                outputs.forEach { (label, icon, statePair) ->
                    val (isEnabled, onToggle) = statePair
                    CompactOptionTile(
                        label = label,
                        icon = icon,
                        isSelected = isEnabled,
                        onClick = { onToggle(!isEnabled) },
                        modifier = Modifier,
                        enabled = true
                    )
                }
            }
        }
    }
}

@Composable
private fun BroadcastCard(
    enabled: Boolean,
    onEnabledChanged: (Boolean) -> Unit,
    connectedClients: Map<InetAddress, Int?>,
    isRunning: Boolean
) {
    ExpressiveCard(modifier = Modifier.fillMaxWidth()) {
        CardHeader(
            title = stringResource(R.string.broadcast_switch),
            trailingContent = {
                ExpressiveSwitch(
                    checked = enabled,
                    onCheckedChange = onEnabledChanged
                )
            }
        )
        Spacer(modifier = Modifier.height(7.dp))
        BodyText(
            text = stringResource(R.string.broadcast_card_description),
            size = 14.sp
        )
        AnimatedVisibility(visible = enabled && isRunning) {
            BroadcastClientDetails(connectedClients)
        }
    }
}

@Composable
private fun BroadcastClientDetails(connectedClients: Map<InetAddress, Int?>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.broadcast_clients),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.connected_count, connectedClients.size),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (connectedClients.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                connectedClients.forEach { (client, latency) ->
                    val latencyText = if (latency != null) stringResource(R.string.latency_format, latency) else ""
                    Text(
                        text = "• ${client.hostAddress}$latencyText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.waiting_for_devices),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun CaptureSourceCard(
    selectedSource: AudioCaptureService.CaptureSource,
    onSourceSelected: (AudioCaptureService.CaptureSource) -> Unit,
    networkDeviceName: String? = null
) {
    val context = LocalContext.current
    var isHelpExpanded by rememberSaveable { mutableStateOf(false) }

    ExpressiveCard(
        modifier = Modifier.fillMaxWidth(),
        topPadding = 8.dp
    ) {
        CardHeader(
            title = stringResource(R.string.select_capture_source),
            centerTitle = true,
            trailingContent = {
                IconButton(
                    onClick = { isHelpExpanded = !isHelpExpanded },
                    modifier = Modifier.offset(x = 8.dp)
                ) {
                    Icon(
                        imageVector = if (isHelpExpanded) Icons.Default.ExpandLess else Icons.Default.Info,
                        contentDescription = stringResource(R.string.help_show),
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                    )
                }
            }
        )

        AnimatedVisibility(
            visible = isHelpExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.padding(bottom = 16.dp)) {
                BodyText(
                    text = stringResource(R.string.help_source_intro),
                    size = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                HelpItem(stringResource(R.string.help_source_internal_title), stringResource(R.string.help_source_internal_desc))
                HelpItem(stringResource(R.string.help_source_mic_title), stringResource(R.string.help_source_mic_desc))
                HelpItem(stringResource(R.string.help_source_viz_title), stringResource(R.string.help_source_viz_desc))
                HelpItem(stringResource(R.string.help_source_network_title), stringResource(R.string.help_source_network_desc))
                
                Spacer(modifier = Modifier.height(8.dp))
                BodyText(
                    text = stringResource(R.string.help_source_privacy),
                    size = 13.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(12.dp))
                BodyText(
                    text = stringResource(R.string.help_sync_title),
                    size = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                BodyText(
                    text = "${stringResource(R.string.help_sync_step1)}\n${stringResource(R.string.help_sync_step2)}",
                    size = 13.sp,
                    lineHeight = 18.sp
                )
            }
        }

        val hasPrivilegedCapture = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAPTURE_AUDIO_OUTPUT
        ) == PackageManager.PERMISSION_GRANTED
        LaunchedEffect(hasPrivilegedCapture, selectedSource) {
            Log.d(
                "GlyphViz:CaptureUI",
                "capture permission=$hasPrivilegedCapture " +
                    "check=${context.checkSelfPermission(Manifest.permission.CAPTURE_AUDIO_OUTPUT)} " +
                    "package=${context.packageName} uid=${android.os.Process.myUid()} " +
                    "selected=$selectedSource rootAvailable=${AudioCaptureService.hasPrivilegedCapturePermission(context)}"
            )
        }
        val primarySource = if (hasPrivilegedCapture) {
            AudioCaptureService.CaptureSource.ROOT
        } else {
            AudioCaptureService.CaptureSource.INTERNAL
        }
        val primaryLabel = if (hasPrivilegedCapture) {
            stringResource(R.string.capture_root)
        } else {
            stringResource(R.string.capture_media_projection)
        }

        val mainSources = listOf(
            Triple(
                primarySource,
                primaryLabel,
                if (hasPrivilegedCapture) Icons.Rounded.Tag else Icons.Default.Cast
            ),
            Triple(
                AudioCaptureService.CaptureSource.MIC,
                stringResource(R.string.capture_microphone),
                Icons.Default.Mic
            ),
            Triple(
                AudioCaptureService.CaptureSource.VIZUALIZER,
                stringResource(R.string.capture_vizualizer),
                Icons.Default.Android
            )
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            maxItemsInEachRow = 2,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            mainSources.forEach { (source, label, icon) ->
                val isSelected = selectedSource == source
                val isInternal = source == AudioCaptureService.CaptureSource.INTERNAL
                val isEnabled = (source != AudioCaptureService.CaptureSource.INTERNAL || Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)

                OptionTile(
                    label = if (isInternal && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) "$label (API 29+)"
                    else label,
                    icon = icon,
                    isSelected = isSelected,
                    enabled = isEnabled,
                    onClick = { onSourceSelected(source) },
                    modifier = Modifier.height(64.dp),
                    maxLines = 2
                )
            }

            OptionTile(
                label = if (selectedSource == AudioCaptureService.CaptureSource.NETWORK && networkDeviceName != null) 
                    networkDeviceName 
                else 
                    stringResource(R.string.help_source_network_title),
                icon = Icons.Default.Wifi,
                isSelected = selectedSource == AudioCaptureService.CaptureSource.NETWORK,
                enabled = true,
                onClick = { onSourceSelected(AudioCaptureService.CaptureSource.NETWORK) },
                modifier = Modifier.height(64.dp),
                maxLines = 2
            )
        }
        AnimatedVisibility(
            visible = selectedSource == AudioCaptureService.CaptureSource.VIZUALIZER,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.padding(top = 16.dp)) {
                Text(
                    text = stringResource(R.string.audio_warning_vizualizer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                )
            }
        }

        val isRooted = remember { isDeviceRooted() }
        var isProjectMediaAllowedState by remember { mutableStateOf(isProjectMediaAllowed(context)) }

        LaunchedEffect(selectedSource) {
            isProjectMediaAllowedState = isProjectMediaAllowed(context)
        }

        val showBypassButton = !isRooted && !isProjectMediaAllowedState && selectedSource == AudioCaptureService.CaptureSource.INTERNAL

        val coroutineScope = rememberCoroutineScope()

        // Automatically execute command as soon as Shizuku permission is granted
        androidx.compose.runtime.DisposableEffect(Unit) {
            val listener = rikka.shizuku.Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
                if (requestCode == 1002 && grantResult == PackageManager.PERMISSION_GRANTED) {
                    coroutineScope.launch {
                        val cmd = "cmd appops set ${context.packageName} PROJECT_MEDIA allow"
                        val result = ShizukuManager.execCommand(cmd)
                        withContext(Dispatchers.Main) {
                            if (result.isSuccess) {
                                Toast.makeText(context, context.getString(R.string.shizuku_permission_granted), Toast.LENGTH_LONG).show()
                                isProjectMediaAllowedState = isProjectMediaAllowed(context)
                                try {
                                    FirebaseAnalytics.getInstance(context).logEvent("shizuku_bypass", null as android.os.Bundle?)
                                } catch (e: Exception) {
                                    Log.e("AudioSetupScreen", "Failed to log Firebase analytics", e)
                                }
                            } else {
                                Toast.makeText(context, context.getString(R.string.shizuku_bypass_failed, result.error), Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
            ShizukuManager.addRequestPermissionResultListener(listener)
            onDispose {
                ShizukuManager.removeRequestPermissionResultListener(listener)
            }
        }

        AnimatedVisibility(
            visible = showBypassButton,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(modifier = Modifier.padding(top = 16.dp)) {
                OutlinedButton(
                    onClick = {
                        if (ShizukuManager.hasPermission()) {
                            coroutineScope.launch {
                                val cmd = "cmd appops set ${context.packageName} PROJECT_MEDIA allow"
                                val result = ShizukuManager.execCommand(cmd)
                                withContext(Dispatchers.Main) {
                                    if (result.isSuccess) {
                                        Toast.makeText(context, context.getString(R.string.screen_share_bypassed), Toast.LENGTH_SHORT).show()
                                        isProjectMediaAllowedState = isProjectMediaAllowed(context)
                                        try {
                                            FirebaseAnalytics.getInstance(context).logEvent("shizuku_bypass", null as android.os.Bundle?)
                                        } catch (e: Exception) {
                                            Log.e("AudioSetupScreen", "Failed to log Firebase analytics", e)
                                        }
                                    } else {
                                        Toast.makeText(context, context.getString(R.string.shizuku_bypass_failed, result.error), Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        } else if (ShizukuManager.isBinderAvailable()) {
                            ShizukuManager.requestPermission(1002)
                            Toast.makeText(context, context.getString(R.string.shizuku_grant_permission_prompt), Toast.LENGTH_LONG).show()
                        } else if (ShizukuManager.isInstalled(context)) {
                            val intent = context.packageManager.getLaunchIntentForPackage(ShizukuManager.SHIZUKU_PACKAGE_NAME)
                            if (intent != null) {
                                try {
                                    context.startActivity(intent)
                                    Toast.makeText(context, context.getString(R.string.shizuku_not_running), Toast.LENGTH_LONG).show()
                                } catch (e: Exception) {
                                    Toast.makeText(context, context.getString(R.string.shizuku_failed_open_app), Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, context.getString(R.string.shizuku_opening_play_store), Toast.LENGTH_SHORT).show()
                                openPlayStore(context)
                            }
                        } else {
                            Toast.makeText(context, context.getString(R.string.shizuku_not_installed), Toast.LENGTH_SHORT).show()
                            openPlayStore(context)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text(text = stringResource(R.string.bypass_screen_share_popup))
                }
            }
        }
    }
}

private fun isDeviceRooted(): Boolean {
    val buildTags = Build.TAGS
    if (buildTags != null && buildTags.contains("test-keys", ignoreCase = false)) {
        return true
    }
    val paths = arrayOf(
        "/system/app/Superuser.apk",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/data/local/xbin/su",
        "/data/local/bin/su",
        "/system/sd/xbin/su",
        "/system/bin/failsafe/su",
        "/data/local/su"
    )
    for (path in paths) {
        if (java.io.File(path).exists()) return true
    }
    return false
}

private fun isProjectMediaAllowed(context: android.content.Context): Boolean {
    val appOpsManager = context.getSystemService(android.content.Context.APP_OPS_SERVICE) as? AppOpsManager ?: return true
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOpsManager.unsafeCheckOpNoThrow(
            "android:project_media",
            android.os.Process.myUid(),
            context.packageName
        )
    } else {
        @Suppress("DEPRECATION")
        appOpsManager.checkOpNoThrow(
            "android:project_media",
            android.os.Process.myUid(),
            context.packageName
        )
    }
    return mode == AppOpsManager.MODE_ALLOWED
}

private fun openPlayStore(context: Context) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${ShizukuManager.SHIZUKU_PACKAGE_NAME}"))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (e: Exception) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=${ShizukuManager.SHIZUKU_PACKAGE_NAME}"))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (ex: Exception) {
            Toast.makeText(context, context.getString(R.string.shizuku_install_prompt), Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun LatencyCard(
    latencyMs: Int,
    onLatencyChanged: (Int) -> Unit,
    latencyPresets: List<Int>,
    onLatencyPresetsChanged: (List<Int>) -> Unit,
    autoDeviceEnabled: Boolean,
    onAutoDeviceToggle: (Boolean) -> Unit,
    connectedDeviceName: String?
) {
    val view = LocalView.current
    var draggingIndex by rememberSaveable { mutableIntStateOf(-1) }
    var isExpanded by rememberSaveable { mutableStateOf(false) }

    val visualOrder = remember(latencyPresets) {
        latencyPresets.mapIndexed { i, v -> i to v }
            .sortedBy { it.second }
            .map { it.first }
    }

    LaunchedEffect(visualOrder) {
        if (draggingIndex != -1) {
            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
        }
    }

    val activeIndex = if (draggingIndex != -1) draggingIndex else latencyPresets.indexOf(latencyMs)

    val updateLatency = { newValue: Int ->
        val clampedValue = newValue.coerceIn(0, 500)
        if (draggingIndex == -1) draggingIndex = latencyPresets.indexOf(latencyMs)

        onLatencyChanged(clampedValue)

        if (draggingIndex != -1) {
            val currentList = latencyPresets.toMutableList()
            val isColliding = currentList.mapIndexed { i, v -> i to v }
                .any { (i, v) -> i != draggingIndex && v == clampedValue }

            if (!isColliding) {
                currentList[draggingIndex] = clampedValue
                onLatencyPresetsChanged(currentList)
            }
        }
    }

    ShowMoreSlidersSubCard(
        title = stringResource(R.string.latency_compensation),
        isExpanded = isExpanded,
        onToggle = { isExpanded = !isExpanded },
        modifier = Modifier.padding(top = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.latency_compensation),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${latencyMs}ms",
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                style = MaterialTheme.typography.bodyMedium
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                    MaterialTheme.shapes.large
                )
                .padding(4.dp)
        ) {
            val spacing = 4.dp
            val itemWidth = (maxWidth - (spacing * (latencyPresets.size - 1))) / latencyPresets.size

            latencyPresets.forEachIndexed { index, preset ->
                val isSelected = index == activeIndex
                val visualIndex = visualOrder.indexOf(index)
                val targetOffset = (itemWidth + spacing) * visualIndex

                val animatedX by animateDpAsState(
                    targetValue = targetOffset,
                    animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow),
                    label = "swap"
                )

                Box(
                    modifier = Modifier
                        .width(itemWidth)
                        .fillMaxHeight()
                        .offset(x = animatedX)
                        .clip(MaterialTheme.shapes.medium)
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            draggingIndex = index
                            onLatencyChanged(preset)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${preset}ms",
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        ExpressiveSlider(
            value = latencyMs.toFloat(),
            onValueChange = { updateLatency(it.toInt()) },
            valueRange = 0f..500f,
            modifier = Modifier.fillMaxWidth(),
            enableCornerShrinking = true
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(-10, -1, 1, 10).forEach { amount ->
                FineTuneButton(
                    label = if (amount > 0) "+$amount" else "$amount",
                    onClick = {
                        updateLatency(latencyMs + amount)
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Auto-Memorize Device Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text =  stringResource(R.string.auto_memorize_device),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = if (autoDeviceEnabled)
                            stringResource(
                                R.string.saving_latency_for,
                                connectedDeviceName
                                    ?: stringResource(R.string.internal_speaker)
                            )
                        else stringResource(R.string.manual_mode_global_latency),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                ExpressiveSwitch(
                    checked = autoDeviceEnabled,
                    onCheckedChange = onAutoDeviceToggle
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FFTSpectrumCard(
    fftRaw: FloatArray,
    isRunning: Boolean,
    captureSource: AudioCaptureService.CaptureSource,
    sensitivity: Float,
    onSensitivityChanged: (Float) -> Unit,
    highQualityAnalysis: Boolean,
    onHighQualityAnalysisChanged: (Boolean) -> Unit,
    hqBackgroundNoise: Float,
    onHqBackgroundNoiseChanged: (Float) -> Unit,
    hqPunchiness: Float,
    onHqPunchinessChanged: (Float) -> Unit,
    microphoneMode: MicrophoneMode,
    onMicrophoneModeChanged: (MicrophoneMode) -> Unit,
    latencyMs: Int,
    onLatencyChanged: (Int) -> Unit,
    latencyPresets: List<Int>,
    onLatencyPresetsChanged: (List<Int>) -> Unit,
    autoDeviceEnabled: Boolean,
    onAutoDeviceToggle: (Boolean) -> Unit,
    connectedDeviceName: String?,
    viewModel: MainViewModel
) {
    var isExpanded by remember { mutableStateOf(false) }
    var touchX by remember { mutableStateOf<Float?>(null) }
    var showIjsEasterEggPopup by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val view = LocalView.current

    if (showIjsEasterEggPopup) {
        BnmvAlertDialog(
            onDismissRequest = { showIjsEasterEggPopup = false },
            title = stringResource(R.string.easter_egg_ijs_popup_title),
            onDismiss = { showIjsEasterEggPopup = false },
            onConfirm = { showIjsEasterEggPopup = false },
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
                        model = "https://github.com/Aleks-Levet/better-nothing-music-visualizer/blob/main/Docs/olive.jpg?raw=true",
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
                    text = stringResource(R.string.easter_egg_ijs_popup_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        )
    }

    val data = fftRaw
    ExpandableExpressiveCard(
        title = if (captureSource == AudioCaptureService.CaptureSource.NETWORK) {
            stringResource(R.string.received_data)
        } else {
            stringResource(R.string.audio_adjustments)
        },
        icon = Icons.AutoMirrored.Filled.VolumeUp,
        expanded = isExpanded,
        onExpandedChange = { isExpanded = it }
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = isRunning &&
                    captureSource != AudioCaptureService.CaptureSource.MIC &&
                    captureSource != AudioCaptureService.CaptureSource.NETWORK
            ) {
                LatencyCard(
                    latencyMs = latencyMs,
                    onLatencyChanged = onLatencyChanged,
                    latencyPresets = latencyPresets,
                    onLatencyPresetsChanged = onLatencyPresetsChanged,
                    autoDeviceEnabled = autoDeviceEnabled,
                    onAutoDeviceToggle = onAutoDeviceToggle,
                    connectedDeviceName = connectedDeviceName
                )
            }

            AnimatedVisibility(visible = isRunning) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceBright)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                touchX = down.position.x
                                val startPosition = down.position
                                val touchSlop = viewConfiguration.touchSlop

                                val holdJob = coroutineScope.launch {
                                    delay(5000L)
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    viewModel.logEasterEggEvent("easter_egg_ijs")
                                    showIjsEasterEggPopup = true
                                    touchX = null
                                }

                                try {
                                    do {
                                        val event = awaitPointerEvent()
                                        val currentPointer = event.changes.firstOrNull { it.id == down.id }
                                        if (currentPointer != null) {
                                            if (currentPointer.pressed) {
                                                touchX = currentPointer.position.x
                                                val distance = (currentPointer.position - startPosition).getDistance()
                                                if (distance > touchSlop) {
                                                    holdJob.cancel()
                                                }
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })
                                } finally {
                                    holdJob.cancel()
                                    touchX = null
                                }
                            }
                        }
                ) {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val width = maxWidth
                    val density = LocalDensity.current

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (data.isEmpty()) return@Canvas

                        val w = size.width
                        val h = size.height

                        val barPath = Path()
                        var first = true

                        val gradient = Brush.verticalGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.7f),
                                primaryColor.copy(alpha = 0.04f)
                            ),
                            startY = 0f,
                            endY = h
                        )

                        val points = data.size - 1
                        for (i in 5..points) {
                            val fraction = i.toFloat() / points.toFloat()
                            val mag = data[i]

                            // data is already normalized 0..1 from MainActivity/MainViewModel
                            val y = h - (mag * (h - 40f)) - 20f
                            val x = fraction * w

                            if (first) {
                                barPath.moveTo(x, y)
                                first = false
                            } else {
                                barPath.lineTo(x, y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(barPath)
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }

                        drawPath(path = fillPath, brush = gradient)


                        drawPath(
                            path = barPath,
                            color = primaryColor,
                            style = Stroke(
                                width = 3.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )

                        touchX?.let { tx ->
                            val x = tx.coerceIn(0f, w)
                            drawLine(
                                color = primaryColor.copy(alpha = 0.5f),
                                start = Offset(x, 0f),
                                end = Offset(x, h),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 10f))
                            )
                        }
                    }

                    touchX?.let { tx ->
                        val fraction = (tx / constraints.maxWidth.toFloat()).coerceIn(0f, 1f)
                        val logMin = log10(30f)
                        val logMax = log10(16000f)
                        val logFreq = logMin + fraction * (logMax - logMin)
                        val freq = 10f.pow(logFreq)

                        val text = if (freq >= 1000) String.format(
                            Locale.US,
                            "%.1fkHz",
                            freq / 1000f
                        ) else String.format(Locale.US, "%dHz", freq.toInt())
                        val txDp = with(density) { tx.toDp() }

                        val isPureBlack = MaterialTheme.colorScheme.background == Color.Black
                        Surface(
                            modifier = Modifier
                                .offset(
                                    x = (txDp - 30.dp).coerceIn(4.dp, width - 64.dp),
                                    y = 12.dp
                                ),
                            color = MaterialTheme.colorScheme.primary,
                            shape = MaterialTheme.shapes.small,
                            tonalElevation = if (isPureBlack) 0.dp else 4.dp
                        ) {
                            Text(
                                text = text,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = captureSource != AudioCaptureService.CaptureSource.NETWORK) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.audio_sensitivity),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = String.format(Locale.US, "%.1fx", sensitivity),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val sensitivityRange = if (captureSource == AudioCaptureService.CaptureSource.MIC) 0.5f..6.0f else 0.5f..3.0f
                    ExpressiveSlider(
                        value = sensitivity,
                        onValueChange = onSensitivityChanged,
                        valueRange = sensitivityRange,
                        modifier = Modifier.fillMaxWidth(),
                        enableCornerShrinking = true
                    )

                    ShowMoreSlidersSubCard(
                        title = stringResource(R.string.hq_audio),
                        isExpanded = highQualityAnalysis,
                        onToggle = { onHighQualityAnalysisChanged(!highQualityAnalysis) },
                        trailingContent = {
                            ExpressiveSwitch(
                                checked = highQualityAnalysis,
                                onCheckedChange = onHighQualityAnalysisChanged
                            )
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.hq_background_noise),
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1fx", hqBackgroundNoise),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                ExpressiveSlider(
                                    value = hqBackgroundNoise,
                                    onValueChange = onHqBackgroundNoiseChanged,
                                    valueRange = 0.5f..2.0f,
                                    modifier = Modifier.fillMaxWidth(),
                                    enableCornerShrinking = true
                                )
                            }

                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.hq_punchiness),
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1fx", hqPunchiness),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                ExpressiveSlider(
                                    value = hqPunchiness,
                                    onValueChange = onHqPunchinessChanged,
                                    valueRange = 0.5f..2.0f,
                                    modifier = Modifier.fillMaxWidth(),
                                    enableCornerShrinking = true
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = captureSource == AudioCaptureService.CaptureSource.MIC) {
                var isMicModeExpanded by rememberSaveable { mutableStateOf(false) }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Spacer(modifier = Modifier.height(4.dp))
                    ShowMoreSlidersSubCard(
                        title = stringResource(R.string.mic_mode),
                        isExpanded = isMicModeExpanded,
                        onToggle = { isMicModeExpanded = !isMicModeExpanded }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ExpressiveSplitButton(
                                items = MicrophoneMode.entries,
                                selectedItem = microphoneMode,
                                onItemSelection = onMicrophoneModeChanged,
                                labelProvider = { stringResource(it.labelRes) },
                                maxButtonsPerRow = 2,
                                modifier = Modifier.fillMaxWidth()
                            )

                            BodyText(
                                text = stringResource(microphoneMode.descriptionRes),
                                size = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlickerWarningDialog(
    onGoBack: () -> Unit,
    onConfirm: () -> Unit
) {
    var secondsRemaining by remember { mutableIntStateOf(5) }

    LaunchedEffect(Unit) {
        repeat(5) {
            delay(1_000L)
            secondsRemaining--
        }
    }

    val haptics = LocalHapticFeedback.current

    Dialog(
        onDismissRequest = onGoBack,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.fullscreen_flicker_warning_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = stringResource(R.string.fullscreen_flicker_warning_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onConfirm()
                    },
                    enabled = secondsRemaining == 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = if (secondsRemaining > 0) {
                            stringResource(R.string.fullscreen_flicker_warning_button_wait, secondsRemaining)
                        } else {
                            stringResource(R.string.fullscreen_flicker_warning_button_dismiss)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onGoBack()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.fullscreen_flicker_warning_button_back),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun HelpItem(title: String, description: String) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 16.sp
        )
    }
}
