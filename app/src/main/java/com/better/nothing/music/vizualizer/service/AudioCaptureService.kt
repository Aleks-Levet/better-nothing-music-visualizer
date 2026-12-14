package com.better.nothing.music.vizualizer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.ui.AudioRoute
import com.better.nothing.music.vizualizer.ui.MainActivity
import com.better.nothing.music.vizualizer.ui.VisualizerStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.InetAddress

class AudioCaptureService : Service() {

    enum class CaptureSource {
        INTERNAL,
        MIC,
        VIZUALIZER,
        NETWORK,
        ROOT
    }

    class PresetInfo(
        @JvmField val key: String,
        @JvmField val name: String,
        @JvmField val description: String
    )

    private val mBinder = LocalBinder()
    var latestUiPeak = 0.0f

    inner class LocalBinder : Binder() {
        fun getService(): AudioCaptureService = this@AudioCaptureService
    }

    override fun onBind(intent: Intent?): IBinder = mBinder

    override fun onCreate() {
        super.onCreate()
        sInstance = this
        sIsRunning = true
        sIsRunningFlow.value = true
        startAsForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (ACTION_STOP == action) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        sIsRunning = false
        sIsRunningFlow.value = false
        sInstance = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        requestTileRefresh(applicationContext)
        super.onDestroy()
    }

