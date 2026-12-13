package com.better.nothing.music.vizualizer.ui.viewmodel

import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.viewModelScope
import com.better.nothing.music.vizualizer.model.BeatEngineMode
import com.better.nothing.music.vizualizer.model.HapticMode
import com.better.nothing.music.vizualizer.ui.MainActivity
import com.better.nothing.music.vizualizer.ui.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

fun MainViewModel.setHapticMotorEnabled(enabled: Boolean, fromService: Boolean = false) {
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

fun MainViewModel.setHapticMode(mode: HapticMode) {
    _hapticMode.value = mode
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("haptic_mode", mode.name) }
    }
    MainActivity.serviceStatic?.setHapticMode(mode)
}

fun MainViewModel.setHapticFreqRange(min: Float, max: Float) {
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

fun MainViewModel.setHapticMultiplier(value: Float) {
    _hapticMultiplier.value = value
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("haptic_multiplier", value) }
    }
    MainActivity.serviceStatic?.setHapticMultiplier(value)
}

fun MainViewModel.setHapticAudioGain(value: Float) {
    _hapticAudioGain.value = value
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("haptic_audio_gain", value) }
    }
    MainActivity.serviceStatic?.setHapticAudioGain(value)
}

fun MainViewModel.setHapticGamma(value: Float) {
    _hapticGamma.value = value
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("haptic_gamma", value) }
    }
    MainActivity.serviceStatic?.setHapticGamma(value)
}

fun MainViewModel.setHapticBeatSensitivity(value: Float) {
    _hapticBeatSensitivity.value = value
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("haptic_beat_sensitivity", value) }
    }
    MainActivity.serviceStatic?.setHapticBeatSensitivity(value)
}

fun MainViewModel.setHapticBeatGamma(value: Float) {
    _hapticBeatGamma.value = value
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("haptic_beat_gamma", value) }
    }
    MainActivity.serviceStatic?.setHapticBeatGamma(value)
}

fun MainViewModel.setHapticBeatEngineMode(mode: BeatEngineMode) {
    _hapticBeatEngineMode.value = mode
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("haptic_beat_engine_mode", mode.name) }
    }
    MainActivity.serviceStatic?.setHapticBeatEngineMode(mode)
}

fun MainViewModel.setHapticPulseDurationMs(ms: Int) {
    _hapticPulseDurationMs.value = ms
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("haptic_pulse_duration_ms", ms) }
    }
    MainActivity.serviceStatic?.setHapticPulseDurationMs(ms)
}
