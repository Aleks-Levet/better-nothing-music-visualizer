package com.better.nothing.music.vizualizer.ui.viewmodel

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.edit
import androidx.lifecycle.viewModelScope
import com.better.nothing.music.vizualizer.model.VisualizerGradient
import com.better.nothing.music.vizualizer.ui.VisualizerStyle
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.ui.MainActivity
import com.better.nothing.music.vizualizer.ui.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

fun MainViewModel.setOverlayStyle(style: VisualizerStyle) {
    _overlayStyle.value = style
    MainActivity.serviceStatic?.setOverlayStyle(style)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("overlay_style", style.name) }
    }
}

fun MainViewModel.setEdgeStyle(style: VisualizerStyle) {
    _edgeStyle.value = style
    MainActivity.serviceStatic?.setEdgeStyle(style)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("edge_style", style.name) }
    }
}

fun MainViewModel.setLensStyle(style: VisualizerStyle) {
    _lensStyle.value = style
    MainActivity.serviceStatic?.setLensStyle(style)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("lens_style", style.name) }
    }
}

fun MainViewModel.setRoundedBarsEnabled(enabled: Boolean) {
    _roundedBarsEnabled.value = enabled
    MainActivity.serviceStatic?.setRoundedBarsEnabled(enabled)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("rounded_bars_enabled", enabled) }
    }
}

fun MainViewModel.setOnScreenVisualizersEnabled(enabled: Boolean, context: Context, onPermissionRequired: () -> Unit) {
    if (enabled && !android.provider.Settings.canDrawOverlays(context)) {
        onPermissionRequired()
        return
    }
    _onScreenVisualizersEnabled.value = enabled
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("on_screen_visualizers_enabled", enabled) }
    }
    if (!enabled) {
        MainActivity.serviceStatic?.setOverlayEnabled(false)
        MainActivity.serviceStatic?.setEdgeVisualizerEnabled(false)
        MainActivity.serviceStatic?.setLensVisualizerEnabled(false)
    } else {
        MainActivity.serviceStatic?.setOverlayEnabled(_overlayEnabled.value)
        MainActivity.serviceStatic?.setEdgeVisualizerEnabled(_edgeVisualizerEnabled.value)
        MainActivity.serviceStatic?.setLensVisualizerEnabled(_lensVisualizerEnabled.value)
    }
}

fun MainViewModel.setOverlayWidth(width: Int) {
    _overlayWidth.value = width
    MainActivity.serviceStatic?.setOverlayWidth(width)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("overlay_width", width) }
    }
}

fun MainViewModel.setOverlayBarCount(count: Int) {
    _overlayBarCount.value = count
    MainActivity.serviceStatic?.setOverlayBarCount(count)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("overlay_bar_count", count) }
    }
}

fun MainViewModel.setEmulateHdrOpacity(opacity: Float) {
    _emulateHdrOpacity.value = opacity
    MainActivity.serviceStatic?.setEmulateHdrOpacity(opacity)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("emulate_hdr_opacity", opacity) }
    }
}

fun MainViewModel.setOverlayTopEnabled(enabled: Boolean) {
    _overlayTopEnabled.value = enabled
    MainActivity.serviceStatic?.setOverlayTopEnabled(enabled)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("overlay_top_enabled", enabled) }
    }
}

fun MainViewModel.setOverlayBottomEnabled(enabled: Boolean) {
    _overlayBottomEnabled.value = enabled
    MainActivity.serviceStatic?.setOverlayBottomEnabled(enabled)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("overlay_bottom_enabled", enabled) }
    }
}

fun MainViewModel.setOverlayHeight(height: Int) {
    _overlayHeight.value = height
    MainActivity.serviceStatic?.setOverlayHeight(height)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("overlay_height", height) }
    }
}

fun MainViewModel.setOverlayHeightBottom(height: Int) {
    _overlayHeightBottom.value = height
    MainActivity.serviceStatic?.setOverlayHeightBottom(height)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("overlay_height_bottom", height) }
    }
}

fun MainViewModel.setTabletTabWidth(width: Int) {
    _tabletTabWidth.value = width
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("tablet_tab_width", width) }
    }
}

fun MainViewModel.setOverlayYOffset(offset: Int) {
    _overlayYOffset.value = offset
    MainActivity.serviceStatic?.setOverlayYOffset(offset)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("overlay_y_offset", offset) }
    }
}

