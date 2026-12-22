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
import com.better.nothing.music.vizualizer.updater.AppUpdateAndStatsManager
import com.better.nothing.music.vizualizer.updater.SilentUpdateInstaller
import com.better.nothing.music.vizualizer.ui.viewmodel.*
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

class MainViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        var instance: MainViewModel? = null
            private set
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

    val _flashlightIntensityLevels = MutableStateFlow(1)
    val flashlightIntensityLevels = _flashlightIntensityLevels.asStateFlow()

    val _flashlightLevel = MutableStateFlow(0)
    val flashlightLevel = _flashlightLevel.asStateFlow()

    internal val _totalVisualizedTime = MutableStateFlow(0L)
    val totalVisualizedTime = _totalVisualizedTime.asStateFlow()

    internal val _totalIdleTime = MutableStateFlow(0L)
    val totalIdleTime = _totalIdleTime.asStateFlow()

    internal val _totalActiveTime = MutableStateFlow(0L)
    val totalActiveTime = _totalActiveTime.asStateFlow()

    internal val _totalGlyphTime = MutableStateFlow(0L)
    val totalGlyphTime = _totalGlyphTime.asStateFlow()

    internal val _totalHapticTime = MutableStateFlow(0L)
    val totalHapticTime = _totalHapticTime.asStateFlow()

    internal val _totalFlashlightTime = MutableStateFlow(0L)
    val totalFlashlightTime = _totalFlashlightTime.asStateFlow()

    internal val _totalBroadcastingTime = MutableStateFlow(0L)
    val totalBroadcastingTime = _totalBroadcastingTime.asStateFlow()

    internal val _totalOverlayTime = MutableStateFlow(0L)
    val totalOverlayTime = _totalOverlayTime.asStateFlow()

    internal val _appUpdateStatus = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)
    val appUpdateStatus = _appUpdateStatus.asStateFlow()

    init {
        checkAppUpdate()
    }

    internal val _licenseStatus = MutableStateFlow<LicenseStatus>(LicenseStatus.Loading)
    val licenseStatus = _licenseStatus.asStateFlow()

    internal val _isShowingAbout = MutableStateFlow(false)
    val isShowingAbout = _isShowingAbout.asStateFlow()

    internal val _isShowingLicense = MutableStateFlow(false)
    val isShowingLicense = _isShowingLicense.asStateFlow()
    fun showLicense() { 
        _isShowingLicense.value = true 
        if (_licenseStatus.value is LicenseStatus.Loading || _licenseStatus.value is LicenseStatus.Error) {
            fetchLicense()
        }
    }
    fun hideLicense() { _isShowingLicense.value = false }

    internal val _isFirstTime = MutableStateFlow(false)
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

    internal val _discordClicked = MutableStateFlow(false)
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


    internal val _m3eEnabled = MutableStateFlow(true)
    val m3eEnabled = _m3eEnabled.asStateFlow()
    fun setM3EEnabled(enabled: Boolean) {
        _m3eEnabled.value = enabled
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("m3e_enabled", enabled) }
        }
    }

    internal val _uiAmplitudeSyncEnabled = MutableStateFlow(true)
    val uiAmplitudeSyncEnabled = _uiAmplitudeSyncEnabled.asStateFlow()
    fun setUiAmplitudeSyncEnabled(enabled: Boolean) {
        _uiAmplitudeSyncEnabled.value = enabled
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("ui_amplitude_sync_enabled", enabled) }
        }
    }

    internal val _broadcastEnabled = MutableStateFlow(false)
    val broadcastEnabled = _broadcastEnabled.asStateFlow()

    internal val _connectedClients = MutableStateFlow<Map<InetAddress, Int?>>(emptyMap())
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

    internal val _discoveredHosts = MutableStateFlow<List<UdpNetworkSync.HostInfo>>(emptyList())
    val discoveredHosts = _discoveredHosts.asStateFlow()

    internal val _isDiscovering = MutableStateFlow(false)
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

    internal val _selectedHost = MutableStateFlow<UdpNetworkSync.HostInfo?>(null)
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

    internal val _onScreenVisualizersEnabled = MutableStateFlow(false)
    val onScreenVisualizersEnabled = _onScreenVisualizersEnabled.asStateFlow()

    internal val _overlayStyle = MutableStateFlow(VisualizerStyle.BARS)
    val overlayStyle = _overlayStyle.asStateFlow()

    internal val _edgeStyle = MutableStateFlow(VisualizerStyle.GLOW)
    val edgeStyle = _edgeStyle.asStateFlow()

    internal val _lensStyle = MutableStateFlow(VisualizerStyle.BARS)
    val lensStyle = _lensStyle.asStateFlow()

    internal val _roundedBarsEnabled = MutableStateFlow(false)
    val roundedBarsEnabled = _roundedBarsEnabled.asStateFlow()

    internal val _overlayWidth = MutableStateFlow(120)
    val overlayWidth = _overlayWidth.asStateFlow()

    internal val _overlayBarCount = MutableStateFlow(16)
    val overlayBarCount = _overlayBarCount.asStateFlow()

    internal val _emulateHdrOpacity = MutableStateFlow(0f)
    val emulateHdrOpacity = _emulateHdrOpacity.asStateFlow()

    internal val _overlayTopEnabled = MutableStateFlow(true)
    val overlayTopEnabled = _overlayTopEnabled.asStateFlow()

    internal val _overlayBottomEnabled = MutableStateFlow(false)
    val overlayBottomEnabled = _overlayBottomEnabled.asStateFlow()

    internal val _overlayHeight = MutableStateFlow(12)
    val overlayHeight = _overlayHeight.asStateFlow()

    internal val _overlayHeightBottom = MutableStateFlow(12)
    val overlayHeightBottom = _overlayHeightBottom.asStateFlow()

    internal val _tabletTabWidth = MutableStateFlow(400)
    val tabletTabWidth = _tabletTabWidth.asStateFlow()

    internal val _overlayYOffset = MutableStateFlow(2)
    val overlayYOffset = _overlayYOffset.asStateFlow()

    internal val _overlaySensitivity = MutableStateFlow(1.0f)
    val overlaySensitivity = _overlaySensitivity.asStateFlow()

    internal val _overlaySensitivityBottom = MutableStateFlow(1.0f)
    val overlaySensitivityBottom = _overlaySensitivityBottom.asStateFlow()

    internal val _overlayGlowBlurRadius = MutableStateFlow(24f)
    val overlayGlowBlurRadius = _overlayGlowBlurRadius.asStateFlow()

    internal val _overlayGlowSmooth = MutableStateFlow(true)
    val overlayGlowSmooth = _overlayGlowSmooth.asStateFlow()

    internal val _overlayColor = MutableStateFlow(Color.White)
    val overlayColor = _overlayColor.asStateFlow()

    internal val _overlayOpacity = MutableStateFlow(1.0f)
    val overlayOpacity = _overlayOpacity.asStateFlow()

    internal val _edgeVisualizerEnabled = MutableStateFlow(false)
    val edgeVisualizerEnabled = _edgeVisualizerEnabled.asStateFlow()

    internal val _edgeThickness = MutableStateFlow(12)
    val edgeThickness = _edgeThickness.asStateFlow()

    internal val _edgeSensitivity = MutableStateFlow(1.0f)
    val edgeSensitivity = _edgeSensitivity.asStateFlow()

    internal val _edgeBarCountHoriz = MutableStateFlow(45)
    val edgeBarCountHoriz = _edgeBarCountHoriz.asStateFlow()

    internal val _edgeBarCountVert = MutableStateFlow(45)
    val edgeBarCountVert = _edgeBarCountVert.asStateFlow()

    internal val _edgeCornerRadius = MutableStateFlow(0f)
    val edgeCornerRadius = _edgeCornerRadius.asStateFlow()

    internal val _edgeTopEnabled = MutableStateFlow(true)
    val edgeTopEnabled = _edgeTopEnabled.asStateFlow()

    internal val _edgeBottomEnabled = MutableStateFlow(true)
    val edgeBottomEnabled = _edgeBottomEnabled.asStateFlow()

    internal val _edgeGlowBlurRadius = MutableStateFlow(24f)
    val edgeGlowBlurRadius = _edgeGlowBlurRadius.asStateFlow()

    internal val _edgeGlowSmooth = MutableStateFlow(true)
    val edgeGlowSmooth = _edgeGlowSmooth.asStateFlow()

    internal val _edgeColor = MutableStateFlow(Color.White)
    val edgeColor = _edgeColor.asStateFlow()

    internal val _edgeOpacity = MutableStateFlow(1.0f)
    val edgeOpacity = _edgeOpacity.asStateFlow()

    internal val _lensVisualizerEnabled = MutableStateFlow(false)
    val lensVisualizerEnabled = _lensVisualizerEnabled.asStateFlow()

    internal val _lensVisualizerRadius = MutableStateFlow(16f)
    val lensVisualizerRadius = _lensVisualizerRadius.asStateFlow()

    internal val _lensVisualizerWidth = MutableStateFlow(0f)
    val lensVisualizerWidth = _lensVisualizerWidth.asStateFlow()

    internal val _lensVisualizerX = MutableStateFlow(540f)
    val lensVisualizerX = _lensVisualizerX.asStateFlow()

    internal val _lensVisualizerY = MutableStateFlow(72f)
    val lensVisualizerY = _lensVisualizerY.asStateFlow()

    internal val _lensVisualizerBarWidth = MutableStateFlow(1f)
    val lensVisualizerBarWidth = _lensVisualizerBarWidth.asStateFlow()

    internal val _lensVisualizerMaxHeight = MutableStateFlow(5f)
    val lensVisualizerMaxHeight = _lensVisualizerMaxHeight.asStateFlow()

    internal val _lensVisualizerBarCount = MutableStateFlow(35)
    val lensVisualizerBarCount = _lensVisualizerBarCount.asStateFlow()

    internal val _lensVisualizerSensitivity = MutableStateFlow(1.0f)
    val lensVisualizerSensitivity = _lensVisualizerSensitivity.asStateFlow()

    internal val _lensGlowBlurRadius = MutableStateFlow(24f)
    val lensGlowBlurRadius = _lensGlowBlurRadius.asStateFlow()

    internal val _lensGlowSmooth = MutableStateFlow(true)
    val lensGlowSmooth = _lensGlowSmooth.asStateFlow()

    internal val _lensColor = MutableStateFlow(Color.White)
    val lensColor = _lensColor.asStateFlow()

    internal val _lensOpacity = MutableStateFlow(1.0f)
    val lensOpacity = _lensOpacity.asStateFlow()

    // ── Visualizer Gradient Glow Mode Properties ───────────────────────────
    internal val _visualizerColorType = MutableStateFlow("solid") // "solid" or "gradient"
    val visualizerColorType = _visualizerColorType.asStateFlow()

    internal val _visualizerGradients = MutableStateFlow<List<VisualizerGradient>>(VisualizerGradient.DEFAULT_PRESETS)
    val visualizerGradients = _visualizerGradients.asStateFlow()

    internal val _activeGradientId = MutableStateFlow("preset_nothing_red")
    val activeGradientId = _activeGradientId.asStateFlow()

    internal val _gradientSpinToBeat = MutableStateFlow(true)
    val gradientSpinToBeat = _gradientSpinToBeat.asStateFlow()

    internal val _gradientSmoothness = MutableStateFlow(0.7f)
    val gradientSmoothness = _gradientSmoothness.asStateFlow()

    private val _selectedTheme = MutableStateFlow("Default")
    val selectedTheme = _selectedTheme.asStateFlow()
    fun setSelectedTheme(theme: String) {
        _selectedTheme.value = theme
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putString("selected_theme", theme) }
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
            SilentUpdateInstaller.install(ctx, file)
        } catch (e: Exception) {
            Log.e("MainViewModel", "Installation failed", e)
            Toast.makeText(ctx, ctx.getString(R.string.installation_failed, e.message), Toast.LENGTH_SHORT).show()
        }
    }

    internal val _isShowingStats = MutableStateFlow(false)
    val isShowingStats = _isShowingStats.asStateFlow()
    fun showStats() { _isShowingStats.value = true }
    fun hideStats() { _isShowingStats.value = false }

    internal val _isShowingAppBlacklist = MutableStateFlow(false)
    val isShowingAppBlacklist = _isShowingAppBlacklist.asStateFlow()
    fun showAppBlacklist() { _isShowingAppBlacklist.value = true }
    fun hideAppBlacklist() { _isShowingAppBlacklist.value = false }

    internal val _isShowingOverlayDisclaimer = MutableStateFlow(false)
    val isShowingOverlayDisclaimer = _isShowingOverlayDisclaimer.asStateFlow()
    fun dismissOverlayDisclaimer() {
        _isShowingOverlayDisclaimer.value = false
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("overlay_disclaimer_shown", true) }
        }
    }

    internal val _isShowingFlashlightDisclaimer = MutableStateFlow(false)
    val isShowingFlashlightDisclaimer = _isShowingFlashlightDisclaimer.asStateFlow()
    fun dismissFlashlightDisclaimer() {
        _isShowingFlashlightDisclaimer.value = false
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("flashlight_disclaimer_shown", true) }
        }
    }

    internal val _isShowingHostPicker = MutableStateFlow(false)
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

    internal val _overlayEnabled = MutableStateFlow(false)
    val overlayEnabled = _overlayEnabled.asStateFlow()

    internal val _overlayAppBlacklist = MutableStateFlow<Set<String>>(emptySet())
    val overlayAppBlacklist = _overlayAppBlacklist.asStateFlow()

    internal val _idleBreathingEnabled = MutableStateFlow(false)
    val idleBreathingEnabled = _idleBreathingEnabled.asStateFlow()

    internal val _idlePattern = MutableStateFlow("pulse")
    val idlePattern = _idlePattern.asStateFlow()
    internal val idlePatternPreferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { preferences, key ->
            if (key == "idle_pattern") {
                preferences.getString(key, null)?.let { pattern ->
                    _idlePattern.value = pattern
                    MainActivity.serviceStatic?.setIdlePattern(pattern)
                }
            }
        }

    internal val _idleBrightness = MutableStateFlow(0.4f)
    val idleBrightness = _idleBrightness.asStateFlow()

    internal val _idleBackgroundBrightness = MutableStateFlow(0.02f)
    val idleBackgroundBrightness = _idleBackgroundBrightness.asStateFlow()

    internal val _idleAnimationSpeed = MutableStateFlow(1.0f)
    val idleAnimationSpeed = _idleAnimationSpeed.asStateFlow()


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
            }
            q7(json.toString())
        } catch (e: Exception) {
            null
        }
    }

    fun importStatsFromBase64(base64: String): Boolean {
        return try {
            val jsonString = w2(base64)
            val json = JSONObject(jsonString)
            
            _totalVisualizedTime.value = json.optLong("total_visualized_time", 0L)
            _totalIdleTime.value = json.optLong("total_idle_time", 0L)
            _totalActiveTime.value = json.optLong("total_active_time", 0L)
            _totalGlyphTime.value = json.optLong("total_glyph_time", 0L)
            _totalHapticTime.value = json.optLong("total_haptic_time", 0L)
            _totalFlashlightTime.value = json.optLong("total_flashlight_time", 0L)
            _totalBroadcastingTime.value = json.optLong("total_broadcasting_time", 0L)
            _totalOverlayTime.value = json.optLong("total_overlay_time", 0L)
            
            saveStatsLocally()
            true
        } catch (e: Exception) {
            false
        }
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
    internal val _expandIdleBreathingSettings = MutableStateFlow(false)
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
    internal val _gammaValue = MutableStateFlow(2.5f)
    val gammaValue = _gammaValue.asStateFlow()

    internal val _glyphThreshold = MutableStateFlow(0.0f)
    val glyphThreshold = _glyphThreshold.asStateFlow()

    internal val _glyphDecaySpeed = MutableStateFlow(0.75f)
    val glyphDecaySpeed = _glyphDecaySpeed.asStateFlow()

    internal val _spectrumGain = MutableStateFlow(4.0f)
    val spectrumGain = _spectrumGain.asStateFlow()

    internal val _sensitivityInternal = MutableStateFlow(1.0f)
    val sensitivityInternal = _sensitivityInternal.asStateFlow()

    internal val _sensitivityMic = MutableStateFlow(1.0f)
    val sensitivityMic = _sensitivityMic.asStateFlow()

    internal val _sensitivityRoot = MutableStateFlow(1.0f)
    val sensitivityRoot = _sensitivityRoot.asStateFlow()

    internal val _sensitivityVizualizer = MutableStateFlow(1.0f)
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

    internal val _fftReadMethod = MutableStateFlow(AudioProcessor.ReadMethod.RMS)
    val fftReadMethod = _fftReadMethod.asStateFlow()

    internal val _microphoneMode = MutableStateFlow(MicrophoneMode.UNPROCESSED)
    val microphoneMode = _microphoneMode.asStateFlow()

    internal val _maxBrightness = MutableStateFlow(10000)
    val maxBrightness = _maxBrightness.asStateFlow()

    internal val _glyphsEnabled = MutableStateFlow(true)
    val glyphsEnabled = _glyphsEnabled.asStateFlow()

    internal fun checkAnyOutputSelected() {
        val hasAnyOutput = _glyphsEnabled.value || _hapticMotorEnabled.value || _flashlightEnabled.value || 
                          _broadcastEnabled.value || _overlayEnabled.value || _edgeVisualizerEnabled.value || 
                          _lensVisualizerEnabled.value
        if (!hasAnyOutput) {
            android.widget.Toast.makeText(ctx, ctx.getString(R.string.toast_no_output), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    internal val _alternateGlyphVizEnabled = MutableStateFlow(false)
    val alternateGlyphVizEnabled = _alternateGlyphVizEnabled.asStateFlow()

    internal val _highQualityAnalysis = MutableStateFlow(false)
    val highQualityAnalysis = _highQualityAnalysis.asStateFlow()

    internal val _hqBackgroundNoiseInternal = MutableStateFlow(1.0f)
    val hqBackgroundNoiseInternal = _hqBackgroundNoiseInternal.asStateFlow()

    internal val _hqBackgroundNoiseMic = MutableStateFlow(1.0f)
    val hqBackgroundNoiseMic = _hqBackgroundNoiseMic.asStateFlow()

    internal val _hqBackgroundNoiseRoot = MutableStateFlow(1.0f)
    val hqBackgroundNoiseRoot = _hqBackgroundNoiseRoot.asStateFlow()

    internal val _hqBackgroundNoiseVizualizer = MutableStateFlow(1.0f)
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

    internal val _hqPunchinessInternal = MutableStateFlow(1.0f)
    val hqPunchinessInternal = _hqPunchinessInternal.asStateFlow()

    internal val _hqPunchinessMic = MutableStateFlow(1.0f)
    val hqPunchinessMic = _hqPunchinessMic.asStateFlow()

    internal val _hqPunchinessRoot = MutableStateFlow(1.0f)
    val hqPunchinessRoot = _hqPunchinessRoot.asStateFlow()

    internal val _hqPunchinessVizualizer = MutableStateFlow(1.0f)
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

    val _runningState = MutableStateFlow(false)
    val runningState = _runningState.asStateFlow()
    internal val _visualizerStartCount = MutableStateFlow(0)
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

    internal val _flashlightBeatGamma = MutableStateFlow(12.0f)
    val flashlightBeatGamma = _flashlightBeatGamma.asStateFlow()

    val _flashlightBeatEngineMode = MutableStateFlow(BeatEngineMode.SMOOTH)
    val flashlightBeatEngineMode = _flashlightBeatEngineMode.asStateFlow()

    val _flashlightPulseDurationMs = MutableStateFlow(40)
    val flashlightPulseDurationMs = _flashlightPulseDurationMs.asStateFlow()

    val _flashlightMaxIntensity = MutableStateFlow(-1)
    val flashlightMaxIntensity = _flashlightMaxIntensity.asStateFlow()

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

    internal val _phone3aLiteBeatGamma = MutableStateFlow(12.0f)
    val phone3aLiteBeatGamma = _phone3aLiteBeatGamma.asStateFlow()

    val _phone3aLiteBeatEngineMode = MutableStateFlow(BeatEngineMode.SMOOTH)
    val phone3aLiteBeatEngineMode = _phone3aLiteBeatEngineMode.asStateFlow()

    val _phone3aLitePulseDurationMs = MutableStateFlow(40)
    val phone3aLitePulseDurationMs = _phone3aLitePulseDurationMs.asStateFlow()

    // ── Notification Button Settings ──────────────────────────────────────────
    internal val _notificationButton1 = MutableStateFlow("glyphs")
    val notificationButton1 = _notificationButton1.asStateFlow()

    internal val _notificationButton2 = MutableStateFlow("haptics")
    val notificationButton2 = _notificationButton2.asStateFlow()

    internal val _notificationButton3 = MutableStateFlow("torch")
    val notificationButton3 = _notificationButton3.asStateFlow()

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
        _selectedTheme.value = get(
            "selected_theme",
            if (DeviceProfile.detectDevice() == DeviceProfile.DEVICE_UNKNOWN) "Material You" else "Default"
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
        _activeGradientId.value = get("active_gradient_id", "preset_nothing_red")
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

    override fun onCleared() {
        super.onCleared()
        IdleBreathingService.setViewModelActive(false)
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(idlePatternPreferenceListener)
        saveStatsLocally()
    }
}
