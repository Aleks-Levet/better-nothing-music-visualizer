package com.better.nothing.music.vizualizer.projectm

import android.content.Context
import android.util.Log
import com.better.nothing.music.vizualizer.R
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
    val thumbnailsDir: File = File(context.filesDir, "projectm/favorite_thumbnails").apply { mkdirs() }
    private val favoritesPreferences =
        context.getSharedPreferences("projectm_prefs", Context.MODE_PRIVATE)

    private var cachedPresets: List<File>? = null

    fun invalidateCache() {
        cachedPresets = null
    }

    fun getThumbnailFile(preset: File): File {
        val nameHash = preset.absolutePath.hashCode().toUInt().toString(16)
        return File(thumbnailsDir, "fav_$nameHash.jpg")
    }

    fun deleteThumbnail(preset: File) {
        val file = getThumbnailFile(preset)
        if (file.exists()) {
            file.delete()
        }
    }

    fun isFavorite(preset: File): Boolean {
        val favorites = favoritesPreferences.getStringSet(FAVORITES_KEY, emptySet()).orEmpty()
        return preset.absolutePath in favorites
    }

    fun toggleFavorite(preset: File): Boolean {
        val favorites = favoritesPreferences.getStringSet(FAVORITES_KEY, emptySet())
            .orEmpty()
            .toMutableSet()
        val isFavorite = if (favorites.remove(preset.absolutePath)) {
            deleteThumbnail(preset)
            false
        } else {
            favorites.add(preset.absolutePath)
            true
        }
        favoritesPreferences.edit().putStringSet(FAVORITES_KEY, favorites).apply()
        return isFavorite
    }

    fun getFavoritePresetPathsForExport(): List<String> {
        val presetRoot = presetsDir.canonicalFile.toPath()
        var invalidPathCount = 0
        val paths = favoritesPreferences.getStringSet(FAVORITES_KEY, emptySet())
            .orEmpty()
            .mapNotNull { path ->
                val presetFile = canonicalPresetFile(File(path))
                if (presetFile == null) {
                    invalidPathCount++
                    return@mapNotNull null
                }
                presetRoot.relativize(presetFile.toPath()).toString()
            }
            .sorted()
        if (invalidPathCount > 0) {
            Log.w(TAG, "Omitted $invalidPathCount invalid MilkDrop favorite path(s) from backup")
        }
        return paths
    }

    fun restoreFavoritePresetPaths(paths: List<String>): Boolean {
        var invalidPathCount = 0
        val absolutePaths = paths.mapNotNull { path ->
            val relativePath = File(path)
            val presetFile = if (relativePath.isAbsolute) {
                null
            } else {
                canonicalPresetFile(File(presetsDir, path))
            }
            if (presetFile == null) {
                invalidPathCount++
                null
            } else {
                presetFile.absolutePath
            }
        }.toSet()
        if (invalidPathCount > 0) {
            Log.w(TAG, "Skipped $invalidPathCount invalid MilkDrop favorite path(s) during backup restore")
        }
        return favoritesPreferences.edit()
            .putStringSet(FAVORITES_KEY, absolutePaths)
            .commit()
    }

    private fun canonicalPresetFile(file: File): File? {
        if (!file.extension.equals("milk", ignoreCase = true)) return null
        val presetFile = file.canonicalFile
        if (!presetFile.toPath().startsWith(presetsDir.canonicalFile.toPath())) return null
        return presetFile
    }

    fun hasPresets(): Boolean {
        return getAvailablePresets().isNotEmpty()
    }

    fun getAvailablePresets(): List<File> {
        cachedPresets?.let { return it }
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
        cachedPresets = results
        return results
    }

    fun getCategoryForPreset(preset: File): String {
        val relativePath = try {
            preset.relativeTo(presetsDir).path
        } catch (_: Exception) {
            preset.name
        }
        val topDir = relativePath.substringBefore(File.separatorChar).substringBefore('/')
        return if (topDir.isNotBlank() && !topDir.endsWith(".milk", ignoreCase = true)) topDir else "Other"
    }

    // Localize category labels for display only. Keep original names for filtering, file paths, and JSON exports.
    fun getCategoryLabel(category: String): String {
        if (category == "Other") return context.getString(R.string.milkdrop_category_other)
        val label = categoryLabels[category] ?: return category
        return context.getString(label)
    }

    fun getAllCategories(): List<String> {
        val onDiskCategories = getAvailablePresets()
            .map { getCategoryForPreset(it) }
            .filter { it.isNotBlank() && !it.startsWith("!") }
            .distinct()

        return (OFFICIAL_CATEGORIES + onDiskCategories).distinct().sorted()
    }

    fun filterPresets(
        presets: List<File>,
        filter: ProjectMSettings.PresetFilter,
        settings: ProjectMSettings? = null,
    ): List<File> {
        return when (filter) {
            ProjectMSettings.PresetFilter.FAVORITES_ONLY -> {
                val favorites = favoritesPreferences.getStringSet(FAVORITES_KEY, emptySet()).orEmpty()
                presets.filter { it.absolutePath in favorites }
            }
            ProjectMSettings.PresetFilter.BNMV_OPTIMIZED -> {
                presets.filter {
                    it.relativeToOrSelf(presetsDir).path in BNMV_OPTIMIZED_PRESET_PATHS
                }
            }
            ProjectMSettings.PresetFilter.ALL_PRESETS -> {
                if (settings != null) {
                    val disabled = settings.disabledCategories
                    if (disabled.isEmpty()) {
                        presets
                    } else {
                        presets.filter { getCategoryForPreset(it) !in disabled }
                    }
                } else {
                    presets
                }
            }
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
                        val targetFile = safeTargetFile(targetDir, relativePath)
                        if (targetFile == null) {
                            Log.w(TAG, "Skipping preset archive entry outside target directory: ${entry.name}")
                        } else {
                            targetFile.parentFile?.mkdirs()

                            FileOutputStream(targetFile).use { out ->
                                var count: Int
                                while (zipStream.read(buffer).also { count = it } != -1) {
                                    out.write(buffer, 0, count)
                                    downloadedBytes += count
                                    if (totalLength > 0) {
                                        val percent = ((downloadedBytes.toDouble() / totalLength) * 100)
                                            .toInt().coerceIn(0, 99)
                                        onProgress(percent)
                                    }
                                }
                            }
                            extractedCount++
                        }
                    }
                }
                zipStream.closeEntry()
                entry = zipStream.nextEntry
            }

            zipStream.close()
            inputStream.close()
            connection.disconnect()

            onProgress(100)
            invalidateCache()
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
            if (!presetName.endsWith(".milk", ignoreCase = true)) {
                return@withContext Result.failure(IllegalArgumentException("Invalid preset file name"))
            }
            val targetFile = safeTargetFile(presetsDir, presetName)
                ?: return@withContext Result.failure(IllegalArgumentException("Invalid preset file name"))
            targetFile.parentFile?.mkdirs()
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

            invalidateCache()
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
        private val categoryLabels = mapOf(
            "Dancer" to R.string.milkdrop_category_dancer,
            "Drawing" to R.string.milkdrop_category_drawing,
            "Fractal" to R.string.milkdrop_category_fractal,
            "Geometric" to R.string.milkdrop_category_geometric,
            "Hypnotic" to R.string.milkdrop_category_hypnotic,
            "Particles" to R.string.milkdrop_category_particles,
            "Reaction" to R.string.milkdrop_category_reaction,
            "Sparkle" to R.string.milkdrop_category_sparkle,
            "Supernova" to R.string.milkdrop_category_supernova,
            "Waveform" to R.string.milkdrop_category_waveform,
        )
        val OFFICIAL_CATEGORIES = categoryLabels.keys.toList()
        private val BNMV_OPTIMIZED_PRESET_PATHS = setOf(
            "Dancer/Aurora/$$$ Royal - Mashup (259).milk",
            "Dancer/Aurora/271 nz+ m1 w2 i love life so much i can't stand it.milk",
            "Dancer/Glowsticks Mirror/262.milk",
            "Dancer/Lasers/Blendin to myself AdamFX Twist 2 martin - glassball dance with AdamFX f.milk",
            "Dancer/Lasers/EoS + Phat - zen prophetmind WTF is it_v2.milk",
            "Dancer/Lasers/EoS + Phat - zen prophetmind.milk",
            "Dancer/Spinner Mirror/$$$ Royal - Mashup (281).milk",
            "Geometric/Wire Cube Trace/EoS - cubetrace demon.milk",
            "Geometric/Wire Sphere/EoS - magnetosphere 05.milk",
            "Waveform/Wire Circular/fed - slowfast 1-1 (geiss composite remix).milk",
            "Waveform/Wire Tunnel/Serge + martin - crystal palace007b.milk",
            "Waveform/Wire Tunnel/The NG + Flexi + AdamFX + shifter + LuxXx + Many Others - My Final Wish.milk",
            "Waveform/Wire Tunnel/shadowharlequin - lovely shiney cubes [ liquid starburst rmx ] - fix vars - wave - 2 - flexin8.milk",
            "Waveform/Wire Tunnel/suksma - christ, the first famous psychologist.milk",
        )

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

    private fun safeTargetFile(targetDir: File, relativePath: String): File? {
        val root = targetDir.canonicalFile.toPath()
        val target = File(targetDir, relativePath).canonicalFile.toPath()
        return target.takeIf { it.startsWith(root) }?.toFile()
    }
}