    private fun startAsForeground() {
        val notificationManager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.app_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.audio_capture_service_desc)
            }
            notificationManager?.createNotificationChannel(channel)
        }

        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.visualizer_is_running))
            .setSmallIcon(R.drawable.ic_qs_tile)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    fun setAppInForeground(inForeground: Boolean) {}
    fun setSourceHqBackgroundNoise(source: CaptureSource, noise: Float) {}
    fun setSourceHqPunchiness(source: CaptureSource, punchiness: Float) {}
    fun setSourceSensitivity(source: CaptureSource, sensitivity: Float) {}
    fun startCapture(resultCode: Int, data: Intent) {}
    fun connectUdp(ip: String, port: Int) {}
    fun discoverHosts(callback: (Any) -> Unit) {}
    fun reloadConfig() {}
    fun setIdlePattern(pattern: String) {}
    fun setCaptureSource(source: CaptureSource) {}
    fun setFlashlightSpoofLevels(levels: Int?) {}
    fun setMaxBrightness(brightness: Int) {}
    fun setDevice(device: Int) {}
    fun setLatencyMs(latency: Int) {}
    fun setSelectedPreset(preset: String) {}
    fun setMicrophoneMode(mode: Int) {}
    fun setFlashlightEnabled(enabled: Boolean) {}
    fun setFlashlightMode(mode: Any) {}
    fun setPhone3aLiteMode(mode: Any) {}
    fun setPhone3aLiteFreqRange(min: Float, max: Float) {}
    fun setPhone3aLiteThreshold(threshold: Float) {}
    fun setPhone3aLiteBeatSensitivity(sensitivity: Float) {}
    fun setPhone3aLiteBeatGamma(gamma: Float) {}
    fun setPhone3aLiteBeatEngineMode(mode: Any) {}
    fun setPhone3aLitePulseDurationMs(ms: Int) {}
    fun setFlashlightFreqRange(min: Float, max: Float) {}
    fun setFlashlightThreshold(threshold: Float) {}
    fun setFlashlightSpeedMs(speed: Float) {}
    fun setFlashlightBeatSensitivity(sensitivity: Float) {}
    fun setFlashlightBeatGamma(gamma: Float) {}
    fun setFlashlightBeatEngineMode(mode: Any) {}
    fun setFlashlightPulseDurationMs(ms: Int) {}
    fun setFlashlightMaxIntensity(intensity: Int) {}
    fun setGlyphThreshold(threshold: Float) {}
    fun setGlyphDecaySpeed(speed: Float) {}
    fun setAlternateGlyphVizEnabled(enabled: Boolean) {}
    fun setIdleBreathingEnabled(enabled: Boolean) {}
    fun setIdleBrightness(brightness: Float) {}
    fun setIdleBackgroundBrightness(brightness: Float) {}
    fun setIdleAnimationSpeed(speed: Float) {}
    fun setHapticMotorEnabled(enabled: Boolean) {}
    fun setHapticMode(mode: Any) {}
    fun setHapticFreqRange(min: Float, max: Float) {}
    fun setHapticMultiplier(multiplier: Float) {}
    fun setHapticAudioGain(gain: Float) {}
    fun setHapticGamma(gamma: Float) {}
    fun setHapticBeatSensitivity(sensitivity: Float) {}
    fun setHapticBeatGamma(gamma: Float) {}
    fun setHapticBeatEngineMode(mode: Any) {}
    fun setHapticPulseDurationMs(ms: Int) {}
    fun setBroadcastEnabled(enabled: Boolean) {}
    private var activeAudioRouteName: String = "Default"
    private var activeAudioRouteKey: String = "default"

    fun getActiveAudioRouteName(): String = activeAudioRouteName
    fun getActiveAudioRouteKey(): String = activeAudioRouteKey
    fun setAudioRoute(route: AudioRoute) {
        activeAudioRouteName = route.displayName
        activeAudioRouteKey = route.storageKey
    }
    fun setAudioRoute(route: String) {
        activeAudioRouteName = route
        activeAudioRouteKey = route
    }
    fun setHighQualityAnalysis(enabled: Boolean) {}

    fun setOverlayStyle(style: VisualizerStyle) {}
    fun setEdgeStyle(style: VisualizerStyle) {}
    fun setLensStyle(style: VisualizerStyle) {}
    fun setRoundedBarsEnabled(enabled: Boolean) {}
    fun setOverlayEnabled(enabled: Boolean) {}
    fun setEdgeVisualizerEnabled(enabled: Boolean) {}
    fun setLensVisualizerEnabled(enabled: Boolean) {}
    fun setOverlayWidth(width: Int) {}
    fun setOverlayBarCount(count: Int) {}
    fun setEmulateHdrOpacity(opacity: Float) {}
    fun setOverlayTopEnabled(enabled: Boolean) {}
    fun setOverlayBottomEnabled(enabled: Boolean) {}
    fun setOverlayHeight(height: Int) {}
    fun setOverlayHeightBottom(height: Int) {}
    fun setOverlayYOffset(offset: Int) {}
    fun setOverlaySensitivity(sensitivity: Float) {}
    fun setOverlaySensitivityBottom(sensitivity: Float) {}
    fun setOverlayGlowBlurRadius(radius: Float) {}
    fun setOverlayGlowSmooth(smooth: Boolean) {}
    fun setOverlayColor(color: Int) {}
    fun setOverlayOpacity(opacity: Float) {}
    fun setEdgeThickness(thickness: Int) {}
    fun setEdgeSensitivity(sensitivity: Float) {}
    fun setEdgeCornerRadius(radius: Float) {}
    fun setEdgeTopEnabled(enabled: Boolean) {}
    fun setEdgeBottomEnabled(enabled: Boolean) {}
    fun setEdgeGlowBlurRadius(radius: Float) {}
    fun setEdgeGlowSmooth(smooth: Boolean) {}
    fun setEdgeColor(color: Int) {}
    fun setEdgeOpacity(opacity: Float) {}
    fun setEdgeBarCounts(horiz: Int, vert: Int) {}
    fun setLensVisualizerRadius(radius: Float) {}
    fun setLensVisualizerWidth(width: Float) {}
    fun setLensVisualizerX(x: Float) {}
    fun setLensVisualizerY(y: Float) {}
    fun setLensVisualizerBarWidth(width: Float) {}
    fun setLensVisualizerMaxHeight(height: Float) {}
    fun setLensVisualizerBarCount(count: Int) {}
    fun setLensVisualizerSensitivity(sensitivity: Float) {}
    fun setLensGlowBlurRadius(radius: Float) {}
    fun setLensGlowSmooth(smooth: Boolean) {}
    fun setLensColor(color: Int) {}
    fun setLensOpacity(opacity: Float) {}
    fun setVisualizerColorType(type: String) {}
    fun setActiveGradientColors(colors: IntArray) {}
    fun setGradientSpinToBeat(spin: Boolean) {}
    fun setGradientSmoothness(smoothness: Float) {}
    fun setGamma(gamma: Float) {}
    fun setSpectrumGain(gain: Float) {}
    fun setOverlayAppBlacklist(blacklist: Set<String>) {}

    companion object {
        private const val TAG = "AudioCaptureService"
        private const val CHANNEL_ID = "glyph_viz_channel"
        private const val NOTIF_ID = 1

        const val ACTION_START = "com.better.nothing.music.vizualizer.action.START"
        const val ACTION_STOP = "com.better.nothing.music.vizualizer.action.STOP"
        const val ACTION_TOGGLE_HAPTICS = "com.better.nothing.music.vizualizer.action.TOGGLE_HAPTICS"
        const val ACTION_TOGGLE_TORCH = "com.better.nothing.music.vizualizer.action.TOGGLE_TORCH"
        const val ACTION_TOGGLE_GLYPHS = "com.better.nothing.music.vizualizer.action.TOGGLE_GLYPHS"
        const val ACTION_TOGGLE_BROADCAST = "com.better.nothing.music.vizualizer.action.TOGGLE_BROADCAST"
        const val ACTION_TOGGLE_OVERLAY = "com.better.nothing.music.vizualizer.action.TOGGLE_OVERLAY"
        const val ACTION_TOGGLE_EDGE = "com.better.nothing.music.vizualizer.action.TOGGLE_EDGE"
        const val ACTION_TOGGLE_LENS = "com.better.nothing.music.vizualizer.action.TOGGLE_LENS"
        const val ACTION_SET_SOURCE = "com.better.nothing.music.vizualizer.action.SET_SOURCE"
        const val ACTION_REFRESH_SETTINGS = "com.better.nothing.music.vizualizer.action.REFRESH_SETTINGS"
        const val ACTION_SET_PRESET = "com.better.nothing.music.vizualizer.action.SET_PRESET"
        const val ACTION_CONNECT_UDP = "com.better.nothing.music.vizualizer.action.CONNECT_UDP"

        const val EXTRA_SOURCE = "extra_source"
        const val EXTRA_PRESET_KEY = "preset_key"
        const val EXTRA_ENABLED = "enabled"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "data"
        const val EXTRA_START_SOURCE = "start_source"
        const val EXTRA_IP = "extra_ip"
        const val EXTRA_PORT = "extra_port"

        @Volatile
        private var sIsRunning = false
        private val sIsRunningFlow = MutableStateFlow(false)

        private val sHapticEnabledFlow = MutableStateFlow(true)
        private val sFlashlightEnabledFlow = MutableStateFlow(false)
        private val sGlyphsEnabledFlow = MutableStateFlow(true)
        private val sBroadcastEnabledFlow = MutableStateFlow(false)
        private val sOverlayEnabledFlow = MutableStateFlow(false)
        private val sEdgeEnabledFlow = MutableStateFlow(false)
        private val sLensEnabledFlow = MutableStateFlow(false)

        private val sHapticMotorIntensityFlow = MutableStateFlow(1.0f)
        private val sFlashlightMotorIntensityFlow = MutableStateFlow(1.0f)
        private val sPhone3aLiteMotorIntensityFlow = MutableStateFlow(1.0f)
        private val sHapticRawPeakFlow = MutableStateFlow(0.0f)
        private val sFlashlightRawPeakFlow = MutableStateFlow(0.0f)
        private val sHapticBeatFlow = MutableStateFlow(false)
        private val sFlashlightBeatFlow = MutableStateFlow(false)

        @Volatile
        var sInstance: AudioCaptureService? = null

        @JvmStatic
        fun isRunning(): Boolean = sIsRunning

        @JvmStatic
        fun isVisualizerRunning(context: Context): Boolean = sIsRunning

        @JvmStatic
        fun stopVisualizer(context: Context) {
            context.startService(createStopIntent(context))
        }

        @JvmStatic
        fun hasHapticMotor(context: Context): Boolean = true

        @JvmStatic
        fun hasFlashlight(context: Context): Boolean = true

        @JvmStatic
        fun isRunningFlow(): StateFlow<Boolean> = sIsRunningFlow.asStateFlow()

        @JvmStatic
        fun hapticEnabledFlow(): StateFlow<Boolean> = sHapticEnabledFlow.asStateFlow()

        @JvmStatic
        fun flashlightEnabledFlow(): StateFlow<Boolean> = sFlashlightEnabledFlow.asStateFlow()

        @JvmStatic
        fun glyphsEnabledFlow(): StateFlow<Boolean> = sGlyphsEnabledFlow.asStateFlow()

        @JvmStatic
        fun broadcastEnabledFlow(): StateFlow<Boolean> = sBroadcastEnabledFlow.asStateFlow()

        @JvmStatic
        fun overlayEnabledFlow(): StateFlow<Boolean> = sOverlayEnabledFlow.asStateFlow()

        @JvmStatic
        fun edgeEnabledFlow(): StateFlow<Boolean> = sEdgeEnabledFlow.asStateFlow()

        @JvmStatic
        fun lensEnabledFlow(): StateFlow<Boolean> = sLensEnabledFlow.asStateFlow()

        @JvmStatic
        fun hapticMotorIntensityFlow(): StateFlow<Float> = sHapticMotorIntensityFlow.asStateFlow()

        @JvmStatic
        fun flashlightMotorIntensityFlow(): StateFlow<Float> = sFlashlightMotorIntensityFlow.asStateFlow()

        @JvmStatic
        fun phone3aLiteMotorIntensityFlow(): StateFlow<Float> = sPhone3aLiteMotorIntensityFlow.asStateFlow()

        @JvmStatic
        fun hapticRawPeakFlow(): StateFlow<Float> = sHapticRawPeakFlow.asStateFlow()

        @JvmStatic
        fun flashlightRawPeakFlow(): StateFlow<Float> = sFlashlightRawPeakFlow.asStateFlow()

        @JvmStatic
        fun hapticBeatFlow(): StateFlow<Boolean> = sHapticBeatFlow.asStateFlow()

        @JvmStatic
        fun flashlightBeatFlow(): StateFlow<Boolean> = sFlashlightBeatFlow.asStateFlow()

        @JvmStatic
        fun getConnectedClientsFlow(): StateFlow<Map<InetAddress, Int>> {
            return MutableStateFlow<Map<InetAddress, Int>>(emptyMap()).asStateFlow()
        }

        @JvmStatic
        fun createStopIntent(context: Context): Intent {
            return Intent(context, AudioCaptureService::class.java).setAction(ACTION_STOP)
        }

        @JvmStatic
        fun requestTileRefresh(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                try {
                    TileService.requestListeningState(
                        context,
                        ComponentName(context, VisualizerTileService::class.java)
                    )
                } catch (_: Exception) {}
            }
        }

        @JvmStatic
        fun hasPrivilegedCapturePermission(context: Context): Boolean = false

        @JvmStatic
        fun hasUsageStatsPermission(context: Context): Boolean = true

        @JvmStatic
        fun defaultCaptureSource(context: Context): CaptureSource = CaptureSource.INTERNAL

        @JvmStatic
        fun loadZonesConfigVersion(context: Context): Int = 1

        @JvmStatic
        fun loadZonesConfigText(context: Context): String = "{}"

        @JvmStatic
        fun loadPresetInfos(context: Context, device: Int): List<PresetInfo> {
            return listOf(PresetInfo("np1", "Default Preset", "Default preset"))
        }

        @JvmStatic
        fun getActiveAudioRouteName(context: Context): String = "Default"
    }
}
