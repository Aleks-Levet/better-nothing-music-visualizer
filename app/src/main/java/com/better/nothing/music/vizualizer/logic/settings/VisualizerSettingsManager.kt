package com.better.nothing.music.vizualizer.logic.settings

import android.content.Context
import androidx.core.content.edit
import com.better.nothing.music.vizualizer.ui.VisualizerStyle
import com.better.nothing.music.vizualizer.logic.safeValueOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class VisualizerSettingsManager(context: Context) {
    private val prefs = context.getSharedPreferences("visualizer_prefs", Context.MODE_PRIVATE)

    private val _overlayStyle = MutableStateFlow(
        safeValueOf(prefs.getString("overlay_style", null), VisualizerStyle.BARS)
    )
    val overlayStyle: StateFlow<VisualizerStyle> = _overlayStyle.asStateFlow()

    private val _edgeStyle = MutableStateFlow(
        safeValueOf(prefs.getString("edge_style", null), VisualizerStyle.BARS)
    )
    val edgeStyle: StateFlow<VisualizerStyle> = _edgeStyle.asStateFlow()

    private val _lensStyle = MutableStateFlow(
        safeValueOf(prefs.getString("lens_style", null), VisualizerStyle.BARS)
    )
    val lensStyle: StateFlow<VisualizerStyle> = _lensStyle.asStateFlow()

    fun reloadFromPreferences() {
        _overlayStyle.value = safeValueOf(
            prefs.getString("overlay_style", null),
            VisualizerStyle.BARS
        )
        _edgeStyle.value = safeValueOf(
            prefs.getString("edge_style", null),
            VisualizerStyle.BARS
        )
        _lensStyle.value = safeValueOf(
            prefs.getString("lens_style", null),
            VisualizerStyle.BARS
        )
    }

    fun setOverlayStyle(style: VisualizerStyle) {
        _overlayStyle.value = style
        prefs.edit { putString("overlay_style", style.name) }
    }

    fun setEdgeStyle(style: VisualizerStyle) {
        _edgeStyle.value = style
        prefs.edit { putString("edge_style", style.name) }
    }

    fun setLensStyle(style: VisualizerStyle) {
        _lensStyle.value = style
        prefs.edit { putString("lens_style", style.name) }
    }
}
