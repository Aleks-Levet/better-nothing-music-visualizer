package com.better.nothing.music.vizualizer.logic.settings

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal fun normalizeThemeName(theme: String?, fallback: String): String =
    when (theme) {
        "Default", "Nothing", "Material You" -> theme
        else -> fallback
    }

class ThemeManager(context: Context) {
    private val prefs = context.getSharedPreferences("visualizer_prefs", Context.MODE_PRIVATE)

    private val _selectedTheme = MutableStateFlow(
        normalizeThemeName(prefs.getString("selected_theme", "Nothing"), "Nothing")
    )
    val selectedTheme: StateFlow<String> = _selectedTheme.asStateFlow()

    private val _selectedFont = MutableStateFlow(prefs.getString("selected_font", "Google Sans") ?: "Google Sans")
    val selectedFont: StateFlow<String> = _selectedFont.asStateFlow()

    fun reloadFromPreferences() {
        _selectedTheme.value = normalizeThemeName(prefs.getString("selected_theme", "Nothing"), "Nothing")
        _selectedFont.value = prefs.getString("selected_font", "Google Sans") ?: "Google Sans"
    }

    fun setSelectedTheme(theme: String) {
        val normalizedTheme = normalizeThemeName(theme, "Default")
        _selectedTheme.value = normalizedTheme
        prefs.edit { putString("selected_theme", normalizedTheme) }
    }

    fun setSelectedFont(font: String) {
        _selectedFont.value = font
        prefs.edit { putString("selected_font", font) }
    }
}
