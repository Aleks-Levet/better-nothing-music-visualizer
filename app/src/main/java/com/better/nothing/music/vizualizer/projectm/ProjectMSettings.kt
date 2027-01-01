package com.better.nothing.music.vizualizer.projectm

import android.content.Context

class ProjectMSettings(context: Context) {
    companion object {
        private const val PREFERENCES_NAME = "projectm_prefs"
        private const val KEY_HAS_SEEN_FLICKER_WARNING = "has_seen_flicker_warning"
        private const val KEY_HAS_SEEN_SWIPE_PRESET_HINT = "has_seen_swipe_preset_hint"
        private const val KEY_MAX_SCREEN_BRIGHTNESS = "max_screen_brightness"
        private const val KEY_RELEASE_BRIGHTNESS_WHEN_SILENT = "release_brightness_when_silent"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_AUTO_SWITCH_PRESETS = "auto_switch_presets"
        private const val KEY_AUTO_SWITCH_DURATION_SECONDS = "auto_switch_duration_seconds"
        private const val KEY_PRESET_FILTER = "preset_filter"
        private const val KEY_RENDER_RESOLUTION = "render_resolution"
        private const val KEY_RENDER_FRAME_RATE = "render_frame_rate"
        private const val KEY_DISABLED_CATEGORIES = "disabled_categories"
        private const val KEY_LAST_PRESET_PATH = "last_preset_path"
        private const val KEY_SHAKE_TO_SWITCH_PRESETS = "shake_to_switch_presets"
        private const val KEY_SYNC_PRESETS_OVER_UDP = "sync_presets_over_udp"

        const val DEFAULT_AUTO_SWITCH_DURATION_SECONDS = 10
        val DEFAULT_PRESET_FILTER = PresetFilter.BNMV_OPTIMIZED
        val DEFAULT_RENDER_RESOLUTION = RenderResolution.HALF
        val DEFAULT_RENDER_FRAME_RATE = RenderFrameRate.AUTO
        val AUTO_SWITCH_DURATIONS = listOf(5, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100)
    }

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    val maxScreenBrightness: Boolean
        get() = preferences.getBoolean(KEY_MAX_SCREEN_BRIGHTNESS, false)

    val releaseBrightnessWhenSilent: Boolean
        get() = preferences.getBoolean(KEY_RELEASE_BRIGHTNESS_WHEN_SILENT, false)

