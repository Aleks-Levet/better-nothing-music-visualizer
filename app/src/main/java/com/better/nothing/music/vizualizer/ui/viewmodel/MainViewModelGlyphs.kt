package com.better.nothing.music.vizualizer.ui.viewmodel

import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.viewModelScope
import com.better.nothing.music.vizualizer.model.DeviceProfile
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.ui.MainActivity
import com.better.nothing.music.vizualizer.ui.MainViewModel
import com.better.nothing.music.vizualizer.ui.Tab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

fun MainViewModel.setGlyphsEnabled(enabled: Boolean, fromService: Boolean = false) {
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
    // AudioCaptureService.requestWidgetRefresh(ctx)
    refreshPresets()
    checkAnyOutputSelected()
}

fun MainViewModel.setGlyphThreshold(value: Float) {
    _glyphThreshold.value = value
    MainActivity.serviceStatic?.setGlyphThreshold(value)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("glyph_threshold", value) }
    }
}

fun MainViewModel.setGlyphDecaySpeed(value: Float) {
    _glyphDecaySpeed.value = value
    MainActivity.serviceStatic?.setGlyphDecaySpeed(value)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("glyph_decay_speed", value) }
    }
}

fun MainViewModel.setAlternateGlyphVizEnabled(enabled: Boolean) {
    _alternateGlyphVizEnabled.value = enabled
    MainActivity.serviceStatic?.setAlternateGlyphVizEnabled(enabled)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("alternate_glyph_viz_enabled", enabled) }
    }
}

fun MainViewModel.setMaxBrightness(value: Int) {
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

fun MainViewModel.setIdleBreathingEnabled(enabled: Boolean) {
    _idleBreathingEnabled.value = enabled
    MainActivity.serviceStatic?.setIdleBreathingEnabled(enabled)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("idle_breathing_enabled", enabled) }
    }
}

fun MainViewModel.setIdlePattern(pattern: String) {
    _idlePattern.value = pattern
    MainActivity.serviceStatic?.setIdlePattern(pattern)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("idle_pattern", pattern) }
    }
}

fun MainViewModel.setIdleBrightness(value: Float) {
    _idleBrightness.value = value
    MainActivity.serviceStatic?.setIdleBrightness(value)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("idle_brightness", value) }
    }
}

fun MainViewModel.setIdleBackgroundBrightness(value: Float) {
    _idleBackgroundBrightness.value = value
    MainActivity.serviceStatic?.setIdleBackgroundBrightness(value)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("idle_background_brightness", value) }
    }
}

fun MainViewModel.setIdleAnimationSpeed(value: Float) {
    val clampedValue = value.coerceIn(0.5f, 2.0f)
    _idleAnimationSpeed.value = clampedValue
    MainActivity.serviceStatic?.setIdleAnimationSpeed(clampedValue)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("idle_animation_speed", clampedValue) }
    }
}

fun MainViewModel.openIdleBreathingSettings() {
    selectTab(Tab.Settings)
    _expandIdleBreathingSettings.value = true
}

fun MainViewModel.consumeIdleBreathingSettingsExpansion() {
    _expandIdleBreathingSettings.value = false
}
