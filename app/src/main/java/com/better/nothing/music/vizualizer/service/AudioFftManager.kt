package com.better.nothing.music.vizualizer.service

import com.better.nothing.music.vizualizer.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AudioFftManager(private val scope: CoroutineScope) {
    private val _fftState = MutableStateFlow(floatArrayOf())
    val fftState: StateFlow<FloatArray> = _fftState.asStateFlow()

    private val _hapticAmplitude = MutableStateFlow(0f)
    val hapticAmplitude: StateFlow<Float> = _hapticAmplitude.asStateFlow()

    private val _hapticMotorIntensity = MutableStateFlow(0f)
    val hapticMotorIntensity: StateFlow<Float> = _hapticMotorIntensity.asStateFlow()

    private val _flashlightAmplitude = MutableStateFlow(0f)
    val flashlightAmplitude: StateFlow<Float> = _flashlightAmplitude.asStateFlow()

    private val _flashlightMotorIntensity = MutableStateFlow(0f)
    val flashlightMotorIntensity: StateFlow<Float> = _flashlightMotorIntensity.asStateFlow()

    private val _phone3aLiteMotorIntensity = MutableStateFlow(0f)
    val phone3aLiteMotorIntensity: StateFlow<Float> = _phone3aLiteMotorIntensity.asStateFlow()

    private val _isBeatDetected = MutableStateFlow(false)
    val isBeatDetected: StateFlow<Boolean> = _isBeatDetected.asStateFlow()

    private val _isFlashlightBeatDetected = MutableStateFlow(false)
    val isFlashlightBeatDetected: StateFlow<Boolean> = _isFlashlightBeatDetected.asStateFlow()

    private val _uiAmplitude = MutableStateFlow(1.0f)
    val uiAmplitude: StateFlow<Float> = _uiAmplitude.asStateFlow()

    var smoothedHapticAmplitude = 0f
    private val manualDecayFft = FloatArray(512)

    fun setFftData(raw: IntArray) {
        if (raw.size == 512) {
            for (i in 0 until 512) {
                val fVal = raw[i] / 4095f
                if (fVal > manualDecayFft[i]) {
                    manualDecayFft[i] = fVal
                } else {
                    manualDecayFft[i] = (manualDecayFft[i] - 0.05f).coerceAtLeast(fVal)
                }
            }
            _fftState.value = manualDecayFft.copyOf()
        }
    }

    fun syncIntensities(
        hPeak: Float, hIntensity: Float, fPeak: Float, fIntensity: Float,
        p3aliteIntensity: Float, hBeat: Boolean, fBeat: Boolean,
        uiAmplitudeSyncEnabled: Boolean
    ) {
        _hapticAmplitude.value = hPeak
        _hapticMotorIntensity.value = hIntensity
        _flashlightAmplitude.value = fPeak
        _flashlightMotorIntensity.value = fIntensity
        _phone3aLiteMotorIntensity.value = p3aliteIntensity

        if (hBeat) {
            _isBeatDetected.value = true
            scope.launch { delay(50); _isBeatDetected.value = false }
        }

        if (fBeat) {
            _isFlashlightBeatDetected.value = true
            scope.launch { delay(50); _isFlashlightBeatDetected.value = false }
        }

        val service = MainActivity.serviceStatic
        if (service != null) {
            val uiPeak = service.latestUiPeak
            val target = 0.8f + (uiPeak * 0.45f)
            val current = _uiAmplitude.value
            val next = if (uiAmplitudeSyncEnabled) target.coerceIn(0.8f, 1.25f) else 1.0f

            if (next > current) {
                _uiAmplitude.value = next
            } else {
                _uiAmplitude.value = current * 0.88f + next * 0.12f
            }
        }
    }

    fun setFftStateEmpty() {
        manualDecayFft.fill(0f)
        _fftState.value = floatArrayOf()
        _hapticAmplitude.value = 0f
        _hapticMotorIntensity.value = 0f
        _flashlightAmplitude.value = 0f
        _flashlightMotorIntensity.value = 0f
        _phone3aLiteMotorIntensity.value = 0f
        _uiAmplitude.value = 1.0f
        smoothedHapticAmplitude = 0f
    }
}