fun MainViewModel.setOverlaySensitivity(sensitivity: Float) {
    val fixed = 1.0f
    _overlaySensitivity.value = fixed
    MainActivity.serviceStatic?.setOverlaySensitivity(fixed)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("overlay_sensitivity", fixed) }
    }
}

fun MainViewModel.setOverlaySensitivityBottom(sensitivity: Float) {
    val fixed = 1.0f
    _overlaySensitivityBottom.value = fixed
    MainActivity.serviceStatic?.setOverlaySensitivityBottom(fixed)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("overlay_sensitivity_bottom", fixed) }
    }
}

fun MainViewModel.setOverlayGlowBlurRadius(radius: Float) {
    _overlayGlowBlurRadius.value = radius
    MainActivity.serviceStatic?.setOverlayGlowBlurRadius(radius)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("overlay_glow_blur_radius", radius) }
    }
}

fun MainViewModel.setOverlayGlowSmooth(smooth: Boolean) {
    _overlayGlowSmooth.value = smooth
    MainActivity.serviceStatic?.setOverlayGlowSmooth(smooth)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("overlay_glow_smooth", smooth) }
    }
}

fun MainViewModel.setOverlayColor(color: Color) {
    _overlayColor.value = color
    MainActivity.serviceStatic?.setOverlayColor(color.toArgb())
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("overlay_color", color.toArgb()) }
    }
}

fun MainViewModel.setOverlayOpacity(opacity: Float) {
    _overlayOpacity.value = opacity
    MainActivity.serviceStatic?.setOverlayOpacity(opacity)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("overlay_opacity", opacity) }
    }
}

fun MainViewModel.setEdgeVisualizerEnabled(enabled: Boolean, fromService: Boolean = false) {
    if (fromService && !_onScreenVisualizersEnabled.value) return
    if (_edgeVisualizerEnabled.value == enabled) return
    _edgeVisualizerEnabled.value = enabled
    if (_onScreenVisualizersEnabled.value && !fromService) {
        MainActivity.serviceStatic?.setEdgeVisualizerEnabled(enabled)
    }
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("edge_visualizer_enabled", enabled) }
    }
    checkAnyOutputSelected()
}

fun MainViewModel.setEdgeThickness(thickness: Int) {
    _edgeThickness.value = thickness
    MainActivity.serviceStatic?.setEdgeThickness(thickness)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("edge_thickness", thickness) }
    }
}

fun MainViewModel.setEdgeSensitivity(sensitivity: Float) {
    val fixed = 1.0f
    _edgeSensitivity.value = fixed
    MainActivity.serviceStatic?.setEdgeSensitivity(fixed)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("edge_sensitivity", fixed) }
    }
}

fun MainViewModel.setEdgeBarCountHoriz(count: Int) {
    _edgeBarCountHoriz.value = count
    MainActivity.serviceStatic?.setEdgeBarCounts(count, _edgeBarCountVert.value)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("edge_bar_count_horiz", count) }
    }
}

fun MainViewModel.setEdgeBarCountVert(count: Int) {
    _edgeBarCountVert.value = count
    MainActivity.serviceStatic?.setEdgeBarCounts(_edgeBarCountHoriz.value, count)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("edge_bar_count_vert", count) }
    }
}

fun MainViewModel.setEdgeBarCount(count: Int) {
    _edgeBarCountHoriz.value = count
    _edgeBarCountVert.value = count
    MainActivity.serviceStatic?.setEdgeBarCounts(count, count)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit {
                putInt("edge_bar_count_horiz", count)
                putInt("edge_bar_count_vert", count)
            }
    }
}

fun MainViewModel.setEdgeCornerRadius(radius: Float) {
    _edgeCornerRadius.value = radius
    MainActivity.serviceStatic?.setEdgeCornerRadius(radius)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("edge_corner_radius", radius) }
    }
}

fun MainViewModel.setEdgeTopEnabled(enabled: Boolean) {
    _edgeTopEnabled.value = enabled
    MainActivity.serviceStatic?.setEdgeTopEnabled(enabled)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("edge_top_enabled", enabled) }
    }
}

