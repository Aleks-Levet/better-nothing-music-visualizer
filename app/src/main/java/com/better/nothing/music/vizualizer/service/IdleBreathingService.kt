package com.better.nothing.music.vizualizer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.service.quicksettings.TileService
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.logic.IdleBreathingRenderer
import com.better.nothing.music.vizualizer.model.DeviceProfile
import com.better.nothing.music.vizualizer.ui.MainActivity
import com.google.firebase.analytics.FirebaseAnalytics
import com.nothing.ketchum.Glyph
import com.nothing.ketchum.GlyphManager
import com.nothing.ketchum.GlyphMatrixManager
import kotlin.math.max
import kotlin.math.min

class IdleBreathingService : Service() {

    private var mAnimationThread: HandlerThread? = null
    private var mHandler: Handler? = null
    private var mWakeLock: PowerManager.WakeLock? = null
    private val mSettingsListener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
        onSettingsChanged(prefs, key)
    }
    private var mStopping = false

    private fun updateWakeLock(shouldHold: Boolean) {
        val lock = mWakeLock ?: return
        try {
            if (shouldHold) {
                if (!lock.isHeld) {
                    lock.acquire()
                    Log.d(TAG, "Acquired WakeLock for idle breathing animation")
                }
            } else {
                if (lock.isHeld) {
                    lock.release()
                    Log.d(TAG, "Released WakeLock for idle breathing animation")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error updating idle breathing WakeLock", e)
        }
    }
    private var mCaptureShouldBeRunning = false
    private var mDeviceType = DeviceProfile.DEVICE_UNKNOWN
    private var mSessionOpen = false
    private var mMatrixConnected = false
    private var mFadeOutStarted = false
    private var mFadeInStarted = false
    private var mFadeStartUptimeMs = 0L
    private var mGlyphManager: GlyphManager? = null
    private var mMatrixManager: GlyphMatrixManager? = null
    private var mRenderer: IdleBreathingRenderer? = null
    private var mNotificationIcon: IconCompat? = null
    private var mMaxBrightness = 4095
    private var mLedCount = 0
    private var mMatrixDevice = false
    private var mLastFrameColors: IntArray? = null
    private var mHasLastFrameColors = false
    private var mFrameEpochUptimeMs = 0L
    private var mNextFrameNumber = 0L
    private var mLastStatsUpdateUptimeMs = 0L

    private val mFrameRunnable = object : Runnable {
        override fun run() {
            if (mStopping) return
            if (AudioCaptureService.isRunning() || mCaptureShouldBeRunning) {
                beginFadeOut()
            }

            val fadeMultiplier = getFadeMultiplier()
            if (mSessionOpen && mRenderer != null) {
                val colors = mRenderer!!.renderFrame(
                    mLedCount,
                    mMaxBrightness,
                    SystemClock.elapsedRealtime(),
                    fadeMultiplier
                )
                val canSendFrame = if (mMatrixDevice) {
                    mMatrixConnected && mMatrixManager != null
                } else {
                    mGlyphManager != null
                }
                if (canSendFrame && frameChanged(colors)) {
                    try {
                        if (mMatrixDevice) {
                            mMatrixManager?.setAppMatrixFrame(colors)
                        } else {
                            mGlyphManager?.setFrameColors(colors)
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to update idle Glyph frame", e)
                    }
                }
            }
            if (mFadeOutStarted && fadeMultiplier <= 0f) {
                stopSelf()
                return
            }
            updateStatsIfNeeded()
            scheduleNextFrame()
        }
    }

    private val mGlyphCallback = object : GlyphManager.Callback {
        override fun onServiceConnected(name: ComponentName?) {
            try {
                if (mGlyphManager == null || mStopping) return
                mGlyphManager?.register(getGlyphDeviceName())
                mGlyphManager?.openSession()
                mSessionOpen = true
                maybeStartAnimation()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to connect to Glyph service", e)
                stopSelf()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            mSessionOpen = false
            updateWakeLock(false)
            stopSelf()
        }
    }

    private val mMatrixCallback = object : GlyphMatrixManager.Callback {
        override fun onServiceConnected(name: ComponentName?) {
            try {
                if (mMatrixManager == null || mStopping) return
                mMatrixManager?.register(getGlyphDeviceName())
                mMatrixConnected = true
                maybeStartAnimation()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to connect to Glyph Matrix service", e)
                stopSelf()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            mMatrixConnected = false
            updateWakeLock(false)
            stopSelf()
        }
    }

    override fun onCreate() {
        super.onCreate()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm != null) {
            mWakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "BetterNothingMusicVisualizer:IdleBreathingWakeLock"
            ).apply {
                setReferenceCounted(false)
            }
        }
        mAnimationThread = HandlerThread("IdleBreathing", Process.THREAD_PRIORITY_DISPLAY).apply {
            start()
        }
        mHandler = Handler(mAnimationThread!!.looper)
        val prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE)
        mCaptureShouldBeRunning = prefs.getBoolean("should_be_running", false)
        prefs.registerOnSharedPreferenceChangeListener(mSettingsListener)
    }

    private fun onSettingsChanged(prefs: SharedPreferences, key: String?) {
        if ("should_be_running" == key) {
            mCaptureShouldBeRunning = prefs.getBoolean("should_be_running", false)
            return
        }
        if (mRenderer == null) return

        when (key) {
            "idle_pattern" -> {
                val pattern = prefs.getString("idle_pattern", "pulse") ?: "pulse"
                mHandler?.post { mRenderer?.setPattern(pattern) }
                refreshNotification(prefs)
            }
            "idle_brightness" -> {
                val brightness = prefs.getFloat("idle_brightness", 0.4f)
                mHandler?.post { mRenderer?.setBrightness(brightness) }
            }
            "idle_background_brightness" -> {
                val brightness = prefs.getFloat("idle_background_brightness", 0.02f)
                mHandler?.post { mRenderer?.setBackgroundBrightness(brightness) }
            }
            "idle_animation_speed" -> {
                val speed = prefs.getFloat("idle_animation_speed", 1.0f)
                mHandler?.post { mRenderer?.setAnimationSpeed(speed) }
            }
            "max_brightness" -> {
                val brightness = prefs.getInt("max_brightness", 4095)
                if (brightness <= 0) {
                    beginFadeOut()
                } else {
                    mMaxBrightness = max(50, min(6143, brightness))
                }
            }
        }
    }

    private fun initializeAnimation(): Boolean {
        mDeviceType = DeviceProfile.detectDevice()
        if (mDeviceType == DeviceProfile.DEVICE_UNKNOWN) {
            Log.w(TAG, "Idle breathing is unavailable on this device")
            return false
        }

        val prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE)
        val brightness = prefs.getInt("max_brightness", 4095)
        if (brightness <= 0) {
            Log.i(TAG, "Idle breathing is disabled because Glyph brightness is off")
            return false
        }

        val count = DeviceProfile.getLedCount(mDeviceType)
        if (count <= 0) {
            Log.e(TAG, "No Glyph zones are available for device $mDeviceType")
            return false
        }

        mLedCount = count
        mMatrixDevice = DeviceProfile.getMatrixWidth(mDeviceType) > 0
        mLastFrameColors = IntArray(count)
        mHasLastFrameColors = false
        mMaxBrightness = max(50, min(6143, brightness))
        mRenderer = IdleBreathingRenderer(mDeviceType, true).apply {
            setPattern(prefs.getString("idle_pattern", "pulse") ?: "pulse")
            setBrightness(prefs.getFloat("idle_brightness", 0.4f))
            setBackgroundBrightness(prefs.getFloat("idle_background_brightness", 0.02f))
            setAnimationSpeed(prefs.getFloat("idle_animation_speed", 1.0f))
            start(SystemClock.elapsedRealtime())
        }

        return initializeGlyphManagers()
    }

    private fun frameChanged(colors: IntArray): Boolean {
        if (mLastFrameColors == null || mLastFrameColors!!.size != colors.size) {
            mLastFrameColors = IntArray(colors.size)
            mHasLastFrameColors = false
        }
        val lastColors = mLastFrameColors!!
        if (mHasLastFrameColors) {
            for (i in colors.indices) {
                if (colors[i] != lastColors[i]) {
                    System.arraycopy(colors, 0, lastColors, 0, colors.size)
                    return true
                }
            }
            return false
        }

        System.arraycopy(colors, 0, lastColors, 0, colors.size)
        mHasLastFrameColors = true
        return true
    }

    private fun updateStatsIfNeeded() {
        if (!sActive || mStopping || mFadeOutStarted) return
        val now = SystemClock.uptimeMillis()
        if (mLastStatsUpdateUptimeMs == 0L) {
            mLastStatsUpdateUptimeMs = now
            return
        }
        val delta = now - mLastStatsUpdateUptimeMs
        if (delta >= 1000) {
            mLastStatsUpdateUptimeMs = now
            tryOpenSessionDirectly()
            if (!sViewModelActive) {
                val prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE)
                val totalViz = prefs.getLong("total_visualized_time", 0L) + delta
                val totalIdle = prefs.getLong("total_idle_time", 0L) + delta
                val totalGlyph = prefs.getLong("total_glyph_time", 0L) + delta
                prefs.edit()
                    .putLong("total_visualized_time", totalViz)
                    .putLong("total_idle_time", totalIdle)
                    .putLong("total_glyph_time", totalGlyph)
                    .apply()
            }
        }
    }

    private fun flushFinalStats() {
        if (mLastStatsUpdateUptimeMs > 0L) {
            val now = SystemClock.uptimeMillis()
            val delta = now - mLastStatsUpdateUptimeMs
            mLastStatsUpdateUptimeMs = 0L
            if (!sViewModelActive && delta > 0) {
                val prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE)
                val totalViz = prefs.getLong("total_visualized_time", 0L) + delta
                val totalIdle = prefs.getLong("total_idle_time", 0L) + delta
                val totalGlyph = prefs.getLong("total_glyph_time", 0L) + delta
                prefs.edit()
                    .putLong("total_visualized_time", totalViz)
                    .putLong("total_idle_time", totalIdle)
                    .putLong("total_glyph_time", totalGlyph)
                    .apply()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (ACTION_STOP == action) {
            if (sActive || mFadeOutStarted) {
                beginFadeOut()
            } else {
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }
        if (action != null && ACTION_START != action && ACTION_PREVIOUS_PATTERN != action && ACTION_NEXT_PATTERN != action) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (ACTION_PREVIOUS_PATTERN == action || ACTION_NEXT_PATTERN == action) {
            if (sActive && !mFadeOutStarted) {
                changePattern(if (ACTION_PREVIOUS_PATTERN == action) -1 else 1)
            } else {
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }

        if (AudioCaptureService.isRunning() || getSharedPreferences("viz_prefs", MODE_PRIVATE).getBoolean("should_be_running", false)) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        if (mFadeOutStarted) {
            mFadeOutStarted = false
            mStopping = false
            mHandler?.removeCallbacks(mStopAfterFadeRunnable)
        } else if (sActive && mSessionOpen) {
            return START_NOT_STICKY
        }

        mStopping = false
        sActive = true
        startAsForegroundService()

        var startSource = "idle_breathing_started"
        if (intent != null) {
            val extra = intent.getStringExtra(EXTRA_START_SOURCE)
            if (extra != null) {
                startSource = extra
            }
        }
        try {
            val analytics = FirebaseAnalytics.getInstance(applicationContext)
            analytics.logEvent(startSource, null)
            if ("idle_breathing_started" != startSource) {
                analytics.logEvent("idle_breathing_started", null)
            }
            if ("idle_breathing_start" != startSource) {
                analytics.logEvent("idle_breathing_start", null)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to log Firebase analytics event", e)
        }
        if (mRenderer == null) {
            if (!initializeAnimation()) {
                sActive = false
                stopSelf(startId)
                return START_NOT_STICKY
            }
        } else {
            tryOpenSessionDirectly()
            mFadeStartUptimeMs = SystemClock.uptimeMillis()
            maybeStartAnimation()
        }
        sActive = true
        mLastStatsUpdateUptimeMs = SystemClock.uptimeMillis()
        requestTileRefresh()
        return START_NOT_STICKY
    }

    private fun changePattern(direction: Int) {
        val prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE)
        val currentPattern = prefs.getString("idle_pattern", IDLE_PATTERNS[0]) ?: IDLE_PATTERNS[0]
        var currentIndex = 0
        for (i in IDLE_PATTERNS.indices) {
            if (IDLE_PATTERNS[i] == currentPattern) {
                currentIndex = i
                break
            }
        }

        val nextIndex = (currentIndex + direction + IDLE_PATTERNS.size) % IDLE_PATTERNS.size
        val nextPattern = IDLE_PATTERNS[nextIndex]
        prefs.edit().putString("idle_pattern", nextPattern).apply()
        if (mRenderer != null) {
            mHandler?.post { mRenderer?.setPattern(nextPattern) }
        }

        refreshNotification(prefs)
    }

    private fun refreshNotification(prefs: SharedPreferences) {
        if (!sActive) return
        val notificationManager = getSystemService(NotificationManager::class.java) ?: return
        notificationManager.notify(
            NOTIFICATION_ID,
            buildNotification(prefs.getString("idle_pattern", IDLE_PATTERNS[0]) ?: IDLE_PATTERNS[0])
        )
    }

    private fun startAsForegroundService() {
        val notificationManager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, getString(R.string.idle_breathing_title), NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.idle_breathing_title)
            }
            notificationManager?.createNotificationChannel(channel)
        }

        val contentIntent = PendingIntent.getActivity(
            this, 0, createSettingsIntent(),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE)
        val currentPattern = prefs.getString("idle_pattern", IDLE_PATTERNS[0]) ?: IDLE_PATTERNS[0]
        val notification = buildNotification(contentIntent, currentPattern)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(currentPattern: String): Notification {
        val contentIntent = PendingIntent.getActivity(
            this, 0, createSettingsIntent(),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return buildNotification(contentIntent, currentPattern)
    }

    private fun buildNotification(contentIntent: PendingIntent, currentPattern: String): Notification {
        val previousIntent = PendingIntent.getService(
            this, 1, Intent(this, IdleBreathingService::class.java).setAction(ACTION_PREVIOUS_PATTERN),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val nextIntent = PendingIntent.getService(
            this, 2, Intent(this, IdleBreathingService::class.java).setAction(ACTION_NEXT_PATTERN),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 3, Intent(this, IdleBreathingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.idle_breathing_title))
            .setContentText(getString(R.string.idle_pattern) + ": " + getPatternLabel(currentPattern))
            .setSmallIcon(getSafeNotificationIcon())
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_previous, getString(R.string.notification_action_previous), previousIntent)
            .addAction(android.R.drawable.ic_media_next, getString(R.string.notification_action_next), nextIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.idle_breathing_action_stop), stopIntent)
            .build()
    }

    @Synchronized
    private fun getSafeNotificationIcon(): IconCompat {
        if (mNotificationIcon == null) {
            val drawable = getDrawable(R.drawable.ic_notif_monochrome)
                ?: throw IllegalStateException("Notification icon drawable is missing")
            val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 96
            val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 96
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, width, height)
            drawable.draw(canvas)
            mNotificationIcon = IconCompat.createWithBitmap(bitmap)
        }
        return mNotificationIcon!!
    }

    private fun createSettingsIntent(): Intent {
        return Intent(this, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_IDLE_BREATHING_SETTINGS, true)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    private fun getPatternLabel(pattern: String): String {
        val labelResource = when (pattern) {
            "static" -> R.string.idle_pattern_static
            "wave" -> R.string.idle_pattern_wave
            "rain" -> R.string.idle_pattern_rain
            "zebra" -> R.string.idle_pattern_zebra
            "orbit" -> R.string.idle_pattern_orbit
            "heartbeat" -> R.string.idle_pattern_heartbeat
            "scanner" -> R.string.idle_pattern_cylon
            else -> R.string.idle_pattern_pulse
        }
        return getString(labelResource)
    }

    private fun initializeGlyphManagers(): Boolean {
        try {
            mGlyphManager = GlyphManager.getInstance(applicationContext)
                ?: throw IllegalStateException("GlyphManager is unavailable")
            mGlyphManager?.init(mGlyphCallback)

            if (DeviceProfile.getMatrixWidth(mDeviceType) > 0) {
                mMatrixManager = GlyphMatrixManager.getInstance(applicationContext)
                    ?: throw IllegalStateException("GlyphMatrixManager is unavailable")
                mMatrixManager?.init(mMatrixCallback)
            }
            tryOpenSessionDirectly()
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Glyph managers", e)
            return false
        }
    }

    private fun tryOpenSessionDirectly() {
        if (!sActive || mStopping || mFadeOutStarted || mGlyphManager == null) return
        try {
            mGlyphManager?.register(getGlyphDeviceName())
            mGlyphManager?.openSession()
            mSessionOpen = true
            if (mMatrixDevice && mMatrixManager != null) {
                try {
                    when (mDeviceType) {
                        DeviceProfile.DEVICE_NP3 -> mMatrixManager?.register(Glyph.DEVICE_23112)
                        DeviceProfile.DEVICE_NP4APRO -> mMatrixManager?.register(Glyph.DEVICE_25111p)
                        else -> mMatrixManager?.register(getGlyphDeviceName())
                    }
                    mMatrixConnected = true
                } catch (_: Exception) {}
            }
            if (!mFadeInStarted) {
                maybeStartAnimation()
            }
        } catch (_: Exception) {
            if (!mSessionOpen && sActive && !mStopping && !mFadeOutStarted) {
                mHandler?.postDelayed({ tryOpenSessionDirectly() }, 1000)
            }
        }
    }

    private fun maybeStartAnimation() {
        if (!mSessionOpen || (mMatrixDevice && !mMatrixConnected)) return
        updateWakeLock(true)
        mHandler?.removeCallbacks(mFrameRunnable)
        if (!mFadeInStarted) {
            mFadeStartUptimeMs = SystemClock.uptimeMillis()
            mFadeInStarted = true
        }
        mFrameEpochUptimeMs = SystemClock.uptimeMillis()
        mNextFrameNumber = 0
        mHandler?.post(mFrameRunnable)
    }

    private fun getFadeMultiplier(): Float {
        val progress = (SystemClock.uptimeMillis() - mFadeStartUptimeMs).toFloat() / FADE_DURATION_MS.toFloat()
        return if (mFadeOutStarted) {
            max(0f, 1f - progress)
        } else {
            min(1f, max(0f, progress))
        }
    }

    @Synchronized
    private fun beginFadeOut() {
        if (mFadeOutStarted) return
        mFadeOutStarted = true
        sActive = false
        updateWakeLock(false)
        mFadeStartUptimeMs = SystemClock.uptimeMillis()
        flushFinalStats()
        requestTileRefresh()
        mHandler?.postDelayed(mStopAfterFadeRunnable, FADE_DURATION_MS)
    }

    private val mStopAfterFadeRunnable = Runnable { stopAfterFade() }

    private fun stopAfterFade() {
        if (!mFadeOutStarted) return
        if (getFadeMultiplier() <= 0f) {
            stopSelf()
        } else {
            mHandler?.postDelayed(mStopAfterFadeRunnable, 16L)
        }
    }

    private fun scheduleNextFrame() {
        val now = SystemClock.uptimeMillis()
        mNextFrameNumber = max(
            mNextFrameNumber + 1,
            ((now - mFrameEpochUptimeMs) * 60 / 1000) + 1
        )
        mHandler?.postAtTime(
            mFrameRunnable,
            mFrameEpochUptimeMs + mNextFrameNumber * 1000 / 60
        )
    }

    private fun getGlyphDeviceName(): String {
        return when (mDeviceType) {
            DeviceProfile.DEVICE_NP1 -> Glyph.DEVICE_20111
            DeviceProfile.DEVICE_NP2 -> Glyph.DEVICE_22111
            DeviceProfile.DEVICE_NP2A -> if (Build.MODEL.contains("23113")) "23113" else Glyph.DEVICE_23111
            DeviceProfile.DEVICE_NP3A -> Glyph.DEVICE_24111
            DeviceProfile.DEVICE_NP4A -> Glyph.DEVICE_25111
            DeviceProfile.DEVICE_NP4APRO -> Glyph.DEVICE_25111p
            DeviceProfile.DEVICE_NP3 -> Glyph.DEVICE_23112
            DeviceProfile.DEVICE_NP4B -> "26111"
            DeviceProfile.DEVICE_NP3ALITE -> if (!Build.MODEL.isNullOrBlank() && Build.MODEL.contains("A001T")) Build.MODEL else "A001T"
            else -> throw IllegalStateException("Unsupported Glyph device")
        }
    }

    private fun requestTileRefresh() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                TileService.requestListeningState(
                    this, ComponentName(this, IdleBreathingTileService::class.java)
                )
            } catch (_: Exception) {}
        }
    }

    override fun onDestroy() {
        mStopping = true
        sActive = false
        updateWakeLock(false)
        mHandler?.removeCallbacks(mFrameRunnable)
        mHandler?.removeCallbacks(mStopAfterFadeRunnable)
        flushFinalStats()
        getSharedPreferences("viz_prefs", MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(mSettingsListener)
        closeGlyphManagers()
        mAnimationThread?.quitSafely()
        stopForeground(STOP_FOREGROUND_REMOVE)
        requestTileRefresh()
        super.onDestroy()
    }

    private fun closeGlyphManagers() {
        if (mSessionOpen && mGlyphManager != null) {
            try {
                val count = DeviceProfile.getLedCount(mDeviceType)
                if (DeviceProfile.getMatrixWidth(mDeviceType) > 0 && mMatrixManager != null) {
                    mMatrixManager?.setAppMatrixFrame(IntArray(count))
                    mMatrixManager?.closeAppMatrix()
                } else {
                    mGlyphManager?.setFrameColors(IntArray(count))
                    mGlyphManager?.turnOff()
                }
                mGlyphManager?.closeSession()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to close idle Glyph session", e)
            }
            mSessionOpen = false
        }
        if (mGlyphManager != null) {
            try {
                mGlyphManager?.unInit()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to release Glyph manager", e)
            }
        }
        if (mMatrixManager != null) {
            try {
                mMatrixManager?.unInit()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to release Glyph Matrix manager", e)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "IdleBreathingService"
        private const val CHANNEL_ID = "idle_breathing"
        private const val NOTIFICATION_ID = 4102
        const val ACTION_START = "com.better.nothing.music.vizualizer.action.IDLE_START"
        const val ACTION_PREVIOUS_PATTERN = "com.better.nothing.music.vizualizer.action.IDLE_PREVIOUS_PATTERN"
        const val ACTION_NEXT_PATTERN = "com.better.nothing.music.vizualizer.action.IDLE_NEXT_PATTERN"
        const val ACTION_STOP = "com.better.nothing.music.vizualizer.action.IDLE_STOP"
        const val EXTRA_START_SOURCE = "start_source"
        private const val FADE_DURATION_MS = 500L
        private val IDLE_PATTERNS = arrayOf("static", "pulse", "wave", "rain", "zebra", "orbit", "heartbeat", "scanner")

        @Volatile
        private var sActive = false
        @Volatile
        private var sViewModelActive = false

        @JvmStatic
        fun setViewModelActive(active: Boolean) {
            sViewModelActive = active
        }

        @JvmStatic
        fun isActive(): Boolean = sActive

        @JvmStatic
        fun requestStop(context: Context) {
            if (sActive) {
                val stopIntent = Intent(context, IdleBreathingService::class.java).setAction(ACTION_STOP)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(stopIntent)
                } else {
                    context.startService(stopIntent)
                }
            }
        }
    }
}
