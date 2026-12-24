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

    fun isFavorite(preset: File): Boolean {
        val favorites = favoritesPreferences.getStringSet(FAVORITES_KEY, emptySet()).orEmpty()
        return preset.absolutePath in favorites
    }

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
                presets.filter {
                    it.relativeToOrSelf(presetsDir).path in BNMV_OPTIMIZED_PRESET_PATHS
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
        private val BNMV_OPTIMIZED_PRESET_PATHS = setOf(
            "! Transition/Slow transition to black - gas effect + zoom out === amandio c - magnetosphere --- Isosceles edit.milk",
            "Dancer/Aurora/$$$ Royal - Mashup (259).milk",
            "Dancer/Blobby Mirror/LuxXx - BadBallz Beta.milk",
            "Dancer/Blobby Mirror/LuxXx - Benefiscient Prescience Power.milk",
            "Dancer/Blobby Mirror/LuxXx - Done For the Night ii.milk",
            "Dancer/Comet Mirror/EoS + Phat - chasers 11 sentinel C_poltergeist_Blue_mix_22 malalol tweak.milk",
            "Dancer/Comet Mirror/beta106S + Phat - sentinel linearity b nz+ crazy drunk rob episode 5 doki66.milk",
            "Dancer/Comet/EoS + Phat - chasers 09 sentinel nz+ qraq antiparty.milk",
            "Dancer/Glowsticks Mirror/$$$ Royal - Mashup (541).milk",
            "Dancer/Glowsticks Mirror/262.milk",
            "Dancer/Glowsticks Mirror/EoS - glowsticks v2 04 music minimal oscilloscope_phat_edit_1.milk",
            "Dancer/Glowsticks/Tripgnosis - Firesticks --- Isosceles edit05.milk",
            "Dancer/Glowsticks/Tripgnosis - Neon Danse.milk",
            "Dancer/Hatches/suksma - biotoxins on strings - chrystalmouthze plumputate rodeo drive.milk",
            "Dancer/Infect/LuxXx - Daily Data Commute to Werk II.milk",
            "Dancer/Infect/drugsincombat - liquifried mind (pitted surface).milk",
            "Dancer/Spinner Mirror/$$$ Royal - Mashup (281).milk",
            "Dancer/Spinner Mirror/$$$ Royal - Mashup (438).milk",
            "Dancer/Streamers/EoS - nematodes C xfr+.milk",
            "Dancer/Wake Mirror/417.milk",
            "Dancer/Whirl Mirror/Tripgnosis - Starblast.milk",
            "Dancer/Whirl/AdamFx 2 Geiss and Zylot - Reaction Diffusion 3 (Overload Mix 2)8.milk",
            "Drawing/Explosions/Zylot - Paint Spill (Music Reactive Paint Mix) nz+ awful universe of infinite shrouds.milk",
            "Drawing/Liquid/suksma - DemonLD_-_Future_domination - mash0000 - sclera torture.milk",
            "Drawing/Trails Mirror/414 bowel rebranding pr skinned to the teeth.milk",
            "Drawing/Trails Mirror/Stahlregen & fishbrain + geiss + martin  - Flowercraft.milk",
            "Drawing/Trails Mirror/suksma - rechivalrizing tents.milk",
            "Drawing/Trails/Tripgnosis - Astralmetric.milk",
            "Drawing/Trails/fiShbRaiN + geiss - witchcraft (Grow Mix 3 - bccnJelly4).milk",
            "Drawing/Trails/suksma - hypnocinagenic drift.milk",
            "Fractal/Core Mirror/LuxXx - Hollowed Out Godwheel I.milk",
            "Fractal/Core Tunnel/A Ultimate AdamFX 2 Martin - disco mix 6 (UFO RMX)Inside the ship (thereShooting)Flexi,Fishbrain,Hexoc10.milk",
            "Fractal/Lattice/EoS - skylight a00 [bass response].milk",
            "Fractal/Mandelbox/martin - frosty caves.milk",
            "Fractal/Nested Circle/yin - 355 - Chromatron (bass boost).milk",
            "Fractal/Nested Square/va ultramix - 286.milk",
            "Geometric/Circles Nested/amandio c - embrace 02.milk",
            "Geometric/Cube/shifter - tumbling cubes (ripples) (Reverse Jelly 2b).milk",
            "Geometric/Dots/martin - beamer code 20h - rhythmic and slower.milk",
            "Geometric/Stripes/Telek-goodoldcollingwoodforever --- Isosceles edit.milk",
            "Geometric/Wire Cube Trace/EoS - cubetrace demon B.milk",
            "Geometric/Wire Morph/Goody on mushrooms + Hexcollie n Fyornulis - Cellsmosis (acid angelated).milk",
            "Geometric/Wire Morph/The NG + amandio c - The Eight of the Gardens (The Flowers of Running Paint).milk",
            "Geometric/Wire Morph/fiShbRaiN - evolution (3d)_phat_edit_v2.milk",
            "Geometric/Wire Sphere/EoS - magnetosphere 05.milk",
            "Geometric/Wire Trace/290.milk",
            "Geometric/Wire Trace/357.milk",
            "Geometric/Wire Trace/37.milk",
            "Geometric/Wire Trace/381.milk",
            "Geometric/Wire Trace/387.milk",
            "Geometric/Wire Trace/397.milk",
            "Geometric/Wire Trace/EVET - 3D Strings.milk",
            "Geometric/Wire Trace/EVET - Superstrings I.milk",
            "Hypnotic/Polar Rolling/martin - the forge of isengard [flexi's moebius transformation vs logarithmic spiral mix].milk",
            "Hypnotic/Polar Rolling/stahlregen + flexi + goody + martin + others - frosted mosaik [moebius'ed].milk",
            "Hypnotic/Polar Static/TonyMilkdrop - Nuclear [Flexi - inflate and reduce + multiverse] --- Isosceles edit1.milk",
            "Particles/Grid/suksma - fuck alltec auto in orem, but then thanks too nz+.milk",
            "Particles/Points Trails/Happening.milk",
            "Particles/Points/fiShbRaiN - swarming glory (spiral remix) (Jelly).milk",
            "Particles/Swarm/$$$ Royal - Mashup (402).milk",
            "Reaction/Automata/the ultimate preset - barn svallow nz.milk",
            "Reaction/Cloudy/ORB - Ethereal Plain.milk",
            "Reaction/Crystalize/suksma - criminally negligent craft and bake sale.milk",
            "Reaction/Dunes/shifter + flexi - liquid circuitry from the fractalism hive --- Isosceles edit3.milk",
            "Reaction/Growth/suksma - sick star bloat --- Isosceles edit12.milk",
            "Reaction/Liquid Blobby/the ultimate preset - third place nz+ r triqle up anti-eqonombiq.milk",
            "Reaction/Liquid Gradient/LuxXx - The Next Evolution (spunmonkey).milk",
            "Reaction/Liquid Ripples/Flexi + geiss - the deep diver's manifesto [mindblob (reworked)].milk",
            "Reaction/Liquid Ripples/TonyMilkdrop - Nuclear [Flexi - i don't want to be responsible + techstyle] --- Isosceles edit2.milk",
            "Reaction/Liquid Windy/fed + Goody + Flexi - intention soft - fuckingdelic.milk",
            "Reaction/Liquid Windy/lemuel - the search for god is absurdit is if everyone dies alone.milk",
            "Sparkle/Explosions/Goody + martin - crystal palace - Schizotoxin - The Wild Iris Bloom - mess2 nz+ almost totalitarian automaticity.milk",
            "Sparkle/Explosions/suksma - god might as well2 - rst korpse behind.milk",
            "Sparkle/Mass Stars/suksma - ed geining hateops - Informal Martini Exit.milk",
            "Sparkle/Mass Triangles/suksma - 3125 bad attempts - couldn't not roams.milk",
            "Supernova/Burst/$$$ Royal - Mashup (276).milk",
            "Supernova/Burst/shadowharlequin, martin - (unfinished) gold pellets [warped synapse].milk",
            "Supernova/Burst/suksma - compelled me to mash, the bastard.milk",
            "Supernova/Gas/Phat + EoS - blah_Smooth_Colors_morph blah.milk",
            "Supernova/Lasers/ORB - Fire and Fumes 2.milk",
            "Supernova/Radiate/bmelgren - Liqurido.milk",
            "Supernova/Radiate/repressed americans - jorbore.milk",
            "Waveform/Spectrum/suksma - n19 3 layer overlap opt 3 flx nz+ loqo my life's over.milk",
            "Waveform/Spectrum/suksma - n6 - n777 - spher.milk",
            "Waveform/Wire Circular/Halfbreak - Chemical Artistry 1.milk",
            "Waveform/Wire Circular/Halfbreak - Yellow Sepia.milk",
            "Waveform/Wire Circular/fed - slowfast 1-1 (geiss composite remix).milk",
            "Waveform/Wire Flat/suksma - Aderrasi - The Waving Shaker - unbelievable talk - got lazy, ked.milk",
            "Waveform/Wire Spirograph/$$$ Royal - Mashup (393).milk",
            "Waveform/Wire Spirograph/$$$ Royal - Mashup (400).milk",
            "Waveform/Wire Spirograph/Fumbling_Foo - Star Forge v7 (HAKAN mash-up) [[pixel theme]] 0-8 v1.milk",
            "Waveform/Wire Tangle/Mig_024_version2.milk",
            "Waveform/Wire Tangle/Rovastar & Rocke - Sugar Spun Sister.milk",
            "Waveform/Wire Tangle/Rovastar - Hyperspace (Hyper Speed Mix) (Jelly).milk",
            "Waveform/Wire Tangle/suksma - earth as seen from no one cares land.milk",
            "Waveform/Wire Tangle/suksma - goetia blade sinew ripe.milk",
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
