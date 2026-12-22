package com.better.nothing.music.vizualizer.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.Process;
import android.os.SystemClock;
import android.service.quicksettings.TileService;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.graphics.drawable.IconCompat;

import com.better.nothing.music.vizualizer.R;
import com.better.nothing.music.vizualizer.logic.IdleBreathingRenderer;
import com.better.nothing.music.vizualizer.model.DeviceProfile;
import com.better.nothing.music.vizualizer.ui.MainActivity;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.nothing.ketchum.Glyph;
import com.nothing.ketchum.GlyphManager;
import com.nothing.ketchum.GlyphMatrixManager;

public class IdleBreathingService extends Service {
    private static final String TAG = "IdleBreathingService";
    private static final String CHANNEL_ID = "idle_breathing";
    private static final int NOTIFICATION_ID = 4102;
    public static final String ACTION_START =
            "com.better.nothing.music.vizualizer.action.IDLE_START";
    public static final String ACTION_PREVIOUS_PATTERN =
            "com.better.nothing.music.vizualizer.action.IDLE_PREVIOUS_PATTERN";
    public static final String ACTION_NEXT_PATTERN =
            "com.better.nothing.music.vizualizer.action.IDLE_NEXT_PATTERN";
    public static final String ACTION_STOP =
            "com.better.nothing.music.vizualizer.action.IDLE_STOP";
    public static final String EXTRA_START_SOURCE = "start_source";
    private static final long FADE_DURATION_MS = 500L;
    private static final String[] IDLE_PATTERNS = {
            "static", "pulse", "wave", "rain", "zebra", "orbit", "heartbeat", "scanner"
    };
    private static volatile boolean sActive;
    private static volatile boolean sViewModelActive;

    public static void setViewModelActive(boolean active) {
        sViewModelActive = active;
    }

    private HandlerThread mAnimationThread;
    private Handler mHandler;
    private final SharedPreferences.OnSharedPreferenceChangeListener mSettingsListener =
            this::onSettingsChanged;
    private volatile boolean mStopping;
    private volatile boolean mCaptureShouldBeRunning;
    private int mDeviceType = DeviceProfile.DEVICE_UNKNOWN;
    private volatile boolean mSessionOpen;
    private volatile boolean mMatrixConnected;
    private volatile boolean mFadeOutStarted;
    private boolean mFadeInStarted;
    private volatile long mFadeStartUptimeMs;
    private volatile GlyphManager mGlyphManager;
    private volatile GlyphMatrixManager mMatrixManager;
    private volatile IdleBreathingRenderer mRenderer;
    private IconCompat mNotificationIcon;
    private volatile int mMaxBrightness;
    private int mLedCount;
    private boolean mMatrixDevice;
    private int[] mLastFrameColors;
    private boolean mHasLastFrameColors;
    private long mFrameEpochUptimeMs;
    private long mNextFrameNumber;
    private long mLastStatsUpdateUptimeMs;
    private PowerManager.WakeLock mWakeLock;

    private final Runnable mFrameRunnable = new Runnable() {
        @Override
        public void run() {
            if (mStopping) return;
            if (AudioCaptureService.isRunning() || mCaptureShouldBeRunning) {
                beginFadeOut();
            }

            float fadeMultiplier = getFadeMultiplier();
            if (mSessionOpen && mRenderer != null) {
                int[] colors = mRenderer.renderFrame(
                        mLedCount,
                        mMaxBrightness,
                        SystemClock.elapsedRealtime(),
                        fadeMultiplier);
                boolean canSendFrame = mMatrixDevice
                        ? mMatrixConnected && mMatrixManager != null
                        : mGlyphManager != null;
                if (canSendFrame && frameChanged(colors)) {
                    try {
                        if (mMatrixDevice) {
                            mMatrixManager.setAppMatrixFrame(colors);
                        } else if (mGlyphManager != null) {
                            mGlyphManager.setFrameColors(colors);
                        }
                    } catch (Exception e) {
                        Log.w(TAG, "Failed to update idle Glyph frame", e);
                    }
                }
            }
            if (mFadeOutStarted && fadeMultiplier <= 0f) {
                stopSelf();
                return;
            }
            updateStatsIfNeeded();
            scheduleNextFrame();
        }
    };

