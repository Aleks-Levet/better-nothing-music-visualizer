package com.better.nothing.music.vizualizer.model

import java.util.UUID

data class VisualizerGradient(
    val id: String = UUID.randomUUID().toString(),
    val colors: List<Int>
) {
    companion object {
        val DEFAULT_PRESETS: List<VisualizerGradient> = listOf(
            VisualizerGradient(
                id = "preset_nothing_red",
                colors = listOf(0xFFFF1744.toInt(), 0xFFD71921.toInt(), 0xFF6D1016.toInt(), 0xFFFFFFFF.toInt())
            ),
            VisualizerGradient(
                id = "preset_neon_cyber",
                colors = listOf(0xFF00F5FF.toInt(), 0xFF00A3FF.toInt(), 0xFFB52EFF.toInt(), 0xFFFF25A8.toInt())
            ),
            VisualizerGradient(
                id = "preset_sunset",
                colors = listOf(0xFFFF3D71.toInt(), 0xFFFF7A45.toInt(), 0xFFFFC83D.toInt(), 0xFFFFE08A.toInt())
            ),
            VisualizerGradient(
                id = "preset_aurora",
                colors = listOf(0xFF00E676.toInt(), 0xFF20E3B2.toInt(), 0xFF00CFF2.toInt(), 0xFF7A52FF.toInt())
            ),
            VisualizerGradient(
                id = "preset_rainbow",
                colors = listOf(0xFFFF365D.toInt(), 0xFFFFC400.toInt(), 0xFF5BE12C.toInt(), 0xFF20C6FF.toInt(), 0xFF8B5CF6.toInt())
            ),
            VisualizerGradient(
                id = "preset_soft_pastel",
                colors = listOf(0xFFFFC2CC.toInt(), 0xFFFFD9A8.toInt(), 0xFFE8F5B7.toInt(), 0xFFA9E7D1.toInt(), 0xFFC4C6FF.toInt())
            ),
            VisualizerGradient(
                id = "preset_monochrome",
                colors = listOf(0xFFFFFFFF.toInt(), 0xFFC5C8CC.toInt(), 0xFF7C828A.toInt(), 0xFF34383D.toInt(), 0xFF111315.toInt())
            ),
            VisualizerGradient(
                id = "preset_deep_space",
                colors = listOf(0xFF071A3D.toInt(), 0xFF102F77.toInt(), 0xFF7B2CBF.toInt(), 0xFF00D4FF.toInt())
            ),
            VisualizerGradient(
                id = "preset_ocean",
                colors = listOf(0xFF001B48.toInt(), 0xFF005A8D.toInt(), 0xFF009FC5.toInt(), 0xFF62D9D4.toInt(), 0xFFDAF7F5.toInt())
            ),
            VisualizerGradient(
                id = "preset_electric_lime",
                colors = listOf(0xFF0B301C.toInt(), 0xFF18A558.toInt(), 0xFF72F22A.toInt(), 0xFFE1FF5C.toInt())
            ),
            VisualizerGradient(
                id = "preset_rose_gold",
                colors = listOf(0xFF5A1A38.toInt(), 0xFFB84E75.toInt(), 0xFFE8A1A1.toInt(), 0xFFF6D1A7.toInt())
            ),
            VisualizerGradient(
                id = "preset_thermal",
                colors = listOf(0xFF10122E.toInt(), 0xFF4B30A8.toInt(), 0xFFF12F76.toInt(), 0xFFFFA62B.toInt(), 0xFFFFF48C.toInt())
            )
        )
    }
}
