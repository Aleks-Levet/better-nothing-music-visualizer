package com.better.nothing.music.vizualizer.projectm

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

class ProjectMPresetManager(private val context: Context) {

    val presetsDir: File = File(context.filesDir, "projectm/presets").apply { mkdirs() }
    val texturesDir: File = File(context.filesDir, "projectm/textures").apply { mkdirs() }
    private val favoritesPreferences =
        context.getSharedPreferences("projectm_prefs", Context.MODE_PRIVATE)

    fun toggleFavorite(preset: File): Boolean {
        val favorites = favoritesPreferences.getStringSet(FAVORITES_KEY, emptySet())
            .orEmpty()
            .toMutableSet()
        val isFavorite = if (favorites.remove(preset.absolutePath)) {
            false
        } else {
            favorites.add(preset.absolutePath)
            true
        }
        favoritesPreferences.edit().putStringSet(FAVORITES_KEY, favorites).apply()
        return isFavorite
    }

    fun getFavoritePresetPathsForExport(): List<String> {
        return favoritesPreferences.getStringSet(FAVORITES_KEY, emptySet())
            .orEmpty()
            .map { File(it).relativeToOrSelf(presetsDir).path }
            .sorted()
    }

    fun restoreFavoritePresetPaths(paths: List<String>): Boolean {
        val presetRoot = presetsDir.canonicalFile.toPath()
        val absolutePaths = paths.map { path ->
            val relativePath = File(path)
            require(!relativePath.isAbsolute && relativePath.extension.equals("milk", ignoreCase = true))
            val presetFile = File(presetsDir, path).canonicalFile
            require(presetFile.toPath().startsWith(presetRoot))
            presetFile.absolutePath
        }.toSet()
        return favoritesPreferences.edit()
            .putStringSet(FAVORITES_KEY, absolutePaths)
            .commit()
    }

    fun hasPresets(): Boolean {
        return getAvailablePresets().isNotEmpty()
    }

    fun getAvailablePresets(): List<File> {
        val results = mutableListOf<File>()
        fun walk(dir: File) {
            dir.listFiles()?.forEach { file ->
                if (file.isDirectory) {
                    if (!isExcludedCategory(file.relativeTo(presetsDir).path)) {
                        walk(file)
                    }
                } else if (file.name.lowercase().endsWith(".milk")) {
                    results.add(file)
                }
            }
        }
        walk(presetsDir)
        return results
    }

    fun filterPresets(presets: List<File>, filter: ProjectMSettings.PresetFilter): List<File> {
        return when (filter) {
            ProjectMSettings.PresetFilter.FAVORITES_ONLY -> {
                val favorites = favoritesPreferences.getStringSet(FAVORITES_KEY, emptySet()).orEmpty()
                presets.filter { it.absolutePath in favorites }
            }
            ProjectMSettings.PresetFilter.BNMV_OPTIMIZED -> {
                if (BNMV_OPTIMIZED_PRESET_PATHS.isEmpty()) {
                    presets
                } else {
                    presets.filter {
                        it.relativeToOrSelf(presetsDir).path in BNMV_OPTIMIZED_PRESET_PATHS
                    }
                }
            }
            ProjectMSettings.PresetFilter.ALL_PRESETS -> presets
        }
    }

    fun getPresetFile(presetName: String): File? {
        val results = getAvailablePresets()
        return results.find { it.name.equals(presetName, ignoreCase = true) || it.absolutePath.endsWith(presetName) }
    }

    suspend fun downloadPresetPack(
        zipUrl: String = DEFAULT_PRESET_PACK_URL,
        onProgress: (progressPercent: Int) -> Unit = {},
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            Log.i(TAG, "Starting preset pack download from: $zipUrl")
            val url = URL(zipUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.requestMethod = "GET"
            connection.connect()

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext Result.failure(
                    Exception("HTTP download error code: ${connection.responseCode} ${connection.responseMessage}")
                )
            }

            val totalLength = connection.contentLength
            val inputStream: InputStream = connection.inputStream
            val zipStream = ZipInputStream(inputStream)
            var downloadedBytes = 0
            var extractedCount = 0

            var entry = zipStream.nextEntry
            val buffer = ByteArray(8192)

            while (entry != null) {
                val entryName = entry.name.lowercase()
                if (!entry.isDirectory && (entryName.endsWith(".milk") || entryName.endsWith(".png") || entryName.endsWith(".jpg"))) {
                    // Strip GitHub root directory prefix (e.g. "presets-cream-of-the-crop-master/")
                    val parts = entry.name.split('/')
                    val relativePath = if (parts.size > 1) parts.drop(1).joinToString("/") else entry.name

                    if (relativePath.isNotBlank() && !isExcludedCategory(relativePath)) {
                        val targetDir = if (entryName.endsWith(".milk")) presetsDir else texturesDir
                        val targetFile = File(targetDir, relativePath)
                        targetFile.parentFile?.mkdirs()

                        FileOutputStream(targetFile).use { out ->
                            var count: Int
                            while (zipStream.read(buffer).also { count = it } != -1) {
                                out.write(buffer, 0, count)
                                downloadedBytes += count
                                if (totalLength > 0) {
                                    val percent = ((downloadedBytes.toDouble() / totalLength) * 100).toInt().coerceIn(0, 99)
                                    onProgress(percent)
                                }
                            }
                        }
                        extractedCount++
                    }
                }
                zipStream.closeEntry()
                entry = zipStream.nextEntry
            }

            zipStream.close()
            inputStream.close()
            connection.disconnect()

            onProgress(100)
            Log.i(TAG, "Successfully extracted $extractedCount Milkdrop presets into $presetsDir preserving theme categories")
            Result.success(extractedCount)
        } catch (e: Exception) {
            Log.e(TAG, "Error downloading preset pack from $zipUrl", e)
            Result.failure(e)
        }
    }

    suspend fun downloadSinglePreset(
        presetName: String,
        fileUrl: String
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val targetFile = File(presetsDir, presetName)
            val url = URL(fileUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 10000
            connection.readTimeout = 15000
            connection.connect()

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext Result.failure(
                    Exception("HTTP error code: ${connection.responseCode}")
                )
            }

            connection.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            }
            connection.disconnect()

            Log.i(TAG, "Downloaded single preset $presetName to ${targetFile.absolutePath}")
            Result.success(targetFile)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to download single preset: $presetName", e)
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "ProjectMPresetManager"
        private const val FAVORITES_KEY = "favorite_presets"
        private val EXCLUDED_PRESET_CATEGORIES = setOf("sparkle", "supernova")
        // Keep all presets available until the curated relative paths are added.
        private val BNMV_OPTIMIZED_PRESET_PATHS = emptySet<String>()

        const val GITHUB_REPO_URL =
            "https://github.com/projectM-visualizer/presets-cream-of-the-crop"

        const val DEFAULT_PRESET_PACK_URL =
            "https://github.com/projectM-visualizer/presets-cream-of-the-crop/archive/refs/heads/master.zip"

        const val RAW_PRESET_BASE_URL =
            "https://raw.githubusercontent.com/projectM-visualizer/presets-cream-of-the-crop/master/"
    }

    private fun isExcludedCategory(relativePath: String): Boolean {
        return relativePath.substringBefore('/').lowercase() in EXCLUDED_PRESET_CATEGORIES
    }
}
