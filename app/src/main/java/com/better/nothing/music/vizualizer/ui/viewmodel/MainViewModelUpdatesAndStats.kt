package com.better.nothing.music.vizualizer.ui.viewmodel

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.core.content.edit
import androidx.lifecycle.viewModelScope
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.ui.MainViewModel
import com.better.nothing.music.vizualizer.ui.model.AppUpdateStatus
import com.better.nothing.music.vizualizer.updater.SilentUpdateInstaller
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

fun MainViewModel.checkAppUpdate() {
    if (_appUpdateStatus.value is AppUpdateStatus.Checking || _appUpdateStatus.value is AppUpdateStatus.Downloading) {
        return
    }
    _appUpdateStatus.value = AppUpdateStatus.Checking
    viewModelScope.launch(Dispatchers.IO) {
        delay(3000)
        var connection: HttpURLConnection? = null
        try {
            Log.d("MainViewModel", "Checking for app updates via GitHub API...")
            val url = URL("https://api.github.com/repos/Aleks-Levet/better-nothing-music-visualizer/releases/latest")
            connection = url.openConnection() as HttpURLConnection
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "BetterNothingMusicVisualizer")
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK) {
                val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseText)

                val rawTagName = json.optString("tag_name", "").trim()
                val tagName = rawTagName.removePrefix("v").removePrefix("V").trim()
                val htmlUrl = json.optString("html_url", "https://github.com/Aleks-Levet/better-nothing-music-visualizer/releases")

                var apkUrl: String? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url", null)
                            break
                        }
                    }
                }

                if (apkUrl.isNullOrBlank() && rawTagName.isNotBlank()) {
                    val repoBase = "https://github.com/Aleks-Levet/better-nothing-music-visualizer/releases/download"
                    apkUrl = "$repoBase/$rawTagName/app-release.apk"
                }

                val currentVersion = com.better.nothing.music.vizualizer.BuildConfig.VERSION_NAME
                Log.d("MainViewModel", "Latest release tag: '$tagName' (raw: '$rawTagName'), current app version: '$currentVersion', apkUrl: '$apkUrl'")

                if (tagName.isNotBlank() && isVersionNewer(tagName, currentVersion)) {
                    _appUpdateStatus.value = AppUpdateStatus.Available(
                        version = tagName,
                        url = htmlUrl,
                        apkUrl = apkUrl
                    )
                } else {
                    _appUpdateStatus.value = AppUpdateStatus.UpToDate
                }
            } else {
                Log.w("MainViewModel", "GitHub releases check failed with HTTP $responseCode")
                _appUpdateStatus.value = AppUpdateStatus.Error(
                    ctx.getString(R.string.download_failed_http, responseCode)
                )
            }
        } catch (e: Exception) {
            Log.e("MainViewModel", "Failed to check for app update", e)
            val errorMsg = e.message ?: ctx.getString(R.string.unknown_error)
            _appUpdateStatus.value = AppUpdateStatus.Error(errorMsg)
        } finally {
            connection?.disconnect()
        }
    }
}

fun MainViewModel.isVersionNewer(remoteVersionStr: String, localVersionStr: String): Boolean {
    fun parseVersion(v: String): List<Int> {
        return v.replace("o", "0")
            .replace("O", "0")
            .replace(Regex("[^0-9.]"), "")
            .split(".")
            .mapNotNull { it.toIntOrNull() }
    }
    val remote = parseVersion(remoteVersionStr)
    val local = parseVersion(localVersionStr)
    if (remote.isEmpty() || local.isEmpty()) {
        return remoteVersionStr.trim() != localVersionStr.trim()
    }
    val maxLen = maxOf(remote.size, local.size)
    for (i in 0 until maxLen) {
        val r = remote.getOrElse(i) { 0 }
        val l = local.getOrElse(i) { 0 }
        if (r > l) return true
        if (r < l) return false
    }
    return false
}

