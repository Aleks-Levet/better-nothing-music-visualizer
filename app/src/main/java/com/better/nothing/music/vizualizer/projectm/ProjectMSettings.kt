package com.better.nothing.music.vizualizer.projectm

import android.content.Context

class ProjectMSettings(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    val maxScreenBrightness: Boolean
        get() = preferences.getBoolean(KEY_MAX_SCREEN_BRIGHTNESS, false)

    val keepScreenOn: Boolean
        get() = preferences.getBoolean(KEY_KEEP_SCREEN_ON, true)

    val autoSwitchPresets: Boolean
        get() = preferences.getBoolean(KEY_AUTO_SWITCH_PRESETS, true)

    val autoSwitchDurationSeconds: Int
        get() = preferences.getInt(KEY_AUTO_SWITCH_DURATION_SECONDS, DEFAULT_AUTO_SWITCH_DURATION_SECONDS)
            .takeIf { it in AUTO_SWITCH_DURATIONS }
            ?: DEFAULT_AUTO_SWITCH_DURATION_SECONDS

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

    companion object {
        private const val PREFERENCES_NAME = "projectm_prefs"
        private const val KEY_MAX_SCREEN_BRIGHTNESS = "max_screen_brightness"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_AUTO_SWITCH_PRESETS = "auto_switch_presets"
        private const val KEY_AUTO_SWITCH_DURATION_SECONDS = "auto_switch_duration_seconds"

        const val DEFAULT_AUTO_SWITCH_DURATION_SECONDS = 10
        val AUTO_SWITCH_DURATIONS = listOf(5, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100)
    }
}
