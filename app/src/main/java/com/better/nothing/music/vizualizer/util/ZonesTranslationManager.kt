package com.better.nothing.music.vizualizer.util

import android.content.Context
import android.util.Log
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

object ZonesTranslationManager {

    private const val TAG = "ZonesTranslationManager"
    private const val TRANSLATIONS_DIR_NAME = "zones_translations"

    @Volatile
    private var cachedMap: Map<String, String>? = null
    @Volatile
    private var cachedLang: String? = null

    @JvmStatic
    fun getTranslationsMap(context: Context): Map<String, String> {
        val currentLang = Locale.getDefault().language
        if (cachedMap != null && cachedLang == currentLang) {
            return cachedMap ?: emptyMap()
        }

        val map = loadFromLocalCache(context, currentLang)
        cachedMap = map
        cachedLang = currentLang
        return map
    }

    @JvmStatic
    fun getTranslatedPresetName(presetKey: String, defaultName: String, translations: Map<String, String>): String {
        if (translations.isEmpty()) return defaultName
        val sanitizedKey = sanitizeKey(presetKey)
        return translations["preset_${sanitizedKey}_name"]
            ?: translations["preset_${presetKey}_name"]
            ?: defaultName
    }

    @JvmStatic
    fun getTranslatedPresetDescription(presetKey: String, defaultDescription: String, translations: Map<String, String>): String {
        if (translations.isEmpty()) return defaultDescription
        val sanitizedKey = sanitizeKey(presetKey)
        return translations["preset_${sanitizedKey}_description"]
            ?: translations["preset_${presetKey}_description"]
            ?: defaultDescription
    }

    suspend fun updateTranslations(context: Context): Boolean = withContext(Dispatchers.IO) {
        val locale = Locale.getDefault()
        val lang = locale.language
        if (lang.equals("en", ignoreCase = true)) {
            Log.d(TAG, "Language is English, default zones.config strings used.")
            return@withContext false
        }

        val candidateUrls = getCandidateUrls(locale)
        var fetchedXml: String? = null

        for (urlString in candidateUrls) {
            try {
                val url = URL("$urlString?t=${System.currentTimeMillis()}")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    useCaches = false
                    connectTimeout = 5000
                    readTimeout = 5000
                }
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_OK) {
                    val content = conn.inputStream.bufferedReader().use { it.readText() }
                    if (content.isNotBlank() && content.contains("<resources>")) {
                        fetchedXml = content
                        Log.d(TAG, "Successfully fetched zones.config translations from: $urlString")
                        conn.disconnect()
                        break
                    }
                }
                conn.disconnect()
            } catch (e: Exception) {
                Log.d(TAG, "Failed attempt for candidate $urlString: ${e.message}")
            }
        }

        if (fetchedXml != null) {
            saveToLocalCache(context, lang, fetchedXml)
            val newMap = parseTranslationXml(fetchedXml)
            cachedMap = newMap
            cachedLang = lang
            Log.d(TAG, "Updated zones.config translations with ${newMap.size} strings")
            return@withContext true
        } else {
            Log.w(TAG, "Could not fetch zones.config translations from any remote candidate URL")
            return@withContext false
        }
    }

    private fun sanitizeKey(key: String): String {
        return key.replace(Regex("[^a-zA-Z0-9_]"), "_")
    }

    private fun getCandidateUrls(locale: Locale): List<String> {
        val lang = locale.language
        val country = locale.country
        val script = locale.script
        val baseUrl = "https://raw.githubusercontent.com/Aleks-Levet/better-nothing-music-visualizer/main/ZonesDotConfig-translations"

        val candidates = mutableListOf<String>()

        if (script.isNotEmpty()) {
            candidates.add("$baseUrl/values-b+$lang+$script/preset_strings.xml")
        }
        if (country.isNotEmpty()) {
            candidates.add("$baseUrl/values-$lang-r$country/preset_strings.xml")
            candidates.add("$baseUrl/values-$lang-$country/preset_strings.xml")
            candidates.add("$baseUrl/$lang-$country/preset_strings.xml")
            candidates.add("$baseUrl/preset_strings-$lang-$country.xml")
            candidates.add("$baseUrl/$lang-$country.xml")
        }
        candidates.add("$baseUrl/values-$lang/preset_strings.xml")
        candidates.add("$baseUrl/$lang/preset_strings.xml")
        candidates.add("$baseUrl/preset_strings-$lang.xml")
        candidates.add("$baseUrl/$lang.xml")

        // Fallbacks
        candidates.add("$baseUrl/values-$lang/strings.xml")
        candidates.add("$baseUrl/$lang/strings.xml")

        return candidates.distinct()
    }

    private fun loadFromLocalCache(context: Context, lang: String): Map<String, String> {
        try {
            val cacheDir = File(context.filesDir, TRANSLATIONS_DIR_NAME)
            val cacheFile = File(cacheDir, "zones_translation_$lang.xml")
            if (cacheFile.exists() && cacheFile.isFile) {
                val xml = cacheFile.readText()
                return parseTranslationXml(xml)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed loading local translation cache", e)
        }
        return emptyMap()
    }

    private fun saveToLocalCache(context: Context, lang: String, xmlContent: String) {
        try {
            val cacheDir = File(context.filesDir, TRANSLATIONS_DIR_NAME)
            if (!cacheDir.exists()) {
                cacheDir.mkdirs()
            }
            val cacheFile = File(cacheDir, "zones_translation_$lang.xml")
            cacheFile.writeText(xmlContent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving local translation cache", e)
        }
    }

    fun parseTranslationXml(xmlContent: String): Map<String, String> {
        val result = HashMap<String, String>()
        try {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(xmlContent))
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG && parser.name == "string") {
                    val name = parser.getAttributeValue(null, "name")
                    val text = parser.nextText()
                    if (!name.isNullOrEmpty() && text != null) {
                        result[name] = unescapeXmlText(text)
                    }
                }
                eventType = parser.next()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing translation XML", e)
        }
        return result
    }

    private fun unescapeXmlText(text: String): String {
        return text
            .replace("\\'", "'")
            .replace("\\\"", "\"")
            .replace("\\n", "\n")
    }
}
