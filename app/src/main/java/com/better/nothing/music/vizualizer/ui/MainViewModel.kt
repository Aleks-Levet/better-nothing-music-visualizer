package com.better.nothing.music.vizualizer.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.SystemClock
import android.os.Vibrator
import android.os.VibratorManager
import android.graphics.Bitmap
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.logic.*
import com.better.nothing.music.vizualizer.logic.settings.*
import com.better.nothing.music.vizualizer.model.*
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.service.AudioFftManager
import com.better.nothing.music.vizualizer.service.IdleBreathingService
import com.better.nothing.music.vizualizer.service.NetworkSyncManager
import com.better.nothing.music.vizualizer.projectm.ProjectMPresetManager
import com.better.nothing.music.vizualizer.updater.AppUpdateAndStatsManager
import com.better.nothing.music.vizualizer.updater.ApkUpdateInstaller
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import androidx.core.content.FileProvider
import com.google.firebase.analytics.FirebaseAnalytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.UUID
import kotlin.math.pow

enum class VisualizerStyle(val labelRes: Int) {
    BARS(R.string.style_bars),
    ROUNDED_BARS(R.string.style_rounded_bars),
    GLOW(R.string.style_glow)
}

enum class MicrophoneMode(val labelRes: Int, val descriptionRes: Int, val audioSource: Int) {
    MIC(R.string.mic_mode_mic, R.string.mic_mode_mic_desc, 1),
    VOICE_COMMUNICATION(R.string.mic_mode_voice_comm, R.string.mic_mode_voice_comm_desc, 7),
    VOICE_PERFORMANCE(R.string.mic_mode_voice_perf, R.string.mic_mode_voice_perf_desc, 10),
    VOICE_RECOGNITION(R.string.mic_mode_voice_rec, R.string.mic_mode_voice_rec_desc, 6),
    UNPROCESSED(R.string.mic_mode_unprocessed, R.string.mic_mode_unprocessed_desc, 9),
    CAMCORDER(R.string.mic_mode_camcorder, R.string.mic_mode_camcorder_desc, 5)
}

enum class Tab(val label: String, val labelRes: Int) {
    Audio("Audio", R.string.tab_audio), 
    Glyphs("Glyphs", R.string.tab_glyphs), 
    Haptics("Haptics", R.string.tab_haptics), 
    Flashlight("Flashlight", R.string.tab_flashlight), 
    Visuals("Visuals", R.string.tab_visuals),
    Settings("Settings", R.string.tab_settings);
}

data class AudioRoute(
    val storageKey: String,
    val displayName: String,
)

