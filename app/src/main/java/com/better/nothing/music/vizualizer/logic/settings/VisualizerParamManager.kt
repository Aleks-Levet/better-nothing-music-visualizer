package com.better.nothing.music.vizualizer.logic.settings

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class VisualizerParamManager(context: Context) {
    private val prefs = context.getSharedPreferences("visualizer_prefs", Context.MODE_PRIVATE)

    private val _overlayWidth = MutableStateFlow(prefs.getInt("overlay_width", 1000))
    val overlayWidth: StateFlow<Int> = _overlayWidth.asStateFlow()

    private val _overlayBarCount = MutableStateFlow(prefs.getInt("overlay_bar_count", 32))
    val overlayBarCount: StateFlow<Int> = _overlayBarCount.asStateFlow()

    private val _edgeThickness = MutableStateFlow(prefs.getInt("edge_thickness", 20))
    val edgeThickness: StateFlow<Int> = _edgeThickness.asStateFlow()

    fun reloadFromPreferences() {
        _overlayWidth.value = prefs.getInt("overlay_width", 1000)
        _overlayBarCount.value = prefs.getInt("overlay_bar_count", 32)
        _edgeThickness.value = prefs.getInt("edge_thickness", 20)
    }

    fun setOverlayWidth(width: Int) {
        _overlayWidth.value = width
        prefs.edit { putInt("overlay_width", width) }
    }

    fun setOverlayBarCount(count: Int) {
        _overlayBarCount.value = count
        prefs.edit { putInt("overlay_bar_count", count) }
    }

    fun setEdgeThickness(thickness: Int) {
        _edgeThickness.value = thickness
        prefs.edit { putInt("edge_thickness", thickness) }
    }
}
