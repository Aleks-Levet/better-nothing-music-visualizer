package com.better.nothing.music.vizualizer.service;

import com.better.nothing.music.vizualizer.model.DeviceProfile;
import com.better.nothing.music.vizualizer.model.HapticMode;
import com.better.nothing.music.vizualizer.model.BeatEngineMode;
import com.better.nothing.music.vizualizer.model.TorchMode;
import com.better.nothing.music.vizualizer.model.AudioRouteInfo;
import com.better.nothing.music.vizualizer.logic.AudioProcessor;
import com.better.nothing.music.vizualizer.logic.GlyphRenderer;
import com.better.nothing.music.vizualizer.logic.AudioDeviceManager;
import com.better.nothing.music.vizualizer.logic.ContinuousHapticEngine;
import com.better.nothing.music.vizualizer.logic.BeatDetectionHapticEngine;
import com.better.nothing.music.vizualizer.logic.FlashlightEngine;
import com.better.nothing.music.vizualizer.logic.OneGlyphController;
import com.better.nothing.music.vizualizer.logic.UdpNetworkSync;
import com.better.nothing.music.vizualizer.ui.MainActivity;
import com.better.nothing.music.vizualizer.R;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.wifi.WifiManager;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.MediaRecorder;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioRecord;
import android.media.audiofx.Visualizer;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.PowerManager;
import android.net.wifi.WifiManager;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Process;
import android.os.SystemClock;
import android.service.quicksettings.TileService;
import android.util.Log;
import android.view.Gravity;
import android.view.WindowManager;
import android.view.Display;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.drawable.Drawable;

import com.google.firebase.analytics.FirebaseAnalytics;

import androidx.core.app.ActivityCompat;
import androidx.core.graphics.drawable.IconCompat;
import androidx.core.app.NotificationCompat;

import com.better.nothing.music.vizualizer.ui.MainViewModel;
import com.better.nothing.music.vizualizer.ui.VisualizerStyle;
import com.better.nothing.music.vizualizer.ui.UnifiedVisualizerView;
import com.better.nothing.music.vizualizer.logic.BeatDetector;

import com.nothing.ketchum.Glyph;
import com.nothing.ketchum.GlyphException;
import com.nothing.ketchum.GlyphManager;
import com.nothing.ketchum.GlyphMatrixManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.net.InetAddress;
import java.util.Set;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import kotlinx.coroutines.flow.MutableStateFlow;
import kotlinx.coroutines.flow.StateFlow;
import kotlinx.coroutines.flow.StateFlowKt;

public class AudioCaptureService extends Service {

    private static final String TAG = "GlyphViz:Service";
    private static final String CHANNEL_ID = "bnmv_audio_capture_channel";
    private static final int NOTIF_ID = 1;
    private static final long SILENCE_CONFIRMATION_MS = 250L;
    public enum CaptureSource { INTERNAL, MIC, VIZUALIZER, NETWORK, ROOT }
    private volatile CaptureSource mCaptureSource = CaptureSource.INTERNAL;

    public static boolean hasPrivilegedCapturePermission(Context context) {
        int result = context.checkSelfPermission(Manifest.permission.CAPTURE_AUDIO_OUTPUT);
        boolean granted = result == PackageManager.PERMISSION_GRANTED;
        Log.d(TAG, "CAPTURE_AUDIO_OUTPUT check: package=" + context.getPackageName()
                + ", uid=" + android.os.Process.myUid()
                + ", result=" + result + ", granted=" + granted);
        return granted;
    }

    public static CaptureSource defaultCaptureSource(Context context) {
        return hasPrivilegedCapturePermission(context) ? CaptureSource.ROOT : CaptureSource.INTERNAL;
    }

    public static final String ACTION_STOP = "com.better.nothing.music.vizualizer.action.STOP";
    public static final String ACTION_NOTIFICATION_DISMISSED = "com.better.nothing.music.vizualizer.action.NOTIFICATION_DISMISSED";
    private String mNetworkHostIp = null;
    private int mNetworkHostPort = 8889;

    private Object mRootAudioPolicy;
    private Object mRootAudioMix;

    public static final String ACTION_START = "com.better.nothing.music.vizualizer.action.START";
    public static final String ACTION_TOGGLE_HAPTICS = "com.better.nothing.music.vizualizer.action.TOGGLE_HAPTICS";
    public static final String ACTION_TOGGLE_TORCH = "com.better.nothing.music.vizualizer.action.TOGGLE_TORCH";
    public static final String ACTION_TOGGLE_GLYPHS = "com.better.nothing.music.vizualizer.action.TOGGLE_GLYPHS";
    public static final String ACTION_TOGGLE_BROADCAST = "com.better.nothing.music.vizualizer.action.TOGGLE_BROADCAST";
    public static final String ACTION_TOGGLE_OVERLAY = "com.better.nothing.music.vizualizer.action.TOGGLE_OVERLAY";
    public static final String ACTION_TOGGLE_EDGE = "com.better.nothing.music.vizualizer.action.TOGGLE_EDGE";
    public static final String ACTION_TOGGLE_LENS = "com.better.nothing.music.vizualizer.action.TOGGLE_LENS";
    public static final String ACTION_SET_SOURCE = "com.better.nothing.music.vizualizer.action.SET_SOURCE";
    public static final String ACTION_REFRESH_SETTINGS = "com.better.nothing.music.vizualizer.action.REFRESH_SETTINGS";
    public static final String ACTION_SET_PRESET = "com.better.nothing.music.vizualizer.action.SET_PRESET";
    public static final String ACTION_CONNECT_UDP = "com.better.nothing.music.vizualizer.action.CONNECT_UDP";

    public static final String EXTRA_SOURCE = "extra_source";
    public static final String EXTRA_PRESET_KEY = "preset_key";
    public static final String EXTRA_ENABLED = "enabled";
    public static final String EXTRA_RESULT_CODE = "result_code";
    public static final String EXTRA_DATA = "data";
    public static final String EXTRA_START_SOURCE = "start_source";
    public static final String EXTRA_IP = "extra_ip";
    public static final String EXTRA_PORT = "extra_port";
    public static final float DEFAULT_GAMMA = 2.2f;
    private volatile float mGlyphThreshold = 0.0f;
    private volatile float mGlyphDecaySpeed = 0.75f;


    private static final String APP_PREFS_NAME = "viz_prefs";
    private static final int MAX_GLYPH_BRIGHTNESS = 4095;

    private static final String DEFAULT_PRESET_KEY = "np1";
    private static final int SAMPLE_RATE = 44100;
    private static final int[] EMPTY_FFT = new int[512];
    private int mCurrentSampleRate = SAMPLE_RATE;
    private static final int FPS = 60;
    private static final long MIN_SEND_INTERVAL_MS = 16L;
    private static final long PROJECTION_SETTLE_DELAY_MS = 500L;

    private static final String PREF_KEY_SHOULD_BE_RUNNING = "should_be_running";
    private static final String PREF_KEY_LAST_CAPTURE_SOURCE = "last_capture_source";

    private static volatile boolean sIsRunning = false;
    private static final MutableStateFlow<Boolean> sIsRunningFlow = StateFlowKt.MutableStateFlow(false);
    private static final MutableStateFlow<Boolean> sHapticEnabledFlow = StateFlowKt.MutableStateFlow(false);
    private static final MutableStateFlow<Boolean> sFlashlightEnabledFlow = StateFlowKt.MutableStateFlow(false);
    private static final MutableStateFlow<Boolean> sGlyphsEnabledFlow = StateFlowKt.MutableStateFlow(true);
    private static final MutableStateFlow<Boolean> sBroadcastEnabledFlow = StateFlowKt.MutableStateFlow(false);
    private static final MutableStateFlow<Boolean> sOverlayEnabledFlow = StateFlowKt.MutableStateFlow(false);
    private static final MutableStateFlow<Boolean> sEdgeEnabledFlow = StateFlowKt.MutableStateFlow(false);
    private static final MutableStateFlow<Boolean> sLensEnabledFlow = StateFlowKt.MutableStateFlow(false);
    private static final MutableStateFlow<Float> sHapticMotorIntensityFlow = StateFlowKt.MutableStateFlow(0f);
    private static final MutableStateFlow<Float> sFlashlightMotorIntensityFlow = StateFlowKt.MutableStateFlow(0f);
    private static final MutableStateFlow<Float> sPhone3aLiteMotorIntensityFlow = StateFlowKt.MutableStateFlow(0f);
    private static final MutableStateFlow<Float> sHapticRawPeakFlow = StateFlowKt.MutableStateFlow(0f);
    private static final MutableStateFlow<Float> sFlashlightRawPeakFlow = StateFlowKt.MutableStateFlow(0f);
    private static final MutableStateFlow<Boolean> sHapticBeatFlow = StateFlowKt.MutableStateFlow(false);
    private static final MutableStateFlow<Boolean> sFlashlightBeatFlow = StateFlowKt.MutableStateFlow(false);

    public StateFlow<Boolean> isRunningFlow() { return sIsRunningFlow; }
    public StateFlow<Boolean> hapticEnabledFlow() { return sHapticEnabledFlow; }
    public StateFlow<Boolean> flashlightEnabledFlow() { return sFlashlightEnabledFlow; }
    public StateFlow<Boolean> glyphsEnabledFlow() { return sGlyphsEnabledFlow; }
    public StateFlow<Boolean> broadcastEnabledFlow() { return sBroadcastEnabledFlow; }
    public StateFlow<Boolean> overlayEnabledFlow() { return sOverlayEnabledFlow; }
    public StateFlow<Boolean> edgeEnabledFlow() { return sEdgeEnabledFlow; }
    public StateFlow<Boolean> lensEnabledFlow() { return sLensEnabledFlow; }
    public static StateFlow<Float> hapticMotorIntensityFlow() { return sHapticMotorIntensityFlow; }
    public static StateFlow<Float> flashlightMotorIntensityFlow() { return sFlashlightMotorIntensityFlow; }
    public static StateFlow<Float> phone3aLiteMotorIntensityFlow() { return sPhone3aLiteMotorIntensityFlow; }
    public static StateFlow<Float> hapticRawPeakFlow() { return sHapticRawPeakFlow; }
    public static StateFlow<Float> flashlightRawPeakFlow() { return sFlashlightRawPeakFlow; }
    public static StateFlow<Boolean> hapticBeatFlow() { return sHapticBeatFlow; }
    public static StateFlow<Boolean> flashlightBeatFlow() { return sFlashlightBeatFlow; }
    public static boolean isRunning() { return sIsRunning; }

    public StateFlow<java.util.Map<InetAddress, Integer>> getConnectedClientsFlow() {
        if (mUdpSync != null) {
            return mUdpSync.getClientIps();
        }
        return StateFlowKt.MutableStateFlow(java.util.Collections.emptyMap());
    }

    public UdpNetworkSync getUdpSync() {
        return mUdpSync;
    }

    public CaptureSource getCaptureSource() {
        return mCaptureSource;
    }

    public boolean isSlaveDevice() {
        return (mCaptureSource == CaptureSource.NETWORK) || (mUdpSync != null && mUdpSync.isListening());
    }

    private void setRunning(boolean running) {
        boolean wasRunning = sIsRunning;
        sIsRunning = running;
        sIsRunningFlow.setValue(running);
        if (running) {
            IdleBreathingService.requestStop(this);
            acquireStreamingLocks();
        } else {
            releaseStreamingLocks();
        }

        SharedPreferences prefs = getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE);
        prefs.edit().putBoolean(PREF_KEY_SHOULD_BE_RUNNING, running).apply();
        if (running) {
            prefs.edit().putString(PREF_KEY_LAST_CAPTURE_SOURCE, mCaptureSource.name()).apply();
        }

        requestWidgetRefresh(this);
        requestTileRefresh(this);

        if (mWorkerHandler != null) {
            if (running && !wasRunning) {
                mWorkerHandler.post(this::ensureGlyphSession);
            } else if (!running && wasRunning) {
                mWorkerHandler.post(this::clearGlyphSession);
            }
        }