fun MainViewModel.setEdgeBottomEnabled(enabled: Boolean) {
    _edgeBottomEnabled.value = enabled
    MainActivity.serviceStatic?.setEdgeBottomEnabled(enabled)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("edge_bottom_enabled", enabled) }
    }
}

fun MainViewModel.setEdgeGlowBlurRadius(radius: Float) {
    _edgeGlowBlurRadius.value = radius
    MainActivity.serviceStatic?.setEdgeGlowBlurRadius(radius)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("edge_glow_blur_radius", radius) }
    }
}

fun MainViewModel.setEdgeGlowSmooth(smooth: Boolean) {
    _edgeGlowSmooth.value = smooth
    MainActivity.serviceStatic?.setEdgeGlowSmooth(smooth)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("edge_glow_smooth", smooth) }
    }
}

fun MainViewModel.setEdgeColor(color: Color) {
    _edgeColor.value = color
    MainActivity.serviceStatic?.setEdgeColor(color.toArgb())
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("edge_color", color.toArgb()) }
    }
}

fun MainViewModel.setEdgeOpacity(opacity: Float) {
    _edgeOpacity.value = opacity
    MainActivity.serviceStatic?.setEdgeOpacity(opacity)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("edge_opacity", opacity) }
    }
}

fun MainViewModel.setLensVisualizerEnabled(enabled: Boolean, fromService: Boolean = false) {
    if (fromService && !_onScreenVisualizersEnabled.value) return
    if (_lensVisualizerEnabled.value == enabled) return
    _lensVisualizerEnabled.value = enabled
    if (_onScreenVisualizersEnabled.value && !fromService) {
        MainActivity.serviceStatic?.setLensVisualizerEnabled(enabled)
    }
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("lens_visualizer_enabled", enabled) }
    }
    checkAnyOutputSelected()
}

fun MainViewModel.setLensVisualizerRadius(radius: Float) {
    _lensVisualizerRadius.value = radius
    MainActivity.serviceStatic?.setLensVisualizerRadius(radius)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("lens_visualizer_radius", radius) }
    }
}

fun MainViewModel.setLensVisualizerWidth(width: Float) {
    _lensVisualizerWidth.value = width
    MainActivity.serviceStatic?.setLensVisualizerWidth(width)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("lens_visualizer_width", width) }
    }
}

fun MainViewModel.setLensVisualizerX(x: Float) {
    _lensVisualizerX.value = x
    MainActivity.serviceStatic?.setLensVisualizerX(x)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("lens_visualizer_x_px", x) }
    }
}

fun MainViewModel.setLensVisualizerY(y: Float) {
    _lensVisualizerY.value = y
    MainActivity.serviceStatic?.setLensVisualizerY(y)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("lens_visualizer_y_px", y) }
    }
}

fun MainViewModel.setLensVisualizerBarWidth(width: Float) {
    _lensVisualizerBarWidth.value = width
    MainActivity.serviceStatic?.setLensVisualizerBarWidth(width)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("lens_visualizer_bar_width", width) }
    }
}

fun MainViewModel.setLensVisualizerMaxHeight(height: Float) {
    _lensVisualizerMaxHeight.value = height
    MainActivity.serviceStatic?.setLensVisualizerMaxHeight(height)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("lens_visualizer_max_height", height) }
    }
}

fun MainViewModel.setLensVisualizerBarCount(count: Int) {
    _lensVisualizerBarCount.value = count
    MainActivity.serviceStatic?.setLensVisualizerBarCount(count)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("lens_visualizer_bar_count", count) }
    }
}

fun MainViewModel.setLensVisualizerSensitivity(sensitivity: Float) {
    val fixed = 1.0f
    _lensVisualizerSensitivity.value = fixed
    MainActivity.serviceStatic?.setLensVisualizerSensitivity(fixed)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("lens_visualizer_sensitivity", fixed) }
    }
}

fun MainViewModel.setLensGlowBlurRadius(radius: Float) {
    _lensGlowBlurRadius.value = radius
    MainActivity.serviceStatic?.setLensGlowBlurRadius(radius)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("lens_glow_blur_radius", radius) }
    }
}

fun MainViewModel.setLensGlowSmooth(smooth: Boolean) {
    _lensGlowSmooth.value = smooth
    MainActivity.serviceStatic?.setLensGlowSmooth(smooth)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("lens_glow_smooth", smooth) }
    }
}

