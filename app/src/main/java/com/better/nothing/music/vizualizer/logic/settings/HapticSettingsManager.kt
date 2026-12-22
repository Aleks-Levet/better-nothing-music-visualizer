package com.better.nothing.music.vizualizer.logic.settings

import android.content.Context
import androidx.core.content.edit
import com.better.nothing.music.vizualizer.model.HapticMode
import com.better.nothing.music.vizualizer.logic.safeValueOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class HapticSettingsManager(context: Context) {
    private val prefs = context.getSharedPreferences("visualizer_prefs", Context.MODE_PRIVATE)

    private val _hapticMotorEnabled = MutableStateFlow(prefs.getBoolean("haptic_motor_enabled", false))
    val hapticMotorEnabled: StateFlow<Boolean> = _hapticMotorEnabled.asStateFlow()

    private val _hapticMode = MutableStateFlow(
        safeValueOf(prefs.getString("haptic_mode", null), HapticMode.BEAT_DETECTION)
    )
    val hapticMode: StateFlow<HapticMode> = _hapticMode.asStateFlow()

    fun reloadFromPreferences() {
        _hapticMotorEnabled.value = prefs.getBoolean("haptic_motor_enabled", false)
        _hapticMode.value = safeValueOf(
            prefs.getString("haptic_mode", null),
            HapticMode.BEAT_DETECTION
        )
    }

    fun setHapticMotorEnabled(enabled: Boolean) {
        _hapticMotorEnabled.value = enabled
        prefs.edit { putBoolean("haptic_motor_enabled", enabled) }
    }

    fun setHapticMode(mode: HapticMode) {
        _hapticMode.value = mode
        prefs.edit { putString("haptic_mode", mode.name) }
    }
}
