package com.better.nothing.music.vizualizer.ui.viewmodel

import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import androidx.lifecycle.viewModelScope
import com.better.nothing.music.vizualizer.model.BeatEngineMode
import com.better.nothing.music.vizualizer.model.TorchMode
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.ui.MainActivity
import com.better.nothing.music.vizualizer.ui.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

fun MainViewModel.setFlashlightEnabled(enabled: Boolean, fromService: Boolean = false) {
    if (_flashlightEnabled.value == enabled) return
    _flashlightEnabled.value = enabled
    if (!fromService) {
        viewModelScope.launch(Dispatchers.IO) {
            ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("flashlight_enabled", enabled) }
        }
        MainActivity.serviceStatic?.setFlashlightEnabled(enabled)
    }
    checkAnyOutputSelected()
}

fun MainViewModel.setFlashlightMode(mode: TorchMode) {
    _flashlightMode.value = mode
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("flashlight_mode", mode.name) }
    }
    MainActivity.serviceStatic?.setFlashlightMode(mode)
}

fun MainViewModel.setPhone3aLiteMode(mode: TorchMode) {
    _phone3aLiteMode.value = mode
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("phone3alite_mode", mode.name) }
    }
    MainActivity.serviceStatic?.setPhone3aLiteMode(mode)
}

fun MainViewModel.setPhone3aLiteFreqRange(min: Float, max: Float) {
    _phone3aLiteFreqMin.value = min
    _phone3aLiteFreqMax.value = max
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit {
                putInt("phone3alite_freq_min", min.toInt())
                putInt("phone3alite_freq_max", max.toInt())
            }
    }
    MainActivity.serviceStatic?.setPhone3aLiteFreqRange(min, max)
}

fun MainViewModel.setPhone3aLiteThreshold(value: Float) {
    _phone3aLiteThreshold.value = value
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("phone3alite_threshold", value) }
    }
    MainActivity.serviceStatic?.setPhone3aLiteThreshold(value)
}

fun MainViewModel.setPhone3aLiteBeatSensitivity(value: Float) {
    _phone3aLiteBeatSensitivity.value = value
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("phone3alite_beat_sensitivity", value) }
    }
    MainActivity.serviceStatic?.setPhone3aLiteBeatSensitivity(value)
}

fun MainViewModel.setPhone3aLiteBeatGamma(value: Float) {
    _phone3aLiteBeatGamma.value = value
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("phone3alite_beat_gamma", value) }
    }
    MainActivity.serviceStatic?.setPhone3aLiteBeatGamma(value)
}

fun MainViewModel.setPhone3aLiteBeatEngineMode(mode: BeatEngineMode) {
    _phone3aLiteBeatEngineMode.value = mode
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("phone3alite_beat_engine_mode", mode.name) }
    }
    MainActivity.serviceStatic?.setPhone3aLiteBeatEngineMode(mode)
}

fun MainViewModel.setPhone3aLitePulseDurationMs(ms: Int) {
    _phone3aLitePulseDurationMs.value = ms
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("phone3alite_pulse_duration_ms", ms) }
    }
    MainActivity.serviceStatic?.setPhone3aLitePulseDurationMs(ms)
}

fun MainViewModel.setNotificationButton1(action: String) {
    if (_notificationButton1.value == action) return
    _notificationButton1.value = action
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("notification_button_1", action) }
    }
    notifyServiceRefresh()
}

fun MainViewModel.setNotificationButton2(action: String) {
    if (_notificationButton2.value == action) return
    _notificationButton2.value = action
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("notification_button_2", action) }
    }
    notifyServiceRefresh()
}

fun MainViewModel.setNotificationButton3(action: String) {
    if (_notificationButton3.value == action) return
    _notificationButton3.value = action
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("notification_button_3", action) }
    }
    notifyServiceRefresh()
}

internal fun MainViewModel.notifyServiceRefresh() {
    try {
        val serviceIntent = Intent(ctx, AudioCaptureService::class.java).apply {
            action = AudioCaptureService.ACTION_REFRESH_SETTINGS
        }
        ctx.startService(serviceIntent)
    } catch (e: Exception) {
        // ignore
    }
}

fun MainViewModel.setFlashlightFreqRange(min: Float, max: Float) {
    _flashlightFreqMin.value = min
    _flashlightFreqMax.value = max
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit {
                putInt("flashlight_freq_min", min.toInt())
                putInt("flashlight_freq_max", max.toInt())
            }
    }
    MainActivity.serviceStatic?.setFlashlightFreqRange(min, max)
}

fun MainViewModel.setFlashlightThreshold(value: Float) {
    _flashlightThreshold.value = value
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("flashlight_threshold", value) }
    }
    MainActivity.serviceStatic?.setFlashlightThreshold(value)
}

fun MainViewModel.setFlashlightSpeedMs(value: Float) {
    _flashlightSpeedMs.value = value
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("flashlight_speed_ms", value) }
    }
    MainActivity.serviceStatic?.setFlashlightSpeedMs(value)
}

fun MainViewModel.setFlashlightBeatSensitivity(value: Float) {
    _flashlightBeatSensitivity.value = value
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("flashlight_beat_sensitivity", value) }
    }
    MainActivity.serviceStatic?.setFlashlightBeatSensitivity(value)
}

fun MainViewModel.setFlashlightBeatGamma(value: Float) {
    _flashlightBeatGamma.value = value
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("flashlight_beat_gamma", value) }
    }
    MainActivity.serviceStatic?.setFlashlightBeatGamma(value)
}

fun MainViewModel.setFlashlightBeatEngineMode(mode: BeatEngineMode) {
    _flashlightBeatEngineMode.value = mode
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("flashlight_beat_engine_mode", mode.name) }
    }
    MainActivity.serviceStatic?.setFlashlightBeatEngineMode(mode)
}

fun MainViewModel.setFlashlightPulseDurationMs(ms: Int) {
    _flashlightPulseDurationMs.value = ms
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("flashlight_pulse_duration_ms", ms) }
    }
    MainActivity.serviceStatic?.setFlashlightPulseDurationMs(ms)
}

fun MainViewModel.setFlashlightMaxIntensity(value: Int) {
    _flashlightMaxIntensity.value = value
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("flashlight_max_intensity", value) }
    }
    MainActivity.serviceStatic?.setFlashlightMaxIntensity(value)
}

fun MainViewModel.setFlashlightIntensityLevels(levels: Int) {
    _flashlightIntensityLevels.value = levels
    reloadFlashlightSpeedForLevels()
}

fun MainViewModel.reloadFlashlightSpeedForLevels() {
    val currentLevels = _flashlightIntensityLevels.value
    val currentSpeed = _flashlightSpeedMs.value

    val min = if (currentLevels > 1) 150f else 20f
    val max = if (currentLevels > 1) 700f else 150f

    _flashlightSpeedMs.value = currentSpeed.coerceIn(min, max)
}

fun MainViewModel.flashlightSpeedForUi(gamma: Float): Float {
    val min = if (_flashlightIntensityLevels.value > 1) 150f else 20f
    val max = if (_flashlightIntensityLevels.value > 1) 700f else 150f
    val normalized = (gamma - min) / (max - min)

    if (_flashlightIntensityLevels.value <= 1) {
        return 150f - (normalized * 130f)
    }
    return gamma.coerceIn(20f, 150f)
}

fun MainViewModel.dismissFlashlightDisclaimer() {
    _isShowingFlashlightDisclaimer.value = false
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("flashlight_disclaimer_shown", true) }
    }
}