    private final GlyphManager.Callback mGlyphCallback = new GlyphManager.Callback() {
        @Override
        public void onServiceConnected(ComponentName name) {
            try {
                if (mGlyphManager == null || mStopping) return;
                mGlyphManager.register(getGlyphDeviceName());
                mGlyphManager.openSession();
                mSessionOpen = true;
                maybeStartAnimation();
            } catch (Exception e) {
                Log.e(TAG, "Failed to connect to Glyph service", e);
                stopSelf();
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mSessionOpen = false;
            stopSelf();
        }
    };

    private final GlyphMatrixManager.Callback mMatrixCallback = new GlyphMatrixManager.Callback() {
        @Override
        public void onServiceConnected(ComponentName name) {
            try {
                if (mMatrixManager == null || mStopping) return;
                mMatrixManager.register(getGlyphDeviceName());
                mMatrixConnected = true;
                maybeStartAnimation();
            } catch (Exception e) {
                Log.e(TAG, "Failed to connect to Glyph Matrix service", e);
                stopSelf();
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mMatrixConnected = false;
            stopSelf();
        }
    };

    public static boolean isActive() {
        return sActive;
    }

    public static void requestStop(Context context) {
        if (sActive) {
            Intent stopIntent = new Intent(context, IdleBreathingService.class).setAction(ACTION_STOP);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(stopIntent);
            } else {
                context.startService(stopIntent);
            }
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null) {
            mWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BetterNothingMusicVisualizer:IdleBreathingServiceWakeLock");
            mWakeLock.setReferenceCounted(false);
        }
        mAnimationThread = new HandlerThread(
                "IdleBreathing", Process.THREAD_PRIORITY_DISPLAY);
        mAnimationThread.start();
        mHandler = new Handler(mAnimationThread.getLooper());
        SharedPreferences prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE);
        mCaptureShouldBeRunning = prefs.getBoolean("should_be_running", false);
        prefs.registerOnSharedPreferenceChangeListener(mSettingsListener);
    }

    private void onSettingsChanged(SharedPreferences prefs, String key) {
        if ("should_be_running".equals(key)) {
            mCaptureShouldBeRunning = prefs.getBoolean("should_be_running", false);
            return;
        }
        if (mRenderer == null) return;

        switch (key) {
            case "idle_pattern" -> {
                String pattern = prefs.getString("idle_pattern", "pulse");
                mHandler.post(() -> {
                    if (mRenderer != null) mRenderer.setPattern(pattern);
                });
                refreshNotification(prefs);
            }
            case "idle_brightness" -> {
                float brightness = prefs.getFloat("idle_brightness", 0.4f);
                mHandler.post(() -> {
                    if (mRenderer != null) mRenderer.setBrightness(brightness);
                });
            }
            case "idle_background_brightness" -> {
                float brightness = prefs.getFloat("idle_background_brightness", 0.02f);
                mHandler.post(() -> {
                    if (mRenderer != null) mRenderer.setBackgroundBrightness(brightness);
                });
            }
            case "idle_animation_speed" -> {
                float speed = prefs.getFloat("idle_animation_speed", 1.0f);
                mHandler.post(() -> {
                    if (mRenderer != null) mRenderer.setAnimationSpeed(speed);
                });
            }
            case "max_brightness" -> {
                int brightness = prefs.getInt("max_brightness", 4095);
                if (brightness <= 0) {
                    beginFadeOut();
                } else {
                    mMaxBrightness = Math.max(50, Math.min(6143, brightness));
                }
            }
            default -> { }
        }
    }

    private boolean initializeAnimation() {
        mDeviceType = DeviceProfile.detectDevice();
        if (mDeviceType == DeviceProfile.DEVICE_UNKNOWN) {
            Log.w(TAG, "Idle breathing is unavailable on this device");
            return false;
        }

        SharedPreferences prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE);
        int brightness = prefs.getInt("max_brightness", 4095);
        if (brightness <= 0) {
            Log.i(TAG, "Idle breathing is disabled because Glyph brightness is off");
            return false;
        }

        int count = DeviceProfile.getLedCount(mDeviceType);
        if (count <= 0) {
            Log.e(TAG, "No Glyph zones are available for device " + mDeviceType);
            return false;
        }