        if (!running) {
            sHapticMotorIntensityFlow.setValue(0f);
            sFlashlightMotorIntensityFlow.setValue(0f);
            sHapticRawPeakFlow.setValue(0f);
            sFlashlightRawPeakFlow.setValue(0f);
            sHapticBeatFlow.setValue(false);
            sFlashlightBeatFlow.setValue(false);
        }
        if (running && !wasRunning) {
            mMainHandler.removeCallbacks(mIdlePulseRunnable);
            mMainHandler.post(mIdlePulseRunnable);
        }
    }
    public static AudioCaptureService sInstance = null;

    private final IBinder mBinder = new LocalBinder();
    private final Object mCaptureLock = new Object();
    private final MediaProjection.Callback mProjectionCallback = new MediaProjection.Callback() {
        @Override public void onStop() {
            Log.i(TAG, "MediaProjection session stopped by system");
            synchronized (mCaptureLock) {
                if (mProjection != null) {
                    try {
                        mProjection.unregisterCallback(this);
                    } catch (Exception ignored) {}
                    mProjection = null;
                }
                stopCaptureLocked(true);
            }
        }
    };
    private final GlyphManager.Callback mGlyphCallback = new GlyphManager.Callback() {
        @Override public void onServiceConnected(ComponentName name) {
            mGMConnected = true;
            registerGlyphManager();
            ensureGlyphSession();
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            mGMConnected = false;
            mSessionOpen = false;
        }
    };

    private final GlyphMatrixManager.Callback mGlyphMatrixCallback = new GlyphMatrixManager.Callback() {
        @Override public void onServiceConnected(ComponentName name) {
            mGMMConnected = true;
            registerGlyphMatrixManager();
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            mGMMConnected = false;
        }
    };

    private void registerGlyphManager() {
        if (mGM == null || !mGMConnected || mSelectedDevice == DeviceProfile.DEVICE_UNKNOWN) return;
        String deviceStr = switch (mSelectedDevice) {
            case DeviceProfile.DEVICE_NP1 -> Glyph.DEVICE_20111;
            case DeviceProfile.DEVICE_NP2 -> Glyph.DEVICE_22111;
            case DeviceProfile.DEVICE_NP2A -> Build.MODEL.contains("23113") ? "23113" : Glyph.DEVICE_23111;
            case DeviceProfile.DEVICE_NP3A -> Glyph.DEVICE_24111;
            case DeviceProfile.DEVICE_NP4A -> Glyph.DEVICE_25111;
            case DeviceProfile.DEVICE_NP4APRO -> Glyph.DEVICE_25111p;
            case DeviceProfile.DEVICE_NP3 -> Glyph.DEVICE_23112;
            case DeviceProfile.DEVICE_NP4B -> "26111";
            case DeviceProfile.DEVICE_NP3ALITE -> Build.MODEL != null && Build.MODEL.contains("A001T") ? Build.MODEL : "A001T";
            default -> Glyph.DEVICE_25111;
        };
        try {
            mGM.register(deviceStr);
        } catch (Exception e) {
            Log.e(TAG, "Failed to register GlyphManager", e);
        }
    }

    private void registerGlyphMatrixManager() {
        if (mGMM == null || !mGMMConnected || mSelectedDevice == DeviceProfile.DEVICE_UNKNOWN) return;
        try {
            if (mSelectedDevice == DeviceProfile.DEVICE_NP3) mGMM.register(Glyph.DEVICE_23112);
            else if (mSelectedDevice == DeviceProfile.DEVICE_NP4APRO) mGMM.register(Glyph.DEVICE_25111p);
        } catch (Exception e) {
            Log.e(TAG, "Failed to register GlyphMatrixManager", e);
        }
    }

    private HandlerThread mWorkerThread;
    private Handler mWorkerHandler;
    private AudioManager mAudioManager;
    private GlyphManager mGM;
    private GlyphMatrixManager mGMM;
    private volatile boolean mGMConnected = false;
    private volatile boolean mGMMConnected = false;
    private volatile boolean mSessionOpen = false;
    private MediaProjection mProjection;
    private AudioRecord mAudioRecord;
    private Visualizer mVisualizer;
    private final ArrayDeque<PendingFrame> mVisualizerPendingFrames = new ArrayDeque<>();
    private ExecutorService mCaptureExecutor;
    private volatile boolean mCapturing = false;
    private volatile AudioProcessor.VisualizerConfig mVisualizerConfig;
    private String mPresetKey = DEFAULT_PRESET_KEY;
    private List<String> mAvailablePresetKeys = Collections.emptyList();
    private int mSelectedDevice = DeviceProfile.DEVICE_UNKNOWN;
    private volatile int mLatencyCompensationMs = 0;
    private final AtomicInteger mPresetConfigVersion = new AtomicInteger(0);
    private volatile float mGamma = DEFAULT_GAMMA;
    private volatile int mMaxBrightness = 4095;

    private boolean mIdleBreathingEnabled = false;
    private PowerManager.WakeLock mIdleBreathingWakeLock;
    private volatile long mLastActivityTimeMs = 0L;
    private volatile boolean mLastHasActivity = false;
    private boolean mOverlayEnabled = false;
    private boolean mEdgeVisualizerEnabled = false;
    private boolean mLensVisualizerEnabled = false;
    private Set<String> mOverlayAppBlacklist = new HashSet<>();
    private boolean mBlacklistSuppressed = false;
    private String mLastForegroundPackage = null;
    private boolean mForegroundCheckScheduled = false;

    public static boolean hasUsageStatsPermission(Context context) {
        try {
            AppOpsManager appOps = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
            int mode;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                mode = appOps.unsafeCheckOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        android.os.Process.myUid(),
                        context.getPackageName()
                );
            } else {
                mode = appOps.checkOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        android.os.Process.myUid(),
                        context.getPackageName()
                );
            }
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) {
            return false;
        }
    }

    private String getForegroundPackageName() {
        try {
            UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return mLastForegroundPackage;

            long now = System.currentTimeMillis();
            UsageEvents events = usm.queryEvents(now - 120000, now);
            String latestPackage = null;
            long latestTimestamp = 0;

            if (events != null) {
                UsageEvents.Event event = new UsageEvents.Event();
                while (events.hasNextEvent()) {
                    events.getNextEvent(event);
                    int type = event.getEventType();
                    if (event.getTimeStamp() >= latestTimestamp) {
                        if (type == UsageEvents.Event.MOVE_TO_FOREGROUND || type == 7 /* ACTIVITY_RESUMED */) {
                            latestTimestamp = event.getTimeStamp();
                            latestPackage = event.getPackageName();
                        } else if (type == UsageEvents.Event.MOVE_TO_BACKGROUND || type == 24 /* ACTIVITY_PAUSED */ || type == 23 /* ACTIVITY_STOPPED */) {
                            if (event.getPackageName().equals(latestPackage)) {
                                latestTimestamp = event.getTimeStamp();
                                latestPackage = null;
                            }
                        }
                    }
                }
            }

            if (latestPackage != null) {
                mLastForegroundPackage = latestPackage;
                Log.d(TAG, "Detected foreground app via events: " + latestPackage);
                return latestPackage;
            }

            List<UsageStats> stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 3600000, now);
            if (stats != null && !stats.isEmpty()) {
                long mostRecentTime = 0;
                String recentPkg = null;
                for (UsageStats stat : stats) {
                    if (stat.getLastTimeUsed() > mostRecentTime) {
                        mostRecentTime = stat.getLastTimeUsed();
                        recentPkg = stat.getPackageName();
                    }
                }
                if (recentPkg != null) {
                    mLastForegroundPackage = recentPkg;
                    Log.d(TAG, "Detected foreground app via usage stats: " + recentPkg);
                    return recentPkg;
                }
            }

            return mLastForegroundPackage;
        } catch (Exception e) {
            Log.e(TAG, "Error querying foreground package", e);
            return mLastForegroundPackage;
        }
    }

    private final Runnable mForegroundCheckRunnable = new Runnable() {
        @Override
        public void run() {
            mForegroundCheckScheduled = false;
            if (!mCapturing || mOverlayAppBlacklist.isEmpty() ||
                (!mOverlayEnabled && !mEdgeVisualizerEnabled && !mLensVisualizerEnabled)) {
                if (mBlacklistSuppressed) {
                    mBlacklistSuppressed = false;
                    updateOverlayVisibility();
                }
                return;
            }

            checkForegroundAppInternal();

            if (mWorkerHandler != null) {
                mForegroundCheckScheduled = true;
                mWorkerHandler.postDelayed(this, 500);
            }
        }
    };

    private void scheduleForegroundCheckIfNeeded() {
        if (mWorkerHandler != null && !mForegroundCheckScheduled && mCapturing &&
            !mOverlayAppBlacklist.isEmpty() &&
            (mOverlayEnabled || mEdgeVisualizerEnabled || mLensVisualizerEnabled)) {
            mForegroundCheckScheduled = true;
            mWorkerHandler.post(mForegroundCheckRunnable);
        }
    }

    private void checkForegroundAppInternal() {
        if (!hasUsageStatsPermission(this)) {
            Log.w(TAG, "Usage stats permission not granted, blacklist suppression inactive");
            if (mBlacklistSuppressed) {
                mBlacklistSuppressed = false;
                updateOverlayVisibility();
            }
            return;
        }

        String currentFgPackage = getForegroundPackageName();
        boolean isBlacklisted = currentFgPackage != null && mOverlayAppBlacklist.contains(currentFgPackage);
        Log.d(TAG, "Current foreground: " + currentFgPackage + ", blacklisted: " + isBlacklisted + ", suppressed: " + mBlacklistSuppressed);

        if (isBlacklisted != mBlacklistSuppressed) {
            mBlacklistSuppressed = isBlacklisted;
            updateOverlayVisibility();
        }
    }

    public void setOverlayAppBlacklist(Set<String> set) {
        mOverlayAppBlacklist = set != null ? new HashSet<>(set) : new HashSet<>();
        SharedPreferences prefs = getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE);
        prefs.edit().putStringSet("overlay_app_blacklist", new HashSet<>(mOverlayAppBlacklist)).apply();
        if (mWorkerHandler != null) {
            mWorkerHandler.post(this::scheduleForegroundCheckIfNeeded);
        }
    }
    private int mNotificationSwipeCount = 0;
    private IconCompat mNotificationIcon;
    public volatile float mLensVisualizerRadius = 40f;
    public volatile float mLensVisualizerWidth = 0f;
    public volatile float mLensVisualizerX = 540f;
    public volatile float mLensVisualizerY = 72f;
    public volatile float mLensVisualizerBarWidth = 3f;
    public volatile float mLensVisualizerMaxHeight = 20f;
    public volatile int mLensVisualizerBarCount = 24;
    public volatile float mLensVisualizerSensitivity = 1.0f;
    public volatile float mLensGlowBlurRadius = 24f;
    public volatile int mLensColor = android.graphics.Color.WHITE;
    public volatile float mLensOpacity = 1.0f;

    public void setLensVisualizerEnabled(boolean enabled) {
        mLensVisualizerEnabled = enabled;
        sLensEnabledFlow.setValue(enabled);
        updateOverlayVisibility();
        requestWidgetRefresh();
        refreshNotification();
    }
    public void setLensVisualizerRadius(float r) { mLensVisualizerRadius = r; updateUnifiedProperties(); }
    public void setLensVisualizerWidth(float w) { mLensVisualizerWidth = w; updateUnifiedProperties(); }
    public void setLensVisualizerX(float x) { mLensVisualizerX = x; updateUnifiedProperties(); }
    public void setLensVisualizerY(float y) { mLensVisualizerY = y; updateUnifiedProperties(); }
    public void setLensVisualizerBarWidth(float w) { mLensVisualizerBarWidth = w; updateUnifiedProperties(); }
    public void setLensVisualizerMaxHeight(float h) { mLensVisualizerMaxHeight = h; updateUnifiedProperties(); }
    public void setLensVisualizerBarCount(int c) { mLensVisualizerBarCount = c; updateUnifiedProperties(); }
    public void setLensVisualizerSensitivity(float s) { mLensVisualizerSensitivity = s; updateUnifiedProperties(); }
    public void setLensGlowBlurRadius(float radius) { mLensGlowBlurRadius = radius; updateUnifiedProperties(); }
    public void setLensGlowSmooth(boolean smooth) { mLensGlowSmooth = smooth; updateUnifiedProperties(); }
    public void setLensColor(int color) { mLensColor = color; updateUnifiedProperties(); }
    public void setLensOpacity(float opacity) { mLensOpacity = opacity; updateUnifiedProperties(); }
    
    private int mOverlayWidth = 120;
    public volatile int mOverlayBarCount = 16;
    private float mEmulateHdrOpacity = 0f;
    private int mOverlayHeight = 12;
    private int mOverlayHeightBottom = 12;
    private int mOverlayYOffset = 2;
    private float mOverlaySensitivity = 1.0f;
    private float mOverlaySensitivityBottom = 1.0f;
    private float mOverlayGlowBlurRadius = 24f;
    private boolean mOverlayGlowSmooth = true;
    private boolean mOverlayTopEnabled = true;
    private boolean mOverlayBottomEnabled = false;
    private int mOverlayColor = android.graphics.Color.WHITE;
    private float mOverlayOpacity = 1.0f;
    public boolean mRoundedBarsEnabled = false;
    private VisualizerStyle mOverlayStyle = VisualizerStyle.BARS;
    private VisualizerStyle mEdgeStyle = VisualizerStyle.GLOW;
    private VisualizerStyle mLensStyle = VisualizerStyle.BARS;

    private int mEdgeThickness = 12;
    private float mEdgeSensitivity = 1.0f;
    private float mEdgeGlowBlurRadius = 24f;
    private boolean mEdgeGlowSmooth = true;
    private boolean mLensGlowSmooth = true;
    private int mEdgeBarCountHoriz = 45;
    private int mEdgeBarCountVert = 45;
    private float mEdgeCornerRadius = 0f;
    private boolean mEdgeTopEnabled = true;
    private boolean mEdgeBottomEnabled = true;
    private int mEdgeColor = android.graphics.Color.WHITE;
    private float mEdgeOpacity = 1.0f;

    // --- Gradient Glow Mode Properties ---
    private String mVisualizerColorType = "solid";
    private int[] mOverlayGradientColors = new int[] { 0xFFD71921, 0xFF330000, 0xFFFFFFFF };
    private int[] mEdgeGradientColors = new int[] { 0xFFD71921, 0xFF330000, 0xFFFFFFFF };
    private int[] mLensGradientColors = new int[] { 0xFFD71921, 0xFF330000, 0xFFFFFFFF };
    private boolean mGradientSpinToBeat = true;
    private float mGradientSmoothness = 0.7f;
    private float mGradientPhase = 0f;
    private final BeatDetector mGradientBeatDetector = new BeatDetector();

    public void setVisualizerColorType(String type) {
        this.mVisualizerColorType = type;
        updateUnifiedProperties();
    }

    public void setOverlayGradientColors(int[] colors) {
        if (colors != null && colors.length > 0) {
            this.mOverlayGradientColors = colors;
        }
        updateUnifiedProperties();
    }

    public void setEdgeGradientColors(int[] colors) {
        if (colors != null && colors.length > 0) {
            this.mEdgeGradientColors = colors;
        }
        updateUnifiedProperties();
    }

    public void setLensGradientColors(int[] colors) {
        if (colors != null && colors.length > 0) {
            this.mLensGradientColors = colors;
        }
        updateUnifiedProperties();
    }

    public void setGradientSpinToBeat(boolean spin) {
        this.mGradientSpinToBeat = spin;
        updateUnifiedProperties();
    }

    public void setGradientSmoothness(float smoothness) {
        this.mGradientSmoothness = smoothness;
        updateUnifiedProperties();
    }

    private UnifiedVisualizerView mUnifiedVisualizerView;
    private WindowManager.LayoutParams mUnifiedLayoutParams;
    private WindowManager mWindowManager;
    private volatile boolean mScreenOn = true;
    private BroadcastReceiver mScreenReceiver;

    private volatile boolean mHapticEnabled = false;
    private boolean mHasHapticMotor = false;
    private boolean mHasFlashlight = false;
    private String mNotifButton1 = "glyphs";
    private String mNotifButton2 = "haptics";
    private String mNotifButton3 = "torch";
    private volatile HapticMode mHapticMode = HapticMode.BEAT_DETECTION;
    private volatile BeatEngineMode mHapticBeatEngineMode = BeatEngineMode.SMOOTH;
    private volatile int mHapticPulseDurationMs = 40;
    private volatile float mHapticMinHz = 70;
    private volatile float mHapticMaxHz = 130;
    private volatile AudioProcessor.FrequencyRange mHapticRange;
    private volatile float mHapticMultiplier = 1.0f;
    private volatile float mHapticAudioGain = 1.0f;
    private volatile float mHapticGamma = 2.0f;
    private volatile float mHapticBeatSensitivity = 1.0f;
    private volatile float mHapticBeatGamma = 12.0f;

    private AudioProcessor.FrequencyRange mUiRange;

    private volatile boolean mFlashlightEnabled = false;
    private volatile TorchMode mFlashlightMode = TorchMode.BEAT_DETECTION;
    private volatile BeatEngineMode mFlashlightBeatEngineMode = BeatEngineMode.SMOOTH;
    private volatile int mFlashlightPulseDurationMs = 40;
    private volatile float mFlashlightMinHz = 70;
    private volatile float mFlashlightMaxHz = 130;
    private volatile AudioProcessor.FrequencyRange mFlashlightRange;
    private volatile float mFlashlightThreshold = 0.8f;
    private volatile float mFlashlightBeatSensitivity = 1.0f;
    private volatile float mFlashlightSpeedMs = 90f;
    private volatile float mFlashlightBeatGamma = 12.0f;
    private volatile int mFlashlightIntensityLevels = 1;
    private volatile Integer mFlashlightSpoofLevels = null;
    private volatile int mFlashlightMaxIntensity = -1;

    private volatile float mSensitivityInternal = 1.0f;
    private volatile float mSensitivityMic = 1.0f;
    private volatile float mSensitivityRoot = 1.0f;
    private volatile float mSensitivityVizualizer = 1.0f;
    private volatile float mHqBackgroundNoiseInternal = 1.0f;
    private volatile float mHqBackgroundNoiseMic = 1.0f;
    private volatile float mHqBackgroundNoiseRoot = 1.0f;
    private volatile float mHqBackgroundNoiseVizualizer = 1.0f;
    private volatile float mHqPunchinessInternal = 1.0f;
    private volatile float mHqPunchinessMic = 1.0f;
    private volatile float mHqPunchinessRoot = 1.0f;
    private volatile float mHqPunchinessVizualizer = 1.0f;

    public void setSourceHqBackgroundNoise(CaptureSource source, float value) {
        float v = Math.max(0.5f, Math.min(2.0f, value));
        if (source == CaptureSource.INTERNAL) mHqBackgroundNoiseInternal = v;
        else if (source == CaptureSource.MIC) mHqBackgroundNoiseMic = v;
        else if (source == CaptureSource.ROOT) mHqBackgroundNoiseRoot = v;
        else if (source == CaptureSource.VIZUALIZER) mHqBackgroundNoiseVizualizer = v;

        if (source == mCaptureSource && mAudioProcessor != null) {
            mAudioProcessor.setHqBackgroundNoise(v);
        }
    }

    public float getHqBackgroundNoiseForSource(CaptureSource source) {
        if (source == CaptureSource.INTERNAL) return mHqBackgroundNoiseInternal;
        if (source == CaptureSource.MIC) return mHqBackgroundNoiseMic;
        if (source == CaptureSource.ROOT) return mHqBackgroundNoiseRoot;
        if (source == CaptureSource.VIZUALIZER) return mHqBackgroundNoiseVizualizer;
        return 1.0f;
    }

    public void setSourceHqPunchiness(CaptureSource source, float value) {
        float v = Math.max(0.5f, Math.min(2.0f, value));
        if (source == CaptureSource.INTERNAL) mHqPunchinessInternal = v;
        else if (source == CaptureSource.MIC) mHqPunchinessMic = v;
        else if (source == CaptureSource.ROOT) mHqPunchinessRoot = v;
        else if (source == CaptureSource.VIZUALIZER) mHqPunchinessVizualizer = v;

        if (source == mCaptureSource && mAudioProcessor != null) {
            mAudioProcessor.setHqPunchiness(v);
        }
    }

    public float getHqPunchinessForSource(CaptureSource source) {
        if (source == CaptureSource.INTERNAL) return mHqPunchinessInternal;
        if (source == CaptureSource.MIC) return mHqPunchinessMic;
        if (source == CaptureSource.ROOT) return mHqPunchinessRoot;
        if (source == CaptureSource.VIZUALIZER) return mHqPunchinessVizualizer;
        return 1.0f;
    }

    public void setSourceSensitivity(CaptureSource source, float value) {
        float max = (source == CaptureSource.MIC) ? 6.0f : 3.0f;
        float v = Math.max(0.5f, Math.min(max, value));
        if (source == CaptureSource.INTERNAL) mSensitivityInternal = v;
        else if (source == CaptureSource.MIC) mSensitivityMic = v;
        else if (source == CaptureSource.ROOT) mSensitivityRoot = v;
        else if (source == CaptureSource.VIZUALIZER) mSensitivityVizualizer = v;
    }

    public float getSensitivityForSource(CaptureSource source) {
        if (source == CaptureSource.INTERNAL) return mSensitivityInternal;
        if (source == CaptureSource.MIC) return mSensitivityMic;
        if (source == CaptureSource.ROOT) return mSensitivityRoot;
        if (source == CaptureSource.VIZUALIZER) return mSensitivityVizualizer;
        return 1.0f;
    }

    private ContinuousHapticEngine mContinuousHapticEngine;
    private BeatDetectionHapticEngine mBeatDetectionEngine;
    private OneGlyphController mOneGlyphController;
    private FlashlightEngine mFlashlightEngine;
    private FlashlightEngine mPhone3aLiteEngine;

    private volatile TorchMode mPhone3aLiteMode = TorchMode.BEAT_DETECTION;
    private volatile BeatEngineMode mPhone3aLiteBeatEngineMode = BeatEngineMode.SMOOTH;
    private volatile int mPhone3aLitePulseDurationMs = 40;
    private volatile float mPhone3aLiteMinHz = 70;
    private volatile float mPhone3aLiteMaxHz = 130;
    private volatile AudioProcessor.FrequencyRange mPhone3aLiteRange;
    private volatile float mPhone3aLiteThreshold = 0.8f;
    private volatile float mPhone3aLiteBeatSensitivity = 1.0f;
    private volatile float mPhone3aLiteBeatGamma = 12.0f;

    public void setPhone3aLiteFreqRange(float min, float max) {
        mPhone3aLiteMinHz = min;
        mPhone3aLiteMaxHz = max;
        mPhone3aLiteRange = new AudioProcessor.FrequencyRange(min, max);
    }
    public void setPhone3aLiteThreshold(float t) {
        mPhone3aLiteThreshold = t;
        if (mPhone3aLiteEngine != null) mPhone3aLiteEngine.setFlashlightThreshold(t);
    }
    public void setPhone3aLiteMode(TorchMode m) {
        mPhone3aLiteMode = m;
        if (mPhone3aLiteEngine != null) mPhone3aLiteEngine.setTorchMode(m);
    }
    public void setPhone3aLiteBeatEngineMode(BeatEngineMode m) {
        mPhone3aLiteBeatEngineMode = m;
        if (mPhone3aLiteEngine != null) mPhone3aLiteEngine.setBeatEngineMode(m);
    }
    public void setPhone3aLitePulseDurationMs(int ms) {
        mPhone3aLitePulseDurationMs = ms;
        if (mPhone3aLiteEngine != null) mPhone3aLiteEngine.setPulseDurationMs(ms);
    }
    public void setPhone3aLiteBeatSensitivity(float s) {
        mPhone3aLiteBeatSensitivity = s;
        if (mPhone3aLiteEngine != null) mPhone3aLiteEngine.setFlashlightBeatSensitivity(s);
    }
    public void setPhone3aLiteBeatGamma(float g) {
        mPhone3aLiteBeatGamma = g;
        if (mPhone3aLiteEngine != null) mPhone3aLiteEngine.setFlashlightBeatGamma(g);
    }
    private AudioProcessor mAudioProcessor;
    private GlyphRenderer mGlyphRenderer;
    private UdpNetworkSync mUdpSync;
    private boolean mBroadcastEnabled = false;
    private PowerManager.WakeLock mStreamingWakeLock;
    private WifiManager.WifiLock mWifiLock;

    private synchronized void acquireStreamingLocks() {
        try {
            if (mStreamingWakeLock == null) {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                if (pm != null) {
                    mStreamingWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BNMV:StreamingWakeLock");
                    mStreamingWakeLock.setReferenceCounted(false);
                }
            }
            if (mStreamingWakeLock != null && !mStreamingWakeLock.isHeld()) {
                mStreamingWakeLock.acquire();
                Log.i(TAG, "Acquired streaming WakeLock");
            }

            if (mWifiLock == null) {
                WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                if (wm != null) {
                    mWifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "BNMV:WifiLock");
                    mWifiLock.setReferenceCounted(false);
                }
            }
            if (mWifiLock != null && !mWifiLock.isHeld()) {
                mWifiLock.acquire();
                Log.i(TAG, "Acquired streaming WifiLock");
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to acquire streaming locks", e);
        }
    }

    private synchronized void releaseStreamingLocks() {
        try {
            if (mStreamingWakeLock != null && mStreamingWakeLock.isHeld()) {
                mStreamingWakeLock.release();
                Log.i(TAG, "Released streaming WakeLock");
            }
            if (mWifiLock != null && mWifiLock.isHeld()) {
                mWifiLock.release();
                Log.i(TAG, "Released streaming WifiLock");
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to release streaming locks", e);
        }
    }
    // Accessed by the capture thread and the main-handler fallback loop.
    private volatile long mLastSendMs = 0L;
    private long mCaptureStartTimeMs = 0L;
    private volatile int[] mLatestRawFFT = new int[512];
    private volatile boolean mIsSilent = true;
    private int[] mPreviousRawFFT = new int[512];
    private volatile float mLatestUiPeakDiff = 0f;
    private final Object mFftLock = new Object();

    public int[] getLatestRawFFT() { synchronized (mFftLock) { return mLatestRawFFT; } }
    public int[] getLatestMagnitudes() { return getLatestRawFFT(); }

    public float[] getCurrentLightState() {
        if (mSelectedDevice == DeviceProfile.DEVICE_NP3ALITE) {
            return new float[] { sPhone3aLiteMotorIntensityFlow.getValue() };
        }
        if (mGlyphRenderer != null) return mGlyphRenderer.getCurrentLightState();
        return new float[0];
    }

    private final Map<String, AudioProcessor.VisualizerConfig> mPresetConfigCache = new HashMap<>();
    private final Map<String, GlyphRenderer> mPresetRendererCache = new HashMap<>();

    public float[] getLightStateForPreset(String presetKey) {
        if (presetKey == null) return new float[0];
        if (presetKey.equals(mPresetKey)) {
            return getCurrentLightState();
        }
        try {
            AudioProcessor.VisualizerConfig config = mPresetConfigCache.get(presetKey);
            if (config == null) {
                config = loadVisualizerConfig(presetKey, mCurrentSampleRate);
                mPresetConfigCache.put(presetKey, config);
            }
            GlyphRenderer renderer = mPresetRendererCache.get(presetKey);
            if (renderer == null) {
                renderer = new GlyphRenderer(mGamma, mIdleBreathingEnabled, mSelectedDevice);
                renderer.resetState(config);
                mPresetRendererCache.put(presetKey, renderer);
            }
            int[] fft = getLatestRawFFT();
            long now = SystemClock.elapsedRealtime();
            renderer.processFrame(fft, config, now, mIsSilent);
            return renderer.getCurrentLightState();
        } catch (Exception e) {
            return new float[0];
        }
    }
    public boolean isVisualizerRunning() { return sIsRunning; }
    public boolean isOverlayVisualizerActive() {
        return mCapturing && (mOverlayEnabled || mEdgeVisualizerEnabled || mLensVisualizerEnabled);
    }

    private boolean mIsAppInForeground = false;
    public void setAppInForeground(boolean foreground) {
        mIsAppInForeground = foreground;
        if (mWorkerHandler != null) {
            mWorkerHandler.post(() -> {
                if (foreground) {
                    if (!mSessionOpen && mMaxBrightness > 0) ensureGlyphSession();
                }
            });
        }
    }

    public float getLatestHapticPeak() {
        int[] fft = getLatestRawFFT();
        if (mHapticRange == null) return 0f;
        int max = 0;
        for (int i = mHapticRange.logBinLo; i <= mHapticRange.logBinHi; i++) if (fft[i] > max) max = fft[i];
        return max / 4095f;
    }

    public float getLatestUiPeak() {
        return mLatestUiPeakDiff;
    }

    public float getLatestFlashlightPeak() {
        int[] fft = getLatestRawFFT();
        if (mFlashlightRange == null) return 0f;
        int max = 0;
        for (int i = mFlashlightRange.logBinLo; i <= mFlashlightRange.logBinHi; i++) if (fft[i] > max) max = fft[i];
        return max / 4095f;
    }

    public long getCaptureDurationMs() { if (!sIsRunning || mCaptureStartTimeMs == 0) return 0; return SystemClock.elapsedRealtime() - mCaptureStartTimeMs; }
    private long mLastNotifUpdateMs = 0L;
    private final Handler mMainHandler = new Handler(android.os.Looper.getMainLooper());
    private final Runnable mIdlePulseRunnable = new Runnable() {
        @Override public void run() {
            if (sIsRunning) {
                long now = SystemClock.elapsedRealtime();
                if (now - mLastNotifUpdateMs >= 1000) { 
                    mLastNotifUpdateMs = now;
                    if (sIsRunning && mMaxBrightness > 0) {
                        mWorkerHandler.post(AudioCaptureService.this::ensureGlyphSession);
                    }
                }

                if (now % 10000 < 100) {
                    Log.i(TAG, "Service Pulse: Broadcaster=" + mBroadcastEnabled + ", Clients=" + (mUdpSync != null ? mUdpSync.getClientIps().getValue().size() : 0));
                }

                synchronized (mVisualizerPendingFrames) {
                    dispatchDueFrames(mVisualizerPendingFrames);
                }

                if (now - mLastSendMs >= MIN_SEND_INTERVAL_MS) {
                    if (mScreenOn) {
                        if ("gradient".equals(mVisualizerColorType) && mGradientSpinToBeat && mLatestRawFFT != null && mLatestRawFFT.length > 0) {
                            if (mGradientBeatDetector.detect(mLatestRawFFT, 0, 15)) {
                                mGradientPhase = (mGradientPhase + 0.08f) % 1.0f;
                                updateUnifiedProperties();
                            }
                        }
                        UnifiedVisualizerView v = mUnifiedVisualizerView;
                        if (v != null) v.updateMagnitudes(mLatestRawFFT);
                    }

                    processFrame(mLatestRawFFT, mVisualizerConfig, mPresetConfigVersion.get(), mIsSilent);
                }

                mMainHandler.postDelayed(this, 16);
            }
        }
    };

    private final AudioDeviceCallback mAudioDeviceCallback = new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] added) { refreshLatencyForCurrentAudioRoute(); }
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) { refreshLatencyForCurrentAudioRoute(); }
    };

    private void applyEffectiveMaxBrightness() {
        int effective = (mSelectedDevice == DeviceProfile.DEVICE_UNKNOWN) ? 0 : mMaxBrightness;
        if (mGlyphRenderer != null) mGlyphRenderer.setMaxBrightness(effective);
    }

    private static final class PendingFrame {
        final int[] fftraw;
        final AudioProcessor.VisualizerConfig config;
        final int configVersion;
        final long dueAtMs;
        final boolean isSilent;

        PendingFrame(int[] fftraw, AudioProcessor.VisualizerConfig config, int configVersion, long dueAtMs, boolean isSilent) {
            this.fftraw = fftraw;
            this.config = config;
            this.configVersion = configVersion;
            this.dueAtMs = dueAtMs;
            this.isSilent = isSilent;
        }
    }

    public static final class PresetInfo {
        public final String key;
        public final String name;
        public final String description;
        public PresetInfo(String key, String name, String description) {
            this.key = key;
            this.name = name;
            this.description = description;
        }
    }

    public static List<PresetInfo> loadPresetInfos(Context c, int deviceType) {
        if (deviceType == DeviceProfile.DEVICE_UNKNOWN) return Collections.emptyList();
        try {
            JSONObject root = loadZonesConfigRoot(c);
            String pm = phoneModelForDevice(deviceType);
            List<String> keys = getPresetKeysForPhoneModel(root, pm);
            if (keys.isEmpty()) {
                keys = getAllPresetKeys(root);
            }
            return buildPresetInfos(c, root, keys);
        } catch (Exception e) {
            Log.e(TAG, "Failed to load preset infos", e);
            return Collections.emptyList();
        }
    }

    public class LocalBinder extends Binder { public AudioCaptureService getService() { return AudioCaptureService.this; } }

    private AudioDeviceManager mAudioDeviceManager;

    @Override
    public void onCreate() {
        super.onCreate();
        Log.i(TAG, "onCreate: Service starting");
        mNotificationSwipeCount = 0;
        sInstance = this;
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        mScreenOn = (pm == null) || pm.isInteractive();
        if (pm != null) {
            mIdleBreathingWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BetterNothingMusicVisualizer:IdleBreathingWakeLock");
            mIdleBreathingWakeLock.setReferenceCounted(false);
        }

        IntentFilter screenFilter = new IntentFilter();
        screenFilter.addAction(Intent.ACTION_SCREEN_OFF);
        screenFilter.addAction(Intent.ACTION_SCREEN_ON);
        screenFilter.addAction(Intent.ACTION_USER_PRESENT);
        mScreenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null) return;
                String action = intent.getAction();
                if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                    mScreenOn = false;
                    if (mWorkerHandler != null) {
                        mWorkerHandler.post(() -> {
                            UnifiedVisualizerView v = mUnifiedVisualizerView;
                            if (v != null) v.setScreenOn(false);
                        });
                    }
                } else if (Intent.ACTION_SCREEN_ON.equals(action) || Intent.ACTION_USER_PRESENT.equals(action)) {
                    PowerManager pManager = (PowerManager) getSystemService(POWER_SERVICE);
                    mScreenOn = (pManager == null) || pManager.isInteractive();
                    if (mWorkerHandler != null) {
                        mWorkerHandler.post(() -> {
                            UnifiedVisualizerView v = mUnifiedVisualizerView;
                            if (v != null) v.setScreenOn(mScreenOn);
                        });
                    }
                }
            }
        };
        try {
            registerReceiver(mScreenReceiver, screenFilter);
        } catch (Exception e) {
            Log.e(TAG, "Failed to register screen receiver", e);
        }
        mWorkerThread = new HandlerThread("GlyphVizWorker", Process.THREAD_PRIORITY_BACKGROUND);
        mWorkerThread.start();
        mWorkerHandler = new Handler(mWorkerThread.getLooper());
        mAudioManager = getSystemService(AudioManager.class);
        if (mAudioManager != null) mAudioManager.registerAudioDeviceCallback(mAudioDeviceCallback, mWorkerHandler);
        mContinuousHapticEngine = new ContinuousHapticEngine(this);
        mBeatDetectionEngine = new BeatDetectionHapticEngine(this);
        mFlashlightEngine = new FlashlightEngine(this);
        mPhone3aLiteEngine = new FlashlightEngine(getApplicationContext(), true);
        mAudioProcessor = new AudioProcessor();
        mUdpSync = new UdpNetworkSync(this);
        mAudioDeviceManager = new AudioDeviceManager(this, this::refreshLatencyForCurrentAudioRoute);
        mSelectedDevice = DeviceProfile.detectDevice();
        mUiRange = new AudioProcessor.FrequencyRange(70f, 120f);
        mLatencyCompensationMs = loadLatencyCompensationMs(this, mSelectedDevice);
        mGamma = loadGamma(this);
        SharedPreferences appPrefs = getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE);
        mMaxBrightness = (mSelectedDevice == DeviceProfile.DEVICE_UNKNOWN) ? 0 : clampGlyphBrightness(getSafeInt(appPrefs, "max_brightness", MAX_GLYPH_BRIGHTNESS));
        mGlyphThreshold = getSafeFloat(appPrefs, "glyph_threshold", 0.0f);
        mGlyphDecaySpeed = getSafeFloat(appPrefs, "glyph_decay_speed", 0.75f);
        try {
            mCaptureSource = CaptureSource.valueOf(appPrefs.getString(
                    "capture_source", defaultCaptureSource(this).name()));
        } catch (Exception e) {
            mCaptureSource = CaptureSource.INTERNAL;
        }
        mIdleBreathingEnabled = appPrefs.getBoolean("idle_breathing_enabled", false);
        mNetworkHostIp = appPrefs.getString("network_host_ip", null);
        mNetworkHostPort = getSafeInt(appPrefs, "network_host_port", 8888);
        if (mGlyphRenderer != null) mGlyphRenderer.setAlternateMode(appPrefs.getBoolean("alternate_glyph_viz_enabled", false));
        mBroadcastEnabled = appPrefs.getBoolean("broadcast_enabled", false);
        if (mBroadcastEnabled && mUdpSync != null) {
            mUdpSync.startBroadcasting(Build.MODEL);
        }
        mOverlayEnabled = appPrefs.getBoolean("overlay_enabled", false);
        Set<String> savedBlacklist = appPrefs.getAll().containsKey("overlay_app_blacklist")
                ? appPrefs.getStringSet("overlay_app_blacklist", new HashSet<String>())
                : new HashSet<>(Arrays.asList("com.android.vending", "com.android.settings"));
        if (savedBlacklist != null) mOverlayAppBlacklist = new HashSet<>(savedBlacklist);
        mRoundedBarsEnabled = appPrefs.getBoolean("rounded_bars_enabled", false);
        try {
            mOverlayStyle = VisualizerStyle.valueOf(appPrefs.getString("overlay_style", VisualizerStyle.BARS.name()));
            mEdgeStyle = VisualizerStyle.valueOf(appPrefs.getString("edge_style", VisualizerStyle.GLOW.name()));
            mLensStyle = VisualizerStyle.valueOf(appPrefs.getString("lens_style", VisualizerStyle.BARS.name()));
        } catch (Exception e) {
            mOverlayStyle = VisualizerStyle.BARS;
            mEdgeStyle = VisualizerStyle.GLOW;
            mLensStyle = VisualizerStyle.BARS;
        }
        mOverlayWidth = getSafeInt(appPrefs, "overlay_width", 120);
        mOverlayBarCount = getSafeInt(appPrefs, "overlay_bar_count", 16);
        mEmulateHdrOpacity = getSafeFloat(appPrefs, "emulate_hdr_opacity", 0f);
        mOverlayHeight = getSafeInt(appPrefs, "overlay_height", 12);
        mOverlayYOffset = getSafeInt(appPrefs, "overlay_y_offset", 2);
        mOverlaySensitivity = getSafeFloat(appPrefs, "overlay_sensitivity", 1.0f);
        mLensVisualizerWidth = getSafeFloat(appPrefs, "lens_visualizer_width", 0f);

        AudioProcessor.ReadMethod readMethod;
        try {
            readMethod = AudioProcessor.ReadMethod.valueOf(appPrefs.getString("fft_read_method", AudioProcessor.ReadMethod.MAX.name()));
        } catch (Exception e) {
            readMethod = AudioProcessor.ReadMethod.MAX;
        }
        mAudioProcessor.setManualGain(getSafeFloat(appPrefs, "spectrum_gain", 4.0f));

        mGlyphRenderer = new GlyphRenderer(mGamma, mIdleBreathingEnabled, mSelectedDevice);
        mGlyphRenderer.setMaxBrightness(mMaxBrightness);
        mGlyphRenderer.setIdleAnimationSpeed(getSafeFloat(appPrefs, "idle_animation_speed", 1.0f));
        mHasHapticMotor = hasHapticMotor(this);
        mHasFlashlight = hasFlashlight(this);
        mHapticEnabled = mHasHapticMotor && appPrefs.getBoolean("haptic_motor_enabled", false);
        mFlashlightEnabled = mHasFlashlight && appPrefs.getBoolean("flashlight_enabled", false);
        refreshLatencyForCurrentAudioRoute();
        try {
            if (mSelectedDevice != DeviceProfile.DEVICE_UNKNOWN) {
                refreshPresetCatalog();
                if (!mAvailablePresetKeys.isEmpty()) {
                    String savedPreset = appPrefs.getString("selected_preset", null);
                    if (savedPreset != null && mAvailablePresetKeys.contains(savedPreset)) {
                        mPresetKey = savedPreset;
                    } else {
                        mPresetKey = chooseDefaultPresetKey(phoneModelForDevice(mSelectedDevice), mAvailablePresetKeys);
                    }
                    mVisualizerConfig = loadVisualizerConfig(mPresetKey, SAMPLE_RATE);
                }
            }
        } catch (Exception ignored) {}
        resetVisualizerState();
        refreshSettingsFromPrefs();
        mMainHandler.post(mIdlePulseRunnable);
    }

    private void refreshSettingsFromPrefs() {
        SharedPreferences appPrefs = getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE);
        
        mNotifButton1 = appPrefs.getString("notification_button_1", "glyphs");
        String defaultBtn2 = mHasHapticMotor ? "haptics" : "overlay";
        mNotifButton2 = appPrefs.getString("notification_button_2", defaultBtn2);
        mNotifButton3 = appPrefs.getString("notification_button_3", "torch");

        String sourceName = appPrefs.getString("capture_source", defaultCaptureSource(this).name());
        try {
            CaptureSource source = CaptureSource.valueOf(sourceName);
            if (mCaptureSource != source) {
                mCaptureSource = source;
                if (sIsRunning) restartCapture();
            }
        } catch (Exception ignored) {}

        String savedPreset = appPrefs.getString("selected_preset", null);
        if (mSelectedDevice != DeviceProfile.DEVICE_UNKNOWN && savedPreset != null && mAvailablePresetKeys != null && mAvailablePresetKeys.contains(savedPreset) && !savedPreset.equals(mPresetKey)) {
            applyPresetSelection(savedPreset);
        }

        setMaxBrightness(getSafeInt(appPrefs, "max_brightness", MAX_GLYPH_BRIGHTNESS));
        mGlyphThreshold = getSafeFloat(appPrefs, "glyph_threshold", 0.0f);
        mGlyphDecaySpeed = getSafeFloat(appPrefs, "glyph_decay_speed", 0.75f);
        setHapticMotorEnabled(mHasHapticMotor && appPrefs.getBoolean("haptic_motor_enabled", false));
        try {
            mHapticMode = HapticMode.valueOf(appPrefs.getString("haptic_mode", HapticMode.BEAT_DETECTION.name()));
        } catch (Exception ignored) {}
        try {
            mHapticBeatEngineMode = BeatEngineMode.valueOf(appPrefs.getString("haptic_beat_engine_mode", BeatEngineMode.SMOOTH.name()));
        } catch (Exception ignored) {}
        setHapticPulseDurationMs(getSafeInt(appPrefs, "haptic_pulse_duration_ms", 40));
        setHapticMultiplier(getSafeFloat(appPrefs, "haptic_multiplier", 1.0f));
        setHapticGamma(getSafeFloat(appPrefs, "haptic_gamma", 2.0f));
        setHapticBeatSensitivity(getSafeFloat(appPrefs, "haptic_beat_sensitivity", 1.0f));
        setHapticBeatGamma(getSafeFloat(appPrefs, "haptic_beat_gamma", 12.0f));
        setHapticFreqRange(getSafeFloat(appPrefs, "haptic_freq_min", 70f), getSafeFloat(appPrefs, "haptic_freq_max", 130f));
        setHapticAudioGain(getSafeFloat(appPrefs, "haptic_audio_gain", 1.0f));
        mSensitivityInternal = getSafeFloat(appPrefs, "sensitivity_internal", 1.0f);
        mSensitivityMic = getSafeFloat(appPrefs, "sensitivity_mic", 1.0f);
        mSensitivityRoot = getSafeFloat(appPrefs, "sensitivity_root", 1.0f);
        mSensitivityVizualizer = getSafeFloat(appPrefs, "sensitivity_vizualizer", 1.0f);

        setFlashlightEnabled(mHasFlashlight && appPrefs.getBoolean("flashlight_enabled", false));
        try {
            mFlashlightMode = TorchMode.valueOf(appPrefs.getString("flashlight_mode", TorchMode.BEAT_DETECTION.name()));
        } catch (Exception ignored) {}
        try {
            mFlashlightBeatEngineMode = BeatEngineMode.valueOf(appPrefs.getString("flashlight_beat_engine_mode", BeatEngineMode.SMOOTH.name()));
        } catch (Exception ignored) {}
        setFlashlightPulseDurationMs(getSafeInt(appPrefs, "flashlight_pulse_duration_ms", 40));
        setFlashlightBeatSensitivity(getSafeFloat(appPrefs, "flashlight_beat_sensitivity", 1.0f));
        setFlashlightSpeedMs(getSafeFloat(appPrefs, "flashlight_speed_ms", 80f));
        float defaultFlashlightThreshold = mFlashlightEngine.getTorchIntensityLevels() <= 1 ? 0.8f : 0.15f;
        setFlashlightThreshold(getSafeFloat(appPrefs, "flashlight_threshold", defaultFlashlightThreshold));
        setFlashlightFreqRange(getSafeFloat(appPrefs, "flashlight_freq_min", 70f), getSafeFloat(appPrefs, "flashlight_freq_max", 130f));
        setFlashlightMaxIntensity(getSafeInt(appPrefs, "flashlight_max_intensity", -1));
        setFlashlightBeatGamma(getSafeFloat(appPrefs, "flashlight_beat_gamma", 12.0f));

        try {
            mPhone3aLiteMode = TorchMode.valueOf(appPrefs.getString("phone3alite_mode", TorchMode.BEAT_DETECTION.name()));
        } catch (Exception ignored) {}
        try {
            mPhone3aLiteBeatEngineMode = BeatEngineMode.valueOf(appPrefs.getString("phone3alite_beat_engine_mode", BeatEngineMode.SMOOTH.name()));
        } catch (Exception ignored) {}
        setPhone3aLitePulseDurationMs(getSafeInt(appPrefs, "phone3alite_pulse_duration_ms", 40));
        setPhone3aLiteBeatSensitivity(getSafeFloat(appPrefs, "phone3alite_beat_sensitivity", 1.0f));
        setPhone3aLiteThreshold(getSafeFloat(appPrefs, "phone3alite_threshold", 0.8f));
        setPhone3aLiteFreqRange(getSafeFloat(appPrefs, "phone3alite_freq_min", 70f), getSafeFloat(appPrefs, "phone3alite_freq_max", 130f));
        setPhone3aLiteBeatGamma(getSafeFloat(appPrefs, "phone3alite_beat_gamma", 12.0f));
        
        mIdleBreathingEnabled = appPrefs.getBoolean("idle_breathing_enabled", false);
        if (mGlyphRenderer != null) {
            mGlyphRenderer.setAlternateMode(appPrefs.getBoolean("alternate_glyph_viz_enabled", false));
            mGlyphRenderer.setIdleBreathingEnabled(mIdleBreathingEnabled);
            mGlyphRenderer.setIdleAnimationSpeed(getSafeFloat(appPrefs, "idle_animation_speed", 1.0f));
        }
        setHighQualityAnalysis(appPrefs.getBoolean("high_quality_analysis", true));
        float legacyHqBgNoise = getSafeFloat(appPrefs, "hq_background_noise", 1.0f);
        mHqBackgroundNoiseInternal = getSafeFloat(appPrefs, "hq_background_noise_internal", legacyHqBgNoise);
        mHqBackgroundNoiseMic = getSafeFloat(appPrefs, "hq_background_noise_mic", legacyHqBgNoise);
        mHqBackgroundNoiseRoot = getSafeFloat(appPrefs, "hq_background_noise_root", legacyHqBgNoise);
        mHqBackgroundNoiseVizualizer = getSafeFloat(appPrefs, "hq_background_noise_vizualizer", legacyHqBgNoise);
        float legacyHqPunchiness = getSafeFloat(appPrefs, "hq_punchiness", 1.0f);
        mHqPunchinessInternal = getSafeFloat(appPrefs, "hq_punchiness_internal", legacyHqPunchiness);
        mHqPunchinessMic = getSafeFloat(appPrefs, "hq_punchiness_mic", legacyHqPunchiness);
        mHqPunchinessRoot = getSafeFloat(appPrefs, "hq_punchiness_root", legacyHqPunchiness);
        mHqPunchinessVizualizer = getSafeFloat(appPrefs, "hq_punchiness_vizualizer", legacyHqPunchiness);
        setBroadcastEnabled(appPrefs.getBoolean("broadcast_enabled", false));
        
        setOverlayEnabled(appPrefs.getBoolean("overlay_enabled", false));
        mOverlayTopEnabled = appPrefs.getBoolean("overlay_top_enabled", true);
        mOverlayBottomEnabled = appPrefs.getBoolean("overlay_bottom_enabled", false);
        mOverlayWidth = getSafeInt(appPrefs, "overlay_width", 120);
        mOverlayBarCount = getSafeInt(appPrefs, "overlay_bar_count", 16);
        mEmulateHdrOpacity = getSafeFloat(appPrefs, "emulate_hdr_opacity", 0f);
        mOverlayHeight = getSafeInt(appPrefs, "overlay_height", 12);
        mOverlayHeightBottom = getSafeInt(appPrefs, "overlay_height_bottom", 12);
        mOverlayYOffset = getSafeInt(appPrefs, "overlay_y_offset", 2);
        mOverlaySensitivity = getSafeFloat(appPrefs, "overlay_sensitivity", 1.0f);
        mOverlaySensitivityBottom = getSafeFloat(appPrefs, "overlay_sensitivity_bottom", 1.0f);
        mOverlayGlowBlurRadius = getSafeFloat(appPrefs, "overlay_glow_blur_radius", 24f);
        mOverlayGlowSmooth = appPrefs.getBoolean("overlay_glow_smooth", true);
        mOverlayColor = getSafeInt(appPrefs, "overlay_color", android.graphics.Color.WHITE);
        mOverlayOpacity = getSafeFloat(appPrefs, "overlay_opacity", 1.0f);

        mVisualizerColorType = appPrefs.getString("visualizer_color_type", "solid");
        mGradientSpinToBeat = appPrefs.getBoolean("gradient_spin_to_beat", true);
        mGradientSmoothness = getSafeFloat(appPrefs, "gradient_smoothness", 0.7f);

        String legacyGradientId = appPrefs.getString("active_gradient_id", "preset_nothing_red");
        String overlayGradId = appPrefs.getString("overlay_gradient_id", legacyGradientId);
        String edgeGradId = appPrefs.getString("edge_gradient_id", legacyGradientId);
        String lensGradId = appPrefs.getString("lens_gradient_id", legacyGradientId);

        if ("album_art".equals(mVisualizerColorType)) {
            int[] albumArtColors = getAlbumArtGradientColors(appPrefs, mOverlayColor);
            mOverlayGradientColors = albumArtColors;
            mEdgeGradientColors = albumArtColors;
            mLensGradientColors = albumArtColors;
        } else {
            mOverlayGradientColors = getGradientColorsForId(appPrefs, overlayGradId, mOverlayColor);
            mEdgeGradientColors = getGradientColorsForId(appPrefs, edgeGradId, mEdgeColor);
            mLensGradientColors = getGradientColorsForId(appPrefs, lensGradId, mLensColor);
        }

        setEdgeVisualizerEnabled(appPrefs.getBoolean("edge_visualizer_enabled", false));
        mEdgeThickness = getSafeInt(appPrefs, "edge_thickness", 12);
        mEdgeSensitivity = getSafeFloat(appPrefs, "edge_sensitivity", 1.0f);
        mEdgeGlowBlurRadius = getSafeFloat(appPrefs, "edge_glow_blur_radius", 24f);
        mEdgeGlowSmooth = appPrefs.getBoolean("edge_glow_smooth", true);
        mEdgeBarCountHoriz = getSafeInt(appPrefs, "edge_bar_count_horiz", 45);
        mEdgeBarCountVert = getSafeInt(appPrefs, "edge_bar_count_vert", 45);
        mEdgeCornerRadius = getSafeFloat(appPrefs, "edge_corner_radius", 0f);
        mEdgeTopEnabled = appPrefs.getBoolean("edge_top_enabled", true);
        mEdgeBottomEnabled = appPrefs.getBoolean("edge_bottom_enabled", true);
        mEdgeColor = getSafeInt(appPrefs, "edge_color", android.graphics.Color.WHITE);
        mEdgeOpacity = getSafeFloat(appPrefs, "edge_opacity", 1.0f);

        setLensVisualizerEnabled(appPrefs.getBoolean("lens_visualizer_enabled", false));
        mLensVisualizerRadius = getSafeFloat(appPrefs, "lens_visualizer_radius", 16f);
        mLensVisualizerWidth = getSafeFloat(appPrefs, "lens_visualizer_width", 0f);
        mLensVisualizerX = getSafeFloat(appPrefs, "lens_visualizer_x_px", 540f);
        mLensVisualizerY = getSafeFloat(appPrefs, "lens_visualizer_y_px", 72f);
        mLensVisualizerBarWidth = getSafeFloat(appPrefs, "lens_visualizer_bar_width", 1f);
        mLensVisualizerMaxHeight = getSafeFloat(appPrefs, "lens_visualizer_max_height", 5f);
        mLensVisualizerBarCount = getSafeInt(appPrefs, "lens_visualizer_bar_count", 35);
        mLensVisualizerSensitivity = getSafeFloat(appPrefs, "lens_visualizer_sensitivity", 0.32f);
        mLensGlowBlurRadius = getSafeFloat(appPrefs, "lens_glow_blur_radius", 24f);
        mLensGlowSmooth = appPrefs.getBoolean("lens_glow_smooth", true);
        mLensColor = getSafeInt(appPrefs, "lens_color", android.graphics.Color.WHITE);
        mLensOpacity = getSafeFloat(appPrefs, "lens_opacity", 1.0f);

        mRoundedBarsEnabled = appPrefs.getBoolean("rounded_bars_enabled", false);
        try {
            mOverlayStyle = VisualizerStyle.valueOf(appPrefs.getString("overlay_style", VisualizerStyle.BARS.name()));
            mEdgeStyle = VisualizerStyle.valueOf(appPrefs.getString("edge_style", VisualizerStyle.GLOW.name()));
            mLensStyle = VisualizerStyle.valueOf(appPrefs.getString("lens_style", VisualizerStyle.BARS.name()));
        } catch (Exception ignored) {}

        updateUnifiedProperties();
        refreshNotification();
    }

    @Override public IBinder onBind(Intent intent) { return mBinder; }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        updateOverlaySize();
    }

    private void updateOverlaySize() {
        mMainHandler.post(() -> {
            if (mUnifiedVisualizerView != null && mUnifiedLayoutParams != null && mWindowManager != null) {
                Point screenSize = new Point();
                mWindowManager.getDefaultDisplay().getRealSize(screenSize);
                mUnifiedLayoutParams.width = WindowManager.LayoutParams.MATCH_PARENT;
                mUnifiedLayoutParams.height = screenSize.y;
                try {
                    mWindowManager.updateViewLayout(mUnifiedVisualizerView, mUnifiedLayoutParams);
                } catch (Exception ignored) {}
            }
        });
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        SharedPreferences prefs = getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE);
        boolean shouldBeRunning = prefs.getBoolean(PREF_KEY_SHOULD_BE_RUNNING, false);

        if (Build.VERSION.SDK_INT >= 34) {
            boolean isStartingProjection = intent != null && intent.hasExtra(EXTRA_RESULT_CODE) && intent.hasExtra(EXTRA_DATA);
            boolean isStartAction = ACTION_START.equals(action);

            if (!ACTION_STOP.equals(action)) {
                if (isStartingProjection) {
                    mCaptureSource = CaptureSource.INTERNAL;
                    startForegroundWithTypes(CaptureSource.INTERNAL, true);
                } else if (isStartAction || (intent == null && shouldBeRunning)) {
                    if (!sIsRunning) {
                        startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
                    }
                }
            }
        }

        if (intent == null) {
            if (shouldBeRunning) {
                if (!sIsRunning) {
                    try {
                        mCaptureSource = CaptureSource.valueOf(prefs.getString(PREF_KEY_LAST_CAPTURE_SOURCE, CaptureSource.INTERNAL.name()));
                    } catch (Exception e) { mCaptureSource = CaptureSource.INTERNAL; }
                    startVisualizer();
                }
                return START_STICKY;
            } else {
                stopSelf();
                return START_NOT_STICKY;
            }
        }

        if (intent != null) {
            String intentAction = intent.getAction();
            if (ACTION_STOP.equals(intentAction)) { stopCapture(); stopSelf(); return START_NOT_STICKY; }
            else if (ACTION_NOTIFICATION_DISMISSED.equals(intentAction)) {
                mNotificationSwipeCount++;
                refreshNotification();
                return START_STICKY;
            }
            else if (ACTION_START.equals(intentAction)) {
                IdleBreathingService.requestStop(this);
                String startSource = intent.getStringExtra(EXTRA_START_SOURCE);
                if (startSource != null) {
                    try {
                        FirebaseAnalytics.getInstance(this).logEvent(startSource, null);
                    } catch (Exception ignored) {}
                }
                startVisualizer();
            }
            else if (ACTION_REFRESH_SETTINGS.equals(intentAction)) refreshSettingsFromPrefs();
            else if (ACTION_SET_SOURCE.equals(intentAction)) {
                String sourceName = intent.getStringExtra(EXTRA_SOURCE);
                if (sourceName != null) {
                    try {
                        CaptureSource source = CaptureSource.valueOf(sourceName);
                        mCaptureSource = source;
                        getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE).edit().putString("capture_source", source.name()).apply();
                        if (sIsRunning) restartCapture();
                        else requestWidgetRefresh();
                    } catch (Exception ignored) {}
                }
            }
            else if (ACTION_TOGGLE_HAPTICS.equals(intentAction)) {
                boolean nextEnabled = intent.hasExtra(EXTRA_ENABLED) ? intent.getBooleanExtra(EXTRA_ENABLED, false) : !mHapticEnabled;
                setHapticMotorEnabled(nextEnabled);
                getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE).edit().putBoolean("haptic_motor_enabled", nextEnabled).apply();
            }
            else if (ACTION_TOGGLE_TORCH.equals(intentAction)) {
                boolean nextEnabled = intent.hasExtra(EXTRA_ENABLED) ? intent.getBooleanExtra(EXTRA_ENABLED, false) : !mFlashlightEnabled;
                setFlashlightEnabled(nextEnabled);
                getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE).edit().putBoolean("flashlight_enabled", nextEnabled).apply();
            }
            else if (ACTION_TOGGLE_BROADCAST.equals(intentAction)) {
                boolean nextEnabled = intent.hasExtra(EXTRA_ENABLED) ? intent.getBooleanExtra(EXTRA_ENABLED, false) : !mBroadcastEnabled;
                setBroadcastEnabled(nextEnabled);
                getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE).edit().putBoolean("broadcast_enabled", nextEnabled).apply();
            }
            else if (ACTION_TOGGLE_OVERLAY.equals(intentAction) || ACTION_TOGGLE_EDGE.equals(intentAction) || ACTION_TOGGLE_LENS.equals(intentAction)) {
                boolean anyEnabled = mOverlayEnabled || mEdgeVisualizerEnabled || mLensVisualizerEnabled;
                boolean nextEnabled = intent.hasExtra(EXTRA_ENABLED) ? intent.getBooleanExtra(EXTRA_ENABLED, false) : !anyEnabled;
                
                if (!nextEnabled) {
                    prefs.edit()
                            .putBoolean("saved_overlay_enabled", mOverlayEnabled)
                            .putBoolean("saved_edge_enabled", mEdgeVisualizerEnabled)
                            .putBoolean("saved_lens_enabled", mLensVisualizerEnabled)
                            .putBoolean("overlay_enabled", false)
                            .putBoolean("edge_visualizer_enabled", false)
                            .putBoolean("lens_visualizer_enabled", false)
                            .putBoolean("on_screen_visualizers_enabled", false)
                            .apply();
                    setOverlayEnabled(false);
                    setEdgeVisualizerEnabled(false);
                    setLensVisualizerEnabled(false);
                } else {
                    boolean savedOverlay = prefs.getBoolean("saved_overlay_enabled", prefs.getBoolean("overlay_enabled", false));
                    boolean savedEdge = prefs.getBoolean("saved_edge_enabled", prefs.getBoolean("edge_visualizer_enabled", false));
                    boolean savedLens = prefs.getBoolean("saved_lens_enabled", prefs.getBoolean("lens_visualizer_enabled", false));

                    if (!savedOverlay && !savedEdge && !savedLens) {
                        savedOverlay = prefs.getBoolean("overlay_enabled", false);
                        savedEdge = prefs.getBoolean("edge_visualizer_enabled", false);
                        savedLens = prefs.getBoolean("lens_visualizer_enabled", false);
                        if (!savedOverlay && !savedEdge && !savedLens) {
                            savedOverlay = true;
                        }
                    }

                    setOverlayEnabled(savedOverlay);
                    setEdgeVisualizerEnabled(savedEdge);
                    setLensVisualizerEnabled(savedLens);

                    prefs.edit()
                            .putBoolean("overlay_enabled", savedOverlay)
                            .putBoolean("edge_visualizer_enabled", savedEdge)
                            .putBoolean("lens_visualizer_enabled", savedLens)
                            .putBoolean("on_screen_visualizers_enabled", true)
                            .apply();
                }
            }
            else if (ACTION_TOGGLE_GLYPHS.equals(intentAction)) {
                int nextVal;
                if (intent.hasExtra(EXTRA_ENABLED)) {
                    boolean enable = intent.getBooleanExtra(EXTRA_ENABLED, false);
                    if (enable) nextVal = getSafeInt(getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE), "max_brightness_last", MAX_GLYPH_BRIGHTNESS);
                    else nextVal = 0;
                } else {
                    if (mMaxBrightness > 0) nextVal = 0;
                    else nextVal = getSafeInt(getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE), "max_brightness_last", MAX_GLYPH_BRIGHTNESS);
                }
                
                setMaxBrightness(nextVal);
                SharedPreferences.Editor editor = getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE).edit();
                editor.putInt("max_brightness", nextVal);
                editor.putBoolean("glyphs_enabled", nextVal > 0);
                if (nextVal > 0) editor.putInt("max_brightness_last", nextVal);
                editor.apply();
            }
            else if (ACTION_SET_PRESET.equals(intentAction)) {
                String presetKey = intent.getStringExtra(EXTRA_PRESET_KEY);
                if (presetKey != null) {
                    setPreset(presetKey);
                    getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE).edit().putString("selected_preset", presetKey).apply();
                }
            }
            else if (ACTION_CONNECT_UDP.equals(intentAction)) {
                String ip = intent.getStringExtra(EXTRA_IP);
                int port = intent.getIntExtra(EXTRA_PORT, 8888);
                if (ip != null) {
                    connectUdp(ip, port);
                }
            }
        }
        if (intent != null && intent.hasExtra(EXTRA_RESULT_CODE) && intent.hasExtra(EXTRA_DATA)) {
            int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
            Intent data = intent.getParcelableExtra(EXTRA_DATA);
            if (data != null) startCapture(resultCode, data);
        }
        return sIsRunning ? START_STICKY : START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        sInstance = null; stopCapture(); clearGlyphSession();
        updateIdleBreathingWakeLock(false);
        releaseStreamingLocks();
        if (mScreenReceiver != null) {
            try { unregisterReceiver(mScreenReceiver); } catch (Exception ignored) {}
            mScreenReceiver = null;
        }
        if (mUdpSync != null) mUdpSync.stopBroadcasting();
        if (mOneGlyphController != null) {
            mOneGlyphController.disconnect();
            mOneGlyphController = null;
        }
        if (mGM != null) {
            try {
                mGM.unInit();
            } catch (Exception e) {
                Log.e(TAG, "Failed to release Glyph manager", e);
            }
        }
        if (mGMM != null) {
            try {
                mGMM.unInit();
            } catch (Exception e) {
                Log.e(TAG, "Failed to release Glyph Matrix manager", e);
            }
        }
        if (mAudioManager != null) mAudioManager.unregisterAudioDeviceCallback(mAudioDeviceCallback);
        if (mWorkerThread != null) mWorkerThread.quitSafely();
        
        mMainHandler.removeCallbacks(mIdlePulseRunnable);
        shutdownCaptureExecutor();
        
        super.onDestroy();
    }

    public void startVisualizer() {
        IdleBreathingService.requestStop(this);
        mNotificationSwipeCount = 0;
        if (mCaptureSource == CaptureSource.MIC) startMicCapture();
        else if (mCaptureSource == CaptureSource.ROOT) startRootCapture();
        else if (mCaptureSource == CaptureSource.VIZUALIZER) startVizualizerCapture();
        else if (mCaptureSource == CaptureSource.NETWORK) startNetworkCapture();
    }
    public void stopVisualizer() { stopCapture(); }

    public void setCaptureSource(CaptureSource source) {
        if (mCaptureSource != source) {
            mCaptureSource = source;
            if (mAudioProcessor != null) {
                mAudioProcessor.setHqBackgroundNoise(getHqBackgroundNoiseForSource(source));
                mAudioProcessor.setHqPunchiness(getHqPunchinessForSource(source));
            }
            if (sIsRunning) restartCapture();
            requestWidgetRefresh();
        }
    }

    private void restartCapture() {
        if (mWorkerHandler != null) mWorkerHandler.post(() -> {
            synchronized (mCaptureLock) {
                stopCaptureLocked(false);
                if (mCaptureSource == CaptureSource.INTERNAL) {
                    if (mProjection != null) {
                        startCaptureInternal(CaptureSource.INTERNAL, 0, null);
                    } else {
                        Log.w(TAG, "Cannot restart INTERNAL capture without valid MediaProjection token");
                        mCapturing = false;
                        setRunning(false);
                        updateOverlayVisibility();
                    }
                } else if (mCaptureSource == CaptureSource.ROOT) {
                    startRootCapture();
                } else if (mCaptureSource == CaptureSource.MIC) {
                    startMicCapture();
                } else if (mCaptureSource == CaptureSource.VIZUALIZER) {
                    startVizualizerCapture();
                } else if (mCaptureSource == CaptureSource.NETWORK) {
                    startNetworkCapture();
                }
            }
        });
    }

    public void setDevice(int device) {
        boolean changed = (mSelectedDevice != device);
        mSelectedDevice = device;
        if (mGlyphRenderer != null) mGlyphRenderer.setDeviceType(device);
        if (device == DeviceProfile.DEVICE_NP3ALITE) {
            if (mOneGlyphController == null) {
                mOneGlyphController = new OneGlyphController(getApplicationContext());
                mOneGlyphController.connect();
            }
        } else {
            if (mOneGlyphController != null) {
                mOneGlyphController.disconnect();
                mOneGlyphController = null;
            }
        }
        if (device != DeviceProfile.DEVICE_UNKNOWN && device != DeviceProfile.DEVICE_NP3ALITE && Build.VERSION.SDK_INT >= 31) ensureGlyphManagerInitialized();
        registerGlyphManager();
        registerGlyphMatrixManager();
        setLatencyCompensationMs(loadLatencyCompensationMs(this, device));
        reloadConfig();
    }

    private void ensureGlyphManagerInitialized() {
        if (mGM == null && Build.VERSION.SDK_INT >= 31) {
            try {
                mGM = GlyphManager.getInstance(getApplicationContext());
                if (mGM != null) mGM.init(mGlyphCallback);
            } catch (Exception e) { Log.e(TAG, "Failed to initialize GlyphManager", e); }
        }
        if (mGMM == null && Build.VERSION.SDK_INT >= 31) {
            try {
                mGMM = GlyphMatrixManager.getInstance(getApplicationContext());
                if (mGMM != null) mGMM.init(mGlyphMatrixCallback);
            } catch (Exception e) { Log.e(TAG, "Failed to initialize GlyphMatrixManager", e); }
        }
    }

    public void setLatencyMs(int latencyMs) { setLatencyCompensationMs(latencyMs); }
    public void setReadMethod(AudioProcessor.ReadMethod method) { }
    public void setLatencyCompensationMs(int latencyMs) { if (mLatencyCompensationMs != latencyMs) { mLatencyCompensationMs = latencyMs; mPresetConfigVersion.incrementAndGet(); } }

    private int getEffectiveLatencyMs() {
        return (mCaptureSource == CaptureSource.MIC) ? 0 : mLatencyCompensationMs;
    }

    public void setGamma(float gamma) { mGamma = gamma; if (mGlyphRenderer != null) mGlyphRenderer.setGamma(gamma); }
    public void setGlyphThreshold(float threshold) { mGlyphThreshold = threshold; }
    public void setGlyphDecaySpeed(float speed) { 
        if (mGlyphDecaySpeed != speed) {
            mGlyphDecaySpeed = speed; 
            reloadConfig();
        }
    }
    public void setSpectrumGain(float gain) { if (mAudioProcessor != null) mAudioProcessor.setManualGain(gain); }
    public void setSelectedPreset(String presetKey) { applyPresetSelection(presetKey); }
    public void setHapticMotorEnabled(boolean enabled) { setHapticEnabled(enabled); }
    public void setHapticMode(HapticMode mode) { mHapticMode = mode; requestWidgetRefresh(); }
    public void setHapticBeatEngineMode(BeatEngineMode mode) { mHapticBeatEngineMode = mode; if (mBeatDetectionEngine != null) mBeatDetectionEngine.setBeatEngineMode(mode); requestWidgetRefresh(); }
    public void setHapticPulseDurationMs(int ms) { mHapticPulseDurationMs = ms; if (mBeatDetectionEngine != null) mBeatDetectionEngine.setPulseDurationMs(ms); }

    public void setMaxBrightness(int brightness) {
        if (mSelectedDevice == DeviceProfile.DEVICE_UNKNOWN) brightness = 0;
        int clamped = clampGlyphBrightness(brightness);
        final int targetBrightness = clamped;
        final boolean reopeningAfterEnable = mMaxBrightness <= 0 && targetBrightness > 0;
        mMaxBrightness = clamped;
        sGlyphsEnabledFlow.setValue(clamped > 0);
        if (mWorkerHandler == null) return;
        mWorkerHandler.post(() -> {
            applyEffectiveMaxBrightness();
            if (targetBrightness <= 0) { clearGlyphSession(); }
            else if (reopeningAfterEnable) { clearGlyphSession(); ensureGlyphSession(); mLastSendMs = 0; } 
            else ensureGlyphSession();
            refreshNotification();
        });
        requestWidgetRefresh();
    }

    public void setIdleBreathingEnabled(boolean enabled) {
        mIdleBreathingEnabled = enabled;
        if (mGlyphRenderer != null) mGlyphRenderer.setIdleBreathingEnabled(enabled);
        updateIdleBreathingWakeLock(enabled && mMaxBrightness > 0);
        if (!enabled) {
            updateIdleBreathingWakeLock(false);
            if (mWorkerHandler != null) {
                mWorkerHandler.post(() -> {
                    long now = SystemClock.elapsedRealtime();
                    boolean recentActivity = mLastHasActivity || (mLastActivityTimeMs > 0 && (now - mLastActivityTimeMs < 1000L));
                    if (!recentActivity && mSessionOpen) {
                        clearGlyphSession();
                    }
                });
            }
        } else {
            if (mWorkerHandler != null) {
                mWorkerHandler.post(() -> {
                    if (mMaxBrightness > 0 && !mSessionOpen) {
                        ensureGlyphSession();
                    }
                });
            }
        }
    }

    public void setIdlePattern(String pattern) { if (mGlyphRenderer != null) mGlyphRenderer.setIdlePattern(pattern); }
    public void setIdleBrightness(float b) { if (mGlyphRenderer != null) mGlyphRenderer.setIdleBrightness(b); }
    public void setIdleBackgroundBrightness(float b) { if (mGlyphRenderer != null) mGlyphRenderer.setIdleBackgroundBrightness(b); }
    public void setIdleAnimationSpeed(float speed) { if (mGlyphRenderer != null) mGlyphRenderer.setIdleAnimationSpeed(speed); }

    public void setBroadcastEnabled(boolean enabled) {
        Log.i(TAG, "setBroadcastEnabled: " + enabled);
        mBroadcastEnabled = enabled;
        sBroadcastEnabledFlow.setValue(enabled);
        if (enabled) {
            mUdpSync.startBroadcasting(Build.MODEL); // Or any device name
        } else {
            mUdpSync.stopBroadcasting();
        }
        requestWidgetRefresh();
        refreshNotification();
    }

    public void startNetworkCapture() {
        if (Build.VERSION.SDK_INT >= 37 && checkSelfPermission("android.permission.ACCESS_LOCAL_NETWORK") != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "Cannot start network capture: ACCESS_LOCAL_NETWORK permission not granted on Android 17+");
            return;
        }
        Log.i(TAG, "startNetworkCapture: starting client mode targeting " + mNetworkHostIp);
        synchronized (mCaptureLock) {
            stopCaptureLocked(false);
            startForegroundWithTypes(CaptureSource.NETWORK, false);
            mCapturing = true; setRunning(true); updateOverlayVisibility(); mCaptureStartTimeMs = SystemClock.elapsedRealtime();
            
            // Ensure ranges are initialized for networking mode
            mHapticRange = new AudioProcessor.FrequencyRange(mHapticMinHz, mHapticMaxHz);
            mFlashlightRange = new AudioProcessor.FrequencyRange(mFlashlightMinHz, mFlashlightMaxHz);
            
            // Ensure we have some config, even if it's a default one
            if (mVisualizerConfig == null) {
                reloadConfig();
            }

            mUdpSync.startListening(mNetworkHostIp, fft -> {
                if (mCapturing && mCaptureSource == CaptureSource.NETWORK) {
                    PendingFrame frame = new PendingFrame(fft, mVisualizerConfig, mPresetConfigVersion.get(), SystemClock.elapsedRealtime() + getEffectiveLatencyMs(), isFftSilent(fft));
                    synchronized (mVisualizerPendingFrames) {
                        mVisualizerPendingFrames.addLast(frame);
                        dispatchDueFrames(mVisualizerPendingFrames);
                    }
                }
                return null;
            });
        }
    }
    
    public void discoverHosts(kotlin.jvm.functions.Function1<? super UdpNetworkSync.HostInfo, kotlin.Unit> callback) {
        if (Build.VERSION.SDK_INT >= 37 && checkSelfPermission("android.permission.ACCESS_LOCAL_NETWORK") != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "Cannot discover hosts: ACCESS_LOCAL_NETWORK permission not granted on Android 17+");
            return;
        }
        mUdpSync.discoverHosts(callback);
    }

    public void setOverlayEnabled(boolean enabled) {
        mOverlayEnabled = enabled;
        sOverlayEnabledFlow.setValue(enabled);
        if (mWorkerHandler != null) mWorkerHandler.post(this::updateOverlayVisibility);
        requestWidgetRefresh();
        refreshNotification();
    }
    public void setOverlayTopEnabled(boolean enabled) { mOverlayTopEnabled = enabled; if (mWorkerHandler != null) mWorkerHandler.post(this::updateOverlayVisibility); requestWidgetRefresh(); }
    public void setOverlayBottomEnabled(boolean enabled) { mOverlayBottomEnabled = enabled; if (mWorkerHandler != null) mWorkerHandler.post(this::updateOverlayVisibility); requestWidgetRefresh(); }
    public void setOverlayWidth(int width) { mOverlayWidth = width; updateUnifiedProperties(); }
    public void setOverlayBarCount(int count) {
        mOverlayBarCount = count;
        updateUnifiedProperties();
        SharedPreferences prefs = getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE);
        prefs.edit().putInt("overlay_bar_count", count).apply();
    }
    public void setEmulateHdrOpacity(float opacity) { mEmulateHdrOpacity = opacity; updateUnifiedProperties(); }
    public void setOverlayHeight(int height) { mOverlayHeight = height; updateUnifiedProperties(); }
    public void setOverlayHeightBottom(int height) { mOverlayHeightBottom = height; updateUnifiedProperties(); }
    public void setOverlayYOffset(int offset) { mOverlayYOffset = offset; updateUnifiedProperties(); }
    public void setOverlaySensitivity(float s) { mOverlaySensitivity = s; updateUnifiedProperties(); }
    public void setOverlaySensitivityBottom(float s) { mOverlaySensitivityBottom = s; updateUnifiedProperties(); }
    public void setOverlayGlowBlurRadius(float radius) { mOverlayGlowBlurRadius = radius; updateUnifiedProperties(); }
    public void setOverlayGlowSmooth(boolean smooth) { mOverlayGlowSmooth = smooth; updateUnifiedProperties(); }
    public void setOverlayOpacity(float opacity) { mOverlayOpacity = opacity; updateUnifiedProperties(); }

    public void setEdgeVisualizerEnabled(boolean enabled) {
        mEdgeVisualizerEnabled = enabled;
        sEdgeEnabledFlow.setValue(enabled);
        if (mWorkerHandler != null) mWorkerHandler.post(this::updateOverlayVisibility);
        requestWidgetRefresh();
        refreshNotification();
    }
    public void setEdgeThickness(int thickness) { mEdgeThickness = thickness; updateUnifiedProperties(); }
    public void setEdgeSensitivity(float sensitivity) { mEdgeSensitivity = sensitivity; updateUnifiedProperties(); }
    public void setEdgeGlowBlurRadius(float radius) { mEdgeGlowBlurRadius = radius; updateUnifiedProperties(); }
    public void setEdgeGlowSmooth(boolean smooth) { mEdgeGlowSmooth = smooth; updateUnifiedProperties(); }
    public void setEdgeBarCounts(int horiz, int vert) { mEdgeBarCountHoriz = horiz; mEdgeBarCountVert = vert; updateUnifiedProperties(); }
    public void setEdgeCornerRadius(float radius) { mEdgeCornerRadius = radius; updateUnifiedProperties(); }
    public void setEdgeColor(int color) { mEdgeColor = color; updateUnifiedProperties(); }
    public void setEdgeTopEnabled(boolean enabled) { mEdgeTopEnabled = enabled; updateUnifiedProperties(); }
    public void setEdgeBottomEnabled(boolean enabled) { mEdgeBottomEnabled = enabled; updateUnifiedProperties(); }
    public void setEdgeOpacity(float opacity) { mEdgeOpacity = opacity; updateUnifiedProperties(); }

    public void reloadConfig() {
        if (mWorkerHandler != null) {
            mWorkerHandler.post(() -> {
                if (mSelectedDevice == DeviceProfile.DEVICE_UNKNOWN) return;
                try {
                    refreshPresetCatalog();
                    if (!mAvailablePresetKeys.isEmpty()) {
                        String savedPreset = getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE).getString("selected_preset", null);
                        if (savedPreset != null && mAvailablePresetKeys.contains(savedPreset)) {
                            mPresetKey = savedPreset;
                        } else if (!mAvailablePresetKeys.contains(mPresetKey)) {
                            mPresetKey = chooseDefaultPresetKey(phoneModelForDevice(mSelectedDevice), mAvailablePresetKeys);
                        }
                    }
                    mVisualizerConfig = loadVisualizerConfig(mPresetKey, mCurrentSampleRate);
                    mPresetConfigVersion.incrementAndGet();
                    resetVisualizerState();
                } catch (Exception e) { Log.e(TAG, "Failed to reload config", e); }
            });
        }
    }

    public void setOverlayColor(int color) { mOverlayColor = color; updateUnifiedProperties(); }
    public void setRoundedBarsEnabled(boolean enabled) {
        mRoundedBarsEnabled = enabled;
        updateUnifiedProperties();
    }

    public void setOverlayStyle(VisualizerStyle style) {
        mOverlayStyle = style;
        updateUnifiedProperties();
    }

    public void setEdgeStyle(VisualizerStyle style) {
        mEdgeStyle = style;
        updateUnifiedProperties();
    }

    public void setLensStyle(VisualizerStyle style) {
        mLensStyle = style;
        updateUnifiedProperties();
    }

    public VisualizerStyle getLensStyle() { return mLensStyle; }

    private void updateVisualizerService() { }

    public void setHapticEnabled(boolean enabled) {
        mHapticEnabled = mHasHapticMotor && enabled;
        sHapticEnabledFlow.setValue(mHapticEnabled);
        if (!mHapticEnabled) { if (mContinuousHapticEngine != null) mContinuousHapticEngine.stopHaptics(); if (mBeatDetectionEngine != null) mBeatDetectionEngine.stopHaptics(); }
        requestTileRefresh(); requestWidgetRefresh(); refreshNotification();
    }

    public void setHapticFreqRange(float min, float max) { mHapticMinHz = min; mHapticMaxHz = max; if (mBeatDetectionEngine != null) mBeatDetectionEngine.resetDetectionState(); }
    public void setHapticMultiplier(float m) { mHapticMultiplier = m; if (mContinuousHapticEngine != null) mContinuousHapticEngine.setHapticMultiplier(m); if (mBeatDetectionEngine != null) mBeatDetectionEngine.setHapticMultiplier(m); }
    public void setHapticAudioGain(float g) { mHapticAudioGain = g; if (mContinuousHapticEngine != null) mContinuousHapticEngine.setHapticAudioGain(g); }
    public void setHapticGamma(float g) { mHapticGamma = g; if (mContinuousHapticEngine != null) mContinuousHapticEngine.setHapticGamma(g); }
    public void setHapticBeatSensitivity(float s) { mHapticBeatSensitivity = s; if (mBeatDetectionEngine != null) mBeatDetectionEngine.setHapticSensitivity(s); }
    public void setHapticBeatGamma(float g) { mHapticBeatGamma = g; if (mBeatDetectionEngine != null) mBeatDetectionEngine.setHapticGamma(g); }

    private int mMicrophoneMode = MediaRecorder.AudioSource.UNPROCESSED;

    public void setMicrophoneMode(int mode) {
        if (mMicrophoneMode != mode) {
            mMicrophoneMode = mode;
            if (sIsRunning && mCaptureSource == CaptureSource.MIC) {
                if (mWorkerHandler != null) {
                    mWorkerHandler.post(() -> startCaptureInternal(CaptureSource.MIC, 0, null));
                }
            }
        }
    }

    public void setFlashlightEnabled(boolean enabled) {
        mFlashlightEnabled = (mHasFlashlight || mFlashlightSpoofLevels != null) && enabled;
        sFlashlightEnabledFlow.setValue(mFlashlightEnabled);
        if (!mFlashlightEnabled && mFlashlightEngine != null) mFlashlightEngine.stopFlashlight();
        requestWidgetRefresh(); refreshNotification();
    }
    public void setFlashlightFreqRange(float min, float max) { mFlashlightMinHz = min; mFlashlightMaxHz = max; }
    public void setFlashlightThreshold(float t) { mFlashlightThreshold = t; if (mFlashlightEngine != null) mFlashlightEngine.setFlashlightThreshold(t); }
    public void setFlashlightMode(TorchMode m) { mFlashlightMode = m; if (mFlashlightEngine != null) mFlashlightEngine.setTorchMode(m); }
    public void setFlashlightBeatEngineMode(BeatEngineMode m) { mFlashlightBeatEngineMode = m; if (mFlashlightEngine != null) mFlashlightEngine.setBeatEngineMode(m); requestWidgetRefresh(); }
    public void setFlashlightPulseDurationMs(int ms) { mFlashlightPulseDurationMs = ms; if (mFlashlightEngine != null) mFlashlightEngine.setPulseDurationMs(ms); }
    public void setFlashlightBeatSensitivity(float s) { mFlashlightBeatSensitivity = s; if (mFlashlightEngine != null) mFlashlightEngine.setFlashlightBeatSensitivity(s); }
    public void setFlashlightBeatGamma(float g) { mFlashlightBeatGamma = g; if (mFlashlightEngine != null) mFlashlightEngine.setFlashlightBeatGamma(g); }
    public void setFlashlightSpeedMs(float s) { mFlashlightSpeedMs = s; if (mFlashlightEngine != null) mFlashlightEngine.setFlashlightSpeedMs(s); }
    public void setFlashlightMaxIntensity(int intensity) {
        mFlashlightMaxIntensity = intensity;
        if (mFlashlightEngine != null) mFlashlightEngine.setUserMaxIntensity(intensity);
    }

    public void setFlashlightSpoofLevels(Integer levels) {
        mFlashlightSpoofLevels = levels;
        if (mFlashlightEngine != null) {
            mFlashlightEngine.setSpoofIntensityLevels(levels);
        }
        // Re-evaluate if we can keep the flashlight enabled if it was disabled due to no hardware
        SharedPreferences appPrefs = getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE);
        if (appPrefs.getBoolean("flashlight_enabled", false)) {
            setFlashlightEnabled(true);
        }
    }

    public int getFlashlightIntensityLevels() { return mFlashlightEngine != null ? mFlashlightEngine.getTorchIntensityLevels() : (mFlashlightIntensityLevels > 0 ? mFlashlightIntensityLevels : 1); }
    public int getFlashlightCurrentLevel() { return mFlashlightEngine != null ? mFlashlightEngine.getCurrentLevel() : 0; }

    public void startCapture(int resultCode, Intent data) { startCaptureInternal(CaptureSource.INTERNAL, resultCode, data); }
    public void startMicCapture() { startCaptureInternal(CaptureSource.MIC, 0, null); }
    public void startVizualizerCapture() { startCaptureInternal(CaptureSource.VIZUALIZER, 0, null); }

    public void startRootCapture() {
        startCaptureInternal(CaptureSource.ROOT, 0, null);
    }

    private void startCaptureInternal(CaptureSource source, int resultCode, Intent data) {
        mCaptureSource = source;

        synchronized (mCaptureLock) {
            // Teardown previous audio record without invalidating active MediaProjection handle
            stopCaptureLocked(false);

            if (source == CaptureSource.INTERNAL) {
                MediaProjectionManager pm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
                if (pm == null) return;

                if (data != null) {
                    // New intent token from MainActivity prompt
                    if (mProjection != null) {
                        try {
                            mProjection.unregisterCallback(mProjectionCallback);
                            mProjection.stop();
                        } catch (Exception ignored) {}
                        mProjection = null;
                    }
                    startForegroundWithTypes(CaptureSource.INTERNAL, true);
                    try {
                        mProjection = pm.getMediaProjection(resultCode, data);
                    } catch (Exception e) {
                        Log.e(TAG, "Failed to obtain MediaProjection: " + e.getMessage(), e);
                        mProjection = null;
                    }
                    if (mProjection == null) {
                        stopForeground(STOP_FOREGROUND_REMOVE);
                        setRunning(false);
                        return;
                    }
                    mProjection.registerCallback(mProjectionCallback, mWorkerHandler);
                } else {
                    // Restarting with existing projection token
                    if (mProjection == null) {
                        Log.w(TAG, "Cannot start INTERNAL capture without valid MediaProjection token");
                        stopForeground(STOP_FOREGROUND_REMOVE);
                        setRunning(false);
                        return;
                    }
                    startForegroundWithTypes(CaptureSource.INTERNAL, true);
                }
            } else {
                startForegroundWithTypes(source, false);
            }

            mCapturing = true;
            setRunning(true);
            updateOverlayVisibility();
            mCaptureStartTimeMs = SystemClock.elapsedRealtime();

            ensureCaptureExecutor();
            mCaptureExecutor.execute(() -> {
                Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
                
                if (source == CaptureSource.INTERNAL) {
                    SystemClock.sleep(300);
                }
                
                AudioRecord lr = null;

                try {
                    mCurrentSampleRate = (source == CaptureSource.MIC) ? SAMPLE_RATE : 48000;
                    int csr = mCurrentSampleRate;
                    int hopSize = Math.max(1, Math.round(csr / (float) FPS));
                    int minBs = AudioRecord.getMinBufferSize(csr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                    int bs = Math.max(minBs, hopSize * 4 * 2);

                    if (source == CaptureSource.INTERNAL) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && mProjection != null) {
                            AudioPlaybackCaptureConfiguration cfg = new AudioPlaybackCaptureConfiguration.Builder(mProjection)
                                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                                    .excludeUid(Process.myUid())
                                    .build();

                            AudioFormat format = new AudioFormat.Builder()
                                    .setSampleRate(csr)
                                    .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .build();

                            // Retry loop to handle native AudioFlinger registration delays
                            int maxRetries = 5;
                            for (int i = 0; i < maxRetries; i++) {
                                try {
                                    AudioRecord.Builder arb = new AudioRecord.Builder()
                                            .setAudioPlaybackCaptureConfig(cfg)
                                            .setAudioFormat(format)
                                            .setBufferSizeInBytes(bs);

                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        arb.setContext(createAttributionContext("AudioVisualizerTag"));
                                    }

                                    lr = arb.build();
                                    if (lr != null && lr.getState() == AudioRecord.STATE_INITIALIZED) {
                                        break; // Success
                                    }

                                    if (lr != null) {
                                        lr.release();
                                        lr = null;
                                    }
                                } catch (UnsupportedOperationException | SecurityException | IllegalStateException e) {
                                    Log.w(TAG, "AudioRecord build attempt " + (i + 1) + " failed: " + e.getMessage());
                                    if (lr != null) {
                                        lr.release();
                                        lr = null;
                                    }
                                    if (i == maxRetries - 1) throw e;
                                    SystemClock.sleep(500);
                                }
                            }
                        }
                    } else if (source == CaptureSource.ROOT) {
                        lr = createRootAudioRecord();
                    } else if (source == CaptureSource.VIZUALIZER) {
                        mWorkerHandler.post(this::setupVisualizerCapture);
                        return;
                    } else if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        int maxRetries = 3;
                        AudioFormat format = new AudioFormat.Builder()
                                .setSampleRate(csr)
                                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .build();

                        for (int i = 0; i < maxRetries; i++) {
                            try {
                                AudioRecord.Builder arb = new AudioRecord.Builder()
                                        .setAudioSource(mMicrophoneMode)
                                        .setAudioFormat(format)
                                        .setBufferSizeInBytes(bs);

                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    arb.setContext(createAttributionContext("AudioVisualizerTag"));
                                }

                                lr = arb.build();
                                if (lr != null && lr.getState() == AudioRecord.STATE_INITIALIZED) {
                                    break;
                                }
                                if (lr != null) {
                                    lr.release();
                                    lr = null;
                                }
                            } catch (Exception e) {
                                Log.w(TAG, "MIC AudioRecord attempt " + (i + 1) + " failed: " + e.getMessage());
                                if (lr != null) { lr.release(); lr = null; }
                                if (i == maxRetries - 1) break;
                                SystemClock.sleep(300);
                            }
                        }
                    }

                    if (lr != null && lr.getState() == AudioRecord.STATE_INITIALIZED) {
                        mHapticRange = new AudioProcessor.FrequencyRange(mHapticMinHz, mHapticMaxHz);
                        mFlashlightRange = new AudioProcessor.FrequencyRange(mFlashlightMinHz, mFlashlightMaxHz);

                        synchronized (mCaptureLock) {
                            if (!mCapturing) {
                                lr.release();
                                return;
                            }
                            mAudioRecord = lr;
                        }

                        lr.startRecording();
                        runCaptureLoop(lr);
                    } else {
                        Log.e(TAG, "AudioRecord not initialized, state: " + (lr != null ? lr.getState() : "null"));
                        if (mCapturing) {
                            setRunning(false);
                            mCapturing = false;
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Capture failed: " + e.getMessage(), e);
                    if (mCapturing) {
                        setRunning(false);
                        mCapturing = false;
                    }
                } finally {
                    synchronized (mCaptureLock) {
                        if (mAudioRecord == lr) {
                            mAudioRecord = null;
                        }
                    }
                    if (lr != null) {
                        try {
                            if (lr.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) lr.stop();
                        } catch (Exception ignored) {}
                        lr.release();
                    }
                }
            });
        }
        refreshNotification();
    }

    private AudioRecord createRootAudioRecord() throws Exception {
        final String base = "android.media.audiopolicy.";

        Class<?> ruleClass = Class.forName(base + "AudioMixingRule");
        Class<?> ruleBuilderClass = Class.forName(base + "AudioMixingRule$Builder");
        Class<?> mixClass = Class.forName(base + "AudioMix");
        Class<?> mixBuilderClass = Class.forName(base + "AudioMix$Builder");
        Class<?> policyClass = Class.forName(base + "AudioPolicy");
        Class<?> policyBuilderClass = Class.forName(base + "AudioPolicy$Builder");

        int matchUsage = ruleClass.getField("RULE_MATCH_ATTRIBUTE_USAGE").getInt(null);

        Object ruleBuilder = ruleBuilderClass.getConstructor().newInstance();

        Method addRule = ruleBuilderClass.getMethod(
                "addRule",
                AudioAttributes.class,
                int.class
        );

        // Music and game playback only.
        for (int usage : new int[]{
                AudioAttributes.USAGE_UNKNOWN,
                AudioAttributes.USAGE_MEDIA,
                AudioAttributes.USAGE_GAME
        }) {
            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(usage)
                    .build();

            addRule.invoke(ruleBuilder, attributes, matchUsage);
        }

        // Enable privileged playback capture when the platform exposes it.
        for (Method method : ruleBuilderClass.getMethods()) {
            if (method.getParameterCount() == 1
                    && method.getParameterTypes()[0] == boolean.class
                    && method.getName().toLowerCase(Locale.ROOT).contains("privileged")) {
                method.invoke(ruleBuilder, true);
                break;
            }
        }

        Object rule = ruleBuilderClass.getMethod("build").invoke(ruleBuilder);

        AudioFormat mixFormat = new AudioFormat.Builder()
                // Privileged loopback mixes are limited to a single channel on
                // Android, even when the playback source is stereo.
                // Also we are locked at the 16K sample rate by android again
                .setSampleRate(16000)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .build();

        int routeFlags =
                mixClass.getField("ROUTE_FLAG_LOOP_BACK").getInt(null)
                        | mixClass.getField("ROUTE_FLAG_RENDER").getInt(null);

        Object mixBuilder = mixBuilderClass
                .getConstructor(ruleClass)
                .newInstance(rule);

        mixBuilderClass.getMethod("setFormat", AudioFormat.class)
                .invoke(mixBuilder, mixFormat);

        mixBuilderClass.getMethod("setRouteFlags", int.class)
                .invoke(mixBuilder, routeFlags);

        Object mix = mixBuilderClass.getMethod("build").invoke(mixBuilder);

        Object policyBuilder = policyBuilderClass
                .getConstructor(Context.class)
                .newInstance(this);

        policyBuilderClass.getMethod("addMix", mixClass)
                .invoke(policyBuilder, mix);

        Object policy = policyBuilderClass.getMethod("build").invoke(policyBuilder);

        int status = (Integer) AudioManager.class
                .getMethod("registerAudioPolicy", policyClass)
                .invoke(mAudioManager, policy);

        if (status == AudioManager.ERROR) {
            throw new IllegalStateException("AudioPolicy registration failed: " + status);
        }

        try {
            AudioRecord record = (AudioRecord) policyClass
                    .getMethod("createAudioRecordSink", mixClass)
                    .invoke(policy, mix);

            if (record == null || record.getState() != AudioRecord.STATE_INITIALIZED) {
                throw new IllegalStateException("Root AudioRecord failed to initialize");
            }

            mRootAudioPolicy = policy;
            mRootAudioMix = mix;

            return record;
        } catch (Exception e) {
            AudioManager.class
                    .getMethod("unregisterAudioPolicy", policyClass)
                    .invoke(mAudioManager, policy);

            throw e;
        }
    }

    private void startForegroundWithTypes(CaptureSource source, boolean forceMediaProjection) {
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= 34) {
            int type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE;
            if (source == CaptureSource.INTERNAL) {
                if (forceMediaProjection || mProjection != null) {
                    type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION;
                }
                if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
                }
            } else if (source == CaptureSource.MIC || source == CaptureSource.VIZUALIZER) {
                if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
                }
            }
            try {
                startForeground(NOTIF_ID, notification, type);
            } catch (Exception e) {
                Log.e(TAG, "Failed to startForeground with types: " + e.getMessage(), e);
            }
        } else if (Build.VERSION.SDK_INT >= 29) {
            int type = 0;
            if (source == CaptureSource.INTERNAL) {
                if (forceMediaProjection || mProjection != null) {
                    type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION;
                }
                if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
                }
            } else if (source == CaptureSource.MIC || source == CaptureSource.VIZUALIZER) {
                if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
                }
            }
            try {
                if (type != 0) startForeground(NOTIF_ID, notification, type);
                else startForeground(NOTIF_ID, notification);
            } catch (Exception e) {
                Log.e(TAG, "Failed to startForeground: " + e.getMessage(), e);
            }
        } else {
            startForeground(NOTIF_ID, notification);
        }
    }

    public void stopCapture() { synchronized (mCaptureLock) { stopCaptureLocked(true); } }
    private void stopCaptureLocked(boolean stopService) {
        mCapturing = false;
        releaseVisualizer();
        updateIdleBreathingWakeLock(false);
        if (mUdpSync != null) mUdpSync.stopListening();
        if (mFlashlightEngine != null) mFlashlightEngine.stopFlashlight();
        if (mContinuousHapticEngine != null) mContinuousHapticEngine.stopHaptics();
        if (mBeatDetectionEngine != null) mBeatDetectionEngine.stopHaptics();

        synchronized (mFftLock) {
            mLatestRawFFT = EMPTY_FFT;
        }
        mIsSilent = true;

        if (mAudioRecord != null) {
            try {
                if (mAudioRecord.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
                    mAudioRecord.stop();
                }
            } catch (Exception ignored) {}
            mAudioRecord.release();
            mAudioRecord = null;
        }

        releaseRootAudioPolicy();

        if (stopService || mCaptureSource != CaptureSource.INTERNAL) {
            if (mProjection != null) {
                try {
                    mProjection.unregisterCallback(mProjectionCallback);
                    mProjection.stop();
                } catch (Exception e) {
                    Log.w(TAG, "Error stopping MediaProjection: " + e.getMessage());
                }
                mProjection = null;
            }
        }

        if (stopService) {
            stopForeground(STOP_FOREGROUND_REMOVE);
            setRunning(false);
            clearGlyphSession();
            stopSelf();
        }
        updateOverlayVisibility();
    }

    private void releaseRootAudioPolicy() {
        if (mRootAudioPolicy == null) return;

        try {
            Class<?> policyClass = Class.forName(
                    "android.media.audiopolicy.AudioPolicy"
            );

            AudioManager.class
                    .getMethod("unregisterAudioPolicy", policyClass)
                    .invoke(mAudioManager, mRootAudioPolicy);

        } catch (Exception e) {
            Log.w(TAG, "Failed to unregister root AudioPolicy", e);
        }

        mRootAudioPolicy = null;
        mRootAudioMix = null;
    }

    private void releaseAudioRecord() { if (mAudioRecord != null) { try { mAudioRecord.stop(); } catch (Exception ignored) {} mAudioRecord.release(); mAudioRecord = null; } }
    private void releaseProjection() { if (mProjection != null) { try { mProjection.stop(); } catch (Exception ignored) {} mProjection = null; } }
    private void releaseVisualizer() {
        if (mVisualizer != null) {
            try { mVisualizer.setEnabled(false); } catch (Exception ignored) {}
            try { mVisualizer.setDataCaptureListener(null, 0, false, false); } catch (Exception ignored) {}
            try { mVisualizer.release(); } catch (Exception ignored) {}
            mVisualizer = null;
        }
        synchronized (mVisualizerPendingFrames) {
            mVisualizerPendingFrames.clear();
        }
    }
    private void ensureCaptureExecutor() { if (mCaptureExecutor == null || mCaptureExecutor.isShutdown()) mCaptureExecutor = Executors.newSingleThreadExecutor(); }
    private void shutdownCaptureExecutor() { if (mCaptureExecutor != null) { mCaptureExecutor.shutdownNow(); mCaptureExecutor = null; } }

    public void setAlternateGlyphVizEnabled(boolean enabled) {
        if (mGlyphRenderer != null) mGlyphRenderer.setAlternateMode(enabled);
    }

    public void setHighQualityAnalysis(boolean enabled) {
        if (mAudioProcessor != null) {
            mAudioProcessor.setHighQualityAnalysis(enabled);
            mAudioProcessor.setHqBackgroundNoise(getHqBackgroundNoiseForSource(mCaptureSource));
            mAudioProcessor.setHqPunchiness(getHqPunchinessForSource(mCaptureSource));
        }
    }

    private void processFrame(int[] fftraw, AudioProcessor.VisualizerConfig config, int configVersion, boolean isSilent) {
        try {
            long now = SystemClock.elapsedRealtime();
            if (now - mLastSendMs < MIN_SEND_INTERVAL_MS) return;

            // Network broadcast is a valid output on devices without Glyph hardware.
            if (mBroadcastEnabled && fftraw != null) {
                mUdpSync.sendFft(fftraw);
            }

            mLastSendMs = now;

            if (mSelectedDevice == DeviceProfile.DEVICE_NP3ALITE) {
                boolean glyphsEnabled = sGlyphsEnabledFlow.getValue();
                boolean flashlightEnabled = mFlashlightEnabled;
                boolean shouldOutput = (glyphsEnabled || flashlightEnabled) && mMaxBrightness > 0;

                if (shouldOutput && mPhone3aLiteEngine != null && fftraw != null) {
                    float fRawPeak = 0f;
                    if (mPhone3aLiteRange != null) {
                        for (int i = mPhone3aLiteRange.logBinLo; i <= mPhone3aLiteRange.logBinHi; i++) {
                            if (i >= 0 && i < fftraw.length && fftraw[i] > fRawPeak) fRawPeak = fftraw[i];
                        }
                    }
                    mPhone3aLiteEngine.performFlashlightFeedback(fRawPeak, null, fftraw, mPhone3aLiteRange != null ? mPhone3aLiteRange.logBinLo : 0, mPhone3aLiteRange != null ? mPhone3aLiteRange.logBinHi : 0);
                    int levels = mPhone3aLiteEngine.getTorchIntensityLevels();
                    float intensity = (levels > 1) ? (float) mPhone3aLiteEngine.getCurrentLevel() / levels : (mPhone3aLiteEngine.getCurrentLevel() > 0 ? 1f : 0f);
                    sPhone3aLiteMotorIntensityFlow.setValue(intensity);
                    sFlashlightMotorIntensityFlow.setValue(intensity);
                    sFlashlightBeatFlow.setValue(mPhone3aLiteMode == TorchMode.BEAT_DETECTION && mPhone3aLiteEngine.isBeatTriggeredThisFrame());
                    int val = Math.round(intensity * mMaxBrightness);
                    if (mOneGlyphController != null) {
                        mOneGlyphController.sendFrame(val);
                    }
                } else {
                    sPhone3aLiteMotorIntensityFlow.setValue(0f);
                    sFlashlightMotorIntensityFlow.setValue(0f);
                    sFlashlightBeatFlow.setValue(false);
                    if (mOneGlyphController != null) {
                        mOneGlyphController.sendFrame(0);
                    }
                }
                return;
            }

            // Glyph processing requires a device preset and a current config.
            if (config == null || configVersion != mPresetConfigVersion.get()) return;

            // Glyph Processing (Only if supported and enabled)
            if (mMaxBrightness > 0 && mSelectedDevice != DeviceProfile.DEVICE_UNKNOWN) {
                boolean hasActivity = false;
                if (fftraw != null) { for (int val : fftraw) if (val > 20) { hasActivity = true; break; } }
                if (hasActivity) {
                    mLastActivityTimeMs = now;
                }
                mLastHasActivity = hasActivity;
                
                boolean recentActivity = hasActivity || (mLastActivityTimeMs > 0 && (now - mLastActivityTimeMs < 1000L));
                boolean shouldMaintain = mIdleBreathingEnabled || recentActivity;
                if (shouldMaintain) { 
                    if (!mSessionOpen) ensureGlyphSession(); 
                } else {
                    if (mSessionOpen) clearGlyphSession();
                }

                int[] processedFft = fftraw;
                if (mGlyphThreshold > 0.001f && fftraw != null) {
                    int thresholdFft = (int) (mGlyphThreshold * 4095f);
                    processedFft = fftraw.clone();
                    for (int i = 0; i < processedFft.length; i++) {
                        if (processedFft[i] < thresholdFft) processedFft[i] = 0;
                    }
                }

                int[] frameColors = mGlyphRenderer.processFrame(processedFft, config, now, isSilent);
                updateIdleBreathingWakeLock(mIdleBreathingEnabled && mMaxBrightness > 0);
                if (frameColors != null && canPushGlyphFrames()) {
                    try {
                        if (DeviceProfile.getMatrixWidth(mSelectedDevice) > 0) {
                            if (mGMM != null) mGMM.setAppMatrixFrame(frameColors);
                        } else if (mGM != null) {
                            mGM.setFrameColors(frameColors);
                        }
                    } catch (Exception ignored) {}
                }
            } else {
                if (mSessionOpen) clearGlyphSession();
            }
        } catch (Exception e) { Log.e(TAG, "processFrame error", e); }
    }

    private static boolean isFftSilent(int[] fftraw) {
        if (fftraw == null) return true;
        for (int value : fftraw) {
            if (value > 20) return false;
        }
        return true;
    }

    private void dispatchDueFrames(ArrayDeque<PendingFrame> pendingFrames) {
        if (pendingFrames == null) return; long nowMs = SystemClock.elapsedRealtime(); PendingFrame latestDueFrame = null;
        while (!pendingFrames.isEmpty()) { PendingFrame frame = pendingFrames.peekFirst(); if (frame == null || frame.dueAtMs > nowMs) break; latestDueFrame = pendingFrames.removeFirst(); }
        if (latestDueFrame != null) {
            try {
                synchronized (mFftLock) {
                    mPreviousRawFFT = mLatestRawFFT.clone();
                    mLatestRawFFT = latestDueFrame.fftraw;
                }
                mIsSilent = latestDueFrame.isSilent;

                if (mUiRange != null) {
                    int maxDiff = 0;
                    for (int i = mUiRange.logBinLo; i <= mUiRange.logBinHi && i < mLatestRawFFT.length; i++) {
                        int diff = Math.max(0, mLatestRawFFT[i] - mPreviousRawFFT[i]);
                        if (diff > maxDiff) maxDiff = diff;
                    }
                    mLatestUiPeakDiff = maxDiff / 2047f; // Use 2047 for diff scaling similar to GlyphRenderer
                }

                if (mScreenOn) {
                    UnifiedVisualizerView v = mUnifiedVisualizerView;
                    if (v != null) v.updateMagnitudes(mLatestRawFFT);
                }

                float hRawPeak = getLatestHapticPeak();
                float fRawPeak = getLatestFlashlightPeak();
                sHapticRawPeakFlow.setValue(hRawPeak);
                sFlashlightRawPeakFlow.setValue(fRawPeak);

                if (mCapturing && mHapticEnabled) {
                    if (mHapticMode == HapticMode.BASS_TO_AMPLITUDE) {
                        if (mContinuousHapticEngine != null) {
                            float intensity = mContinuousHapticEngine.performHapticFeedback(hRawPeak, latestDueFrame.config);
                            sHapticMotorIntensityFlow.setValue(intensity);
                        }
                        sHapticBeatFlow.setValue(false);
                    } else if (mBeatDetectionEngine != null) {
                        mBeatDetectionEngine.performHapticFeedback(mLatestRawFFT, mHapticRange);
                        sHapticMotorIntensityFlow.setValue(mBeatDetectionEngine.getCurrentIntensity());
                        sHapticBeatFlow.setValue(mBeatDetectionEngine.isBeatTriggeredThisFrame());
                    }
                } else {
                    sHapticMotorIntensityFlow.setValue(0f);
                    sHapticBeatFlow.setValue(false);
                }

                if (mCapturing && mFlashlightEnabled && mFlashlightEngine != null && mSelectedDevice != DeviceProfile.DEVICE_NP3ALITE) {
                    mFlashlightEngine.performFlashlightFeedback(fRawPeak, latestDueFrame.config, mLatestRawFFT, mFlashlightRange != null ? mFlashlightRange.logBinLo : 0, mFlashlightRange != null ? mFlashlightRange.logBinHi : 0);
                    int levels = mFlashlightEngine.getTorchIntensityLevels();
                    float intensity = (levels > 1) ? (float) mFlashlightEngine.getCurrentLevel() / levels : (mFlashlightEngine.getCurrentLevel() > 0 ? 1f : 0f);
                    sFlashlightMotorIntensityFlow.setValue(intensity);
                    sFlashlightBeatFlow.setValue(mFlashlightMode == TorchMode.BEAT_DETECTION && mFlashlightEngine.isBeatTriggeredThisFrame());
                } else if (mSelectedDevice != DeviceProfile.DEVICE_NP3ALITE) {
                    sFlashlightMotorIntensityFlow.setValue(0f);
                    sFlashlightBeatFlow.setValue(false);
                }

                processFrame(latestDueFrame.fftraw, latestDueFrame.config, latestDueFrame.configVersion, latestDueFrame.isSilent);
            } catch (Exception e) { Log.e(TAG, "Error dispatching frame", e); }
        }
    }
    private void setupVisualizerCapture() {
        releaseVisualizer(); SystemClock.sleep(250);
        try {
            mAudioProcessor.updateFFTSize();
            mHapticRange = new AudioProcessor.FrequencyRange(mHapticMinHz, mHapticMaxHz);
            mFlashlightRange = new AudioProcessor.FrequencyRange(mFlashlightMinHz, mFlashlightMaxHz);
            
            Log.d(TAG, "setupVisualizerCapture: initializing Android Visualizer (session 0)");
            int maxRetries = 2;
            for (int attempt = 0; attempt < maxRetries; attempt++) {
                try {
                    mVisualizer = new Visualizer(0);
                    if (mVisualizer != null) break;
                } catch (Exception e) {
                    Log.e(TAG, "Failed to create Visualizer(0) (attempt " + (attempt + 1) + "): " + e.getMessage(), e);
                    releaseVisualizer();
                    if (attempt < maxRetries - 1) {
                        SystemClock.sleep(500);
                    }
                }
            }

            if (mVisualizer != null) {
                int captureSize = 1024;
                try {
                    int[] range = Visualizer.getCaptureSizeRange();
                    if (range != null && range.length > 1) {
                        captureSize = Math.min(range[1], 1024);
                    }
                } catch (Exception e) {
                    Log.w(TAG, "Failed to query Visualizer capture size range: " + e.getMessage());
                }

                try {
                    mVisualizer.setCaptureSize(captureSize);
                } catch (Exception e) {
                    Log.e(TAG, "Failed to set Visualizer capture size: " + e.getMessage(), e);
                }
                
                int captureRate = 50000;
                try {
                    captureRate = Math.min(Visualizer.getMaxCaptureRate(), 50000);
                } catch (Exception ignored) {}

                mVisualizer.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                    @Override public void onWaveFormDataCapture(Visualizer v, byte[] w, int sr) {
                        try {
                            processVisualizerWaveform(w, sr);
                        } catch (Exception e) {
                            Log.e(TAG, "Error in processVisualizerWaveform callback", e);
                        }
                    }
                    @Override public void onFftDataCapture(Visualizer v, byte[] f, int sr) {}
                }, captureRate, true, false);
                
                int result = Visualizer.ERROR;
                try {
                    result = mVisualizer.setEnabled(true);
                } catch (Exception e) {
                    Log.e(TAG, "Exception enabling Visualizer: " + e.getMessage(), e);
                }

                if (result != Visualizer.SUCCESS) {
                    Log.e(TAG, "setupVisualizerCapture: failed to enable visualizer, error code: " + result);
                    releaseVisualizer();
                } else {
                    Log.d(TAG, "setupVisualizerCapture: visualizer enabled successfully with rate " + captureRate);
                }
            }
        } catch (Exception e) { 
            Log.e(TAG, "setupVisualizerCapture: exception during initialization", e);
            releaseVisualizer(); 
        }
    }

    private void processVisualizerWaveform(byte[] waveform, int samplingRate) {
        if (!mCapturing || waveform == null || waveform.length == 0) return;

        try {
            boolean hasSignal = false;
            for (byte b : waveform) {
                if (Math.abs((b & 0xFF) - 128) > 3) {
                    hasSignal = true;
                    break;
                }
            }
            boolean isSilent = !hasSignal;

            boolean deepSilence = mGlyphRenderer != null && mGlyphRenderer.isDeeplySilent();
            if (deepSilence && isSilent) {
                PendingFrame frame = new PendingFrame(EMPTY_FFT, mVisualizerConfig, mPresetConfigVersion.get(), SystemClock.elapsedRealtime() + getEffectiveLatencyMs(), true);
                synchronized (mVisualizerPendingFrames) { mVisualizerPendingFrames.addLast(frame); dispatchDueFrames(mVisualizerPendingFrames); }
                return;
            }

            // Robust sampling rate detection: handle both Hz (most devices) and mHz (docs)
            int hz = (samplingRate > 1000000) ? (samplingRate / 1000) : samplingRate;
            if (hz < 8000) hz = 44100; // Fallback for invalid values

            mAudioProcessor.updateFFTSize(hz);
            float sensitivity = getSensitivityForSource(CaptureSource.VIZUALIZER);
            short[] hop = new short[waveform.length]; 
            for (int i = 0; i < waveform.length; i++) {
                int val = (int) ((((waveform[i] & 0xFF) - 128) << 8) * sensitivity);
                hop[i] = (short) Math.max(-32768, Math.min(32767, val));
            }
            AudioProcessor.AudioFrameResult result = mAudioProcessor.processAudioFrame(hop, AudioProcessor.SourceType.VIZUALIZER, mVisualizerConfig != null ? mVisualizerConfig.decay : 0.85f);
            if (result == null) return;
            PendingFrame frame = new PendingFrame(result.fftraw, mVisualizerConfig, mPresetConfigVersion.get(), SystemClock.elapsedRealtime() + getEffectiveLatencyMs(), isSilent);
            synchronized (mVisualizerPendingFrames) { mVisualizerPendingFrames.addLast(frame); dispatchDueFrames(mVisualizerPendingFrames); }
        } catch (Exception e) {
            Log.e(TAG, "Error in processVisualizerWaveform", e);
        }
    }

    private void runCaptureLoop(AudioRecord record) {
        int sampleRate = record.getSampleRate();
        if (sampleRate <= 0) sampleRate = SAMPLE_RATE;
        mCurrentSampleRate = sampleRate;
        mAudioProcessor.updateFFTSize(sampleRate);
        int hopSize = Math.max(1, Math.round(sampleRate / (float) FPS));
        short[] hop = new short[hopSize];
        boolean confirmedSilent = true;
        long silenceStartedAtMs = 0L;
        while (mCapturing) {
            int read = 0;
            try {
                read = record.read(hop, 0, hopSize, AudioRecord.READ_BLOCKING);
            } catch (Exception e) {
                Log.w(TAG, "AudioRecord read interrupted or record closed: " + e.getMessage());
                break;
            }
            if (!mCapturing) break;
            if (read < 0) {
                Log.w(TAG, "AudioRecord read error: " + read);
                break;
            }
            if (read == 0) continue;

            CaptureSource source = mCaptureSource;
            float sensitivity = getSensitivityForSource(source);
            if (sensitivity != 1.0f) {
                for (int i = 0; i < read; i++) {
                    int scaled = (int) (hop[i] * sensitivity);
                    hop[i] = (short) Math.max(-32768, Math.min(32767, scaled));
                }
            }

            int silThreshold = source == CaptureSource.INTERNAL ? 50
                    : source == CaptureSource.MIC ? 100 : 250;
            boolean hasSignal = false;
            for (int i = 0; i < read; i++) {
                if (Math.abs(hop[i]) > silThreshold) {
                    hasSignal = true;
                    break;
                }
            }
            long nowMs = SystemClock.elapsedRealtime();
            if (hasSignal) {
                if (confirmedSilent && source == CaptureSource.MIC) {
                    mAudioProcessor.resetMicState();
                }
                confirmedSilent = false;
                silenceStartedAtMs = 0L;
            } else if (!confirmedSilent) {
                if (silenceStartedAtMs == 0L) silenceStartedAtMs = nowMs;
                if (nowMs - silenceStartedAtMs >= SILENCE_CONFIRMATION_MS) {
                    confirmedSilent = true;
                }
            }
            boolean isSilent = confirmedSilent;

            boolean deepSilence = mGlyphRenderer != null && mGlyphRenderer.isDeeplySilent();
            if (deepSilence && isSilent) {
                PendingFrame frame = new PendingFrame(EMPTY_FFT, mVisualizerConfig, mPresetConfigVersion.get(), SystemClock.elapsedRealtime() + getEffectiveLatencyMs(), true);
                synchronized(mVisualizerPendingFrames) { mVisualizerPendingFrames.addLast(frame); dispatchDueFrames(mVisualizerPendingFrames); }
                continue;
            }

            AudioProcessor.SourceType type;
            if (source == CaptureSource.MIC) {
                type = AudioProcessor.SourceType.MIC;
            } else if (source == CaptureSource.ROOT) {
                type = AudioProcessor.SourceType.ROOT;
            } else {
                type = AudioProcessor.SourceType.INTERNAL;
            }
            AudioProcessor.AudioFrameResult result = mAudioProcessor.processAudioFrame(
                    hop, read, type, mVisualizerConfig != null ? mVisualizerConfig.decay : 0.85f);
            if (result == null) continue;
            PendingFrame frame = new PendingFrame(result.fftraw, mVisualizerConfig, mPresetConfigVersion.get(), SystemClock.elapsedRealtime() + getEffectiveLatencyMs(), isSilent);
            synchronized(mVisualizerPendingFrames) { mVisualizerPendingFrames.addLast(frame); dispatchDueFrames(mVisualizerPendingFrames); }
        }
    }

    private void turnOffGlyphs() {
        if (mGM != null && mSessionOpen) { int count = resolveGlyphCount(); if (count > 0) try { mGM.setFrameColors(new int[count]); } catch (Exception ignored) {} try { mGM.turnOff(); } catch (Exception ignored) {} }
        if (mGMM != null && mSessionOpen) { int size = DeviceProfile.getMatrixWidth(mSelectedDevice) * DeviceProfile.getMatrixHeight(mSelectedDevice); if (size > 0) try { mGMM.setAppMatrixFrame(new int[size]); } catch (Exception ignored) {} }
    }

    private void ensureGlyphSession() {
        if (mMaxBrightness <= 0 || mSelectedDevice == DeviceProfile.DEVICE_UNKNOWN || !sIsRunning) return;

        if (!mIdleBreathingEnabled) {
            long now = SystemClock.elapsedRealtime();
            boolean recentActivity = mLastHasActivity || (mLastActivityTimeMs > 0 && (now - mLastActivityTimeMs < 1000L));
            if (!recentActivity) {
                return;
            }
        }

        boolean isMatrixDevice = DeviceProfile.getMatrixWidth(mSelectedDevice) > 0;
        if (mGM == null || !mGMConnected || (isMatrixDevice && (mGMM == null || !mGMMConnected))) {
            ensureGlyphManagerInitialized();
            return; // Callback will re-invoke this
        }

        try {
            registerGlyphManager();
            if (isMatrixDevice) {
                registerGlyphMatrixManager();
            }
            if (mGM != null) {
                mGM.openSession();
                mSessionOpen = true;
            }
        } catch (GlyphException | NullPointerException e) {
            Log.e(TAG, "Failed to open Glyph session", e);
        }
    }

    private void clearGlyphSession() {
        try {
            turnOffGlyphs();
            updateIdleBreathingWakeLock(false);
            if (mSessionOpen) {
                if (DeviceProfile.getMatrixWidth(mSelectedDevice) > 0) {
                    if (mGMM != null) {
                        try { mGMM.closeAppMatrix(); } catch (Exception ignored) {}
                    }
                }
                if (mGM != null) {
                    try { mGM.closeSession(); } catch (Exception ignored) {}
                }
                mSessionOpen = false;
            }
        } catch (Exception ignored) {}
    }

    private boolean canPushGlyphFrames() { if (mSelectedDevice == DeviceProfile.DEVICE_UNKNOWN) return false; if (DeviceProfile.getMatrixWidth(mSelectedDevice) > 0) return mGMM != null; return mGM != null && mSessionOpen; }

    private void updateIdleBreathingWakeLock(boolean shouldHold) {
        if (mIdleBreathingWakeLock == null) return;
        try {
            if (shouldHold) {
                if (!mIdleBreathingWakeLock.isHeld()) {
                    mIdleBreathingWakeLock.acquire();
                    Log.d(TAG, "Acquired WakeLock for idle breathing animation");
                }
            } else {
                if (mIdleBreathingWakeLock.isHeld()) {
                    mIdleBreathingWakeLock.release();
                    Log.d(TAG, "Released WakeLock for idle breathing animation");
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error updating idle breathing WakeLock", e);
        }
    }

    private int resolveGlyphCount() { return mVisualizerConfig != null ? mVisualizerConfig.zones.length : DeviceProfile.getLedCount(mSelectedDevice); }

    private Notification buildNotification() {
        ensureNotificationChannel();
        
        PendingIntent contentIntent = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent deleteIntent = PendingIntent.getService(
                this, 99,
                new Intent(this, AudioCaptureService.class).setAction(ACTION_NOTIFICATION_DISMISSED),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
        );

        long captureStartTime = System.currentTimeMillis() - getCaptureDurationMs();
        
        String baseContent = mMaxBrightness > 0 && mVisualizerConfig != null ? mVisualizerConfig.name : getString(R.string.notification_title);
        String suffix = "";
        if (mNotificationSwipeCount == 1) {
            suffix = getString(R.string.notification_swipe_away_1);
        } else if (mNotificationSwipeCount == 2) {
            suffix = getString(R.string.notification_swipe_away_2);
        } else if (mNotificationSwipeCount >= 3) {
            suffix = getString(R.string.notification_swipe_away_3);
        }
        String content = suffix.isEmpty() ? baseContent : baseContent + " " + suffix;
        
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(content)
            .setSmallIcon(getSafeNotificationIcon())
            .setContentIntent(contentIntent)
            .setDeleteIntent(deleteIntent)
            .setUsesChronometer(true)
            .setWhen(captureStartTime)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true);
            
        int addedButtons = 0;
        String[] buttons = {mNotifButton1, mNotifButton2, mNotifButton3};
        for (int i = 0; i < buttons.length; i++) {
            String actionType = buttons[i];
            if (actionType == null || "none".equals(actionType)) continue;

            String label = "";
            String intentAction = "";
            boolean isActive = false;
            int reqCode = 10 + i;

            if ("glyphs".equals(actionType)) {
                if (mSelectedDevice == DeviceProfile.DEVICE_UNKNOWN) continue;
                label = getString(R.string.notification_action_glyphs);
                intentAction = ACTION_TOGGLE_GLYPHS;
                isActive = mMaxBrightness > 0;
            } else if ("haptics".equals(actionType)) {
                if (!mHasHapticMotor) continue;
                label = getString(R.string.notification_action_haptics);
                intentAction = ACTION_TOGGLE_HAPTICS;
                isActive = mHapticEnabled;
            } else if ("torch".equals(actionType)) {
                if (!mHasFlashlight) continue;
                label = getString(R.string.notification_action_flash);
                intentAction = ACTION_TOGGLE_TORCH;
                isActive = mFlashlightEnabled;
            } else if ("overlay".equals(actionType) || "edge".equals(actionType) || "lens".equals(actionType)) {
                label = getString(R.string.notification_action_overlay);
                intentAction = ACTION_TOGGLE_OVERLAY;
                isActive = mOverlayEnabled || mEdgeVisualizerEnabled || mLensVisualizerEnabled;
            } else if ("broadcast".equals(actionType)) {
                label = getString(R.string.notification_action_broadcast);
                intentAction = ACTION_TOGGLE_BROADCAST;
                isActive = mBroadcastEnabled;
            }

            if (!intentAction.isEmpty() && !label.isEmpty()) {
                PendingIntent pi = PendingIntent.getService(this, reqCode, new Intent(this, AudioCaptureService.class).setAction(intentAction), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                builder.addAction(0, isActive ? label.toUpperCase(Locale.ROOT) : label, pi);
                addedButtons++;
            }
        }
        
        if (addedButtons <= 2) {
            PendingIntent stopPi = PendingIntent.getService(this, 1, createStopIntent(this), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            builder.addAction(android.R.drawable.ic_media_pause, getString(R.string.notification_action_stop), stopPi);
        }

        return builder.build();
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

    private String formatDuration(long ms) { long s = (ms / 1000) % 60; long m = (ms / 60000) % 60; long h = (ms / 3600000); return h > 0 ? String.format(Locale.US, "%d:%02d:%02d", h, m, s) : String.format(Locale.US, "%02d:%02d", m, s); }
    private void ensureNotificationChannel() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notification_channel_audio_capture_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription(getString(R.string.notification_channel_audio_capture_desc));
            nm.createNotificationChannel(channel);
        }
    }
    private void refreshNotification() { if (mCapturing) { NotificationManager nm = getSystemService(NotificationManager.class); if (nm != null) nm.notify(NOTIF_ID, buildNotification()); } }

    private void updateOverlayVisibility() {
        scheduleForegroundCheckIfNeeded();
        mMainHandler.post(() -> {
            if (mWindowManager == null) mWindowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
            
            boolean anyEnabled = (mEdgeVisualizerEnabled || mOverlayEnabled || mLensVisualizerEnabled) && mCapturing && !mBlacklistSuppressed;

            if (anyEnabled) {
                if (mUnifiedVisualizerView == null) {
                    mUnifiedVisualizerView = new UnifiedVisualizerView(this);
                    mUnifiedVisualizerView.setAlpha(0f);
                    Point screenSize = new Point();
                    mWindowManager.getDefaultDisplay().getRealSize(screenSize);

                    mUnifiedLayoutParams = new WindowManager.LayoutParams(
                            WindowManager.LayoutParams.MATCH_PARENT,
                            screenSize.y,
                            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE |
                                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN |
                                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS |
                                    WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS,
                            PixelFormat.TRANSLUCENT
                    );
                    mUnifiedLayoutParams.gravity = Gravity.TOP | Gravity.START;
                    if (Build.VERSION.SDK_INT >= 28) {
                        mUnifiedLayoutParams.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                    }
                    if (Build.VERSION.SDK_INT >= 30) {
                        mUnifiedLayoutParams.setFitInsetsTypes(0);
                        mUnifiedLayoutParams.setFitInsetsIgnoringVisibility(true);
                    }
                    try { 
                        mWindowManager.addView(mUnifiedVisualizerView, mUnifiedLayoutParams); 
                    } catch (Exception ignored) {}
                }
                mUnifiedVisualizerView.animate().alpha(1f).setDuration(250).start();
                updateUnifiedProperties();
            } else if (mUnifiedVisualizerView != null) {
                mUnifiedVisualizerView.animate().alpha(0f).setDuration(250).withEndAction(() -> {
                    if (mUnifiedVisualizerView != null && mUnifiedVisualizerView.getAlpha() < 0.01f) {
                        try { mWindowManager.removeView(mUnifiedVisualizerView); } catch (Exception ignored) {}
                        mUnifiedVisualizerView = null;
                        mUnifiedLayoutParams = null;
                    }
                }).start();
            }
        });
    }

    private void updateUnifiedProperties() {
        mMainHandler.post(() -> {
            if (mUnifiedVisualizerView == null) return;
            float density = getResources().getDisplayMetrics().density;
            
            mUnifiedVisualizerView.setScreenOn(mScreenOn);
            mUnifiedVisualizerView.setRoundedBarsEnabled(mRoundedBarsEnabled);
            
            mUnifiedVisualizerView.setEdgeProperties(
                    mEdgeVisualizerEnabled && mCapturing,
                    (int) (mEdgeThickness * density),
                    mEdgeSensitivity,
                    mEdgeBarCountHoriz,
                    mEdgeBarCountVert,
                    mEdgeCornerRadius * density,
                    mEdgeTopEnabled,
                    mEdgeBottomEnabled,
                    mEdgeColor,
                    mEdgeOpacity,
                    mEdgeGlowBlurRadius,
                    mEdgeStyle,
                    mEdgeGlowSmooth
            );

            int extraPaddingPx = (int) (64 * density);
            int glowInsetPx = (mOverlayStyle == VisualizerStyle.GLOW)
                    ? (int) Math.max(extraPaddingPx, mOverlayGlowBlurRadius * 4f)
                    : extraPaddingPx;
            
            mUnifiedVisualizerView.setOverlayProperties(
                    mOverlayEnabled && mCapturing,
                    (int) (mOverlayWidth * density) + glowInsetPx * 2,
                    (int) (mOverlayHeight * density),
                    (int) (mOverlayHeightBottom * density),
                    (int) (mOverlayYOffset * density) - glowInsetPx,
                    mOverlaySensitivity,
                    mOverlaySensitivityBottom,
                    mOverlayTopEnabled,
                    mOverlayBottomEnabled,
                    mOverlayColor,
                    mOverlayOpacity,
                    mOverlayGlowBlurRadius,
                    mOverlayStyle,
                    glowInsetPx,
                    mEmulateHdrOpacity,
                    mOverlayGlowSmooth,
                    mOverlayBarCount
            );

            mUnifiedVisualizerView.setLensProperties(
                    mLensVisualizerEnabled && mCapturing,
                    mLensVisualizerRadius * density,
                    mLensVisualizerWidth * density,
                    mLensVisualizerX,
                    mLensVisualizerY,
                    mLensVisualizerBarWidth * density,
                    mLensVisualizerMaxHeight * density,
                    mLensVisualizerBarCount,
                    mLensVisualizerSensitivity,
                    mLensColor,
                    mLensOpacity,
                    mLensGlowBlurRadius,
                    mLensStyle,
                    mLensGlowSmooth
            );

            mUnifiedVisualizerView.setGradientProperties(
                    mVisualizerColorType,
                    mOverlayGradientColors,
                    mEdgeGradientColors,
                    mLensGradientColors,
                    mGradientSpinToBeat,
                    mGradientSmoothness,
                    mGradientPhase
            );
        });
    }

    public static void requestTileRefresh(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                TileService.requestListeningState(context, new ComponentName(context, VisualizerTileService.class));
                TileService.requestListeningState(context, new ComponentName(context, IdleBreathingTileService.class));
            } catch (Exception ignored) {}
        }
    }

    private void requestTileRefresh() {
        requestTileRefresh(this);
    }

    public static void requestWidgetRefresh(Context context) { Intent intent = new Intent("com.better.nothing.music.vizualizer.REFRESH_WIDGET"); intent.setPackage(context.getPackageName()); context.sendBroadcast(intent); }
    private void requestWidgetRefresh() { requestWidgetRefresh(this); }
    private static int[] getAlbumArtGradientColors(SharedPreferences prefs, int fallbackColor) {
        String encoded = prefs.getString("album_art_gradient_colors", null);
        if (encoded == null) return new int[] { fallbackColor, fallbackColor, fallbackColor };
        String[] parts = encoded.split(",");
        if (parts.length != 3) return new int[] { fallbackColor, fallbackColor, fallbackColor };
        try {
            return new int[] {
                    Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])
            };
        } catch (NumberFormatException ignored) {
            return new int[] { fallbackColor, fallbackColor, fallbackColor };
        }
    }

    private static int[] getGradientColorsForId(SharedPreferences prefs, String gradientId, int fallbackColor) {
        if (gradientId == null) {
            return new int[] { (int) 0xFFFF1744, (int) 0xFFD71921, (int) 0xFF6D1016, (int) 0xFFFFFFFF };
        }
        int[] colors = getDefaultPresetColors(gradientId);
        if (colors != null) {
            return colors;
        }
        String customJson = prefs.getString("custom_visualizer_gradients", null);
        if (customJson != null) {
            try {
                org.json.JSONArray arr = new org.json.JSONArray(customJson);
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONObject obj = arr.getJSONObject(i);
                    if (gradientId.equals(obj.optString("id"))) {
                        org.json.JSONArray cArr = obj.optJSONArray("colors");
                        if (cArr != null && cArr.length() > 0) {
                            int[] cList = new int[cArr.length()];
                            for (int j = 0; j < cArr.length(); j++) {
                                cList[j] = cArr.getInt(j);
                            }
                            return cList;
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return new int[] { (int) 0xFFFF1744, (int) 0xFFD71921, (int) 0xFF6D1016, (int) 0xFFFFFFFF };
    }

    private static int[] getDefaultPresetColors(String id) {
        switch (id) {
            case "preset_nothing_red":
                return new int[] { (int) 0xFFFF1744, (int) 0xFFD71921, (int) 0xFF6D1016, (int) 0xFFFFFFFF };
            case "preset_neon_cyber":
                return new int[] { (int) 0xFF00F5FF, (int) 0xFF00A3FF, (int) 0xFFB52EFF, (int) 0xFFFF25A8 };
            case "preset_sunset":
                return new int[] { (int) 0xFFFF3D71, (int) 0xFFFF7A45, (int) 0xFFFFC83D, (int) 0xFFFFE08A };
            case "preset_aurora":
                return new int[] { (int) 0xFF00E676, (int) 0xFF20E3B2, (int) 0xFF00CFF2, (int) 0xFF7A52FF };
            case "preset_rainbow":
                return new int[] { (int) 0xFFFF365D, (int) 0xFFFFC400, (int) 0xFF5BE12C, (int) 0xFF20C6FF, (int) 0xFF8B5CF6 };
            case "preset_soft_pastel":
                return new int[] { (int) 0xFFFFC2CC, (int) 0xFFFFD9A8, (int) 0xFFE8F5B7, (int) 0xFFA9E7D1, (int) 0xFFC4C6FF };
            case "preset_monochrome":
                return new int[] { (int) 0xFFFFFFFF, (int) 0xFFC5C8CC, (int) 0xFF7C828A, (int) 0xFF34383D, (int) 0xFF111315 };
            case "preset_deep_space":
                return new int[] { (int) 0xFF071A3D, (int) 0xFF102F77, (int) 0xFF7B2CBF, (int) 0xFF00D4FF };
            case "preset_ocean":
                return new int[] { (int) 0xFF001B48, (int) 0xFF005A8D, (int) 0xFF009FC5, (int) 0xFF62D9D4, (int) 0xFFDAF7F5 };
            case "preset_electric_lime":
                return new int[] { (int) 0xFF0B301C, (int) 0xFF18A558, (int) 0xFF72F22A, (int) 0xFFE1FF5C };
            case "preset_rose_gold":
                return new int[] { (int) 0xFF5A1A38, (int) 0xFFB84E75, (int) 0xFFE8A1A1, (int) 0xFFF6D1A7 };
            case "preset_thermal":
                return new int[] { (int) 0xFF10122E, (int) 0xFF4B30A8, (int) 0xFFF12F76, (int) 0xFFFFA62B, (int) 0xFFFFF48C };
            default:
                return null;
        }
    }

    public static float getSafeFloat(SharedPreferences prefs, String key, float defValue) {
        if (prefs == null) return defValue;
        try {
            return prefs.getFloat(key, defValue);
        } catch (ClassCastException e) {
            try {
                Object val = prefs.getAll().get(key);
                if (val instanceof Number) {
                    float f = ((Number) val).floatValue();
                    prefs.edit().putFloat(key, f).apply();
                    return f;
                }
            } catch (Exception ignored) {}
            return defValue;
        }
    }

    public static int getSafeInt(SharedPreferences prefs, String key, int defValue) {
        if (prefs == null) return defValue;
        try {
            return prefs.getInt(key, defValue);
        } catch (ClassCastException e) {
            try {
                Object val = prefs.getAll().get(key);
                if (val instanceof Number) {
                    int i = ((Number) val).intValue();
                    prefs.edit().putInt(key, i).apply();
                    return i;
                }
            } catch (Exception ignored) {}
            return defValue;
        }
    }

    public static int loadLatencyCompensationMs(Context context, int device) { return getSafeInt(context.getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE), "latency_device_" + device, 0); }
    public static int loadLatencyCompensationMs(Context context, int device, String routeKey) { if (routeKey == null || routeKey.isEmpty()) return loadLatencyCompensationMs(context, device); return getSafeInt(context.getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE), "latency_" + routeKey, loadLatencyCompensationMs(context, device)); }
    public static float loadGamma(Context context) { return getSafeFloat(context.getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE), "gamma_value", 2.5f); }

    public static boolean isHapticEnabledGlobal(Context context) { return context.getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE).getBoolean("haptic_motor_enabled", false); }
    public static Intent createStopIntent(Context context) { Intent intent = new Intent(context, AudioCaptureService.class); intent.setAction(ACTION_STOP); return intent; }
    private void refreshPresetCatalog() throws IOException, JSONException {
        JSONObject root = loadZonesConfigRoot(this); mAvailablePresetKeys = getPresetKeysForPhoneModel(root, phoneModelForDevice(mSelectedDevice)); if (mAvailablePresetKeys.isEmpty()) mAvailablePresetKeys = getAllPresetKeys(root);
    }

    private AudioProcessor.VisualizerConfig loadVisualizerConfig(String presetKey, int sampleRate) throws IOException, JSONException {
        JSONObject root = loadZonesConfigRoot(this); JSONObject p = root.optJSONObject(presetKey); if (p == null) throw new JSONException("Preset not found"); JSONArray za = p.optJSONArray("zones"); if (za == null || za.length() == 0) throw new JSONException("No zones");
        double da = p.has("decay-alpha") ? p.optDouble("decay-alpha", 0.8) : root.optDouble("decay-alpha", 0.8);
        da *= mGlyphDecaySpeed;
        AudioProcessor.ZoneSpec[] zs = parseZoneSpecs(za);
        Map<String, String> translations = com.better.nothing.music.vizualizer.util.ZonesTranslationManager.getTranslationsMap(this);
        String defaultName = p.optString("preset_name", presetKey);
        String defaultDesc = p.optString("description", presetKey);
        String name = com.better.nothing.music.vizualizer.util.ZonesTranslationManager.getTranslatedPresetName(presetKey, defaultName, translations);
        String desc = com.better.nothing.music.vizualizer.util.ZonesTranslationManager.getTranslatedPresetDescription(presetKey, defaultDesc, translations);
        return buildVisualizerConfig(presetKey, name, desc, da, zs);
    }

    private AudioProcessor.VisualizerConfig buildVisualizerConfig(String pk, String name, String d, double da, AudioProcessor.ZoneSpec[] zs) {
        float ad = 0.86f + ((float) da / 10f); List<float[]> up = new ArrayList<>(); Set<String> sp = new HashSet<>();
        for (AudioProcessor.ZoneSpec z : zs) { String key = String.format(Locale.US, "%.4f|%.4f", z.lowHz, z.highHz); if (sp.add(key)) up.add(new float[]{z.lowHz, z.highHz}); }
        up.sort((l, r) -> Float.compare(l[0], r[0])); AudioProcessor.FrequencyRange[] ur = new AudioProcessor.FrequencyRange[up.size()];
        for (int i = 0; i < up.size(); i++) ur[i] = new AudioProcessor.FrequencyRange(up.get(i)[0], up.get(i)[1]);
        int[][] zr = new int[zs.length][];
        for (int z = 0; z < zs.length; z++) {
            ArrayList<Integer> os = new ArrayList<>();
            for (int r = 0; r < ur.length; r++)
                if (ur[r].lowHz == zs[z].lowHz && ur[r].highHz == zs[z].highHz) os.add(r);
            int[] m = new int[os.size()];
            for (int i = 0; i < os.size(); i++) m[i] = os.get(i);
            zr[z] = m;
        }
        return new AudioProcessor.VisualizerConfig(pk, name, d, ad, zs, ur, zr);
    }

    private AudioProcessor.ZoneSpec[] parseZoneSpecs(JSONArray za) throws JSONException {
        AudioProcessor.ZoneSpec[] zs = new AudioProcessor.ZoneSpec[za.length()];
        for (int i = 0; i < za.length(); i++) { JSONArray z = za.getJSONArray(i); float lh = (float) z.getDouble(0); float hh = (float) z.getDouble(1); zs[i] = new AudioProcessor.ZoneSpec(Math.min(lh, hh), Math.max(lh, hh), parseOptionalPercent(z, 3), parseOptionalPercent(z, 4)); }
        return zs;
    }

    private static String chooseDefaultPresetKey(String pm, List<String> pks) {
        if (pks == null || pks.isEmpty()) return DEFAULT_PRESET_KEY;
        List<String> prefs = switch (pm) { case "PHONE1" -> Arrays.asList("np1s", "np1"); case "PHONE2" -> Collections.singletonList("np2"); case "PHONE2A" -> Collections.singletonList("np2a"); case "PHONE3A" -> Arrays.asList("np3as", "np3a"); case "PHONE3" -> Collections.singletonList("np3test"); case "PHONE4A" -> Collections.singletonList("np4a"); case "PHONE4A_PRO" -> Collections.singletonList("np4ap-test"); case "PHONE4B" -> Collections.singletonList("np4b"); case "PHONE3ALITE" -> Collections.singletonList("np3alite"); default -> Collections.emptyList(); };
        for (String p : prefs) if (pks.contains(p)) return p; return pks.get(0);
    }

    private static String phoneModelForDevice(int d) { return switch (d) { case DeviceProfile.DEVICE_NP1 -> "PHONE1"; case DeviceProfile.DEVICE_NP2 -> "PHONE2"; case DeviceProfile.DEVICE_NP2A -> "PHONE2A"; case DeviceProfile.DEVICE_NP3A -> "PHONE3A"; case DeviceProfile.DEVICE_NP4A -> "PHONE4A"; case DeviceProfile.DEVICE_NP4APRO -> "PHONE4A_PRO"; case DeviceProfile.DEVICE_NP3 -> "PHONE3"; case DeviceProfile.DEVICE_NP4B -> "PHONE4B"; case DeviceProfile.DEVICE_NP3ALITE -> "PHONE3ALITE"; default -> "UNKNOWN"; }; }
    public static String loadZonesConfigVersion(Context c) { try { JSONObject root = loadZonesConfigRoot(c); return root != null ? root.optString("version", "Unknown") : "Unknown"; } catch (Exception e) { return "Unknown"; } }
    private static JSONObject loadZonesConfigRoot(Context c) throws IOException, JSONException {
        String text = loadZonesConfigText(c);
        if (text == null || text.trim().isEmpty()) return new JSONObject();
        return new JSONObject(text);
    }
    public static String loadZonesConfigText(Context c) throws IOException {
        File f = new File(c.getFilesDir(), "zones.config");
        if (f.isFile()) {
            try (FileInputStream is = new FileInputStream(f)) {
                return readFully(is);
            }
        }
        try (InputStream is = c.getAssets().open("zones.config")) {
            return readFully(is);
        } catch (java.io.FileNotFoundException e) {
            return "";
        }
    }
    private static String readFully(InputStream is) throws IOException { ByteArrayOutputStream os = new ByteArrayOutputStream(); byte[] buf = new byte[4096]; int r; while ((r = is.read(buf)) != -1) os.write(buf, 0, r); return os.toString("UTF-8"); }
    private static List<String> getAllPresetKeys(JSONObject root) { ArrayList<String> res = new ArrayList<>(); JSONArray names = root.names(); if (names != null) for (int i = 0; i < names.length(); i++) res.add(names.optString(i, "")); Collections.sort(res); return res; }
    private static List<PresetInfo> buildPresetInfos(Context c, JSONObject root, List<String> keys) {
        Map<String, String> translations = com.better.nothing.music.vizualizer.util.ZonesTranslationManager.getTranslationsMap(c);
        ArrayList<PresetInfo> res = new ArrayList<>();
        for (String k : keys) {
            JSONObject p = root.optJSONObject(k);
            if (p != null) {
                String defaultName = p.optString("preset_name", k);
                String defaultDesc = p.optString("description", k);
                String name = com.better.nothing.music.vizualizer.util.ZonesTranslationManager.getTranslatedPresetName(k, defaultName, translations);
                String desc = com.better.nothing.music.vizualizer.util.ZonesTranslationManager.getTranslatedPresetDescription(k, defaultDesc, translations);
                res.add(new PresetInfo(k, name, desc));
            }
        }
        return res;
    }
    private static List<String> getPresetKeysForPhoneModel(JSONObject root, String pm) { ArrayList<String> res = new ArrayList<>(); if ("UNKNOWN".equals(pm)) return res; JSONArray names = root.names(); if (names != null) for (int i = 0; i < names.length(); i++) { String k = names.optString(i, ""); JSONObject p = root.optJSONObject(k); if (p != null && pm.equalsIgnoreCase(p.optString("phone_model", ""))) res.add(k); } Collections.sort(res); return res; }
    private static float parseOptionalPercent(JSONArray arr, int idx) { if (idx >= arr.length()) return Float.NaN; Object r = arr.opt(idx); if (r == null || r == JSONObject.NULL) return Float.NaN; try { float v; if (r instanceof Number n) v = n.floatValue(); else { String t = String.valueOf(r).trim(); if (t.endsWith("%")) t = t.substring(0, t.length() - 1).trim(); v = Float.parseFloat(t); } if (v >= 0f && v <= 1f) v *= 100f; return v; } catch (Exception ignored) { return Float.NaN; } }
    private AudioRouteInfo mCurrentAudioRoute = null;

    public void setAudioRoute(com.better.nothing.music.vizualizer.ui.AudioRoute route) {
        if (route == null) {
            mCurrentAudioRoute = null;
        } else {
            mCurrentAudioRoute = new AudioRouteInfo(route.getStorageKey(), route.getDisplayName());
        }
        refreshLatencyForCurrentAudioRoute();
    }

    public String getActiveAudioRouteKey() {
        return mCurrentAudioRoute != null ? mCurrentAudioRoute.storageKey : null;
    }

    public String getActiveAudioRouteName() {
        return mCurrentAudioRoute != null ? mCurrentAudioRoute.displayName : getString(R.string.audio_route_none);
    }

    private void refreshLatencyForCurrentAudioRoute() {
        mCurrentAudioRoute = resolveCurrentAudioRoute();
        int latency = loadLatencyCompensationMs(this, mSelectedDevice, getActiveAudioRouteKey());
        setLatencyCompensationMs(latency);
        Log.d(TAG, "Refreshed latency for route: " + getActiveAudioRouteName() + " -> " + latency + "ms");
    }

    private boolean isBluetoothOutput(AudioDeviceInfo device) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                return device.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                       device.getType() == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                       device.getType() == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                       device.getType() == AudioDeviceInfo.TYPE_BLE_BROADCAST;
            } else {
                return device.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP;
            }
        } else {
            return device.getType() == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP;
        }
    }

    private boolean isWiredOutput(AudioDeviceInfo device) {
        return device.getType() == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
               device.getType() == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
               device.getType() == AudioDeviceInfo.TYPE_USB_HEADSET;
    }

    public static boolean hasHapticMotor(Context c) { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) { VibratorManager vm = (VibratorManager) c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE); return vm != null && vm.getDefaultVibrator().hasVibrator(); } Vibrator v = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE); return v != null && v.hasVibrator(); }
    public static boolean hasFlashlight(Context c) { return c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH); }
    private AudioRouteInfo resolveCurrentAudioRoute() {
        if (mAudioManager == null) return null;
        AudioDeviceInfo[] outputs = mAudioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS);
        AudioDeviceInfo preferred = null;
        for (AudioDeviceInfo device : outputs) {
            if (isBluetoothOutput(device)) {
                preferred = device;
                break;
            }
        }
        if (preferred == null) {
            for (AudioDeviceInfo device : outputs) {
                if (isWiredOutput(device)) {
                    preferred = device;
                    break;
                }
            }
        }
        if (preferred == null) {
            for (AudioDeviceInfo device : outputs) {
                if (device.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                    preferred = device;
                    break;
                }
            }
        }

        if (preferred != null) {
            String name = (preferred.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) ?
                    getString(R.string.internal_speaker) :
                    preferred.getProductName().toString();
            return new AudioRouteInfo(preferred.getType() + "_" + name, name);
        }
        return null;
    }

    private void applyPresetSelection(String pk) {
        if (mSelectedDevice == DeviceProfile.DEVICE_UNKNOWN) return;
        mPresetKey = pk;
        reloadConfig();
    }
    public void setPreset(String p) {
        if (mSelectedDevice == DeviceProfile.DEVICE_UNKNOWN) return;
        mPresetKey = p;
        reloadConfig();
    }

    public void connectUdp(String ip, int port) {
        Log.i(TAG, "Connecting to external UDP source: " + ip + ":" + port);
        mNetworkHostIp = ip;
        mNetworkHostPort = port;
        mCaptureSource = CaptureSource.NETWORK;
        getSharedPreferences(APP_PREFS_NAME, MODE_PRIVATE).edit()
                .putString("capture_source", CaptureSource.NETWORK.name())
                .putString("network_host_ip", ip)
                .putInt("network_host_port", port)
                .apply();
        
        if (!sIsRunning) {
            startNetworkCapture();
        } else {
            restartCapture();
        }
        
        if (mUdpSync != null) {
            mUdpSync.sendHandshake(ip, port);
        }
    }

    private int clampGlyphBrightness(int b) { return Math.max(0, Math.min(6143, b)); }
    private void resetVisualizerState() { if (mGlyphRenderer != null) mGlyphRenderer.resetState(mVisualizerConfig); }
}