fun MainViewModel.downloadAndInstallUpdate(apkUrl: String, versionName: String) {
    val currentStatus = _appUpdateStatus.value
    val fallbackAvailable = if (currentStatus is AppUpdateStatus.Available) {
        currentStatus
    } else {
        AppUpdateStatus.Available(
            version = versionName,
            url = "https://github.com/Aleks-Levet/better-nothing-music-visualizer/releases",
            apkUrl = apkUrl
        )
    }

    viewModelScope.launch(Dispatchers.IO) {
        val destinationFile = File(ctx.externalCacheDir, "update_$versionName.apk")

        if (destinationFile.exists() && destinationFile.length() > 0) {
            Log.d("MainViewModel", "APK already downloaded (${destinationFile.length()} bytes). Proceeding to install directly.")
            withContext(Dispatchers.Main) {
                _appUpdateStatus.value = fallbackAvailable
                installApk(destinationFile)
            }
            return@launch
        }

        val candidateUrls = mutableListOf<String>()
        if (apkUrl.isNotBlank()) {
            candidateUrls.add(apkUrl)
        }

        val rawTag = if (versionName.startsWith("v", ignoreCase = true)) versionName else "v$versionName"
        val cleanTag = versionName.removePrefix("v").removePrefix("V")
        val repoBase = "https://github.com/Aleks-Levet/better-nothing-music-visualizer/releases/download"

        val guessedUrls = listOf(
            "$repoBase/$rawTag/app-release.apk",
            "$repoBase/$rawTag/app-debug.apk",
            "$repoBase/$rawTag/app.apk",
            "$repoBase/$rawTag/better-nothing-music-visualizer.apk",
            "$repoBase/$cleanTag/app-release.apk",
            "$repoBase/$cleanTag/app-debug.apk",
            "$repoBase/$cleanTag/app.apk"
        )
        for (guessed in guessedUrls) {
            if (!candidateUrls.contains(guessed)) {
                candidateUrls.add(guessed)
            }
        }

        var connection: HttpURLConnection? = null
        var lastResponseCode = -1

        for (targetUrl in candidateUrls) {
            try {
                Log.d("MainViewModel", "Attempting update download from: $targetUrl")
                var currentUrl = targetUrl
                var redirectsCount = 0

                while (redirectsCount < 5) {
                    val conn = URL(currentUrl).openConnection() as HttpURLConnection
                    conn.connectTimeout = 15000
                    conn.readTimeout = 60000
                    conn.instanceFollowRedirects = true
                    conn.setRequestProperty("User-Agent", "BetterNothingMusicVisualizer")

                    val code = conn.responseCode
                    lastResponseCode = code

                    if (code == HttpURLConnection.HTTP_OK) {
                        connection = conn
                        break
                    } else if (code == HttpURLConnection.HTTP_MOVED_TEMP || code == HttpURLConnection.HTTP_MOVED_PERM || code == 307 || code == 308) {
                        val location = conn.getHeaderField("Location")
                        conn.disconnect()
                        if (!location.isNullOrBlank()) {
                            currentUrl = location
                            redirectsCount++
                        } else {
                            break
                        }
                    } else {
                        conn.disconnect()
                        break
                    }
                }

                if (connection != null && connection.responseCode == HttpURLConnection.HTTP_OK) {
                    break
                }
            } catch (e: Exception) {
                Log.w("MainViewModel", "Failed connecting to $targetUrl: ${e.message}")
            }
        }

        try {
            if (connection != null && connection.responseCode == HttpURLConnection.HTTP_OK) {
                val fileLength = connection.contentLength

                if (destinationFile.exists()) {
                    destinationFile.delete()
                }

                connection.inputStream.use { input ->
                    FileOutputStream(destinationFile).use { output ->
                        val buffer = ByteArray(16384)
                        var bytesRead: Int
                        var totalBytesRead = 0L

                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            totalBytesRead += bytesRead
                            if (fileLength > 0) {
                                val progress = totalBytesRead.toFloat() / fileLength.toFloat()
                                _appUpdateStatus.value = AppUpdateStatus.Downloading(progress)
                            }
                        }
                    }
                }

                if (destinationFile.exists() && destinationFile.length() > 0) {
                    Log.d("MainViewModel", "Update downloaded successfully to ${destinationFile.absolutePath}")
                    withContext(Dispatchers.Main) {
                        _appUpdateStatus.value = fallbackAvailable
                        installApk(destinationFile)
                    }
                } else {
                    throw Exception("Downloaded file is missing or empty")
                }
            } else {
                Log.e("MainViewModel", "Download failed for all candidate URLs. Last HTTP code: $lastResponseCode")
                withContext(Dispatchers.Main) {
                    Toast.makeText(ctx, ctx.getString(R.string.download_failed_http, lastResponseCode), Toast.LENGTH_SHORT).show()
                    _appUpdateStatus.value = AppUpdateStatus.Error(ctx.getString(R.string.download_failed_http, lastResponseCode))
                }
            }
        } catch (e: Exception) {
            Log.e("MainViewModel", "Download failed with error", e)
            withContext(Dispatchers.Main) {
                val errorMsg = e.message ?: ctx.getString(R.string.unknown_error)
                Toast.makeText(ctx, ctx.getString(R.string.download_error, errorMsg), Toast.LENGTH_SHORT).show()
                _appUpdateStatus.value = AppUpdateStatus.Error(errorMsg)
            }
        } finally {
            connection?.disconnect()
        }
    }
}