fun MainViewModel.setLensColor(color: Color) {
    _lensColor.value = color
    MainActivity.serviceStatic?.setLensColor(color.toArgb())
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putInt("lens_color", color.toArgb()) }
    }
}

fun MainViewModel.setLensOpacity(opacity: Float) {
    _lensOpacity.value = opacity
    MainActivity.serviceStatic?.setLensOpacity(opacity)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("lens_opacity", opacity) }
    }
}

fun MainViewModel.setVisualizerColorType(type: String) {
    _visualizerColorType.value = type
    MainActivity.serviceStatic?.setVisualizerColorType(type)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("visualizer_color_type", type) }
    }
}

fun MainViewModel.setActiveGradientId(id: String) {
    _activeGradientId.value = id
    val activeGrad = _visualizerGradients.value.find { it.id == id } ?: VisualizerGradient.DEFAULT_PRESETS.first()
    MainActivity.serviceStatic?.setActiveGradientColors(activeGrad.colors.toIntArray())
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("active_gradient_id", id) }
    }
}

fun MainViewModel.setGradientSpinToBeat(spin: Boolean) {
    _gradientSpinToBeat.value = spin
    MainActivity.serviceStatic?.setGradientSpinToBeat(spin)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("gradient_spin_to_beat", spin) }
    }
}

fun MainViewModel.setGradientSmoothness(smoothness: Float) {
    _gradientSmoothness.value = smoothness
    MainActivity.serviceStatic?.setGradientSmoothness(smoothness)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("gradient_smoothness", smoothness) }
    }
}

fun MainViewModel.addCustomGradient(colors: List<Int>) {
    val newGrad = VisualizerGradient(colors = colors)
    val current = _visualizerGradients.value.toMutableList()
    current.add(newGrad)
    _visualizerGradients.value = current
    setActiveGradientId(newGrad.id)
    saveCustomGradientsToPrefs(current.filter { !it.id.startsWith("preset_") })
}

fun MainViewModel.deleteCustomGradient(id: String) {
    if (id.startsWith("preset_")) return
    val current = _visualizerGradients.value.toMutableList()
    current.removeAll { it.id == id }
    _visualizerGradients.value = current
    if (_activeGradientId.value == id) {
        setActiveGradientId(current.firstOrNull()?.id ?: "preset_nothing_red")
    }
    saveCustomGradientsToPrefs(current.filter { !it.id.startsWith("preset_") })
}

internal fun MainViewModel.saveCustomGradientsToPrefs(customs: List<VisualizerGradient>) {
    viewModelScope.launch(Dispatchers.IO) {
        val jsonArray = JSONArray()
        for (grad in customs) {
            val obj = JSONObject()
            obj.put("id", grad.id)
            val colorsArr = JSONArray()
            for (c in grad.colors) {
                colorsArr.put(c)
            }
            obj.put("colors", colorsArr)
            jsonArray.put(obj)
        }
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("custom_visualizer_gradients", jsonArray.toString()) }
    }
}

internal fun MainViewModel.loadCustomGradientsFromPrefs(): List<VisualizerGradient> {
    val jsonStr = ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
        .getString("custom_visualizer_gradients", null) ?: return emptyList()
    val list = mutableListOf<VisualizerGradient>()
    try {
        val jsonArray = JSONArray(jsonStr)
        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            val id = obj.optString("id", UUID.randomUUID().toString())
            val colorsArr = obj.optJSONArray("colors") ?: continue
            val colors = mutableListOf<Int>()
            for (j in 0 until colorsArr.length()) {
                colors.add(colorsArr.getInt(j))
            }
            if (colors.isNotEmpty()) {
                list.add(VisualizerGradient(id = id, colors = colors))
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return list
}

fun MainViewModel.setGammaValue(value: Float) {
    _gammaValue.value = value
    MainActivity.serviceStatic?.setGamma(value)
}

fun MainViewModel.persistGamma(gamma: Float) {
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("gamma_value", gamma) }
    }
}

fun MainViewModel.setSpectrumGain(value: Float) {
    _spectrumGain.value = value
    MainActivity.serviceStatic?.setSpectrumGain(value)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("spectrum_gain", value) }
    }
}

