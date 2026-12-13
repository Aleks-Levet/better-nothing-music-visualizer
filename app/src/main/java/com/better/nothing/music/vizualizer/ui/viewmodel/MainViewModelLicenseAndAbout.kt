package com.better.nothing.music.vizualizer.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.lifecycle.viewModelScope
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.ui.MainViewModel
import com.better.nothing.music.vizualizer.ui.*
import com.google.firebase.analytics.FirebaseAnalytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

fun MainViewModel.showAbout() { _isShowingAbout.value = true }
fun MainViewModel.hideAbout() { _isShowingAbout.value = false }

fun MainViewModel.showLicense() {
    _isShowingLicense.value = true
    if (_licenseStatus.value is LicenseStatus.Loading || _licenseStatus.value is LicenseStatus.Error) {
        fetchLicense()
    }
}
fun MainViewModel.hideLicense() { _isShowingLicense.value = false }

fun MainViewModel.markDiscordClicked() {
    _discordClicked.value = true
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putBoolean("discord_clicked", true) }
    }
}

fun MainViewModel.fetchLicense() {
    viewModelScope.launch(Dispatchers.IO) {
        _licenseStatus.value = LicenseStatus.Loading
        var connection: HttpURLConnection? = null
        try {
            val url = URL("https://raw.githubusercontent.com/aleks-levet/better-nothing-music-visualizer/main/LICENSE.md")
            connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                val content = connection.inputStream.bufferedReader().use { it.readText() }
                _licenseStatus.value = LicenseStatus.Success(content)
            } else {
                _licenseStatus.value = LicenseStatus.Error(ctx.getString(R.string.license_load_error, connection.responseCode))
            }
        } catch (e: Exception) {
            _licenseStatus.value = LicenseStatus.Error(e.message ?: ctx.getString(R.string.unknown_error))
        } finally {
            connection?.disconnect()
        }
    }
}