    fun setReleaseBrightnessWhenSilent(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_RELEASE_BRIGHTNESS_WHEN_SILENT, enabled).apply()
    }

    val keepScreenOn: Boolean
        get() = preferences.getBoolean(KEY_KEEP_SCREEN_ON, true)

    val autoSwitchPresets: Boolean
        get() = preferences.getBoolean(KEY_AUTO_SWITCH_PRESETS, true)

    val autoSwitchDurationSeconds: Int
        get() = preferences.getInt(KEY_AUTO_SWITCH_DURATION_SECONDS, DEFAULT_AUTO_SWITCH_DURATION_SECONDS)
            .takeIf { it in AUTO_SWITCH_DURATIONS }
            ?: DEFAULT_AUTO_SWITCH_DURATION_SECONDS

    val presetFilter: PresetFilter
        get() = preferences.getString(KEY_PRESET_FILTER, null)
            ?.let { storedValue ->
                PresetFilter.entries.firstOrNull { it.preferenceValue == storedValue }
            }
            ?: DEFAULT_PRESET_FILTER

    val renderResolution: RenderResolution
        get() = preferences.getString(KEY_RENDER_RESOLUTION, null)
            ?.let { storedValue ->
                RenderResolution.entries.firstOrNull { it.preferenceValue == storedValue }
            }
            ?: DEFAULT_RENDER_RESOLUTION

    val renderFrameRate: RenderFrameRate
        get() = preferences.getString(KEY_RENDER_FRAME_RATE, null)
            ?.let { storedValue ->
                RenderFrameRate.entries.firstOrNull { it.preferenceValue == storedValue }
            }
            ?: DEFAULT_RENDER_FRAME_RATE

    var hasSeenFlickerWarning: Boolean
        get() = preferences.getBoolean(KEY_HAS_SEEN_FLICKER_WARNING, false)
        set(value) {
            preferences.edit().putBoolean(KEY_HAS_SEEN_FLICKER_WARNING, value).apply()
        }

    var hasSeenSwipePresetHint: Boolean
        get() = preferences.getBoolean(KEY_HAS_SEEN_SWIPE_PRESET_HINT, false)
        set(value) {
            preferences.edit().putBoolean(KEY_HAS_SEEN_SWIPE_PRESET_HINT, value).apply()
        }

    var lastPresetPath: String?
        get() = preferences.getString(KEY_LAST_PRESET_PATH, null)
        set(value) {
            preferences.edit().putString(KEY_LAST_PRESET_PATH, value).apply()
        }

    val shakeToSwitchPresets: Boolean
        get() = preferences.getBoolean(KEY_SHAKE_TO_SWITCH_PRESETS, true)

    fun setShakeToSwitchPresets(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_SHAKE_TO_SWITCH_PRESETS, enabled).apply()
    }

    val syncPresetsOverUdp: Boolean
        get() = preferences.getBoolean(KEY_SYNC_PRESETS_OVER_UDP, true)

    fun setSyncPresetsOverUdp(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_SYNC_PRESETS_OVER_UDP, enabled).apply()
    }

    fun setMaxScreenBrightness(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_MAX_SCREEN_BRIGHTNESS, enabled).apply()
    }

    fun setKeepScreenOn(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_KEEP_SCREEN_ON, enabled).apply()
    }

    fun setAutoSwitchPresets(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_AUTO_SWITCH_PRESETS, enabled).apply()
    }

    fun setAutoSwitchDurationSeconds(seconds: Int) {
        require(seconds in AUTO_SWITCH_DURATIONS)
        preferences.edit().putInt(KEY_AUTO_SWITCH_DURATION_SECONDS, seconds).apply()
    }

    val disabledCategories: Set<String>
        get() = preferences.getStringSet(KEY_DISABLED_CATEGORIES, emptySet()).orEmpty()

    fun isCategoryEnabled(category: String): Boolean {
        return category !in disabledCategories
    }

    fun setCategoryEnabled(category: String, enabled: Boolean) {
        val disabled = disabledCategories.toMutableSet()
        if (enabled) {
            disabled.remove(category)
        } else {
            disabled.add(category)
        }
        preferences.edit().putStringSet(KEY_DISABLED_CATEGORIES, disabled).apply()
    }

    fun setPresetFilter(filter: PresetFilter) {
        preferences.edit().putString(KEY_PRESET_FILTER, filter.preferenceValue).apply()
    }

    fun setRenderResolution(resolution: RenderResolution) {
        preferences.edit().putString(KEY_RENDER_RESOLUTION, resolution.preferenceValue).apply()
    }

    fun setRenderFrameRate(frameRate: RenderFrameRate) {
        preferences.edit().putString(KEY_RENDER_FRAME_RATE, frameRate.preferenceValue).apply()
    }

    enum class PresetFilter(internal val preferenceValue: String) {
        FAVORITES_ONLY("favorites_only"),
        BNMV_OPTIMIZED("bnmv_optimized"),
        ALL_PRESETS("all_presets"),
    }

    enum class RenderResolution(val scale: Float, internal val preferenceValue: String) {
        FULL(1f, "full"),
        HALF(0.5f, "half"),
        QUARTER(0.25f, "quarter"),
        ONE_EIGHTH(0.125f, "one_eighth"),
    }

    enum class RenderFrameRate(val fps: Int?, internal val preferenceValue: String) {
        FPS_30(30, "30"),
        FPS_60(60, "60"),
        FPS_75(75, "75"),
        FPS_90(90, "90"),
        FPS_120(120, "120"),
        AUTO(null, "auto"),
    }
}