fun MainViewModel.setSourceSensitivity(source: AudioCaptureService.CaptureSource, value: Float) {
    val max = if (source == AudioCaptureService.CaptureSource.MIC) 6.0f else 3.0f
    val fixed = value.coerceIn(0.5f, max)
    when (source) {
        AudioCaptureService.CaptureSource.INTERNAL -> _sensitivityInternal.value = fixed
        AudioCaptureService.CaptureSource.MIC -> _sensitivityMic.value = fixed
        AudioCaptureService.CaptureSource.ROOT -> _sensitivityRoot.value = fixed
        AudioCaptureService.CaptureSource.VIZUALIZER -> _sensitivityVizualizer.value = fixed
        AudioCaptureService.CaptureSource.NETWORK -> {}
    }
    MainActivity.serviceStatic?.setSourceSensitivity(source, fixed)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("sensitivity_${source.name.lowercase()}", fixed) }
    }
}

fun MainViewModel.setCurrentSourceSensitivity(value: Float) {
    setSourceSensitivity(captureSource.value, value)
}

fun MainViewModel.setHighQualityAnalysis(enabled: Boolean) {
    _highQualityAnalysis.value = enabled
    MainActivity.serviceStatic?.setHighQualityAnalysis(enabled)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("high_quality_analysis", enabled) }
    }
}

fun MainViewModel.setSourceHqBackgroundNoise(source: AudioCaptureService.CaptureSource, value: Float) {
    val fixed = value.coerceIn(0.5f, 2.0f)
    when (source) {
        AudioCaptureService.CaptureSource.INTERNAL -> _hqBackgroundNoiseInternal.value = fixed
        AudioCaptureService.CaptureSource.MIC -> _hqBackgroundNoiseMic.value = fixed
        AudioCaptureService.CaptureSource.ROOT -> _hqBackgroundNoiseRoot.value = fixed
        AudioCaptureService.CaptureSource.VIZUALIZER -> _hqBackgroundNoiseVizualizer.value = fixed
        AudioCaptureService.CaptureSource.NETWORK -> {}
    }
    MainActivity.serviceStatic?.setSourceHqBackgroundNoise(source, fixed)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("hq_background_noise_${source.name.lowercase()}", fixed) }
    }
}

fun MainViewModel.setCurrentSourceHqBackgroundNoise(value: Float) {
    setSourceHqBackgroundNoise(captureSource.value, value)
}

fun MainViewModel.setSourceHqPunchiness(source: AudioCaptureService.CaptureSource, value: Float) {
    val fixed = value.coerceIn(0.5f, 2.0f)
    when (source) {
        AudioCaptureService.CaptureSource.INTERNAL -> _hqPunchinessInternal.value = fixed
        AudioCaptureService.CaptureSource.MIC -> _hqPunchinessMic.value = fixed
        AudioCaptureService.CaptureSource.ROOT -> _hqPunchinessRoot.value = fixed
        AudioCaptureService.CaptureSource.VIZUALIZER -> _hqPunchinessVizualizer.value = fixed
        AudioCaptureService.CaptureSource.NETWORK -> {}
    }
    MainActivity.serviceStatic?.setSourceHqPunchiness(source, fixed)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putFloat("hq_punchiness_${source.name.lowercase()}", fixed) }
    }
}

fun MainViewModel.setCurrentSourceHqPunchiness(value: Float) {
    setSourceHqPunchiness(captureSource.value, value)
}

fun MainViewModel.setOverlayAppBlacklist(blacklist: Set<String>) {
    val newSet = blacklist.toSet()
    _overlayAppBlacklist.value = newSet
    MainActivity.serviceStatic?.setOverlayAppBlacklist(newSet)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putStringSet("overlay_app_blacklist", newSet) }
    }
}

fun MainViewModel.setOverlayEnabled(enabled: Boolean, fromService: Boolean = false) {
    if (fromService && !_onScreenVisualizersEnabled.value) return
    if (_overlayEnabled.value == enabled) return
    _overlayEnabled.value = enabled
    if (_onScreenVisualizersEnabled.value && !fromService) {
        MainActivity.serviceStatic?.setOverlayEnabled(enabled)
    }
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("overlay_enabled", enabled) }
    }
    checkAnyOutputSelected()
}

fun MainViewModel.dismissOverlayDisclaimer() {
    _isShowingOverlayDisclaimer.value = false
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("overlay_disclaimer_shown", true) }
    }
}