        mLedCount = count;
        mMatrixDevice = DeviceProfile.getMatrixWidth(mDeviceType) > 0;
        mLastFrameColors = new int[count];
        mHasLastFrameColors = false;
        mMaxBrightness = Math.max(50, Math.min(6143, brightness));
        mRenderer = new IdleBreathingRenderer(mDeviceType, true);
        mRenderer.setPattern(prefs.getString("idle_pattern", "pulse"));
        mRenderer.setBrightness(prefs.getFloat("idle_brightness", 0.4f));
        mRenderer.setBackgroundBrightness(prefs.getFloat("idle_background_brightness", 0.02f));
        mRenderer.setAnimationSpeed(prefs.getFloat("idle_animation_speed", 1.0f));
        mRenderer.start(SystemClock.elapsedRealtime());

        return initializeGlyphManagers();
    }

    private boolean frameChanged(int[] colors) {
        if (mLastFrameColors == null || mLastFrameColors.length != colors.length) {
            mLastFrameColors = new int[colors.length];
            mHasLastFrameColors = false;
        }
        if (mHasLastFrameColors) {
            for (int i = 0; i < colors.length; i++) {
                if (colors[i] != mLastFrameColors[i]) {
                    System.arraycopy(colors, 0, mLastFrameColors, 0, colors.length);
                    return true;
                }
            }
            return false;
        }

        System.arraycopy(colors, 0, mLastFrameColors, 0, colors.length);
        mHasLastFrameColors = true;
        return true;
    }

    private void updateStatsIfNeeded() {
        if (!sActive || mStopping || mFadeOutStarted) return;
        long now = SystemClock.uptimeMillis();
        if (mLastStatsUpdateUptimeMs == 0) {
            mLastStatsUpdateUptimeMs = now;
            return;
        }
        long delta = now - mLastStatsUpdateUptimeMs;
        if (delta >= 1000) {
            mLastStatsUpdateUptimeMs = now;
            tryOpenSessionDirectly();
            if (!sViewModelActive) {
                SharedPreferences prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE);
                long totalViz = prefs.getLong("total_visualized_time", 0L) + delta;
                long totalIdle = prefs.getLong("total_idle_time", 0L) + delta;
                long totalGlyph = prefs.getLong("total_glyph_time", 0L) + delta;
                prefs.edit()
                        .putLong("total_visualized_time", totalViz)
                        .putLong("total_idle_time", totalIdle)
                        .putLong("total_glyph_time", totalGlyph)
                        .apply();
            }
        }
    }

    private void flushFinalStats() {
        if (mLastStatsUpdateUptimeMs > 0) {
            long now = SystemClock.uptimeMillis();
            long delta = now - mLastStatsUpdateUptimeMs;
            mLastStatsUpdateUptimeMs = 0;
            if (!sViewModelActive && delta > 0) {
                SharedPreferences prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE);
                long totalViz = prefs.getLong("total_visualized_time", 0L) + delta;
                long totalIdle = prefs.getLong("total_idle_time", 0L) + delta;
                long totalGlyph = prefs.getLong("total_glyph_time", 0L) + delta;
                prefs.edit()
                        .putLong("total_visualized_time", totalViz)
                        .putLong("total_idle_time", totalIdle)
                        .putLong("total_glyph_time", totalGlyph)
                        .apply();
            }
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_STOP.equals(action)) {
            if (sActive || mFadeOutStarted) {
                beginFadeOut();
            } else {
                stopSelf(startId);
            }
            return START_NOT_STICKY;
        }
        if (action != null && !ACTION_START.equals(action)
                && !ACTION_PREVIOUS_PATTERN.equals(action)
                && !ACTION_NEXT_PATTERN.equals(action)) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        if (ACTION_PREVIOUS_PATTERN.equals(action) || ACTION_NEXT_PATTERN.equals(action)) {
            if (sActive && !mFadeOutStarted) {
                changePattern(ACTION_PREVIOUS_PATTERN.equals(action) ? -1 : 1);
            } else {
                stopSelf(startId);
            }
            return START_NOT_STICKY;
        }

        if (AudioCaptureService.isRunning()
                || getSharedPreferences("viz_prefs", MODE_PRIVATE).getBoolean("should_be_running", false)) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }

        if (mFadeOutStarted) {
            mFadeOutStarted = false;
            mStopping = false;
            mHandler.removeCallbacks(mStopAfterFadeRunnable);
        } else if (sActive && mSessionOpen) {
            return START_NOT_STICKY;
        }

        mStopping = false;
        sActive = true;
        if (mWakeLock != null && !mWakeLock.isHeld()) {
            try {
                mWakeLock.acquire();
                Log.d(TAG, "Acquired WakeLock for IdleBreathingService");
            } catch (Exception e) {
                Log.e(TAG, "Error acquiring WakeLock", e);
            }
        }
        startAsForegroundService();

        String startSource = "idle_breathing_started";
        if (intent != null) {
            String extra = intent.getStringExtra(EXTRA_START_SOURCE);
            if (extra != null) {
                startSource = extra;
            }
        }
        try {
            FirebaseAnalytics analytics = FirebaseAnalytics.getInstance(getApplicationContext());
            analytics.logEvent(startSource, null);
            if (!"idle_breathing_started".equals(startSource)) {
                analytics.logEvent("idle_breathing_started", null);
            }
            if (!"idle_breathing_start".equals(startSource)) {
                analytics.logEvent("idle_breathing_start", null);
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to log Firebase analytics event", e);
        }
        if (mRenderer == null) {
            if (!initializeAnimation()) {
                sActive = false;
                stopSelf(startId);
                return START_NOT_STICKY;
            }
        } else {
            tryOpenSessionDirectly();
            mFadeStartUptimeMs = SystemClock.uptimeMillis();
            maybeStartAnimation();
        }
        sActive = true;
        mLastStatsUpdateUptimeMs = SystemClock.uptimeMillis();
        requestTileRefresh();
        return START_NOT_STICKY;
    }

    private void changePattern(int direction) {
        SharedPreferences prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE);
        String currentPattern = prefs.getString("idle_pattern", IDLE_PATTERNS[0]);
        int currentIndex = 0;
        for (int i = 0; i < IDLE_PATTERNS.length; i++) {
            if (IDLE_PATTERNS[i].equals(currentPattern)) {
                currentIndex = i;
                break;
            }
        }

        int nextIndex = (currentIndex + direction + IDLE_PATTERNS.length) % IDLE_PATTERNS.length;
        String nextPattern = IDLE_PATTERNS[nextIndex];
        prefs.edit().putString("idle_pattern", nextPattern).apply();
        if (mRenderer != null) {
            mHandler.post(() -> {
                if (mRenderer != null) mRenderer.setPattern(nextPattern);
            });
        }

        refreshNotification(prefs);
    }

    private void refreshNotification(SharedPreferences prefs) {
        if (!sActive) return;
        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        if (notificationManager == null) {
            Log.e(TAG, "NotificationManager is unavailable; cannot refresh idle notification");
            return;
        }
        notificationManager.notify(
                NOTIFICATION_ID,
                buildNotification(prefs.getString("idle_pattern", IDLE_PATTERNS[0])));
    }

    private void startAsForegroundService() {
        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, getString(R.string.idle_breathing_title), NotificationManager.IMPORTANCE_LOW);
            channel.setDescription(getString(R.string.idle_breathing_title));
            notificationManager.createNotificationChannel(channel);
        }

        PendingIntent contentIntent = PendingIntent.getActivity(
                this, 0, createSettingsIntent(),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        SharedPreferences prefs = getSharedPreferences("viz_prefs", MODE_PRIVATE);
        String currentPattern = prefs.getString("idle_pattern", IDLE_PATTERNS[0]);
        Notification notification = buildNotification(contentIntent, currentPattern);
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private Notification buildNotification(String currentPattern) {
        PendingIntent contentIntent = PendingIntent.getActivity(
                this, 0, createSettingsIntent(),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return buildNotification(contentIntent, currentPattern);
    }

    private Notification buildNotification(PendingIntent contentIntent, String currentPattern) {
        PendingIntent previousIntent = PendingIntent.getService(
                this, 1, new Intent(this, IdleBreathingService.class).setAction(ACTION_PREVIOUS_PATTERN),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent nextIntent = PendingIntent.getService(
                this, 2, new Intent(this, IdleBreathingService.class).setAction(ACTION_NEXT_PATTERN),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stopIntent = PendingIntent.getService(
                this, 3, new Intent(this, IdleBreathingService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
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
                .build();
    }

    private synchronized IconCompat getSafeNotificationIcon() {
        if (mNotificationIcon == null) {
            Drawable drawable = getDrawable(R.drawable.ic_notif_monochrome);
            if (drawable == null) {
                throw new IllegalStateException("Notification icon drawable is missing");
            }

            int width = drawable.getIntrinsicWidth() > 0 ? drawable.getIntrinsicWidth() : 96;
            int height = drawable.getIntrinsicHeight() > 0 ? drawable.getIntrinsicHeight() : 96;
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            drawable.setBounds(0, 0, width, height);
            drawable.draw(canvas);
            mNotificationIcon = IconCompat.createWithBitmap(bitmap);
        }
        return mNotificationIcon;
    }

    private Intent createSettingsIntent() {
        return new Intent(this, MainActivity.class)
                .putExtra(MainActivity.EXTRA_OPEN_IDLE_BREATHING_SETTINGS, true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }

    private String getPatternLabel(String pattern) {
        int labelResource = switch (pattern) {
            case "static" -> R.string.idle_pattern_static;
            case "wave" -> R.string.idle_pattern_wave;
            case "rain" -> R.string.idle_pattern_rain;
            case "zebra" -> R.string.idle_pattern_zebra;
            case "orbit" -> R.string.idle_pattern_orbit;
            case "heartbeat" -> R.string.idle_pattern_heartbeat;
            case "scanner" -> R.string.idle_pattern_cylon;
            default -> R.string.idle_pattern_pulse;
        };
        return getString(labelResource);
    }

    private boolean initializeGlyphManagers() {
        try {
            mGlyphManager = GlyphManager.getInstance(getApplicationContext());
            if (mGlyphManager == null) throw new IllegalStateException("GlyphManager is unavailable");
            mGlyphManager.init(mGlyphCallback);

            if (DeviceProfile.getMatrixWidth(mDeviceType) > 0) {
                mMatrixManager = GlyphMatrixManager.getInstance(getApplicationContext());
                if (mMatrixManager == null) throw new IllegalStateException("GlyphMatrixManager is unavailable");
                mMatrixManager.init(mMatrixCallback);
            }
            tryOpenSessionDirectly();
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize Glyph managers", e);
            return false;
        }
    }

    private void tryOpenSessionDirectly() {
        if (!sActive || mStopping || mFadeOutStarted || mGlyphManager == null) return;
        try {
            mGlyphManager.register(getGlyphDeviceName());
            mGlyphManager.openSession();
            mSessionOpen = true;
            if (mMatrixDevice && mMatrixManager != null) {
                try {
                    if (mDeviceType == DeviceProfile.DEVICE_NP3) {
                        mMatrixManager.register(Glyph.DEVICE_23112);
                    } else if (mDeviceType == DeviceProfile.DEVICE_NP4APRO) {
                        mMatrixManager.register(Glyph.DEVICE_25111p);
                    } else {
                        mMatrixManager.register(getGlyphDeviceName());
                    }
                    mMatrixConnected = true;
                } catch (Exception ignored) {}
            }
            if (!mFadeInStarted) {
                maybeStartAnimation();
            }
        } catch (Exception ignored) {
            if (!mSessionOpen && sActive && !mStopping && !mFadeOutStarted) {
                mHandler.postDelayed(this::tryOpenSessionDirectly, 1000);
            }
        }
    }

    private void maybeStartAnimation() {
        if (!mSessionOpen || (mMatrixDevice && !mMatrixConnected)) return;
        mHandler.removeCallbacks(mFrameRunnable);
        if (!mFadeInStarted) {
            mFadeStartUptimeMs = SystemClock.uptimeMillis();
            mFadeInStarted = true;
        }
        mFrameEpochUptimeMs = SystemClock.uptimeMillis();
        mNextFrameNumber = 0;
        mHandler.post(mFrameRunnable);
    }

    private float getFadeMultiplier() {
        float progress = (SystemClock.uptimeMillis() - mFadeStartUptimeMs)
                / (float) FADE_DURATION_MS;
        return mFadeOutStarted
                ? Math.max(0f, 1f - progress)
                : Math.min(1f, Math.max(0f, progress));
    }

    private synchronized void beginFadeOut() {
        if (mFadeOutStarted) return;
        mFadeOutStarted = true;
        sActive = false;
        mFadeStartUptimeMs = SystemClock.uptimeMillis();
        flushFinalStats();
        requestTileRefresh();
        mHandler.postDelayed(mStopAfterFadeRunnable, FADE_DURATION_MS);
    }

    private final Runnable mStopAfterFadeRunnable = this::stopAfterFade;

    private void stopAfterFade() {
        if (!mFadeOutStarted) return;
        if (getFadeMultiplier() <= 0f) {
            stopSelf();
        } else {
            mHandler.postDelayed(mStopAfterFadeRunnable, 16L);
        }
    }

    private void scheduleNextFrame() {
        long now = SystemClock.uptimeMillis();
        mNextFrameNumber = Math.max(
                mNextFrameNumber + 1,
                ((now - mFrameEpochUptimeMs) * 60 / 1000) + 1);
        mHandler.postAtTime(
                mFrameRunnable,
                mFrameEpochUptimeMs + mNextFrameNumber * 1000 / 60);
    }

    private String getGlyphDeviceName() {
        return switch (mDeviceType) {
            case DeviceProfile.DEVICE_NP1 -> Glyph.DEVICE_20111;
            case DeviceProfile.DEVICE_NP2 -> Glyph.DEVICE_22111;
            case DeviceProfile.DEVICE_NP2A -> Build.MODEL.contains("23113") ? "23113" : Glyph.DEVICE_23111;
            case DeviceProfile.DEVICE_NP3A -> Glyph.DEVICE_24111;
            case DeviceProfile.DEVICE_NP4A -> Glyph.DEVICE_25111;
            case DeviceProfile.DEVICE_NP4APRO -> Glyph.DEVICE_25111p;
            case DeviceProfile.DEVICE_NP3 -> Glyph.DEVICE_23112;
            case DeviceProfile.DEVICE_NP4B -> "26111";
            case DeviceProfile.DEVICE_NP3ALITE -> Build.MODEL != null && Build.MODEL.contains("A001T") ? Build.MODEL : "A001T";
            default -> throw new IllegalStateException("Unsupported Glyph device");
        };
    }

    private void requestTileRefresh() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                TileService.requestListeningState(
                        this, new ComponentName(this, IdleBreathingTileService.class));
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onDestroy() {
        mStopping = true;
        sActive = false;
        if (mWakeLock != null && mWakeLock.isHeld()) {
            try {
                mWakeLock.release();
                Log.d(TAG, "Released WakeLock for IdleBreathingService");
            } catch (Exception e) {
                Log.e(TAG, "Error releasing WakeLock", e);
            }
        }
        mHandler.removeCallbacks(mFrameRunnable);
        mHandler.removeCallbacks(mStopAfterFadeRunnable);
        flushFinalStats();
        getSharedPreferences("viz_prefs", MODE_PRIVATE)
                .unregisterOnSharedPreferenceChangeListener(mSettingsListener);
        closeGlyphManagers();
        mAnimationThread.quitSafely();
        stopForeground(STOP_FOREGROUND_REMOVE);
        requestTileRefresh();
        super.onDestroy();
    }

    private void closeGlyphManagers() {
        if (mSessionOpen && mGlyphManager != null) {
            try {
                int count = DeviceProfile.getLedCount(mDeviceType);
                if (DeviceProfile.getMatrixWidth(mDeviceType) > 0 && mMatrixManager != null) {
                    mMatrixManager.setAppMatrixFrame(new int[count]);
                    mMatrixManager.closeAppMatrix();
                } else {
                    mGlyphManager.setFrameColors(new int[count]);
                    mGlyphManager.turnOff();
                }
                mGlyphManager.closeSession();
            } catch (Exception e) {
                Log.e(TAG, "Failed to close idle Glyph session", e);
            }
            mSessionOpen = false;
        }
        if (mGlyphManager != null) {
            try {
                mGlyphManager.unInit();
            } catch (Exception e) {
                Log.e(TAG, "Failed to release Glyph manager", e);
            }
        }
        if (mMatrixManager != null) {
            try {
                mMatrixManager.unInit();
            } catch (Exception e) {
                Log.e(TAG, "Failed to release Glyph Matrix manager", e);
            }
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
