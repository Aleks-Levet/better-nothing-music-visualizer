package com.better.nothing.music.vizualizer.logic.settings

import android.content.Context
import androidx.core.content.edit
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.logic.AudioProcessor
import com.better.nothing.music.vizualizer.logic.safeValueOf
import com.better.nothing.music.vizualizer.ui.MicrophoneMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AudioSettingsManager(context: Context) {
    private val prefs = context.getSharedPreferences("visualizer_prefs", Context.MODE_PRIVATE)

    private val _captureSource = MutableStateFlow(
        safeValueOf(
            prefs.getString("capture_source", null),
            AudioCaptureService.CaptureSource.MIC
        )
    )
    val captureSource: StateFlow<AudioCaptureService.CaptureSource> = _captureSource.asStateFlow()

    private val _microphoneMode = MutableStateFlow(
        safeValueOf(
            prefs.getString("microphone_mode", null),
            MicrophoneMode.VOICE_COMMUNICATION
        )
    )
    val microphoneMode: StateFlow<MicrophoneMode> = _microphoneMode.asStateFlow()

    private val _fftReadMethod = MutableStateFlow(
        safeValueOf(
            prefs.getString("fft_read_method", null),
            AudioProcessor.ReadMethod.RMS
        )
    )
    val fftReadMethod: StateFlow<AudioProcessor.ReadMethod> = _fftReadMethod.asStateFlow()

    private val _highQualityAnalysis = MutableStateFlow(prefs.getBoolean("high_quality_analysis", true))
    val highQualityAnalysis: StateFlow<Boolean> = _highQualityAnalysis.asStateFlow()

    fun reloadFromPreferences() {
        _captureSource.value = safeValueOf(
            prefs.getString("capture_source", null),
            AudioCaptureService.CaptureSource.MIC
        )
        _microphoneMode.value = safeValueOf(
            prefs.getString("microphone_mode", null),
            MicrophoneMode.VOICE_COMMUNICATION
        )
        _fftReadMethod.value = safeValueOf(
            prefs.getString("fft_read_method", null),
            AudioProcessor.ReadMethod.RMS
        )
        _highQualityAnalysis.value = prefs.getBoolean("high_quality_analysis", true)
    }

    fun setCaptureSource(source: AudioCaptureService.CaptureSource) {
        _captureSource.value = source
        prefs.edit { putString("capture_source", source.name) }
    }

    fun setMicrophoneMode(mode: MicrophoneMode) {
        _microphoneMode.value = mode
        prefs.edit { putString("microphone_mode", mode.name) }
    }

    fun setFftReadMethod(method: AudioProcessor.ReadMethod) {
        _fftReadMethod.value = method
        prefs.edit { putString("fft_read_method", method.name) }
    }

    fun setHighQualityAnalysis(enabled: Boolean) {
        _highQualityAnalysis.value = enabled
        prefs.edit { putBoolean("high_quality_analysis", enabled) }
    }
}
