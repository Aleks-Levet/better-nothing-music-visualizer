package com.better.nothing.music.vizualizer.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.model.DeviceProfile
import com.better.nothing.music.vizualizer.service.AudioCaptureService
import com.better.nothing.music.vizualizer.ui.MainActivity
import com.better.nothing.music.vizualizer.ui.MainViewModel
import com.better.nothing.music.vizualizer.ui.MicrophoneMode
import com.better.nothing.music.vizualizer.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

fun MainViewModel.checkRemoteConfigVersion() {
    if (selectedDevice.value == DeviceProfile.DEVICE_UNKNOWN || !_glyphsEnabled.value) return
    viewModelScope.launch(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            Log.d("MainViewModel", "Checking remote config version...")
            val url =
                URL("https://raw.githubusercontent.com/Aleks-Levet/better-nothing-music-visualizer/main/zones.config?t=${System.currentTimeMillis()}")
            connection = url.openConnection() as HttpURLConnection
            connection.useCaches = false
            connection.connectTimeout = 5000
            connection.readTimeout = 5000

            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK) {
                val content = connection.inputStream.bufferedReader().use { it.readText() }
                if (content.isBlank()) {
                    Log.w("MainViewModel", "Remote config content is empty")
                    return@launch
                }
                val json = JSONObject(content)
                val remoteVersion = json.optString("version", "Unknown")
                Log.d("MainViewModel", "Remote config version: $remoteVersion")
                _remoteConfigVersion.value = remoteVersion
            } else {
                Log.w("MainViewModel", "Failed to check remote version: HTTP $responseCode")
            }
        } catch (e: Exception) {
            Log.e("MainViewModel", "Failed to check remote version", e)
        } finally {
            connection?.disconnect()
        }
    }
}

fun MainViewModel.importZonesConfig(uri: Uri) {
    if (selectedDevice.value == DeviceProfile.DEVICE_UNKNOWN || !_glyphsEnabled.value) return
    _configUpdateStatus.value = ConfigUpdateStatus.Updating

    viewModelScope.launch {
        try {
            val success = withContext(Dispatchers.IO) {
                val content = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (content == null) return@withContext false

                JSONObject(content)

                val file = File(ctx.filesDir, "zones.config")
                file.writeText(content)

                refreshPresetsInternal()

                val newVersion = AudioCaptureService.loadZonesConfigVersion(ctx)
                _configVersion.value = newVersion
                _remoteConfigVersion.value = null

                MainActivity.serviceStatic?.reloadConfig()
                true
            }

            if (success) {
                _configUpdateStatus.value = ConfigUpdateStatus.Success(ctx.getString(R.string.config_import_success))
            } else {
                _configUpdateStatus.value = ConfigUpdateStatus.Error(ctx.getString(R.string.config_import_error))
            }
        } catch (e: Exception) {
            _configUpdateStatus.value = ConfigUpdateStatus.Error(ctx.getString(R.string.config_error_importing, e.message))
        }
    }
}

fun MainViewModel.updateZonesConfig() {
    if (selectedDevice.value == DeviceProfile.DEVICE_UNKNOWN || !_glyphsEnabled.value) return
    _configUpdateStatus.value = ConfigUpdateStatus.Updating

    viewModelScope.launch {
        try {
            val success = withContext(Dispatchers.IO) {
                performUpdateAction()
            }

            if (success) {
                _configUpdateStatus.value = ConfigUpdateStatus.Success(ctx.getString(R.string.config_update_success))
            }
        } catch (e: Exception) {
            _configUpdateStatus.value = ConfigUpdateStatus.Error(ctx.getString(R.string.config_error_updating, e.message))
        }
    }
}

suspend fun MainViewModel.performUpdateAction(): Boolean {
    if (selectedDevice.value == DeviceProfile.DEVICE_UNKNOWN) {
        return false
    }
    var connection: HttpURLConnection? = null
    return try {
        Log.d("MainViewModel", "Performing zones.config update...")
        val url = URL("https://raw.githubusercontent.com/Aleks-Levet/better-nothing-music-visualizer/main/zones.config?t=${System.currentTimeMillis()}")
        connection = withContext(Dispatchers.IO) {
            url.openConnection()
        } as HttpURLConnection
        connection.useCaches = false
        connection.connectTimeout = 10000
        connection.readTimeout = 10000

        val responseCode = connection.responseCode
        if (responseCode == HttpURLConnection.HTTP_OK) {
            val content = connection.inputStream.bufferedReader().use { it.readText() }
            if (content.isBlank()) {
                throw Exception("Downloaded content is empty")
            }

            try {
                JSONObject(content)
            } catch (e: Exception) {
                throw Exception("Invalid JSON format in zones.config")
            }

            val file = File(ctx.filesDir, "zones.config")
            file.writeText(content)
            Log.d("MainViewModel", "zones.config updated and saved to ${file.absolutePath}")

            refreshPresetsInternal()

            val newVersion = AudioCaptureService.loadZonesConfigVersion(ctx)
            _configVersion.value = newVersion
            _remoteConfigVersion.value = newVersion

            MainActivity.serviceStatic?.reloadConfig()
            true
        } else {
            Log.e("MainViewModel", "Update failed with HTTP $responseCode")
            withContext(Dispatchers.Main) {
                _configUpdateStatus.value = ConfigUpdateStatus.Error(ctx.getString(R.string.config_download_error, responseCode))
            }
            false
        }
    } catch (e: Exception) {
        Log.e("MainViewModel", "Error during performUpdateAction", e)
        withContext(Dispatchers.Main) {
            _configUpdateStatus.value = ConfigUpdateStatus.Error(ctx.getString(R.string.config_error_updating, e.message))
        }
        false
    } finally {
        connection?.disconnect()
    }
}

fun MainViewModel.resetConfigUpdateStatus() {
    _configUpdateStatus.value = ConfigUpdateStatus.Idle
}

fun MainViewModel.setMusicArtwork(bitmap: Bitmap?) {
    if (bitmap == null) {
        _musicThemeColor.value = Color(0xFFD71921)
        return
    }
    Palette.from(bitmap).generate { palette ->
        val extracted = palette?.let { p ->
            p.getVibrantColor(0).takeIf { it != 0 }
                ?: p.getDarkVibrantColor(0).takeIf { it != 0 }
                ?: p.getLightVibrantColor(0).takeIf { it != 0 }
                ?: p.getMutedColor(0).takeIf { it != 0 }
                ?: p.getDominantColor(0).takeIf { it != 0 }
        } ?: 0xFFD71921.toInt()

        _musicThemeColor.value = Color(extracted)
    }
}

fun MainViewModel.setMicrophoneMode(mode: MicrophoneMode) {
    _microphoneMode.value = mode
    MainActivity.serviceStatic?.setMicrophoneMode(mode.audioSource)
    viewModelScope.launch(Dispatchers.IO) {
        ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
            .edit { putString("microphone_mode", mode.name) }
    }
}

fun MainViewModel.logEasterEggEvent(eventName: String) {
    try {
        com.google.firebase.analytics.FirebaseAnalytics.getInstance(ctx).logEvent(eventName, null)
    } catch (e: Exception) {
        Log.w("MainViewModel", "Failed to log easter egg event", e)
    }
}



