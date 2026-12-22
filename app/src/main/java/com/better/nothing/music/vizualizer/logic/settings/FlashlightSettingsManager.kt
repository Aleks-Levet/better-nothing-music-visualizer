package com.better.nothing.music.vizualizer.logic.settings

import android.content.Context
import androidx.core.content.edit
import com.better.nothing.music.vizualizer.model.TorchMode
import com.better.nothing.music.vizualizer.logic.safeValueOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FlashlightSettingsManager(context: Context) {
    private val prefs = context.getSharedPreferences("visualizer_prefs", Context.MODE_PRIVATE)

    private val _flashlightEnabled = MutableStateFlow(prefs.getBoolean("flashlight_enabled", false))
    val flashlightEnabled: StateFlow<Boolean> = _flashlightEnabled.asStateFlow()

    private val _flashlightMode = MutableStateFlow(
        safeValueOf(prefs.getString("flashlight_mode", null), TorchMode.BEAT_DETECTION)
    )
    val flashlightMode: StateFlow<TorchMode> = _flashlightMode.asStateFlow()

    fun reloadFromPreferences() {
        _flashlightEnabled.value = prefs.getBoolean("flashlight_enabled", false)
        _flashlightMode.value = safeValueOf(
            prefs.getString("flashlight_mode", null),
            TorchMode.BEAT_DETECTION
        )
    }

    fun setFlashlightEnabled(enabled: Boolean) {
        _flashlightEnabled.value = enabled
        prefs.edit { putBoolean("flashlight_enabled", enabled) }
    }

    fun setFlashlightMode(mode: TorchMode) {
        _flashlightMode.value = mode
        prefs.edit { putString("flashlight_mode", mode.name) }
    }
}