inline fun <reified T : Enum<T>> safeValueOf(value: String?, default: T): T {
    return try {
        if (value == null) default else enumValueOf<T>(value)
    } catch (e: Exception) {
        default
    }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        var instance: MainViewModel? = null
            private set

        private val BACKUP_PREFERENCES_NAMES =
            listOf("viz_prefs", "visualizer_prefs", "projectm_prefs")
        private const val PROJECTM_PREFERENCES_NAME = "projectm_prefs"
        private const val FAVORITE_PRESETS_KEY = "favorite_presets"
    }

    init {
        instance = this
    }

    val ctx = application

    val audioSettings = AudioSettingsManager(application)
    val visualizerSettings = VisualizerSettingsManager(application)
    val hapticSettings = HapticSettingsManager(application)
    val flashlightSettings = FlashlightSettingsManager(application)
    val themeManager = ThemeManager(application)
    val visualizerParamManager = VisualizerParamManager(application)
    val networkSyncManager = NetworkSyncManager(application)
    val appUpdateAndStatsManager = AppUpdateAndStatsManager(application)
    val audioFftManager = AudioFftManager(viewModelScope)

    val hasHapticMotor: Boolean by lazy {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.hasVibrator() == true
    }

    val hasAmplitudeControl: Boolean by lazy {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.hasAmplitudeControl() == true
    }

    val hasFlashlight: Boolean by lazy {
        ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
    }

    fun logEasterEggEvent(eventName: String) {
        try {
            FirebaseAnalytics.getInstance(ctx).logEvent(eventName, null)
        } catch (e: Exception) {
            Log.w("MainViewModel", "Failed to log easter egg event", e)
        }
    }

    val _flashlightIntensityLevels = MutableStateFlow(1)
    val flashlightIntensityLevels = _flashlightIntensityLevels.asStateFlow()

    val _flashlightLevel = MutableStateFlow(0)
    val flashlightLevel = _flashlightLevel.asStateFlow()

    val _totalVisualizedTime = MutableStateFlow(0L)
    val totalVisualizedTime = _totalVisualizedTime.asStateFlow()

    val _totalIdleTime = MutableStateFlow(0L)
    val totalIdleTime = _totalIdleTime.asStateFlow()

    val _totalActiveTime = MutableStateFlow(0L)
    val totalActiveTime = _totalActiveTime.asStateFlow()

    val _totalGlyphTime = MutableStateFlow(0L)
    val totalGlyphTime = _totalGlyphTime.asStateFlow()

    val _totalHapticTime = MutableStateFlow(0L)
    val totalHapticTime = _totalHapticTime.asStateFlow()

    val _totalFlashlightTime = MutableStateFlow(0L)
    val totalFlashlightTime = _totalFlashlightTime.asStateFlow()

    val _totalBroadcastingTime = MutableStateFlow(0L)
    val totalBroadcastingTime = _totalBroadcastingTime.asStateFlow()

    val _totalOverlayTime = MutableStateFlow(0L)
    val totalOverlayTime = _totalOverlayTime.asStateFlow()

    private val _isFullscreenActive = MutableStateFlow(false)
    val isFullscreenActive = _isFullscreenActive.asStateFlow()
    fun setFullscreenActive(active: Boolean) {
        _isFullscreenActive.value = active
    }

    val _totalFullscreenTime = MutableStateFlow(0L)
    val totalFullscreenTime = _totalFullscreenTime.asStateFlow()

    sealed class AppUpdateStatus {
        object Idle : AppUpdateStatus()
        object Checking : AppUpdateStatus()
        data class Available(val version: String, val url: String, val apkUrl: String? = null) : AppUpdateStatus()
        data class Downloading(val progress: Float) : AppUpdateStatus()
        object UpToDate : AppUpdateStatus()
        data class Error(val message: String) : AppUpdateStatus()
    }
    private val _appUpdateStatus = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)
    val appUpdateStatus = _appUpdateStatus.asStateFlow()

    init {
        checkAppUpdate()
    }

    sealed class LicenseStatus {
        object Loading : LicenseStatus()
        data class Success(val content: String) : LicenseStatus()
        data class Error(val message: String) : LicenseStatus()
    }
    private val _licenseStatus = MutableStateFlow<LicenseStatus>(LicenseStatus.Loading)
    val licenseStatus = _licenseStatus.asStateFlow()

    private val _isShowingAbout = MutableStateFlow(false)
    val isShowingAbout = _isShowingAbout.asStateFlow()
    fun showAbout() { _isShowingAbout.value = true }
    fun hideAbout() { _isShowingAbout.value = false }

    private val _isShowingLicense = MutableStateFlow(false)
    val isShowingLicense = _isShowingLicense.asStateFlow()
    fun showLicense() { 
        _isShowingLicense.value = true 
        if (_licenseStatus.value is LicenseStatus.Loading || _licenseStatus.value is LicenseStatus.Error) {
            fetchLicense()
        }
    }
    fun hideLicense() { _isShowingLicense.value = false }

    private val _isFirstTime = MutableStateFlow(false)
    val isFirstTime = _isFirstTime.asStateFlow()

    private val _isShowingWelcomeTour = MutableStateFlow(false)
    val isShowingWelcomeTour = _isShowingWelcomeTour.asStateFlow()
    fun showWelcomeTour() { _isShowingWelcomeTour.value = true }
    fun hideWelcomeTour() { _isShowingWelcomeTour.value = false }

    fun dismissFirstTime() {
        _isFirstTime.value = false
        _isShowingWelcomeTour.value = false
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("first_time_v2", false) }
        }
    }

    private val _discordClicked = MutableStateFlow(false)
    val discordClicked = _discordClicked.asStateFlow()
    fun markDiscordClicked() {
        _discordClicked.value = true
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("discord_clicked", true) }
        }
    }

    fun fetchLicense() {
        viewModelScope.launch(Dispatchers.IO) {
            _licenseStatus.value = LicenseStatus.Loading
            var connection: HttpURLConnection? = null
            try {
                val url = URL("https://raw.githubusercontent.com/aleks-levet/better-nothing-music-visualizer/main/LICENSE.md")
                connection = url.openConnection() as HttpURLConnection
                connection.connectTimeout = 10000
                connection.readTimeout = 10000

                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val content = connection.inputStream.bufferedReader().use { it.readText() }
                    _licenseStatus.value = LicenseStatus.Success(content)
                } else {
                    _licenseStatus.value = LicenseStatus.Error(ctx.getString(R.string.license_load_error, connection.responseCode))
                }
            } catch (e: Exception) {
                _licenseStatus.value = LicenseStatus.Error(e.message ?: ctx.getString(R.string.unknown_error))
            } finally {
                connection?.disconnect()
            }
        }
    }


    private val _m3eEnabled = MutableStateFlow(true)
    val m3eEnabled = _m3eEnabled.asStateFlow()
    fun setM3EEnabled(enabled: Boolean) {
        _m3eEnabled.value = enabled
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("m3e_enabled", enabled) }
        }
    }

    private val _uiAmplitudeSyncEnabled = MutableStateFlow(true)
    val uiAmplitudeSyncEnabled = _uiAmplitudeSyncEnabled.asStateFlow()
    fun setUiAmplitudeSyncEnabled(enabled: Boolean) {
        _uiAmplitudeSyncEnabled.value = enabled
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("ui_amplitude_sync_enabled", enabled) }
        }
    }

    private val _broadcastEnabled = MutableStateFlow(false)
    val broadcastEnabled = _broadcastEnabled.asStateFlow()

    private val _connectedClients = MutableStateFlow<Map<InetAddress, Int?>>(emptyMap())
    val connectedClients = _connectedClients.asStateFlow()

    fun setBroadcastEnabled(enabled: Boolean, fromService: Boolean = false) {
        if (_broadcastEnabled.value == enabled) return
        _broadcastEnabled.value = enabled
        if (!fromService) {
            MainActivity.serviceStatic?.setBroadcastEnabled(enabled)
            viewModelScope.launch(Dispatchers.IO) {
                ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                    .edit { putBoolean("broadcast_enabled", enabled) }
            }
        }
        checkAnyOutputSelected()
    }

    private val _discoveredHosts = MutableStateFlow<List<UdpNetworkSync.HostInfo>>(emptyList())
    val discoveredHosts = _discoveredHosts.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering = _isDiscovering.asStateFlow()

    fun startDiscovery() {
        _isDiscovering.value = true
        _discoveredHosts.value = emptyList()
        MainActivity.serviceStatic?.discoverHosts { host ->
            val current = _discoveredHosts.value.toMutableList()
            if (!current.any { it.ip == host.ip }) {
                current.add(host)
                _discoveredHosts.value = current
            }
            return@discoverHosts kotlin.Unit
        }
        viewModelScope.launch {
            delay(5000)
            _isDiscovering.value = false
        }
    }

    private val _selectedHost = MutableStateFlow<UdpNetworkSync.HostInfo?>(null)
    val selectedHost = _selectedHost.asStateFlow()

    fun connectToHost(host: UdpNetworkSync.HostInfo) {
        _selectedHost.value = host
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit {
                    putString("network_host_ip", host.ip)
                    putInt("network_host_port", host.port)
                    putString("capture_source", AudioCaptureService.CaptureSource.NETWORK.name)
                }
        }
        val s = MainActivity.serviceStatic
        if (s != null) {
            s.connectUdp(host.ip, host.port)
        } else {
            setCaptureSource(AudioCaptureService.CaptureSource.NETWORK)
        }
    }

    private val _onScreenVisualizersEnabled = MutableStateFlow(false)
    val onScreenVisualizersEnabled = _onScreenVisualizersEnabled.asStateFlow()

    private val _overlayStyle = MutableStateFlow(VisualizerStyle.BARS)
    val overlayStyle = _overlayStyle.asStateFlow()
    fun setOverlayStyle(style: VisualizerStyle) {
        _overlayStyle.value = style
        MainActivity.serviceStatic?.setOverlayStyle(style)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("overlay_style", style.name) }
        }
    }

    private val _edgeStyle = MutableStateFlow(VisualizerStyle.GLOW)
    val edgeStyle = _edgeStyle.asStateFlow()
    fun setEdgeStyle(style: VisualizerStyle) {
        _edgeStyle.value = style
        MainActivity.serviceStatic?.setEdgeStyle(style)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("edge_style", style.name) }
        }
    }

    private val _lensStyle = MutableStateFlow(VisualizerStyle.BARS)
    val lensStyle = _lensStyle.asStateFlow()
    fun setLensStyle(style: VisualizerStyle) {
        _lensStyle.value = style
        MainActivity.serviceStatic?.setLensStyle(style)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("lens_style", style.name) }
        }
    }

    private val _roundedBarsEnabled = MutableStateFlow(false)
    val roundedBarsEnabled = _roundedBarsEnabled.asStateFlow()

    fun setRoundedBarsEnabled(enabled: Boolean) {
        _roundedBarsEnabled.value = enabled
        MainActivity.serviceStatic?.setRoundedBarsEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("rounded_bars_enabled", enabled) }
        }
    }

    fun setOnScreenVisualizersEnabled(enabled: Boolean, context: Context, onPermissionRequired: () -> Unit) {
        if (enabled && !android.provider.Settings.canDrawOverlays(context)) {
            onPermissionRequired()
            return
        }
        _onScreenVisualizersEnabled.value = enabled
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("on_screen_visualizers_enabled", enabled) }
        }
        // If master switch is turned off, we should probably tell the service to hide everything
        if (!enabled) {
            MainActivity.serviceStatic?.setOverlayEnabled(false)
            MainActivity.serviceStatic?.setEdgeVisualizerEnabled(false)
            MainActivity.serviceStatic?.setLensVisualizerEnabled(false)
        } else {
            // Restore individual states
            MainActivity.serviceStatic?.setOverlayEnabled(_overlayEnabled.value)
            MainActivity.serviceStatic?.setEdgeVisualizerEnabled(_edgeVisualizerEnabled.value)
            MainActivity.serviceStatic?.setLensVisualizerEnabled(_lensVisualizerEnabled.value)
        }
    }

    private val _overlayWidth = MutableStateFlow(120)
    val overlayWidth = _overlayWidth.asStateFlow()
    fun setOverlayWidth(width: Int) {
        _overlayWidth.value = width
        MainActivity.serviceStatic?.setOverlayWidth(width)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("overlay_width", width) }
        }
    }

    private val _overlayBarCount = MutableStateFlow(16)
    val overlayBarCount = _overlayBarCount.asStateFlow()
    fun setOverlayBarCount(count: Int) {
        _overlayBarCount.value = count
        MainActivity.serviceStatic?.setOverlayBarCount(count)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("overlay_bar_count", count) }
        }
    }

    private val _emulateHdrOpacity = MutableStateFlow(0f)
    val emulateHdrOpacity = _emulateHdrOpacity.asStateFlow()
    fun setEmulateHdrOpacity(opacity: Float) {
        _emulateHdrOpacity.value = opacity
        MainActivity.serviceStatic?.setEmulateHdrOpacity(opacity)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("emulate_hdr_opacity", opacity) }
        }
    }

    private val _overlayTopEnabled = MutableStateFlow(true)
    val overlayTopEnabled = _overlayTopEnabled.asStateFlow()
    fun setOverlayTopEnabled(enabled: Boolean) {
        _overlayTopEnabled.value = enabled
        MainActivity.serviceStatic?.setOverlayTopEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("overlay_top_enabled", enabled) }
        }
    }

    private val _overlayBottomEnabled = MutableStateFlow(false)
    val overlayBottomEnabled = _overlayBottomEnabled.asStateFlow()
    fun setOverlayBottomEnabled(enabled: Boolean) {
        _overlayBottomEnabled.value = enabled
        MainActivity.serviceStatic?.setOverlayBottomEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("overlay_bottom_enabled", enabled) }
        }
    }

    private val _overlayHeight = MutableStateFlow(12)
    val overlayHeight = _overlayHeight.asStateFlow()
    fun setOverlayHeight(height: Int) {
        _overlayHeight.value = height
        MainActivity.serviceStatic?.setOverlayHeight(height)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("overlay_height", height) }
        }
    }

    private val _overlayHeightBottom = MutableStateFlow(12)
    val overlayHeightBottom = _overlayHeightBottom.asStateFlow()
    fun setOverlayHeightBottom(height: Int) {
        _overlayHeightBottom.value = height
        MainActivity.serviceStatic?.setOverlayHeightBottom(height)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("overlay_height_bottom", height) }
        }
    }

    private val _tabletTabWidth = MutableStateFlow(400)
    val tabletTabWidth = _tabletTabWidth.asStateFlow()
    fun setTabletTabWidth(width: Int) {
        _tabletTabWidth.value = width
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("tablet_tab_width", width) }
        }
    }

    private val _overlayYOffset = MutableStateFlow(2)
    val overlayYOffset = _overlayYOffset.asStateFlow()
    fun setOverlayYOffset(offset: Int) {
        _overlayYOffset.value = offset
        MainActivity.serviceStatic?.setOverlayYOffset(offset)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("overlay_y_offset", offset) }
        }
    }

    private val _overlaySensitivity = MutableStateFlow(1.0f)
    val overlaySensitivity = _overlaySensitivity.asStateFlow()
    fun setOverlaySensitivity(sensitivity: Float) {
        val fixed = 1.0f
        _overlaySensitivity.value = fixed
        MainActivity.serviceStatic?.setOverlaySensitivity(fixed)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("overlay_sensitivity", fixed) }
        }
    }

    private val _overlaySensitivityBottom = MutableStateFlow(1.0f)
    val overlaySensitivityBottom = _overlaySensitivityBottom.asStateFlow()
    fun setOverlaySensitivityBottom(sensitivity: Float) {
        val fixed = 1.0f
        _overlaySensitivityBottom.value = fixed
        MainActivity.serviceStatic?.setOverlaySensitivityBottom(fixed)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("overlay_sensitivity_bottom", fixed) }
        }
    }

    private val _overlayGlowBlurRadius = MutableStateFlow(24f)
    val overlayGlowBlurRadius = _overlayGlowBlurRadius.asStateFlow()
    fun setOverlayGlowBlurRadius(radius: Float) {
        _overlayGlowBlurRadius.value = radius
        MainActivity.serviceStatic?.setOverlayGlowBlurRadius(radius)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("overlay_glow_blur_radius", radius) }
        }
    }

    private val _overlayGlowSmooth = MutableStateFlow(true)
    val overlayGlowSmooth = _overlayGlowSmooth.asStateFlow()
    fun setOverlayGlowSmooth(smooth: Boolean) {
        _overlayGlowSmooth.value = smooth
        MainActivity.serviceStatic?.setOverlayGlowSmooth(smooth)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("overlay_glow_smooth", smooth) }
        }
    }

    private val _overlayColor = MutableStateFlow(Color.White)
    val overlayColor = _overlayColor.asStateFlow()
    fun setOverlayColor(color: Color) {
        _overlayColor.value = color
        MainActivity.serviceStatic?.setOverlayColor(color.toArgb())
        if (_visualizerColorType.value == "album_art" && !ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .getBoolean("album_art_available", false)) {
            val fallbackColors = IntArray(3) { color.toArgb() }
            MainActivity.serviceStatic?.let { service ->
                service.setOverlayGradientColors(fallbackColors)
                service.setEdgeGradientColors(fallbackColors)
                service.setLensGradientColors(fallbackColors)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("overlay_color", color.toArgb()) }
        }
    }

    private val _overlayOpacity = MutableStateFlow(1.0f)
    val overlayOpacity = _overlayOpacity.asStateFlow()
    fun setOverlayOpacity(opacity: Float) {
        _overlayOpacity.value = opacity
        MainActivity.serviceStatic?.setOverlayOpacity(opacity)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("overlay_opacity", opacity) }
        }
    }

    private val _edgeVisualizerEnabled = MutableStateFlow(false)
    val edgeVisualizerEnabled = _edgeVisualizerEnabled.asStateFlow()
    fun setEdgeVisualizerEnabled(enabled: Boolean, fromService: Boolean = false) {
        if (fromService && !_onScreenVisualizersEnabled.value) return
        if (_edgeVisualizerEnabled.value == enabled) return
        _edgeVisualizerEnabled.value = enabled
        if (_onScreenVisualizersEnabled.value && !fromService) {
            MainActivity.serviceStatic?.setEdgeVisualizerEnabled(enabled)
        }
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("edge_visualizer_enabled", enabled) }
        }
        checkAnyOutputSelected()
    }

    private val _edgeThickness = MutableStateFlow(12)
    val edgeThickness = _edgeThickness.asStateFlow()
    fun setEdgeThickness(thickness: Int) {
        _edgeThickness.value = thickness
        MainActivity.serviceStatic?.setEdgeThickness(thickness)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("edge_thickness", thickness) }
        }
    }

    private val _edgeSensitivity = MutableStateFlow(1.0f)
    val edgeSensitivity = _edgeSensitivity.asStateFlow()
    fun setEdgeSensitivity(sensitivity: Float) {
        val fixed = 1.0f
        _edgeSensitivity.value = fixed
        MainActivity.serviceStatic?.setEdgeSensitivity(fixed)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("edge_sensitivity", fixed) }
        }
    }

    private val _edgeBarCountHoriz = MutableStateFlow(45)
    val edgeBarCountHoriz = _edgeBarCountHoriz.asStateFlow()
    fun setEdgeBarCountHoriz(count: Int) {
        _edgeBarCountHoriz.value = count
        MainActivity.serviceStatic?.setEdgeBarCounts(count, _edgeBarCountVert.value)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("edge_bar_count_horiz", count) }
        }
    }

    private val _edgeBarCountVert = MutableStateFlow(45)
    val edgeBarCountVert = _edgeBarCountVert.asStateFlow()
    fun setEdgeBarCountVert(count: Int) {
        _edgeBarCountVert.value = count
        MainActivity.serviceStatic?.setEdgeBarCounts(_edgeBarCountHoriz.value, count)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("edge_bar_count_vert", count) }
        }
    }

    fun setEdgeBarCount(count: Int) {
        _edgeBarCountHoriz.value = count
        _edgeBarCountVert.value = count
        MainActivity.serviceStatic?.setEdgeBarCounts(count, count)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit {
                    putInt("edge_bar_count_horiz", count)
                    putInt("edge_bar_count_vert", count)
                }
        }
    }

    private val _edgeCornerRadius = MutableStateFlow(0f)
    val edgeCornerRadius = _edgeCornerRadius.asStateFlow()
    fun setEdgeCornerRadius(radius: Float) {
        _edgeCornerRadius.value = radius
        MainActivity.serviceStatic?.setEdgeCornerRadius(radius)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("edge_corner_radius", radius) }
        }
    }

    private val _edgeTopEnabled = MutableStateFlow(true)
    val edgeTopEnabled = _edgeTopEnabled.asStateFlow()
    fun setEdgeTopEnabled(enabled: Boolean) {
        _edgeTopEnabled.value = enabled
        MainActivity.serviceStatic?.setEdgeTopEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("edge_top_enabled", enabled) }
        }
    }

    private val _edgeBottomEnabled = MutableStateFlow(true)
    val edgeBottomEnabled = _edgeBottomEnabled.asStateFlow()
    fun setEdgeBottomEnabled(enabled: Boolean) {
        _edgeBottomEnabled.value = enabled
        MainActivity.serviceStatic?.setEdgeBottomEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("edge_bottom_enabled", enabled) }
        }
    }

    private val _edgeGlowBlurRadius = MutableStateFlow(24f)
    val edgeGlowBlurRadius = _edgeGlowBlurRadius.asStateFlow()
    fun setEdgeGlowBlurRadius(radius: Float) {
        _edgeGlowBlurRadius.value = radius
        MainActivity.serviceStatic?.setEdgeGlowBlurRadius(radius)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("edge_glow_blur_radius", radius) }
        }
    }

    private val _edgeGlowSmooth = MutableStateFlow(true)
    val edgeGlowSmooth = _edgeGlowSmooth.asStateFlow()
    fun setEdgeGlowSmooth(smooth: Boolean) {
        _edgeGlowSmooth.value = smooth
        MainActivity.serviceStatic?.setEdgeGlowSmooth(smooth)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("edge_glow_smooth", smooth) }
        }
    }

    private val _edgeColor = MutableStateFlow(Color.White)
    val edgeColor = _edgeColor.asStateFlow()
    fun setEdgeColor(color: Color) {
        _edgeColor.value = color
        MainActivity.serviceStatic?.setEdgeColor(color.toArgb())
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("edge_color", color.toArgb()) }
        }
    }

    private val _edgeOpacity = MutableStateFlow(1.0f)
    val edgeOpacity = _edgeOpacity.asStateFlow()
    fun setEdgeOpacity(opacity: Float) {
        _edgeOpacity.value = opacity
        MainActivity.serviceStatic?.setEdgeOpacity(opacity)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("edge_opacity", opacity) }
        }
    }

    private val _lensVisualizerEnabled = MutableStateFlow(false)
    val lensVisualizerEnabled = _lensVisualizerEnabled.asStateFlow()
    fun setLensVisualizerEnabled(enabled: Boolean, fromService: Boolean = false) {
        if (fromService && !_onScreenVisualizersEnabled.value) return
        if (_lensVisualizerEnabled.value == enabled) return
        _lensVisualizerEnabled.value = enabled
        if (_onScreenVisualizersEnabled.value && !fromService) {
            MainActivity.serviceStatic?.setLensVisualizerEnabled(enabled)
        }
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("lens_visualizer_enabled", enabled) }
        }
        checkAnyOutputSelected()
    }

    private val _lensVisualizerRadius = MutableStateFlow(16f)
    val lensVisualizerRadius = _lensVisualizerRadius.asStateFlow()
    fun setLensVisualizerRadius(radius: Float) {
        _lensVisualizerRadius.value = radius
        MainActivity.serviceStatic?.setLensVisualizerRadius(radius)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("lens_visualizer_radius", radius) }
        }
    }

    private val _lensVisualizerWidth = MutableStateFlow(0f)
    val lensVisualizerWidth = _lensVisualizerWidth.asStateFlow()
    fun setLensVisualizerWidth(width: Float) {
        _lensVisualizerWidth.value = width
        MainActivity.serviceStatic?.setLensVisualizerWidth(width)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("lens_visualizer_width", width) }
        }
    }

    private val _lensVisualizerX = MutableStateFlow(540f)
    val lensVisualizerX = _lensVisualizerX.asStateFlow()
    fun setLensVisualizerX(x: Float) {
        _lensVisualizerX.value = x
        MainActivity.serviceStatic?.setLensVisualizerX(x)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("lens_visualizer_x_px", x) }
        }
    }

    private val _lensVisualizerY = MutableStateFlow(72f)
    val lensVisualizerY = _lensVisualizerY.asStateFlow()
    fun setLensVisualizerY(y: Float) {
        _lensVisualizerY.value = y
        MainActivity.serviceStatic?.setLensVisualizerY(y)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("lens_visualizer_y_px", y) }
        }
    }

    private val _lensVisualizerBarWidth = MutableStateFlow(1f)
    val lensVisualizerBarWidth = _lensVisualizerBarWidth.asStateFlow()
    fun setLensVisualizerBarWidth(width: Float) {
        _lensVisualizerBarWidth.value = width
        MainActivity.serviceStatic?.setLensVisualizerBarWidth(width)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("lens_visualizer_bar_width", width) }
        }
    }

    private val _lensVisualizerMaxHeight = MutableStateFlow(5f)
    val lensVisualizerMaxHeight = _lensVisualizerMaxHeight.asStateFlow()
    fun setLensVisualizerMaxHeight(height: Float) {
        _lensVisualizerMaxHeight.value = height
        MainActivity.serviceStatic?.setLensVisualizerMaxHeight(height)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("lens_visualizer_max_height", height) }
        }
    }

    private val _lensVisualizerBarCount = MutableStateFlow(35)
    val lensVisualizerBarCount = _lensVisualizerBarCount.asStateFlow()
    fun setLensVisualizerBarCount(count: Int) {
        _lensVisualizerBarCount.value = count
        MainActivity.serviceStatic?.setLensVisualizerBarCount(count)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("lens_visualizer_bar_count", count) }
        }
    }

    private val _lensVisualizerSensitivity = MutableStateFlow(1.0f)
    val lensVisualizerSensitivity = _lensVisualizerSensitivity.asStateFlow()
    fun setLensVisualizerSensitivity(sensitivity: Float) {
        val fixed = 1.0f
        _lensVisualizerSensitivity.value = fixed
        MainActivity.serviceStatic?.setLensVisualizerSensitivity(fixed)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("lens_visualizer_sensitivity", fixed) }
        }
    }

    private val _lensGlowBlurRadius = MutableStateFlow(24f)
    val lensGlowBlurRadius = _lensGlowBlurRadius.asStateFlow()
    fun setLensGlowBlurRadius(radius: Float) {
        _lensGlowBlurRadius.value = radius
        MainActivity.serviceStatic?.setLensGlowBlurRadius(radius)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("lens_glow_blur_radius", radius) }
        }
    }

    private val _lensGlowSmooth = MutableStateFlow(true)
    val lensGlowSmooth = _lensGlowSmooth.asStateFlow()
    fun setLensGlowSmooth(smooth: Boolean) {
        _lensGlowSmooth.value = smooth
        MainActivity.serviceStatic?.setLensGlowSmooth(smooth)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("lens_glow_smooth", smooth) }
        }
    }

    private val _lensColor = MutableStateFlow(Color.White)
    val lensColor = _lensColor.asStateFlow()
    fun setLensColor(color: Color) {
        _lensColor.value = color
        MainActivity.serviceStatic?.setLensColor(color.toArgb())
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("lens_color", color.toArgb()) }
        }
    }

    private val _lensOpacity = MutableStateFlow(1.0f)
    val lensOpacity = _lensOpacity.asStateFlow()
    fun setLensOpacity(opacity: Float) {
        _lensOpacity.value = opacity
        MainActivity.serviceStatic?.setLensOpacity(opacity)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("lens_opacity", opacity) }
        }
    }

    // ── Visualizer Gradient Glow Mode Properties ───────────────────────────
    private val _visualizerColorType = MutableStateFlow("solid") // "solid", "gradient", or "album_art"
    val visualizerColorType = _visualizerColorType.asStateFlow()
    fun setVisualizerColorType(type: String) {
        _visualizerColorType.value = type
        MainActivity.serviceStatic?.setVisualizerColorType(type)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("visualizer_color_type", type) }
        }
    }

    private val _visualizerGradients = MutableStateFlow<List<VisualizerGradient>>(VisualizerGradient.DEFAULT_PRESETS)
    val visualizerGradients = _visualizerGradients.asStateFlow()

    private val _overlayGradientId = MutableStateFlow("preset_nothing_red")
    val overlayGradientId = _overlayGradientId.asStateFlow()
    fun setOverlayGradientId(id: String) {
        _overlayGradientId.value = id
        val activeGrad = gradientForId(id)
        MainActivity.serviceStatic?.setOverlayGradientColors(activeGrad.colors.toIntArray())
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("overlay_gradient_id", id) }
        }
    }

    private val _edgeGradientId = MutableStateFlow("preset_nothing_red")
    val edgeGradientId = _edgeGradientId.asStateFlow()
    fun setEdgeGradientId(id: String) {
        _edgeGradientId.value = id
        val activeGrad = gradientForId(id)
        MainActivity.serviceStatic?.setEdgeGradientColors(activeGrad.colors.toIntArray())
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("edge_gradient_id", id) }
        }
    }

    private val _lensGradientId = MutableStateFlow("preset_nothing_red")
    val lensGradientId = _lensGradientId.asStateFlow()
    fun setLensGradientId(id: String) {
        _lensGradientId.value = id
        val activeGrad = gradientForId(id)
        MainActivity.serviceStatic?.setLensGradientColors(activeGrad.colors.toIntArray())
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("lens_gradient_id", id) }
        }
    }

    private fun gradientForId(id: String): VisualizerGradient =
        _visualizerGradients.value.find { it.id == id } ?: VisualizerGradient.DEFAULT_PRESETS.first()

    private val _gradientSpinToBeat = MutableStateFlow(true)
    val gradientSpinToBeat = _gradientSpinToBeat.asStateFlow()
    fun setGradientSpinToBeat(spin: Boolean) {
        _gradientSpinToBeat.value = spin
        MainActivity.serviceStatic?.setGradientSpinToBeat(spin)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("gradient_spin_to_beat", spin) }
        }
    }

    private val _gradientSmoothness = MutableStateFlow(0.7f)
    val gradientSmoothness = _gradientSmoothness.asStateFlow()
    fun setGradientSmoothness(smoothness: Float) {
        _gradientSmoothness.value = smoothness
        MainActivity.serviceStatic?.setGradientSmoothness(smoothness)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("gradient_smoothness", smoothness) }
        }
    }

    fun addCustomGradient(colors: List<Int>): String {
        val newGrad = VisualizerGradient(colors = colors)
        val current = _visualizerGradients.value.toMutableList()
        current.add(newGrad)
        _visualizerGradients.value = current
        saveCustomGradientsToPrefs(current.filter { !it.id.startsWith("preset_") })
        return newGrad.id
    }

    fun deleteCustomGradient(id: String) {
        if (id.startsWith("preset_")) return
        val current = _visualizerGradients.value.toMutableList()
        current.removeAll { it.id == id }
        _visualizerGradients.value = current
        val fallbackId = current.firstOrNull()?.id ?: "preset_nothing_red"
        if (_overlayGradientId.value == id) setOverlayGradientId(fallbackId)
        if (_edgeGradientId.value == id) setEdgeGradientId(fallbackId)
        if (_lensGradientId.value == id) setLensGradientId(fallbackId)
        saveCustomGradientsToPrefs(current.filter { !it.id.startsWith("preset_") })
    }

    private fun saveCustomGradientsToPrefs(customs: List<VisualizerGradient>) {
        viewModelScope.launch(Dispatchers.IO) {
            val jsonArray = JSONArray()
            for (grad in customs) {
                val obj = JSONObject()
                obj.put("id", grad.id)
                val colorsArr = JSONArray()
                for (c in grad.colors) {
                    colorsArr.put(c)
                }
                obj.put("colors", colorsArr)
                jsonArray.put(obj)
            }
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("custom_visualizer_gradients", jsonArray.toString()) }
        }
    }

    private fun loadCustomGradientsFromPrefs(): List<VisualizerGradient> {
        val jsonStr = ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .getString("custom_visualizer_gradients", null) ?: return emptyList()
        val list = mutableListOf<VisualizerGradient>()
        try {
            val jsonArray = JSONArray(jsonStr)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val id = obj.optString("id", UUID.randomUUID().toString())
                val colorsArr = obj.optJSONArray("colors") ?: continue
                val colors = mutableListOf<Int>()
                for (j in 0 until colorsArr.length()) {
                    colors.add(colorsArr.getInt(j))
                }
                if (colors.isNotEmpty()) {
                    list.add(VisualizerGradient(id = id, colors = colors))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    private val _selectedTheme = MutableStateFlow("Default")
    val selectedTheme = _selectedTheme.asStateFlow()
    fun setSelectedTheme(theme: String) {
        val normalizedTheme = normalizeThemeName(theme, "Default")
        _selectedTheme.value = normalizedTheme
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("selected_theme", normalizedTheme) }
        }
    }

    private val _selectedFont = MutableStateFlow("Google Sans Flex")
    val selectedFont = _selectedFont.asStateFlow()
    fun setSelectedFont(font: String) {
        _selectedFont.value = font
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("selected_font", font) }
        }
    }

    // ── Google Sans Flex Axes ───────────────────────────────────────────────
    private val _googleSansWeight = MutableStateFlow(400f)
    val googleSansWeight = _googleSansWeight.asStateFlow()
    fun setGoogleSansWeight(value: Float) {
        _googleSansWeight.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("gsans_weight", value) }
        }
    }

    private val _googleSansWidth = MutableStateFlow(100f)
    val googleSansWidth = _googleSansWidth.asStateFlow()
    fun setGoogleSansWidth(value: Float) {
        _googleSansWidth.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("gsans_width", value) }
        }
    }

    private val _googleSansSlant = MutableStateFlow(0f)
    val googleSansSlant = _googleSansSlant.asStateFlow()
    fun setGoogleSansSlant(value: Float) {
        _googleSansSlant.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("gsans_slant", value) }
        }
    }

    private val _googleSansRounding = MutableStateFlow(100f)
    val googleSansRounding = _googleSansRounding.asStateFlow()
    fun setGoogleSansRounding(value: Float) {
        _googleSansRounding.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("gsans_rounding", value) }
        }
    }

    fun resetGoogleSansAxes() {
        setGoogleSansWeight(400f)
        setGoogleSansWidth(100f)
        setGoogleSansSlant(0f)
        setGoogleSansRounding(100f)
    }

    private val _customFontPath = MutableStateFlow<String?>(null)
    val customFontPath = _customFontPath.asStateFlow()

    fun downloadCustomFont() {
        viewModelScope.launch(Dispatchers.IO) {
            val fontFile = File(ctx.filesDir, "google_sans_flex.ttf")
            if (fontFile.exists() && fontFile.length() > 1000000) {
                _customFontPath.value = fontFile.absolutePath
                return@launch
            }

            try {
                val url = URL("https://raw.githubusercontent.com/Aleks-Levet/better-nothing-music-visualizer/main/google_sans_flex.ttf")
                val connection = url.openConnection() as HttpURLConnection
                connection.connectTimeout = 15000
                connection.readTimeout = 30000
                
                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val input = connection.inputStream
                    val output = FileOutputStream(fontFile)
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                    }
                    output.close()
                    input.close()
                    
                    if (fontFile.exists()) {
                        _customFontPath.value = fontFile.absolutePath
                    }
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Failed to download font", e)
            }
        }
    }

    fun checkAppUpdate() {
        if (_appUpdateStatus.value is AppUpdateStatus.Checking || _appUpdateStatus.value is AppUpdateStatus.Downloading) {
            return
        }
        _appUpdateStatus.value = AppUpdateStatus.Checking
        viewModelScope.launch(Dispatchers.IO) {
            delay(3000)
            var connection: HttpURLConnection? = null
            try {
                Log.d("MainViewModel", "Checking for app updates via GitHub API...")
                val url = URL("https://api.github.com/repos/Aleks-Levet/better-nothing-music-visualizer/releases/latest")
                connection = url.openConnection() as HttpURLConnection
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", "BetterNothingMusicVisualizer")
                connection.connectTimeout = 10000
                connection.readTimeout = 10000

                val responseCode = connection.responseCode
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(responseText)

                    val rawTagName = json.optString("tag_name", "").trim()
                    val tagName = rawTagName.removePrefix("v").removePrefix("V").trim()
                    val htmlUrl = json.optString("html_url", "https://github.com/Aleks-Levet/better-nothing-music-visualizer/releases")

                    var apkUrl: String? = null
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.getJSONObject(i)
                            val name = asset.optString("name", "")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url", null)
                                break
                            }
                        }
                    }

                    // If release JSON assets didn't contain an explicit APK link, guess direct APK download links
                    if (apkUrl.isNullOrBlank() && rawTagName.isNotBlank()) {
                        val repoBase = "https://github.com/Aleks-Levet/better-nothing-music-visualizer/releases/download"
                        apkUrl = "$repoBase/$rawTagName/app-release.apk"
                    }

                    val currentVersion = com.better.nothing.music.vizualizer.BuildConfig.VERSION_NAME
                    Log.d("MainViewModel", "Latest release tag: '$tagName' (raw: '$rawTagName'), current app version: '$currentVersion', apkUrl: '$apkUrl'")

                    if (tagName.isNotBlank() && isVersionNewer(tagName, currentVersion)) {
                        _appUpdateStatus.value = AppUpdateStatus.Available(
                            version = tagName,
                            url = htmlUrl,
                            apkUrl = apkUrl
                        )
                    } else {
                        _appUpdateStatus.value = AppUpdateStatus.UpToDate
                    }
                } else {
                    Log.w("MainViewModel", "GitHub releases check failed with HTTP $responseCode")
                    _appUpdateStatus.value = AppUpdateStatus.Error(
                        ctx.getString(R.string.download_failed_http, responseCode)
                    )
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Failed to check for app update", e)
                val errorMsg = e.message ?: ctx.getString(R.string.unknown_error)
                _appUpdateStatus.value = AppUpdateStatus.Error(errorMsg)
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun isVersionNewer(remoteVersionStr: String, localVersionStr: String): Boolean {
        fun parseVersion(v: String): List<Int> {
            return v.replace("o", "0")
                .replace("O", "0")
                .replace(Regex("[^0-9.]"), "")
                .split(".")
                .mapNotNull { it.toIntOrNull() }
        }
        val remote = parseVersion(remoteVersionStr)
        val local = parseVersion(localVersionStr)
        if (remote.isEmpty() || local.isEmpty()) {
            return remoteVersionStr.trim() != localVersionStr.trim()
        }
        val maxLen = maxOf(remote.size, local.size)
        for (i in 0 until maxLen) {
            val r = remote.getOrElse(i) { 0 }
            val l = local.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    fun downloadAndInstallUpdate(apkUrl: String, versionName: String) {
        val currentStatus = _appUpdateStatus.value
        val fallbackAvailable = if (currentStatus is AppUpdateStatus.Available) {
            currentStatus
        } else {
            AppUpdateStatus.Available(
                version = versionName,
                url = "https://github.com/Aleks-Levet/better-nothing-music-visualizer/releases",
                apkUrl = apkUrl
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
            val destinationFile = File(ctx.externalCacheDir, "update_$versionName.apk")

            // If APK file is already downloaded and non-empty, directly attempt installation
            if (destinationFile.exists() && destinationFile.length() > 0) {
                Log.d("MainViewModel", "APK already downloaded (${destinationFile.length()} bytes). Proceeding to install directly.")
                withContext(Dispatchers.Main) {
                    _appUpdateStatus.value = fallbackAvailable
                    installApk(destinationFile)
                }
                return@launch
            }

            val candidateUrls = mutableListOf<String>()
            if (apkUrl.isNotBlank()) {
                candidateUrls.add(apkUrl)
            }

            // Generate guessed candidate URLs as fallback direct links
            val rawTag = if (versionName.startsWith("v", ignoreCase = true)) versionName else "v$versionName"
            val cleanTag = versionName.removePrefix("v").removePrefix("V")
            val repoBase = "https://github.com/Aleks-Levet/better-nothing-music-visualizer/releases/download"

            val guessedUrls = listOf(
                "$repoBase/$rawTag/app-release.apk",
                "$repoBase/$rawTag/app-debug.apk",
                "$repoBase/$rawTag/app.apk",
                "$repoBase/$rawTag/better-nothing-music-visualizer.apk",
                "$repoBase/$cleanTag/app-release.apk",
                "$repoBase/$cleanTag/app-debug.apk",
                "$repoBase/$cleanTag/app.apk"
            )
            for (guessed in guessedUrls) {
                if (!candidateUrls.contains(guessed)) {
                    candidateUrls.add(guessed)
                }
            }

            var connection: HttpURLConnection? = null
            var lastResponseCode = -1

            for (targetUrl in candidateUrls) {
                try {
                    Log.d("MainViewModel", "Attempting update download from: $targetUrl")
                    var currentUrl = targetUrl
                    var redirectsCount = 0

                    while (redirectsCount < 5) {
                        val conn = URL(currentUrl).openConnection() as HttpURLConnection
                        conn.connectTimeout = 15000
                        conn.readTimeout = 60000
                        conn.instanceFollowRedirects = true
                        conn.setRequestProperty("User-Agent", "BetterNothingMusicVisualizer")

                        val code = conn.responseCode
                        lastResponseCode = code

                        if (code == HttpURLConnection.HTTP_OK) {
                            connection = conn
                            break
                        } else if (code == HttpURLConnection.HTTP_MOVED_TEMP || code == HttpURLConnection.HTTP_MOVED_PERM || code == 307 || code == 308) {
                            val location = conn.getHeaderField("Location")
                            conn.disconnect()
                            if (!location.isNullOrBlank()) {
                                currentUrl = location
                                redirectsCount++
                            } else {
                                break
                            }
                        } else {
                            conn.disconnect()
                            break
                        }
                    }

                    if (connection != null && connection.responseCode == HttpURLConnection.HTTP_OK) {
                        break
                    }
                } catch (e: Exception) {
                    Log.w("MainViewModel", "Failed connecting to $targetUrl: ${e.message}")
                }
            }

            try {
                if (connection != null && connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val fileLength = connection.contentLength

                    if (destinationFile.exists()) {
                        destinationFile.delete()
                    }

                    connection.inputStream.use { input ->
                        FileOutputStream(destinationFile).use { output ->
                            val buffer = ByteArray(16384)
                            var bytesRead: Int
                            var totalBytesRead = 0L

                            while (input.read(buffer).also { bytesRead = it } != -1) {
                                output.write(buffer, 0, bytesRead)
                                totalBytesRead += bytesRead
                                if (fileLength > 0) {
                                    val progress = totalBytesRead.toFloat() / fileLength.toFloat()
                                    _appUpdateStatus.value = AppUpdateStatus.Downloading(progress)
                                }
                            }
                        }
                    }

                    if (destinationFile.exists() && destinationFile.length() > 0) {
                        Log.d("MainViewModel", "Update downloaded successfully to ${destinationFile.absolutePath}")
                        withContext(Dispatchers.Main) {
                            _appUpdateStatus.value = fallbackAvailable
                            installApk(destinationFile)
                        }
                    } else {
                        throw Exception("Downloaded file is missing or empty")
                    }
                } else {
                    Log.e("MainViewModel", "Download failed for all candidate URLs. Last HTTP code: $lastResponseCode")
                    withContext(Dispatchers.Main) {
                        Toast.makeText(ctx, ctx.getString(R.string.download_failed_http, lastResponseCode), Toast.LENGTH_SHORT).show()
                        _appUpdateStatus.value = AppUpdateStatus.Error(ctx.getString(R.string.download_failed_http, lastResponseCode))
                    }
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Download failed with error", e)
                withContext(Dispatchers.Main) {
                    val errorMsg = e.message ?: ctx.getString(R.string.unknown_error)
                    Toast.makeText(ctx, ctx.getString(R.string.download_error, errorMsg), Toast.LENGTH_SHORT).show()
                    _appUpdateStatus.value = AppUpdateStatus.Error(errorMsg)
                }
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun installApk(file: File) {
        try {
            ApkUpdateInstaller.install(ctx, file)
        } catch (e: Exception) {
            Log.e("MainViewModel", "Installation failed", e)
            Toast.makeText(ctx, ctx.getString(R.string.installation_failed, e.message), Toast.LENGTH_SHORT).show()
        }
    }

    private val _isShowingStats = MutableStateFlow(false)
    val isShowingStats = _isShowingStats.asStateFlow()
    fun showStats() { _isShowingStats.value = true }
    fun hideStats() { _isShowingStats.value = false }

    private val _isShowingAppBlacklist = MutableStateFlow(false)
    val isShowingAppBlacklist = _isShowingAppBlacklist.asStateFlow()
    fun showAppBlacklist() { _isShowingAppBlacklist.value = true }
    fun hideAppBlacklist() { _isShowingAppBlacklist.value = false }

    private val _isShowingOverlayDisclaimer = MutableStateFlow(false)
    val isShowingOverlayDisclaimer = _isShowingOverlayDisclaimer.asStateFlow()
    fun dismissOverlayDisclaimer() {
        _isShowingOverlayDisclaimer.value = false
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("overlay_disclaimer_shown", true) }
        }
    }

    private val _isShowingFlashlightDisclaimer = MutableStateFlow(false)
    val isShowingFlashlightDisclaimer = _isShowingFlashlightDisclaimer.asStateFlow()
    fun dismissFlashlightDisclaimer() {
        _isShowingFlashlightDisclaimer.value = false
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("flashlight_disclaimer_shown", true) }
        }
    }

    private val _isShowingHostPicker = MutableStateFlow(false)
    val isShowingHostPicker = _isShowingHostPicker.asStateFlow()
    fun showHostPicker() {
        startDiscovery()
        _isShowingHostPicker.value = true
    }
    fun hideHostPicker() { _isShowingHostPicker.value = false }

    fun checkRemoteConfigVersion() {
        if (selectedDevice.value == DeviceProfile.DEVICE_UNKNOWN || !_glyphsEnabled.value) return
        viewModelScope.launch(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                Log.d("MainViewModel", "Checking remote config version...")
                val url =
                    URL("https://raw.githubusercontent.com/Aleks-Levet/better-nothing-music-visualizer/main/zones.config?t=${System.currentTimeMillis()}")
                connection = url.openConnection() as HttpURLConnection
                connection.useCaches = false
                connection.connectTimeout = 5000
                connection.readTimeout = 5000

                val responseCode = connection.responseCode
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    val content = connection.inputStream.bufferedReader().use { it.readText() }
                    if (content.isBlank()) {
                        Log.w("MainViewModel", "Remote config content is empty")
                        return@launch
                    }
                    val json = JSONObject(content)
                    val remoteVersion = json.optString("version", "Unknown")
                    Log.d("MainViewModel", "Remote config version: $remoteVersion")
                    _remoteConfigVersion.value = remoteVersion
                } else {
                    Log.w("MainViewModel", "Failed to check remote version: HTTP $responseCode")
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Failed to check remote version", e)
            } finally {
                connection?.disconnect()
            }
        }
    }
    fun importZonesConfig(uri: Uri) {
        if (selectedDevice.value == DeviceProfile.DEVICE_UNKNOWN || !_glyphsEnabled.value) return
        _configUpdateStatus.value = ConfigUpdateStatus.Updating

        viewModelScope.launch {
            try {
                val success = withContext(Dispatchers.IO) {
                    val content = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    if (content == null) return@withContext false

                    // Basic validation
                    JSONObject(content)

                    val file = File(ctx.filesDir, "zones.config")
                    file.writeText(content)

                    // Refresh presets (file IO)
                    refreshPresetsInternal()

                    val newVersion = AudioCaptureService.loadZonesConfigVersion(ctx)
                    _configVersion.value = newVersion
                    _remoteConfigVersion.value = null // Clear remote version since we are on local

                    // Force running service to reload its config from disk
                    MainActivity.serviceStatic?.reloadConfig()
                    true
                }

                if (success) {
                    _configUpdateStatus.value = ConfigUpdateStatus.Success(ctx.getString(R.string.config_import_success))
                } else {
                    _configUpdateStatus.value = ConfigUpdateStatus.Error(ctx.getString(R.string.config_import_error))
                }
            } catch (e: Exception) {
                _configUpdateStatus.value = ConfigUpdateStatus.Error(ctx.getString(R.string.config_error_importing, e.message))
            }
        }
    }
    fun updateZonesConfig() {
        if (selectedDevice.value == DeviceProfile.DEVICE_UNKNOWN || !_glyphsEnabled.value) return
        // 1. Set loading state immediately on Main Thread
        _configUpdateStatus.value = ConfigUpdateStatus.Updating

        viewModelScope.launch {
            try {
                // 2. Perform network/download on IO Thread
                val success = withContext(Dispatchers.IO) {
                    performUpdateAction()
                }

                // 3. Back on Main Thread automatically after withContext
                if (success) {
                    _configUpdateStatus.value = ConfigUpdateStatus.Success(ctx.getString(R.string.config_update_success))
                }
            } catch (e: Exception) {
                // Catch unexpected errors
                _configUpdateStatus.value = ConfigUpdateStatus.Error(ctx.getString(R.string.config_error_updating, e.message))
            }
        }
    }
    private suspend fun performUpdateAction(): Boolean {
        if (selectedDevice.value == DeviceProfile.DEVICE_UNKNOWN) {
            return false
        }
        // This runs on Dispatchers.IO (called from withContext(IO) above)
        var connection: HttpURLConnection? = null
        return try {
            Log.d("MainViewModel", "Performing zones.config update...")
            val url = URL("https://raw.githubusercontent.com/Aleks-Levet/better-nothing-music-visualizer/main/zones.config?t=${System.currentTimeMillis()}")
            connection = withContext(Dispatchers.IO) {
                url.openConnection()
            } as HttpURLConnection
            connection.useCaches = false
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK) {
                val content = connection.inputStream.bufferedReader().use { it.readText() }
                if (content.isBlank()) {
                    throw Exception("Downloaded content is empty")
                }
                
                // Basic validation
                try {
                    JSONObject(content)
                } catch (e: Exception) {
                    throw Exception("Invalid JSON format in zones.config")
                }

                val file = File(ctx.filesDir, "zones.config")
                file.writeText(content)
                Log.d("MainViewModel", "zones.config updated and saved to ${file.absolutePath}")

                // Refresh presets (file IO)
                refreshPresetsInternal()

                val newVersion = AudioCaptureService.loadZonesConfigVersion(ctx)
                _configVersion.value = newVersion
                _remoteConfigVersion.value = newVersion

                // Force running service to reload its config from disk
                MainActivity.serviceStatic?.reloadConfig()
                true
            } else {
                Log.e("MainViewModel", "Update failed with HTTP $responseCode")
                withContext(Dispatchers.Main) {
                    _configUpdateStatus.value = ConfigUpdateStatus.Error(ctx.getString(R.string.config_download_error, responseCode))
                }
                false
            }
        } catch (e: Exception) {
            Log.e("MainViewModel", "Error during performUpdateAction", e)
            withContext(Dispatchers.Main) {
                _configUpdateStatus.value = ConfigUpdateStatus.Error(ctx.getString(R.string.config_error_updating, e.message))
            }
            false
        } finally {
            connection?.disconnect()
        }
    }

    private val _overlayEnabled = MutableStateFlow(false)
    val overlayEnabled = _overlayEnabled.asStateFlow()

    private val _overlayAppBlacklist = MutableStateFlow<Set<String>>(emptySet())
    val overlayAppBlacklist = _overlayAppBlacklist.asStateFlow()

    fun setOverlayAppBlacklist(blacklist: Set<String>) {
        val newSet = blacklist.toSet()
        _overlayAppBlacklist.value = newSet
        MainActivity.serviceStatic?.setOverlayAppBlacklist(newSet)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putStringSet("overlay_app_blacklist", newSet) }
        }
    }

    fun setOverlayEnabled(enabled: Boolean, fromService: Boolean = false) {
        if (fromService && !_onScreenVisualizersEnabled.value) return
        if (_overlayEnabled.value == enabled) return
        _overlayEnabled.value = enabled
        if (_onScreenVisualizersEnabled.value && !fromService) {
            MainActivity.serviceStatic?.setOverlayEnabled(enabled)
        }
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("overlay_enabled", enabled) }
        }
        checkAnyOutputSelected()
    }

    val _idleBreathingEnabled = MutableStateFlow(false)
    val idleBreathingEnabled = _idleBreathingEnabled.asStateFlow()

    fun setIdleBreathingEnabled(enabled: Boolean) {
        _idleBreathingEnabled.value = enabled
        MainActivity.serviceStatic?.setIdleBreathingEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("idle_breathing_enabled", enabled) }
        }
    }

    val _idlePattern = MutableStateFlow("pulse")
    val idlePattern = _idlePattern.asStateFlow()
    private val idlePatternPreferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { preferences, key ->
            if (key == "idle_pattern") {
                preferences.getString(key, null)?.let { pattern ->
                    _idlePattern.value = pattern
                    MainActivity.serviceStatic?.setIdlePattern(pattern)
                }
            }
        }

    fun setIdlePattern(pattern: String) {
        _idlePattern.value = pattern
        MainActivity.serviceStatic?.setIdlePattern(pattern)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("idle_pattern", pattern) }
        }
    }

    val _idleBrightness = MutableStateFlow(0.4f)
    val idleBrightness = _idleBrightness.asStateFlow()

    fun setIdleBrightness(value: Float) {
        _idleBrightness.value = value
        MainActivity.serviceStatic?.setIdleBrightness(value)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("idle_brightness", value) }
        }
    }

    val _idleBackgroundBrightness = MutableStateFlow(0.02f)
    val idleBackgroundBrightness = _idleBackgroundBrightness.asStateFlow()

    fun setIdleBackgroundBrightness(value: Float) {
        _idleBackgroundBrightness.value = value
        MainActivity.serviceStatic?.setIdleBackgroundBrightness(value)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("idle_background_brightness", value) }
        }
    }

    val _idleAnimationSpeed = MutableStateFlow(1.0f)
    val idleAnimationSpeed = _idleAnimationSpeed.asStateFlow()

    fun setIdleAnimationSpeed(value: Float) {
        val clampedValue = value.coerceIn(0.5f, 2.0f)
        _idleAnimationSpeed.value = clampedValue
        MainActivity.serviceStatic?.setIdleAnimationSpeed(clampedValue)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("idle_animation_speed", clampedValue) }
        }
    }


    val _musicThemeColor = MutableStateFlow(Color(0xFFD71921))
    val musicThemeColor = _musicThemeColor.asStateFlow()

    fun setMusicArtwork(bitmap: Bitmap?) {
        if (bitmap == null) {
            _musicThemeColor.value = Color(0xFFD71921)
            return
        }
        Palette.from(bitmap).generate { palette ->
            // Try to get a good color in order of preference
            val extracted = palette?.let { p ->
                p.getVibrantColor(0).takeIf { it != 0 }
                    ?: p.getDarkVibrantColor(0).takeIf { it != 0 }
                    ?: p.getLightVibrantColor(0).takeIf { it != 0 }
                    ?: p.getMutedColor(0).takeIf { it != 0 }
                    ?: p.getDominantColor(0).takeIf { it != 0 }
            } ?: 0xFFD71921.toInt()

            _musicThemeColor.value = Color(extracted)
        }
    }

    fun saveStatsLocally() {
        val prefs = ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
        viewModelScope.launch(Dispatchers.IO) {
            prefs.edit()
                .putLong("total_visualized_time", _totalVisualizedTime.value)
                .putLong("total_idle_time", _totalIdleTime.value)
                .putLong("total_active_time", _totalActiveTime.value)
                .putLong("total_glyph_time", _totalGlyphTime.value)
                .putLong("total_haptic_time", _totalHapticTime.value)
                .putLong("total_flashlight_time", _totalFlashlightTime.value)
                .putLong("total_broadcasting_time", _totalBroadcastingTime.value)
                .putLong("total_overlay_time", _totalOverlayTime.value)
                .putLong("total_fullscreen_time", _totalFullscreenTime.value)
                .apply()
        }
    }

    fun getStatsJsonBase64(): String? {
        return try {
            val json = JSONObject().apply {
                put("total_visualized_time", _totalVisualizedTime.value)
                put("total_idle_time", _totalIdleTime.value)
                put("total_active_time", _totalActiveTime.value)
                put("total_glyph_time", _totalGlyphTime.value)
                put("total_haptic_time", _totalHapticTime.value)
                put("total_flashlight_time", _totalFlashlightTime.value)
                put("total_broadcasting_time", _totalBroadcastingTime.value)
                put("total_overlay_time", _totalOverlayTime.value)
                put("total_fullscreen_time", _totalFullscreenTime.value)
            }
            q7(json.toString())
        } catch (e: Exception) {
            null
        }
    }

    fun getBackupJson(): String? {
        return try {
            val statistics = getStatsJsonBase64() ?: return null
            val settings = JSONObject().apply {
                for (preferencesName in BACKUP_PREFERENCES_NAMES) {
                    val values = ctx.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
                        .all
                        .filterKeys { key ->
                            !key.startsWith("total_") &&
                                !(preferencesName == PROJECTM_PREFERENCES_NAME &&
                                    key == FAVORITE_PRESETS_KEY)
                        }
                    put(preferencesName, JSONObject(values))
                }
            }
            val favorites = ProjectMPresetManager(ctx).getFavoritePresetPathsForExport()
            JSONObject().apply {
                put("statistics", statistics)
                put("settings", settings)
                put("favorite_milkdrop_presets", JSONArray(favorites))
            }.toString(2)
        } catch (e: Exception) {
            Log.e("MainViewModel", "Failed to create settings backup", e)
            null
        }
    }

    fun importBackupJson(backup: String): Boolean {
        return try {
            val input = backup.trim()
            if (!input.startsWith("{")) {
                return importStatsFromBase64(input)
            }

            val root = JSONObject(input)
            if (!root.has("settings") || !root.has("favorite_milkdrop_presets")) {
                return importStatsFromBase64(input)
            }

            val statistics = root.getString("statistics")
            JSONObject(w2(statistics))

            val settings = root.getJSONObject("settings")
            val restoredPreferences = BACKUP_PREFERENCES_NAMES.associateWith { preferencesName ->
                val preferenceObject = settings.getJSONObject(preferencesName)
                val values = mutableMapOf<String, Any>()
                val keys = preferenceObject.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key.startsWith("total_") ||
                        (preferencesName == PROJECTM_PREFERENCES_NAME &&
                            key == FAVORITE_PRESETS_KEY)
                    ) {
                        continue
                    }
                    values[key] = preferenceObject.get(key).toPreferenceValue()
                }
                values
            }

            val favoriteJson = root.getJSONArray("favorite_milkdrop_presets")
            val favoritePaths = buildList {
                for (index in 0 until favoriteJson.length()) {
                    add(favoriteJson.getString(index))
                }
            }

            for ((preferencesName, values) in restoredPreferences) {
                val preferences = ctx.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
                val editor = preferences.edit().clear()
                for ((key, value) in values) {
                    when (value) {
                        is Boolean -> editor.putBoolean(key, value)
                        is Int -> editor.putInt(key, value)
                        is Long -> editor.putLong(key, value)
                        is Float -> editor.putFloat(key, value)
                        is String -> editor.putString(key, value)
                        is Set<*> -> {
                            @Suppress("UNCHECKED_CAST")
                            editor.putStringSet(key, value as Set<String>)
                        }
                        else -> throw IllegalArgumentException("Unsupported setting value for $key")
                    }
                }
                if (!editor.commit()) {
                    return false
                }
            }

            if (!ProjectMPresetManager(ctx).restoreFavoritePresetPaths(favoritePaths)) {
                return false
            }

            reloadSettingsFromPreferences()
            importStatsFromBase64(statistics)
        } catch (e: Exception) {
            Log.e("MainViewModel", "Failed to restore settings backup", e)
            false
        }
    }

    fun importStatsFromBase64(base64: String): Boolean {
        return try {
            val trimmedInput = base64.trim()
            val encodedStats = if (trimmedInput.startsWith("{")) {
                JSONObject(trimmedInput).getString("statistics")
            } else {
                trimmedInput
            }
            val jsonString = w2(encodedStats)
            val json = JSONObject(jsonString)
            
            _totalVisualizedTime.value = json.optLong("total_visualized_time", 0L)
            _totalIdleTime.value = json.optLong("total_idle_time", 0L)
            _totalActiveTime.value = json.optLong("total_active_time", 0L)
            _totalGlyphTime.value = json.optLong("total_glyph_time", 0L)
            _totalHapticTime.value = json.optLong("total_haptic_time", 0L)
            _totalFlashlightTime.value = json.optLong("total_flashlight_time", 0L)
            _totalBroadcastingTime.value = json.optLong("total_broadcasting_time", 0L)
            _totalOverlayTime.value = json.optLong("total_overlay_time", 0L)
            _totalFullscreenTime.value = json.optLong("total_fullscreen_time", 0L)
            
            saveStatsLocally()
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun Any?.toPreferenceValue(): Any = when (this) {
        is Boolean, is Int, is Long, is String -> this
        is Double -> toFloat()
        is JSONArray -> {
            buildSet {
                for (index in 0 until length()) {
                    add(getString(index))
                }
            }
        }
        else -> throw IllegalArgumentException(ctx.getString(R.string.backup_unsupported_setting_value))
    }

    private fun q7(value: String): String {
        var result = value
        repeat(5) {
            result = android.util.Base64.encodeToString(
                result.toByteArray(Charsets.UTF_8),
                android.util.Base64.NO_WRAP
            ).map { (it.code + 3).toChar() }.joinToString("")
        }
        return result
    }

    private fun w2(value: String): String {
        var result = value
        repeat(5) {
            result = String(
                android.util.Base64.decode(
                    result.map { (it.code - 3).toChar() }.joinToString(""),
                    android.util.Base64.NO_WRAP
                ),
                Charsets.UTF_8
            )
        }
        return result
    }

    val _captureSource = MutableStateFlow(AudioCaptureService.CaptureSource.INTERNAL)
    val captureSource = _captureSource.asStateFlow()

    val _showSpoofingSettings = MutableStateFlow(false)
    val showSpoofingSettings = _showSpoofingSettings.asStateFlow()

    fun setShowSpoofingSettings(show: Boolean) {
        _showSpoofingSettings.value = show
    }

    val _spoofLocale = MutableStateFlow<String?>(null)
    val spoofLocale = _spoofLocale.asStateFlow()

    // ── Tab ───────────────────────────────────────────────────────────────────
    val _selectedTab = MutableStateFlow(Tab.Audio)
    val selectedTab = _selectedTab.asStateFlow()
    private val tabHistory = mutableListOf<Tab>()
    private val _expandIdleBreathingSettings = MutableStateFlow(false)
    val expandIdleBreathingSettings = _expandIdleBreathingSettings.asStateFlow()

    fun openIdleBreathingSettings() {
        selectTab(Tab.Settings)
        _expandIdleBreathingSettings.value = true
    }

    fun consumeIdleBreathingSettingsExpansion() {
        _expandIdleBreathingSettings.value = false
    }

    fun selectTab(tab: Tab, recordHistory: Boolean = true) {
        if (selectedDevice.value == DeviceProfile.DEVICE_UNKNOWN && tab == Tab.Glyphs) return
        if (!hasHapticMotor && tab == Tab.Haptics) return
        if (!hasFlashlight && _spoofFlashlightLevels.value == null && tab == Tab.Flashlight) return
        
        if (recordHistory && _selectedTab.value != tab) {
            tabHistory.add(_selectedTab.value)
            if (tabHistory.size > 20) tabHistory.removeAt(0)
        }
        
        _selectedTab.value = tab
        if (tab == Tab.Visuals) {
            val prefs = ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("overlay_disclaimer_shown", false)) {
                _isShowingOverlayDisclaimer.value = true
            }
        }
        if (tab == Tab.Flashlight) {
            val prefs = ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("flashlight_disclaimer_shown", false)) {
                _isShowingFlashlightDisclaimer.value = true
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("selected_tab", tab.name) }
        }
    }

    fun navigateBack(): Boolean {
        if (_isShowingAppBlacklist.value) { hideAppBlacklist(); return true }
        if (_isShowingStats.value) { hideStats(); return true }
        if (_isShowingLicense.value) { hideLicense(); return true }
        if (_isShowingAbout.value) { hideAbout(); return true }
        if (_isShowingHostPicker.value) { hideHostPicker(); return true }

        if (_selectedTab.value != Tab.Audio) {
            selectTab(Tab.Audio)
            return true
        }
        return false
    }

    fun setCaptureSource(source: AudioCaptureService.CaptureSource) {
        _captureSource.value = source
        MainActivity.serviceStatic?.setCaptureSource(source)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("capture_source", source.name) }
        }
    }

    // ── Device ────────────────────────────────────────────────────────────────
    val selectedDevice = MutableStateFlow(DeviceProfile.DEVICE_NP2)

    val _developerModeEnabled = MutableStateFlow(false)
    val developerModeEnabled = _developerModeEnabled.asStateFlow()

    val _spoofedDevice = MutableStateFlow(DeviceProfile.DEVICE_NP1)
    val spoofedDevice = _spoofedDevice.asStateFlow()

    val _spoofFlashlightLevels = MutableStateFlow<Int?>(null)
    val spoofFlashlightLevels = _spoofFlashlightLevels.asStateFlow()

    val canAccessFlashlight = _spoofFlashlightLevels.map { it != null || hasFlashlight }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), hasFlashlight)

    fun setDeveloperModeEnabled(enabled: Boolean) {
        _developerModeEnabled.value = enabled
        updateSelectedDevice()
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("developer_mode_v2", enabled) }
        }
    }

    fun setSpoofedDevice(device: Int) {
        _spoofedDevice.value = device
        if (_developerModeEnabled.value) {
            updateSelectedDevice()
        }
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("spoofed_device", device) }
        }
    }

    fun setSpoofFlashlightLevels(levels: Int?) {
        _spoofFlashlightLevels.value = levels
        MainActivity.serviceStatic?.setFlashlightSpoofLevels(levels)
        if (levels != null) {
            setFlashlightIntensityLevels(levels)
            setFlashlightMaxIntensity(levels)
        } else {
            MainActivity.serviceStatic?.let { s ->
                setFlashlightIntensityLevels(s.flashlightIntensityLevels)
                setFlashlightMaxIntensity(s.flashlightIntensityLevels)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit {
                    if (levels == null) remove("spoof_flashlight_levels")
                    else putInt("spoof_flashlight_levels", levels)
                }
        }
    }

    fun setSpoofLocale(localeTag: String?) {
        _spoofLocale.value = localeTag
        val appLocales = if (localeTag == null) {
            androidx.core.os.LocaleListCompat.getEmptyLocaleList()
        } else {
            androidx.core.os.LocaleListCompat.forLanguageTags(localeTag)
        }
        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(appLocales)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("spoof_locale", localeTag) }
        }
    }

    fun updateSelectedDevice() {
        val actualDevice = DeviceProfile.detectDevice()
        val targetDevice = if (_developerModeEnabled.value) _spoofedDevice.value else actualDevice

        if (!_developerModeEnabled.value) {
            setSpoofFlashlightLevels(null)
        } else {
            MainActivity.serviceStatic?.setFlashlightSpoofLevels(_spoofFlashlightLevels.value)
        }

        selectedDevice.value = targetDevice
        if (targetDevice == DeviceProfile.DEVICE_UNKNOWN) {
            _glyphsEnabled.value = false
            MainActivity.serviceStatic?.setMaxBrightness(0)
            if (_selectedTab.value == Tab.Glyphs) {
                _selectedTab.value = Tab.Audio
            }
        }
        refreshPresets()
        reloadLatencyForCurrentRoute()
        MainActivity.serviceStatic?.setDevice(targetDevice)
    }

    // ── Latency ───────────────────────────────────────────────────────────────
    val _latencyMs = MutableStateFlow(0)
    val latencyMs = _latencyMs.asStateFlow()

    val _latencyPresets = MutableStateFlow(listOf(0, 150, 300, 500))
    val latencyPresets = _latencyPresets.asStateFlow()

    fun setLatencyMs(value: Int) {
        _latencyMs.value = value
        viewModelScope.launch(Dispatchers.IO) {
            val key = activeLatencyRouteKey()
            if (key != null) {
                ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                    .edit { putInt("latency_$key", value) }
            }
        }
        MainActivity.serviceStatic?.setLatencyMs(value)
    }

    val _autoDeviceMemorize = MutableStateFlow(true)
    val autoDeviceMemorize = _autoDeviceMemorize.asStateFlow()

    fun setAutoDeviceMemorize(enabled: Boolean) {
        _autoDeviceMemorize.value = enabled
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("auto_device_memorize", enabled) }
        }
    }

    // ── Gamma ─────────────────────────────────────────────────────────────────
    val _gammaValue = MutableStateFlow(2.5f)
    val gammaValue = _gammaValue.asStateFlow()

    fun setGammaValue(value: Float) {
        _gammaValue.value = value
        MainActivity.serviceStatic?.setGamma(value)
    }

    val _glyphThreshold = MutableStateFlow(0.0f)
    val glyphThreshold = _glyphThreshold.asStateFlow()

    fun setGlyphThreshold(value: Float) {
        _glyphThreshold.value = value
        MainActivity.serviceStatic?.setGlyphThreshold(value)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("glyph_threshold", value) }
        }
    }

    val _glyphDecaySpeed = MutableStateFlow(0.75f)
    val glyphDecaySpeed = _glyphDecaySpeed.asStateFlow()

    fun setGlyphDecaySpeed(value: Float) {
        _glyphDecaySpeed.value = value
        MainActivity.serviceStatic?.setGlyphDecaySpeed(value)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("glyph_decay_speed", value) }
        }
    }

    val _spectrumGain = MutableStateFlow(4.0f)
    val spectrumGain = _spectrumGain.asStateFlow()

    fun setSpectrumGain(value: Float) {
        _spectrumGain.value = value
        MainActivity.serviceStatic?.setSpectrumGain(value)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("spectrum_gain", value) }
        }
    }

    private val _sensitivityInternal = MutableStateFlow(1.0f)
    val sensitivityInternal = _sensitivityInternal.asStateFlow()

    private val _sensitivityMic = MutableStateFlow(1.0f)
    val sensitivityMic = _sensitivityMic.asStateFlow()

    private val _sensitivityRoot = MutableStateFlow(1.0f)
    val sensitivityRoot = _sensitivityRoot.asStateFlow()

    private val _sensitivityVizualizer = MutableStateFlow(1.0f)
    val sensitivityVizualizer = _sensitivityVizualizer.asStateFlow()

    val currentSourceSensitivity: StateFlow<Float> = combine(
        captureSource,
        _sensitivityInternal,
        _sensitivityMic,
        _sensitivityRoot,
        _sensitivityVizualizer
    ) { source, internal, mic, root, viz ->
        when (source) {
            AudioCaptureService.CaptureSource.INTERNAL -> internal
            AudioCaptureService.CaptureSource.MIC -> mic
            AudioCaptureService.CaptureSource.ROOT -> root
            AudioCaptureService.CaptureSource.VIZUALIZER -> viz
            AudioCaptureService.CaptureSource.NETWORK -> 1.0f
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    fun setSourceSensitivity(source: AudioCaptureService.CaptureSource, value: Float) {
        val max = if (source == AudioCaptureService.CaptureSource.MIC) 6.0f else 3.0f
        val fixed = value.coerceIn(0.5f, max)
        when (source) {
            AudioCaptureService.CaptureSource.INTERNAL -> _sensitivityInternal.value = fixed
            AudioCaptureService.CaptureSource.MIC -> _sensitivityMic.value = fixed
            AudioCaptureService.CaptureSource.ROOT -> _sensitivityRoot.value = fixed
            AudioCaptureService.CaptureSource.VIZUALIZER -> _sensitivityVizualizer.value = fixed
            AudioCaptureService.CaptureSource.NETWORK -> {}
        }
        MainActivity.serviceStatic?.setSourceSensitivity(source, fixed)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("sensitivity_${source.name.lowercase()}", fixed) }
        }
    }

    fun setCurrentSourceSensitivity(value: Float) {
        setSourceSensitivity(captureSource.value, value)
    }

    val _fftReadMethod = MutableStateFlow(AudioProcessor.ReadMethod.RMS)
    val fftReadMethod = _fftReadMethod.asStateFlow()

    fun setFftReadMethod(method: AudioProcessor.ReadMethod) {
        _fftReadMethod.value = method
        MainActivity.serviceStatic?.setReadMethod(method)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("fft_read_method", method.name) }
        }
    }

    val _microphoneMode = MutableStateFlow(MicrophoneMode.UNPROCESSED)
    val microphoneMode = _microphoneMode.asStateFlow()

    fun setMicrophoneMode(mode: MicrophoneMode) {
        _microphoneMode.value = mode
        MainActivity.serviceStatic?.setMicrophoneMode(mode.audioSource)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("microphone_mode", mode.name) }
        }
    }

    val _maxBrightness = MutableStateFlow(10000)
    val maxBrightness = _maxBrightness.asStateFlow()

    val _glyphsEnabled = MutableStateFlow(true)
    val glyphsEnabled = _glyphsEnabled.asStateFlow()

    fun setGlyphsEnabled(enabled: Boolean, fromService: Boolean = false) {
        if (selectedDevice.value == DeviceProfile.DEVICE_UNKNOWN && enabled) return
        if (_glyphsEnabled.value == enabled) return
        _glyphsEnabled.value = enabled
        if (!fromService) {
            viewModelScope.launch(Dispatchers.IO) {
                ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                    .edit { putBoolean("glyphs_enabled", enabled) }
            }
            MainActivity.serviceStatic?.setMaxBrightness(if (enabled) _maxBrightness.value else 0)
        }
        AudioCaptureService.requestWidgetRefresh(ctx)
        refreshPresets()
        checkAnyOutputSelected()
    }

    private fun checkAnyOutputSelected() {
        val hasAnyOutput = _glyphsEnabled.value || _hapticMotorEnabled.value || _flashlightEnabled.value || 
                          _broadcastEnabled.value || _overlayEnabled.value || _edgeVisualizerEnabled.value || 
                          _lensVisualizerEnabled.value
        if (!hasAnyOutput) {
            android.widget.Toast.makeText(ctx, ctx.getString(R.string.toast_no_output), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun setMaxBrightness(value: Int) {
        val clamped = value.coerceIn(50, 6143)
        _maxBrightness.value = clamped
        MainActivity.serviceStatic?.setMaxBrightness(clamped)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { 
                    putInt("max_brightness", clamped)
                    putInt("max_brightness_last", clamped)
                }
        }
    }

    private val _alternateGlyphVizEnabled = MutableStateFlow(false)
    val alternateGlyphVizEnabled = _alternateGlyphVizEnabled.asStateFlow()

    private val _highQualityAnalysis = MutableStateFlow(false)
    val highQualityAnalysis = _highQualityAnalysis.asStateFlow()

    private val _hqBackgroundNoiseInternal = MutableStateFlow(1.0f)
    val hqBackgroundNoiseInternal = _hqBackgroundNoiseInternal.asStateFlow()

    private val _hqBackgroundNoiseMic = MutableStateFlow(1.0f)
    val hqBackgroundNoiseMic = _hqBackgroundNoiseMic.asStateFlow()

    private val _hqBackgroundNoiseRoot = MutableStateFlow(1.0f)
    val hqBackgroundNoiseRoot = _hqBackgroundNoiseRoot.asStateFlow()

    private val _hqBackgroundNoiseVizualizer = MutableStateFlow(1.0f)
    val hqBackgroundNoiseVizualizer = _hqBackgroundNoiseVizualizer.asStateFlow()

    val currentSourceHqBackgroundNoise: StateFlow<Float> = combine(
        captureSource,
        _hqBackgroundNoiseInternal,
        _hqBackgroundNoiseMic,
        _hqBackgroundNoiseRoot,
        _hqBackgroundNoiseVizualizer
    ) { source, internal, mic, root, viz ->
        when (source) {
            AudioCaptureService.CaptureSource.INTERNAL -> internal
            AudioCaptureService.CaptureSource.MIC -> mic
            AudioCaptureService.CaptureSource.ROOT -> root
            AudioCaptureService.CaptureSource.VIZUALIZER -> viz
            AudioCaptureService.CaptureSource.NETWORK -> 1.0f
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    private val _hqPunchinessInternal = MutableStateFlow(1.0f)
    val hqPunchinessInternal = _hqPunchinessInternal.asStateFlow()

    private val _hqPunchinessMic = MutableStateFlow(1.0f)
    val hqPunchinessMic = _hqPunchinessMic.asStateFlow()

    private val _hqPunchinessRoot = MutableStateFlow(1.0f)
    val hqPunchinessRoot = _hqPunchinessRoot.asStateFlow()

    private val _hqPunchinessVizualizer = MutableStateFlow(1.0f)
    val hqPunchinessVizualizer = _hqPunchinessVizualizer.asStateFlow()

    val currentSourceHqPunchiness: StateFlow<Float> = combine(
        captureSource,
        _hqPunchinessInternal,
        _hqPunchinessMic,
        _hqPunchinessRoot,
        _hqPunchinessVizualizer
    ) { source, internal, mic, root, viz ->
        when (source) {
            AudioCaptureService.CaptureSource.INTERNAL -> internal
            AudioCaptureService.CaptureSource.MIC -> mic
            AudioCaptureService.CaptureSource.ROOT -> root
            AudioCaptureService.CaptureSource.VIZUALIZER -> viz
            AudioCaptureService.CaptureSource.NETWORK -> 1.0f
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    fun setHighQualityAnalysis(enabled: Boolean) {
        _highQualityAnalysis.value = enabled
        MainActivity.serviceStatic?.setHighQualityAnalysis(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("high_quality_analysis", enabled) }
        }
    }

    fun setSourceHqBackgroundNoise(source: AudioCaptureService.CaptureSource, value: Float) {
        val fixed = value.coerceIn(0.5f, 2.0f)
        when (source) {
            AudioCaptureService.CaptureSource.INTERNAL -> _hqBackgroundNoiseInternal.value = fixed
            AudioCaptureService.CaptureSource.MIC -> _hqBackgroundNoiseMic.value = fixed
            AudioCaptureService.CaptureSource.ROOT -> _hqBackgroundNoiseRoot.value = fixed
            AudioCaptureService.CaptureSource.VIZUALIZER -> _hqBackgroundNoiseVizualizer.value = fixed
            AudioCaptureService.CaptureSource.NETWORK -> {}
        }
        MainActivity.serviceStatic?.setSourceHqBackgroundNoise(source, fixed)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("hq_background_noise_${source.name.lowercase()}", fixed) }
        }
    }

    fun setCurrentSourceHqBackgroundNoise(value: Float) {
        setSourceHqBackgroundNoise(captureSource.value, value)
    }

    fun setSourceHqPunchiness(source: AudioCaptureService.CaptureSource, value: Float) {
        val fixed = value.coerceIn(0.5f, 2.0f)
        when (source) {
            AudioCaptureService.CaptureSource.INTERNAL -> _hqPunchinessInternal.value = fixed
            AudioCaptureService.CaptureSource.MIC -> _hqPunchinessMic.value = fixed
            AudioCaptureService.CaptureSource.ROOT -> _hqPunchinessRoot.value = fixed
            AudioCaptureService.CaptureSource.VIZUALIZER -> _hqPunchinessVizualizer.value = fixed
            AudioCaptureService.CaptureSource.NETWORK -> {}
        }
        MainActivity.serviceStatic?.setSourceHqPunchiness(source, fixed)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("hq_punchiness_${source.name.lowercase()}", fixed) }
        }
    }

    fun setCurrentSourceHqPunchiness(value: Float) {
        setSourceHqPunchiness(captureSource.value, value)
    }

    fun setAlternateGlyphVizEnabled(enabled: Boolean) {
        _alternateGlyphVizEnabled.value = enabled
        MainActivity.serviceStatic?.setAlternateGlyphVizEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("alternate_glyph_viz_enabled", enabled) }
        }
    }

    val _runningState = MutableStateFlow(false)
    val runningState = _runningState.asStateFlow()
    private val _visualizerStartCount = MutableStateFlow(0)
    val visualizerStartCount = _visualizerStartCount.asStateFlow()

    fun setRunning(running: Boolean) {
        if (running && !_runningState.value) {
            _visualizerStartCount.value++
        }

        if (running) {
            val hasAnyOutput = _glyphsEnabled.value || _hapticMotorEnabled.value || _flashlightEnabled.value || 
                              _broadcastEnabled.value || _overlayEnabled.value || _edgeVisualizerEnabled.value || 
                              _lensVisualizerEnabled.value
            
            if (!hasAnyOutput) {
                android.widget.Toast.makeText(ctx, ctx.getString(R.string.toast_no_output), android.widget.Toast.LENGTH_SHORT).show()
            }

            if (selectedDevice.value != DeviceProfile.DEVICE_UNKNOWN && _glyphsEnabled.value) {
                val configFile = File(ctx.filesDir, "zones.config")
                if (!configFile.exists()) {
                    updateZonesConfig()
                }
            }
            
            _runningState.value = running
            viewModelScope.launch {
                MainActivity.serviceStatic?.getConnectedClientsFlow()?.collect {
                    _connectedClients.value = it
                }
            }
        } else {
            _runningState.value = running
            _connectedClients.value = emptyMap()
            saveStatsLocally()
        }
        AudioCaptureService.requestTileRefresh(ctx)
    }

    val _selectedPreset = MutableStateFlow("Default")
    val selectedPreset = _selectedPreset.asStateFlow()

    fun currentPreset() = _selectedPreset.value

    fun setSelectedPreset(preset: String) {
        _selectedPreset.value = preset
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("selected_preset", preset) }
        }
        MainActivity.serviceStatic?.setSelectedPreset(preset)
    }

    val _presetInfos = MutableStateFlow<List<AudioCaptureService.PresetInfo>>(emptyList())
    val presetInfos = _presetInfos.asStateFlow()

    // ── Haptics ───────────────────────────────────────────────────────────────
    val _hapticMotorEnabled = MutableStateFlow(false)
    val hapticMotorEnabled = _hapticMotorEnabled.asStateFlow()

    val _hapticMode = MutableStateFlow(HapticMode.BEAT_DETECTION)
    val hapticMode = _hapticMode.asStateFlow()

    val _hapticFreqMin = MutableStateFlow(70f)
    val hapticFreqMin = _hapticFreqMin.asStateFlow()

    val _hapticFreqMax = MutableStateFlow(130f)
    val hapticFreqMax = _hapticFreqMax.asStateFlow()

    val _hapticMultiplier = MutableStateFlow(1.0f)
    val hapticMultiplier = _hapticMultiplier.asStateFlow()

    val _hapticAudioGain = MutableStateFlow(1.0f)
    val hapticAudioGain = _hapticAudioGain.asStateFlow()

    val _hapticGamma = MutableStateFlow(2.0f)
    val hapticGamma = _hapticGamma.asStateFlow()

    val _hapticBeatSensitivity = MutableStateFlow(1.0f)
    val hapticBeatSensitivity = _hapticBeatSensitivity.asStateFlow()

    val _hapticBeatGamma = MutableStateFlow(12.0f)
    val hapticBeatGamma = _hapticBeatGamma.asStateFlow()
    
    val _hapticBeatEngineMode = MutableStateFlow(BeatEngineMode.SMOOTH)
    val hapticBeatEngineMode = _hapticBeatEngineMode.asStateFlow()
    
    val _hapticPulseDurationMs = MutableStateFlow(40)
    val hapticPulseDurationMs = _hapticPulseDurationMs.asStateFlow()

    fun setHapticMotorEnabled(enabled: Boolean, fromService: Boolean = false) {
        if (_hapticMotorEnabled.value == enabled) return
        _hapticMotorEnabled.value = enabled
        if (!fromService) {
            viewModelScope.launch(Dispatchers.IO) {
                ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                    .edit { putBoolean("haptic_motor_enabled", enabled) }
            }
            MainActivity.serviceStatic?.setHapticMotorEnabled(enabled)
        }
        checkAnyOutputSelected()
    }

    fun setHapticMode(mode: HapticMode) {
        _hapticMode.value = mode
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("haptic_mode", mode.name) }
        }
        MainActivity.serviceStatic?.setHapticMode(mode)
    }

    fun setHapticFreqRange(min: Float, max: Float) {
        _hapticFreqMin.value = min
        _hapticFreqMax.value = max
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit {
                    putInt("haptic_freq_min", min.toInt())
                    putInt("haptic_freq_max", max.toInt())
                }
        }
        MainActivity.serviceStatic?.setHapticFreqRange(min, max)
    }

    fun setHapticMultiplier(value: Float) {
        _hapticMultiplier.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("haptic_multiplier", value) }
        }
        MainActivity.serviceStatic?.setHapticMultiplier(value)
    }

    fun setHapticAudioGain(value: Float) {
        _hapticAudioGain.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("haptic_audio_gain", value) }
        }
        MainActivity.serviceStatic?.setHapticAudioGain(value)
    }

    fun setHapticGamma(value: Float) {
        _hapticGamma.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("haptic_gamma", value) }
        }
        MainActivity.serviceStatic?.setHapticGamma(value)
    }

    fun setHapticBeatSensitivity(value: Float) {
        _hapticBeatSensitivity.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("haptic_beat_sensitivity", value) }
        }
        MainActivity.serviceStatic?.setHapticBeatSensitivity(value)
    }

    fun setHapticBeatGamma(value: Float) {
        _hapticBeatGamma.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("haptic_beat_gamma", value) }
        }
        MainActivity.serviceStatic?.setHapticBeatGamma(value)
    }

    fun setHapticBeatEngineMode(mode: BeatEngineMode) {
        _hapticBeatEngineMode.value = mode
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("haptic_beat_engine_mode", mode.name) }
        }
        MainActivity.serviceStatic?.setHapticBeatEngineMode(mode)
    }

    fun setHapticPulseDurationMs(ms: Int) {
        _hapticPulseDurationMs.value = ms
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("haptic_pulse_duration_ms", ms) }
        }
        MainActivity.serviceStatic?.setHapticPulseDurationMs(ms)
    }

    // ── Flashlight ────────────────────────────────────────────────────────────
    val _flashlightEnabled = MutableStateFlow(false)
    val flashlightEnabled = _flashlightEnabled.asStateFlow()

    val _flashlightMode = MutableStateFlow(TorchMode.BEAT_DETECTION)
    val flashlightMode = _flashlightMode.asStateFlow()

    val _flashlightFreqMin = MutableStateFlow(70f)
    val flashlightFreqMin = _flashlightFreqMin.asStateFlow()

    val _flashlightFreqMax = MutableStateFlow(130f)
    val flashlightFreqMax = _flashlightFreqMax.asStateFlow()

    val _flashlightThreshold = MutableStateFlow(0.8f)
    val flashlightThreshold = _flashlightThreshold.asStateFlow()

    val _flashlightSpeedMs = MutableStateFlow(80f)
    val flashlightSpeedMs = _flashlightSpeedMs.asStateFlow()

    val _flashlightBeatSensitivity = MutableStateFlow(1.0f)
    val flashlightBeatSensitivity = _flashlightBeatSensitivity.asStateFlow()

    private val _flashlightBeatGamma = MutableStateFlow(12.0f)
    val flashlightBeatGamma = _flashlightBeatGamma.asStateFlow()

    val _flashlightBeatEngineMode = MutableStateFlow(BeatEngineMode.SMOOTH)
    val flashlightBeatEngineMode = _flashlightBeatEngineMode.asStateFlow()

    val _flashlightPulseDurationMs = MutableStateFlow(40)
    val flashlightPulseDurationMs = _flashlightPulseDurationMs.asStateFlow()

    val _flashlightMaxIntensity = MutableStateFlow(-1)
    val flashlightMaxIntensity = _flashlightMaxIntensity.asStateFlow()

    fun setFlashlightEnabled(enabled: Boolean, fromService: Boolean = false) {
        if (_flashlightEnabled.value == enabled) return
        _flashlightEnabled.value = enabled
        if (!fromService) {
            viewModelScope.launch(Dispatchers.IO) {
                ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                    .edit { putBoolean("flashlight_enabled", enabled) }
            }
            MainActivity.serviceStatic?.setFlashlightEnabled(enabled)
        }
        checkAnyOutputSelected()
    }

    fun setFlashlightMode(mode: TorchMode) {
        _flashlightMode.value = mode
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("flashlight_mode", mode.name) }
        }
        MainActivity.serviceStatic?.setFlashlightMode(mode)
    }

    // Phone 3a Lite independent actuator settings
    val _phone3aLiteMode = MutableStateFlow(TorchMode.BEAT_DETECTION)
    val phone3aLiteMode = _phone3aLiteMode.asStateFlow()

    val _phone3aLiteFreqMin = MutableStateFlow(70f)
    val phone3aLiteFreqMin = _phone3aLiteFreqMin.asStateFlow()

    val _phone3aLiteFreqMax = MutableStateFlow(130f)
    val phone3aLiteFreqMax = _phone3aLiteFreqMax.asStateFlow()

    val _phone3aLiteThreshold = MutableStateFlow(0.8f)
    val phone3aLiteThreshold = _phone3aLiteThreshold.asStateFlow()

    val _phone3aLiteBeatSensitivity = MutableStateFlow(1.0f)
    val phone3aLiteBeatSensitivity = _phone3aLiteBeatSensitivity.asStateFlow()

    private val _phone3aLiteBeatGamma = MutableStateFlow(12.0f)
    val phone3aLiteBeatGamma = _phone3aLiteBeatGamma.asStateFlow()

    val _phone3aLiteBeatEngineMode = MutableStateFlow(BeatEngineMode.SMOOTH)
    val phone3aLiteBeatEngineMode = _phone3aLiteBeatEngineMode.asStateFlow()

    val _phone3aLitePulseDurationMs = MutableStateFlow(40)
    val phone3aLitePulseDurationMs = _phone3aLitePulseDurationMs.asStateFlow()

    fun setPhone3aLiteMode(mode: TorchMode) {
        _phone3aLiteMode.value = mode
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("phone3alite_mode", mode.name) }
        }
        MainActivity.serviceStatic?.setPhone3aLiteMode(mode)
    }

    fun setPhone3aLiteFreqRange(min: Float, max: Float) {
        _phone3aLiteFreqMin.value = min
        _phone3aLiteFreqMax.value = max
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit {
                    putInt("phone3alite_freq_min", min.toInt())
                    putInt("phone3alite_freq_max", max.toInt())
                }
        }
        MainActivity.serviceStatic?.setPhone3aLiteFreqRange(min, max)
    }

    fun setPhone3aLiteThreshold(value: Float) {
        _phone3aLiteThreshold.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("phone3alite_threshold", value) }
        }
        MainActivity.serviceStatic?.setPhone3aLiteThreshold(value)
    }

    fun setPhone3aLiteBeatSensitivity(value: Float) {
        _phone3aLiteBeatSensitivity.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("phone3alite_beat_sensitivity", value) }
        }
        MainActivity.serviceStatic?.setPhone3aLiteBeatSensitivity(value)
    }

    fun setPhone3aLiteBeatGamma(value: Float) {
        _phone3aLiteBeatGamma.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("phone3alite_beat_gamma", value) }
        }
        MainActivity.serviceStatic?.setPhone3aLiteBeatGamma(value)
    }

    fun setPhone3aLiteBeatEngineMode(mode: BeatEngineMode) {
        _phone3aLiteBeatEngineMode.value = mode
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("phone3alite_beat_engine_mode", mode.name) }
        }
        MainActivity.serviceStatic?.setPhone3aLiteBeatEngineMode(mode)
    }

    fun setPhone3aLitePulseDurationMs(ms: Int) {
        _phone3aLitePulseDurationMs.value = ms
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("phone3alite_pulse_duration_ms", ms) }
        }
        MainActivity.serviceStatic?.setPhone3aLitePulseDurationMs(ms)
    }

    // ── Notification Button Settings ──────────────────────────────────────────
    private val _notificationButton1 = MutableStateFlow("glyphs")
    val notificationButton1 = _notificationButton1.asStateFlow()

    private val _notificationButton2 = MutableStateFlow("haptics")
    val notificationButton2 = _notificationButton2.asStateFlow()

    private val _notificationButton3 = MutableStateFlow("torch")
    val notificationButton3 = _notificationButton3.asStateFlow()

    fun setNotificationButton1(action: String) {
        if (_notificationButton1.value == action) return
        _notificationButton1.value = action
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("notification_button_1", action) }
        }
        notifyServiceRefresh()
    }

    fun setNotificationButton2(action: String) {
        if (_notificationButton2.value == action) return
        _notificationButton2.value = action
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("notification_button_2", action) }
        }
        notifyServiceRefresh()
    }

    fun setNotificationButton3(action: String) {
        if (_notificationButton3.value == action) return
        _notificationButton3.value = action
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("notification_button_3", action) }
        }
        notifyServiceRefresh()
    }

    private fun notifyServiceRefresh() {
        try {
            val serviceIntent = Intent(ctx, AudioCaptureService::class.java).apply {
                action = AudioCaptureService.ACTION_REFRESH_SETTINGS
            }
            ctx.startService(serviceIntent)
        } catch (e: Exception) {
            // ignore
        }
    }

    fun setFlashlightFreqRange(min: Float, max: Float) {
        _flashlightFreqMin.value = min
        _flashlightFreqMax.value = max
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit {
                    putInt("flashlight_freq_min", min.toInt())
                    putInt("flashlight_freq_max", max.toInt())
                }
        }
        MainActivity.serviceStatic?.setFlashlightFreqRange(min, max)
    }

    fun setFlashlightThreshold(value: Float) {
        _flashlightThreshold.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("flashlight_threshold", value) }
        }
        MainActivity.serviceStatic?.setFlashlightThreshold(value)
    }

    fun setFlashlightSpeedMs(value: Float) {
        _flashlightSpeedMs.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("flashlight_speed_ms", value) }
        }
        MainActivity.serviceStatic?.setFlashlightSpeedMs(value)
    }

    fun setFlashlightBeatSensitivity(value: Float) {
        _flashlightBeatSensitivity.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("flashlight_beat_sensitivity", value) }
        }
        MainActivity.serviceStatic?.setFlashlightBeatSensitivity(value)
    }

    fun setFlashlightBeatGamma(value: Float) {
        _flashlightBeatGamma.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("flashlight_beat_gamma", value) }
        }
        MainActivity.serviceStatic?.setFlashlightBeatGamma(value)
    }

    fun setFlashlightBeatEngineMode(mode: BeatEngineMode) {
        _flashlightBeatEngineMode.value = mode
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("flashlight_beat_engine_mode", mode.name) }
        }
        MainActivity.serviceStatic?.setFlashlightBeatEngineMode(mode)
    }

    fun setFlashlightPulseDurationMs(ms: Int) {
        _flashlightPulseDurationMs.value = ms
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("flashlight_pulse_duration_ms", ms) }
        }
        MainActivity.serviceStatic?.setFlashlightPulseDurationMs(ms)
    }

    fun setFlashlightMaxIntensity(value: Int) {
        _flashlightMaxIntensity.value = value
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putInt("flashlight_max_intensity", value) }
        }
        MainActivity.serviceStatic?.setFlashlightMaxIntensity(value)
    }

    fun setFlashlightIntensityLevels(levels: Int) {
        _flashlightIntensityLevels.value = levels
        reloadFlashlightSpeedForLevels()
    }

    fun reloadFlashlightSpeedForLevels() {
        val currentLevels = _flashlightIntensityLevels.value
        val currentSpeed = _flashlightSpeedMs.value
        
        val defaultVal = if (currentLevels > 1) 350f else 80f
        
        val min = if (currentLevels > 1) 150f else 20f
        val max = if (currentLevels > 1) 700f else 150f

        _flashlightSpeedMs.value = currentSpeed.coerceIn(min, max)
    }

    fun flashlightSpeedForUi(gamma: Float): Float {
        val min = if (_flashlightIntensityLevels.value > 1) 150f else 20f
        val max = if (_flashlightIntensityLevels.value > 1) 700f else 150f
        val normalized = (gamma - min) / (max - min)

        if (_flashlightIntensityLevels.value <= 1) {
            return 150f - (normalized * 130f)
        }
        return gamma.coerceIn(20f, 150f)
    }

    // ── Logic ─────────────────────────────────────────────────────────────────
    val _visualizerState = MutableStateFlow(floatArrayOf())
    val visualizerState = _visualizerState.asStateFlow()

    fun setVisualizerState(state: FloatArray) {
        _visualizerState.value = state
    }

    val isFlashlightBeatDetected = audioFftManager.isFlashlightBeatDetected
    var smoothedHapticAmplitude: Float
        get() = audioFftManager.smoothedHapticAmplitude
        set(value) { audioFftManager.smoothedHapticAmplitude = value }
    val fftState = audioFftManager.fftState
    val hapticAmplitude = audioFftManager.hapticAmplitude
    val hapticMotorIntensity = audioFftManager.hapticMotorIntensity
    val flashlightAmplitude = audioFftManager.flashlightAmplitude
    val flashlightMotorIntensity = audioFftManager.flashlightMotorIntensity
    val phone3aLiteMotorIntensity = audioFftManager.phone3aLiteMotorIntensity
    val isBeatDetected = audioFftManager.isBeatDetected
    val uiAmplitude = audioFftManager.uiAmplitude

    fun setFftData(raw: IntArray) = audioFftManager.setFftData(raw)

    fun syncIntensities(hPeak: Float, hIntensity: Float, fPeak: Float, fIntensity: Float, p3aliteIntensity: Float, hBeat: Boolean, fBeat: Boolean) {
        audioFftManager.syncIntensities(hPeak, hIntensity, fPeak, fIntensity, p3aliteIntensity, hBeat, fBeat, _uiAmplitudeSyncEnabled.value)
    }

    fun setFftStateEmpty() = audioFftManager.setFftStateEmpty()

    fun phoneModelForDevice(device: Int): String {
        return when (device) {
            DeviceProfile.DEVICE_NP1 -> ctx.getString(R.string.device_np1)
            DeviceProfile.DEVICE_NP2 -> ctx.getString(R.string.device_np2)
            DeviceProfile.DEVICE_NP2A -> ctx.getString(R.string.device_np2a)
            DeviceProfile.DEVICE_NP3A -> ctx.getString(R.string.device_np3a)
            DeviceProfile.DEVICE_NP4A -> ctx.getString(R.string.device_np4a)
            DeviceProfile.DEVICE_NP4APRO -> ctx.getString(R.string.device_np4apro)
            DeviceProfile.DEVICE_NP3 -> ctx.getString(R.string.device_np3)
            DeviceProfile.DEVICE_NP4B -> ctx.getString(R.string.device_np4b)
            DeviceProfile.DEVICE_NP3ALITE -> ctx.getString(R.string.device_np3alite)
            else -> ctx.getString(R.string.device_unknown)
        }
    }

    // ── Updates ───────────────────────────────────────────────────────────────
    val _configVersion = MutableStateFlow("Unknown")
    val configVersion = _configVersion.asStateFlow()

    val _remoteConfigVersion = MutableStateFlow<String?>(null)
    val remoteConfigVersion = _remoteConfigVersion.asStateFlow()

    sealed class ConfigUpdateStatus {
        object Idle : ConfigUpdateStatus()
        object Updating : ConfigUpdateStatus()
        data class Success(val message: String) : ConfigUpdateStatus()
        data class Error(val message: String) : ConfigUpdateStatus()
    }
    val _configUpdateStatus = MutableStateFlow<ConfigUpdateStatus>(ConfigUpdateStatus.Idle)
    val configUpdateStatus = _configUpdateStatus.asStateFlow()

    fun resetConfigUpdateStatus() { _configUpdateStatus.value = ConfigUpdateStatus.Idle }

    fun refreshPresets() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                refreshPresetsInternal()
                val current = _selectedPreset.value
                val validKeys = _presetInfos.value.map { it.key }
                if (validKeys.isNotEmpty() && !validKeys.contains(current)) {
                    val defaultKey = validKeys.firstOrNull()
                    if (defaultKey != null) {
                        withContext(Dispatchers.Main) {
                            setSelectedPreset(defaultKey)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Presets refresh failed, pulling from remote", e)
                if (_configUpdateStatus.value !is ConfigUpdateStatus.Updating) {
                    withContext(Dispatchers.Main) {
                        updateZonesConfig()
                    }
                }
            }
        }
    }

    fun refreshPresetsInternal() {
        if (selectedDevice.value == DeviceProfile.DEVICE_UNKNOWN || !_glyphsEnabled.value) {
            _configVersion.value = "Disabled"
            _presetInfos.value = emptyList()
            return
        }
        try {
            val json = AudioCaptureService.loadZonesConfigText(ctx)
            if (json != null) {
                try {
                    val root = JSONObject(json)
                    val version = root.optString("version", "Unknown")
                    _configVersion.value = version
                    
                    if (version.contains(".simple")) {
                        Log.d("MainViewModel", "Simple config detected (v$version), clearing preset list")
                        _presetInfos.value = emptyList()
                    } else {
                        val list = AudioCaptureService.loadPresetInfos(ctx, selectedDevice.value)
                        Log.d("MainViewModel", "Loaded ${list.size} presets from zones.config (v$version)")
                        _presetInfos.value = list
                    }
                } catch (e: JSONException) {
                    Log.e("MainViewModel", "Invalid JSON in zones.config", e)
                    _configVersion.value = "Invalid JSON"
                    _presetInfos.value = emptyList()
                }
            } else {
                Log.w("MainViewModel", "zones.config text is null")
                _configVersion.value = "Missing"
                _presetInfos.value = emptyList()
            }
        } catch (e: Exception) {
            Log.e("MainViewModel", "Failed to refresh presets internally", e)
            _presetInfos.value = emptyList()
        }
    }

    fun updateLatencyPresets(newPresets: List<Int>) {
        _latencyPresets.value = newPresets
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit {
                    putString("latency_presets", newPresets.joinToString(","))
                }
        }
    }

    fun persistGamma(gamma: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putFloat("gamma_value", gamma) }
        }
    }

    fun reloadLatencyForCurrentRoute(): Int {
        val key = activeLatencyRouteKey()
        if (key != null) {
            val prefs = ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            val saved = prefs.getInt("latency_$key", 0)
            _latencyMs.value = saved
            return saved
        }
        return 0
    }

    fun activeLatencyRouteKey(): String? {
        return MainActivity.serviceStatic?.getActiveAudioRouteKey()
    }

    init {
        reloadSettingsFromPreferences(initialLoad = true)
    }

    private fun reloadSettingsFromPreferences(initialLoad: Boolean = false) {
        IdleBreathingService.setViewModelActive(true)
        val prefs = ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
        val all = prefs.all

        // Helper to safely get values from the 'all' map
        fun <T> get(key: String, default: T): T {
            val value = all[key] ?: return default
            if (default != null && default::class.java.isInstance(value)) {
                @Suppress("UNCHECKED_CAST")
                return value as T
            }
            if (default is Float && value is Number) {
                @Suppress("UNCHECKED_CAST")
                return value.toFloat() as T
            }
            if (default is Int && value is Number) {
                @Suppress("UNCHECKED_CAST")
                return value.toInt() as T
            }
            if (default is Long && value is Number) {
                @Suppress("UNCHECKED_CAST")
                return value.toLong() as T
            }
            if (default is Double && value is Number) {
                @Suppress("UNCHECKED_CAST")
                return value.toDouble() as T
            }
            @Suppress("UNCHECKED_CAST")
            return (value as? T) ?: default
        }

        // Stats and Basic settings
        _captureSource.value = safeValueOf(
            get("capture_source", ""),
            AudioCaptureService.defaultCaptureSource(ctx)
        )
        _uiAmplitudeSyncEnabled.value = get("ui_amplitude_sync_enabled", true)
        _totalVisualizedTime.value = get("total_visualized_time", 0L)
        _totalIdleTime.value = get("total_idle_time", 0L)
        _totalActiveTime.value = get("total_active_time", 0L)
        _totalGlyphTime.value = get("total_glyph_time", 0L)
        _totalHapticTime.value = get("total_haptic_time", 0L)
        _totalFlashlightTime.value = get("total_flashlight_time", 0L)
        _totalBroadcastingTime.value = get("total_broadcasting_time", 0L)
        _totalOverlayTime.value = get("total_overlay_time", 0L)
        _totalFullscreenTime.value = get("total_fullscreen_time", 0L)
        
        val savedSpoofLocale = get("spoof_locale", null as String?)
        _spoofLocale.value = savedSpoofLocale
        if (savedSpoofLocale != null) {
            val initialLocales = androidx.core.os.LocaleListCompat.forLanguageTags(savedSpoofLocale)
            androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(initialLocales)
        }

        // General settings
        _developerModeEnabled.value = get("developer_mode_v2", false)
        _spoofedDevice.value = get("spoofed_device", DeviceProfile.DEVICE_NP1)

        val spoofFlashlight = all["spoof_flashlight_levels"] as? Int
        _spoofFlashlightLevels.value = spoofFlashlight
        if (spoofFlashlight != null) {
            _flashlightIntensityLevels.value = spoofFlashlight
        }

        _autoDeviceMemorize.value = get("auto_device_memorize", true)
        _m3eEnabled.value = get("m3e_enabled", true)
        _gammaValue.value = get("gamma_value", 2.5f)
        _glyphThreshold.value = get("glyph_threshold", 0.0f)
        _glyphDecaySpeed.value = get("glyph_decay_speed", 0.75f)
        _spectrumGain.value = get("spectrum_gain", 4.0f)
        _sensitivityInternal.value = get("sensitivity_internal", 1.0f).coerceIn(0.5f, 3.0f)
        _sensitivityMic.value = get("sensitivity_mic", 1.0f).coerceIn(0.5f, 6.0f)
        _sensitivityRoot.value = get("sensitivity_root", 1.0f).coerceIn(0.5f, 3.0f)
        _sensitivityVizualizer.value = get("sensitivity_vizualizer", 1.0f).coerceIn(0.5f, 3.0f)
        
        val savedBrightness = get("max_brightness", 4095)
        if (savedBrightness > 0) {
            _maxBrightness.value = savedBrightness.coerceIn(50, 6143)
        } else {
            _maxBrightness.value = get("max_brightness_last", 4095).coerceIn(50, 6143)
        }

        viewModelScope.launch(Dispatchers.IO) {
            val levels = FlashlightEngine.detectTorchIntensityLevels(ctx)
            _flashlightIntensityLevels.value = levels
        }
        
        _fftReadMethod.value = safeValueOf(get("fft_read_method", ""), AudioProcessor.ReadMethod.RMS)
        _microphoneMode.value = safeValueOf(get("microphone_mode", ""), MicrophoneMode.UNPROCESSED)
        _glyphsEnabled.value = get("glyphs_enabled", true)
        _selectedPreset.value = get("selected_preset", "Default")
        val defaultTheme =
            if (DeviceProfile.detectDevice() == DeviceProfile.DEVICE_UNKNOWN) "Material You" else "Default"
        _selectedTheme.value = normalizeThemeName(
            get("selected_theme", defaultTheme),
            defaultTheme
        )
        _selectedFont.value = get("selected_font", "Google Sans Flex")
        _broadcastEnabled.value = get("broadcast_enabled", false)

        // Google Sans Flex Axes
        _googleSansWeight.value = get("gsans_weight", 400f)
        _googleSansWidth.value = get("gsans_width", 100f)
        _googleSansSlant.value = get("gsans_slant", 0f)
        _googleSansRounding.value = get("gsans_rounding", 100f)

        // Haptics settings
        _hapticMotorEnabled.value = get("haptic_motor_enabled", false)
        _hapticMode.value = safeValueOf(get("haptic_mode", ""), HapticMode.BEAT_DETECTION)
        _hapticFreqMin.value = get("haptic_freq_min", 70).toFloat()
        _hapticFreqMax.value = get("haptic_freq_max", 130).toFloat()
        _hapticMultiplier.value = get("haptic_multiplier", 1.0f)
        _hapticAudioGain.value = get("haptic_audio_gain", 1.0f)
        _hapticGamma.value = get("haptic_gamma", 2.0f)
        _hapticBeatSensitivity.value = get("haptic_beat_sensitivity", 1.0f)
        _hapticBeatGamma.value = get("haptic_beat_gamma", 12.0f)

        val defaultHapticEngineMode = if (hasAmplitudeControl) BeatEngineMode.SMOOTH else BeatEngineMode.SHORT_PULSE
        _hapticBeatEngineMode.value = safeValueOf(get("haptic_beat_engine_mode", ""), defaultHapticEngineMode)
        _hapticPulseDurationMs.value = get("haptic_pulse_duration_ms", 40)

        // Flashlight settings
        _flashlightEnabled.value = get("flashlight_enabled", false)
        _flashlightMode.value = safeValueOf(get("flashlight_mode", ""), TorchMode.BEAT_DETECTION)
        _flashlightFreqMin.value = get("flashlight_freq_min", 70).toFloat()
        _flashlightFreqMax.value = get("flashlight_freq_max", 130).toFloat()
        val defaultFlashlightThreshold =
            if (_flashlightIntensityLevels.value <= 1) 0.8f else 0.15f
        _flashlightThreshold.value = get("flashlight_threshold", defaultFlashlightThreshold)
        _flashlightBeatSensitivity.value = get("flashlight_beat_sensitivity", 1.0f)
        _flashlightBeatGamma.value = get("flashlight_beat_gamma", 12.0f)
        _flashlightSpeedMs.value = get("flashlight_speed_ms", 80f)
        _flashlightMaxIntensity.value = get("flashlight_max_intensity", -1)
        
        val defaultFlashlightEngineMode = if (flashlightIntensityLevels.value > 1) BeatEngineMode.SMOOTH else BeatEngineMode.SHORT_PULSE
        _flashlightBeatEngineMode.value = safeValueOf(get("flashlight_beat_engine_mode", ""), defaultFlashlightEngineMode)
        _flashlightPulseDurationMs.value = get("flashlight_pulse_duration_ms", 40)

        // Phone 3a Lite settings
        _phone3aLiteMode.value = safeValueOf(get("phone3alite_mode", ""), TorchMode.BEAT_DETECTION)
        _phone3aLiteFreqMin.value = get("phone3alite_freq_min", 70).toFloat()
        _phone3aLiteFreqMax.value = get("phone3alite_freq_max", 130).toFloat()
        _phone3aLiteThreshold.value = get("phone3alite_threshold", 0.8f)
        _phone3aLiteBeatSensitivity.value = get("phone3alite_beat_sensitivity", 1.0f)
        _phone3aLiteBeatGamma.value = get("phone3alite_beat_gamma", 12.0f)
        _phone3aLiteBeatEngineMode.value = safeValueOf(get("phone3alite_beat_engine_mode", ""), BeatEngineMode.SMOOTH)
        _phone3aLitePulseDurationMs.value = get("phone3alite_pulse_duration_ms", 40)

        // Overlay and other visual settings
        _idleBreathingEnabled.value = get("idle_breathing_enabled", false)
        _idlePattern.value = get("idle_pattern", "pulse")
        prefs.registerOnSharedPreferenceChangeListener(idlePatternPreferenceListener)
        _idleBrightness.value = get("idle_brightness", 0.4f)
        _idleBackgroundBrightness.value = get("idle_background_brightness", 0.02f)
        _idleAnimationSpeed.value = get("idle_animation_speed", 1.0f).coerceIn(0.5f, 2.0f)
        _overlayAppBlacklist.value = if (prefs.contains("overlay_app_blacklist")) {
            prefs.getStringSet("overlay_app_blacklist", emptySet())?.toSet() ?: emptySet()
        } else {
            setOf("com.android.vending", "com.android.settings")
        }
        _overlayEnabled.value = get("overlay_enabled", false)
        _overlayTopEnabled.value = get("overlay_top_enabled", true)
        _overlayBottomEnabled.value = get("overlay_bottom_enabled", false)
        _overlayWidth.value = get("overlay_width", 120)
        _overlayBarCount.value = get("overlay_bar_count", 16)
        _emulateHdrOpacity.value = get("emulate_hdr_opacity", 0f)
        _overlayHeight.value = get("overlay_height", 12)
        _overlayHeightBottom.value = get("overlay_height_bottom", 12)
        _tabletTabWidth.value = get("tablet_tab_width", 400)
        _overlayYOffset.value = get("overlay_y_offset", 2)
        _overlaySensitivity.value = get("overlay_sensitivity", 1.0f)
        _overlaySensitivityBottom.value = get("overlay_sensitivity_bottom", 1.0f)
        _overlayGlowBlurRadius.value = get("overlay_glow_blur_radius", 24f)
        _overlayGlowSmooth.value = get("overlay_glow_smooth", true)
        _overlayColor.value = Color(get("overlay_color", Color.White.toArgb()))
        _overlayOpacity.value = get("overlay_opacity", 1.0f)
        
        _edgeVisualizerEnabled.value = get("edge_visualizer_enabled", false)
        _edgeThickness.value = get("edge_thickness", 12)
        _edgeSensitivity.value = get("edge_sensitivity", 1.0f)
        _edgeGlowBlurRadius.value = get("edge_glow_blur_radius", 24f)
        _edgeGlowSmooth.value = get("edge_glow_smooth", true)
        _edgeBarCountHoriz.value = get("edge_bar_count_horiz", 45)
        _edgeBarCountVert.value = get("edge_bar_count_vert", 45)
        _edgeCornerRadius.value = get("edge_corner_radius", 0f)
        _edgeTopEnabled.value = get("edge_top_enabled", true)
        _edgeBottomEnabled.value = get("edge_bottom_enabled", true)
        _edgeColor.value = Color(get("edge_color", Color.White.toArgb()))
        _edgeOpacity.value = get("edge_opacity", 1.0f)

        _lensVisualizerEnabled.value = get("lens_visualizer_enabled", false)
        _lensVisualizerRadius.value = get("lens_visualizer_radius", 16f)
        _lensVisualizerWidth.value = get("lens_visualizer_width", 0f)
        _lensVisualizerX.value = get("lens_visualizer_x_px", 540f)
        _lensVisualizerY.value = get("lens_visualizer_y_px", 72f)
        _lensVisualizerBarWidth.value = get("lens_visualizer_bar_width", 1f)
        _lensVisualizerMaxHeight.value = get("lens_visualizer_max_height", 5f)
        _lensVisualizerBarCount.value = get("lens_visualizer_bar_count", 35)
        _lensVisualizerSensitivity.value = get("lens_visualizer_sensitivity", 0.32f)
        _lensGlowBlurRadius.value = get("lens_glow_blur_radius", 24f)
        _lensGlowSmooth.value = get("lens_glow_smooth", true)
        _lensColor.value = Color(get("lens_color", Color.White.toArgb()))
        _lensOpacity.value = get("lens_opacity", 1.0f)

        _alternateGlyphVizEnabled.value = get("alternate_glyph_viz_enabled", false)
        _highQualityAnalysis.value = get("high_quality_analysis", false)
        val legacyHqBgNoise = get("hq_background_noise", 1.0f)
        _hqBackgroundNoiseInternal.value = get("hq_background_noise_internal", legacyHqBgNoise).coerceIn(0.5f, 2.0f)
        _hqBackgroundNoiseMic.value = get("hq_background_noise_mic", legacyHqBgNoise).coerceIn(0.5f, 2.0f)
        _hqBackgroundNoiseRoot.value = get("hq_background_noise_root", legacyHqBgNoise).coerceIn(0.5f, 2.0f)
        _hqBackgroundNoiseVizualizer.value = get("hq_background_noise_vizualizer", legacyHqBgNoise).coerceIn(0.5f, 2.0f)
        val legacyHqPunchiness = get("hq_punchiness", 1.0f)
        _hqPunchinessInternal.value = get("hq_punchiness_internal", legacyHqPunchiness).coerceIn(0.5f, 2.0f)
        _hqPunchinessMic.value = get("hq_punchiness_mic", legacyHqPunchiness).coerceIn(0.5f, 2.0f)
        _hqPunchinessRoot.value = get("hq_punchiness_root", legacyHqPunchiness).coerceIn(0.5f, 2.0f)
        _hqPunchinessVizualizer.value = get("hq_punchiness_vizualizer", legacyHqPunchiness).coerceIn(0.5f, 2.0f)
        _onScreenVisualizersEnabled.value = get("on_screen_visualizers_enabled", false)
        _overlayStyle.value = safeValueOf(get("overlay_style", ""), VisualizerStyle.BARS)
        _edgeStyle.value = safeValueOf(get("edge_style", ""), VisualizerStyle.GLOW)
        _lensStyle.value = safeValueOf(get("lens_style", ""), VisualizerStyle.BARS)
        _roundedBarsEnabled.value = get("rounded_bars_enabled", false)

        _visualizerColorType.value = get("visualizer_color_type", "solid")
        val customs = loadCustomGradientsFromPrefs()
        _visualizerGradients.value = VisualizerGradient.DEFAULT_PRESETS + customs
        val legacyGradientId = get("active_gradient_id", "preset_nothing_red")
        _overlayGradientId.value = get("overlay_gradient_id", legacyGradientId)
        _edgeGradientId.value = get("edge_gradient_id", legacyGradientId)
        _lensGradientId.value = get("lens_gradient_id", legacyGradientId)
        _gradientSpinToBeat.value = get("gradient_spin_to_beat", true)
        _gradientSmoothness.value = get("gradient_smoothness", 0.7f)

        _isFirstTime.value = get("first_time_v2", true)
        _discordClicked.value = get("discord_clicked", false)

        val defaultBtn2 = if (hasHapticMotor) "haptics" else "overlay"
        _notificationButton1.value = get("notification_button_1", "glyphs")
        _notificationButton2.value = get("notification_button_2", defaultBtn2)
        _notificationButton3.value = get("notification_button_3", "torch")

        val savedTab = get("selected_tab", Tab.Audio.name)
        _selectedTab.value = safeValueOf(savedTab, Tab.Audio)

        if (initialLoad) {
            // Launch background tasks - deferred slightly to prioritize UI
            viewModelScope.launch {
                delay(1000)
                var lastUpdate = SystemClock.elapsedRealtime()
                var lastSave = lastUpdate
                while (true) {
                    val isStatsVisible = _isShowingStats.value
                    val loopDelay = if (isStatsVisible) 50L else 1000L
                    delay(loopDelay)
                    val now = SystemClock.elapsedRealtime()
                    val delta = now - lastUpdate
                    lastUpdate = now

                    val service = MainActivity.serviceStatic
                    val isCapturing = service?.isVisualizerRunning() ?: _runningState.value
                    val isIdleBreathingActive = IdleBreathingService.isActive()

                    if (_isFullscreenActive.value) {
                        _totalFullscreenTime.value += delta
                        _totalVisualizedTime.value += delta
                    }
                    if (isCapturing) {
                        _totalVisualizedTime.value += delta
                        val isOverlayActive = service?.isOverlayVisualizerActive()
                            ?: (_onScreenVisualizersEnabled.value &&
                                (_overlayEnabled.value || _edgeVisualizerEnabled.value || _lensVisualizerEnabled.value))
                        if (isOverlayActive) {
                            _totalOverlayTime.value += delta
                        }
                        val hasActivity = if (service != null) {
                            service.latestMagnitudes.any { it > 4 }
                        } else {
                            fftState.value.any { it > 0.001f }
                        }
                        if (hasActivity) {
                            _totalActiveTime.value += delta
                            if (_hapticMotorEnabled.value) _totalHapticTime.value += delta
                            if (_flashlightEnabled.value) _totalFlashlightTime.value += delta
                            if (_glyphsEnabled.value && _maxBrightness.value > 0) _totalGlyphTime.value += delta
                            if (_broadcastEnabled.value) _totalBroadcastingTime.value += delta
                        } else {
                            _totalIdleTime.value += delta
                            if (_idleBreathingEnabled.value && _glyphsEnabled.value && _maxBrightness.value > 0) {
                                _totalGlyphTime.value += delta
                            }
                        }
                        if (now - lastSave >= 5000) {
                            lastSave = now
                            saveStatsLocally()
                        }
                    } else if (isIdleBreathingActive) {
                        _totalVisualizedTime.value += delta
                        _totalIdleTime.value += delta
                        _totalGlyphTime.value += delta
                        if (now - lastSave >= 5000) {
                            lastSave = now
                            saveStatsLocally()
                        }
                    }
                }
            }

            viewModelScope.launch {
                delay(1500)
                while (true) {
                    MainActivity.serviceStatic?.let { s ->
                        if ((hasFlashlight || _spoofFlashlightLevels.value != null)
                            && _flashlightEnabled.value
                            && s.isVisualizerRunning()
                        ) {
                            _flashlightIntensityLevels.value = s.flashlightIntensityLevels
                            _flashlightLevel.value = s.flashlightCurrentLevel
                        } else {
                            _flashlightLevel.value = 0
                        }
                    }
                    delay(250)
                }
            }

            // Final initialization calls
            reloadFlashlightSpeedForLevels()
            updateSelectedDevice()
            refreshPresets()
            downloadCustomFont()
            MainActivity.serviceStatic?.setMicrophoneMode(_microphoneMode.value.audioSource)
        }

        audioSettings.reloadFromPreferences()
        visualizerSettings.reloadFromPreferences()
        hapticSettings.reloadFromPreferences()
        flashlightSettings.reloadFromPreferences()
        themeManager.reloadFromPreferences()
        visualizerParamManager.reloadFromPreferences()
        if (!initialLoad) {
            MainActivity.reapplyServiceSettings()
        }
    }

    override fun onCleared() {
        super.onCleared()
        IdleBreathingService.setViewModelActive(false)
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(idlePatternPreferenceListener)
        saveStatsLocally()
    }
}