fun MainViewModel.installApk(file: File) {
    try {
        SilentUpdateInstaller.install(ctx, file)
    } catch (e: Exception) {
        Log.e("MainViewModel", "Installation failed", e)
        Toast.makeText(ctx, ctx.getString(R.string.installation_failed, e.message), Toast.LENGTH_SHORT).show()
    }
}

fun MainViewModel.showStats() { _isShowingStats.value = true }
fun MainViewModel.hideStats() { _isShowingStats.value = false }

fun MainViewModel.showAppBlacklist() { _isShowingAppBlacklist.value = true }
fun MainViewModel.hideAppBlacklist() { _isShowingAppBlacklist.value = false }

fun MainViewModel.saveStatsLocally() {
    val prefs = ctx.getSharedPreferences("viz_prefs", Context.MODE_PRIVATE)
    viewModelScope.launch(Dispatchers.IO) {
        prefs.edit()
            .putLong("total_visualized_time", _totalVisualizedTime.value)
            .putLong("total_idle_time", _totalIdleTime.value)
            .putLong("total_active_time", _totalActiveTime.value)
            .putLong("total_glyph_time", _totalGlyphTime.value)
            .putLong("total_haptic_time", _totalHapticTime.value)
            .putLong("total_flashlight_time", _totalFlashlightTime.value)
            .putLong("total_broadcasting_time", _totalBroadcastingTime.value)
            .putLong("total_overlay_time", _totalOverlayTime.value)
            .apply()
    }
}

fun MainViewModel.getStatsJsonBase64(): String? {
    return try {
        val json = JSONObject().apply {
            put("total_visualized_time", _totalVisualizedTime.value)
            put("total_idle_time", _totalIdleTime.value)
            put("total_active_time", _totalActiveTime.value)
            put("total_glyph_time", _totalGlyphTime.value)
            put("total_haptic_time", _totalHapticTime.value)
            put("total_flashlight_time", _totalFlashlightTime.value)
            put("total_broadcasting_time", _totalBroadcastingTime.value)
            put("total_overlay_time", _totalOverlayTime.value)
        }
        q7(json.toString())
    } catch (e: Exception) {
        null
    }
}

fun MainViewModel.importStatsFromBase64(base64: String): Boolean {
    return try {
        val jsonString = w2(base64)
        val json = JSONObject(jsonString)

        _totalVisualizedTime.value = json.optLong("total_visualized_time", 0L)
        _totalIdleTime.value = json.optLong("total_idle_time", 0L)
        _totalActiveTime.value = json.optLong("total_active_time", 0L)
        _totalGlyphTime.value = json.optLong("total_glyph_time", 0L)
        _totalHapticTime.value = json.optLong("total_haptic_time", 0L)
        _totalFlashlightTime.value = json.optLong("total_flashlight_time", 0L)
        _totalBroadcastingTime.value = json.optLong("total_broadcasting_time", 0L)
        _totalOverlayTime.value = json.optLong("total_overlay_time", 0L)

        saveStatsLocally()
        true
    } catch (e: Exception) {
        false
    }
}

private fun q7(value: String): String {
    var result = value
    repeat(5) {
        result = android.util.Base64.encodeToString(
            result.toByteArray(Charsets.UTF_8),
            android.util.Base64.NO_WRAP
        ).map { (it.code + 3).toChar() }.joinToString("")
    }
    return result
}

private fun w2(value: String): String {
    var result = value
    repeat(5) {
        result = String(
            android.util.Base64.decode(
                result.map { (it.code - 3).toChar() }.joinToString(""),
                android.util.Base64.NO_WRAP
            ),
            Charsets.UTF_8
        )
    }
    return result
}
