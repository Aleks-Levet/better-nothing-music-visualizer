package com.better.nothing.music.vizualizer.ui

import com.better.nothing.music.vizualizer.R

enum class VisualizerStyle(val labelRes: Int) {
    BARS(R.string.style_bars),
    ROUNDED_BARS(R.string.style_rounded_bars),
    GLOW(R.string.style_glow)
}

enum class MicrophoneMode(val labelRes: Int, val descriptionRes: Int, val audioSource: Int) {
    MIC(R.string.mic_mode_mic, R.string.mic_mode_mic_desc, 1),
    VOICE_COMMUNICATION(R.string.mic_mode_voice_comm, R.string.mic_mode_voice_comm_desc, 7),
    VOICE_PERFORMANCE(R.string.mic_mode_voice_perf, R.string.mic_mode_voice_perf_desc, 10),
    VOICE_RECOGNITION(R.string.mic_mode_voice_rec, R.string.mic_mode_voice_rec_desc, 6),
    UNPROCESSED(R.string.mic_mode_unprocessed, R.string.mic_mode_unprocessed_desc, 9),
    CAMCORDER(R.string.mic_mode_camcorder, R.string.mic_mode_camcorder_desc, 5)
}

enum class Tab(val label: String, val labelRes: Int) {
    Audio("Audio", R.string.tab_audio),
    Glyphs("Glyphs", R.string.tab_glyphs),
    Haptics("Haptics", R.string.tab_haptics),
    Flashlight("Flashlight", R.string.tab_flashlight),
    Visuals("Visuals", R.string.tab_visuals),
    Settings("Settings", R.string.tab_settings);
}

data class AudioRoute(
    val storageKey: String,
    val displayName: String,
)
