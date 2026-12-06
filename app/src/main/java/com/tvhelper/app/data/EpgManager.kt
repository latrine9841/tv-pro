package com.tvhelper.app.data

import android.content.Context
import android.util.Xml
import com.tvhelper.app.model.ChannelEpgInfo
import com.tvhelper.app.model.EpgProgram
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

class EpgManager(private val context: Context? = null) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    @Volatile
    private var programsByChannel: Map<String, List<EpgProgram>> = emptyMap()

    @Volatile
    private var normalizedIndex: Map<String, List<EpgProgram>> = emptyMap()

    @Volatile
    var lastUpdatedMs: Long = 0L
        private set

    private fun cacheFile(): File? = context?.let { File(it.filesDir, "epg_cache.json") }

    suspend fun loadCache(): Boolean = withContext(Dispatchers.IO) {
        val file = cacheFile() ?: return@withContext false
        if (!file.exists()) return@withContext false
        try {
            val raw = file.readText(Charsets.UTF_8)
            val parsed = json.decodeFromString<Map<String, List<EpgProgram>>>(raw)
            val now = System.currentTimeMillis()
            val minTime = now - TimeUnit.HOURS.toMillis(6)
            val filtered = parsed.mapValues { (_, list) ->
                list.filter { it.endTimeMs > minTime }.sortedBy { it.startTimeMs }
            }.filterValues { it.isNotEmpty() }
            if (filtered.isNotEmpty()) {
                applyPrograms(filtered)
                lastUpdatedMs = file.lastModified()
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun refresh(epgUrl: String): Boolean = withContext(Dispatchers.IO) {
        if (epgUrl.isBlank()) return@withContext false
        try {
            val req = Request.Builder()
                .url(epgUrl)
                .header("User-Agent", "TVHelper/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext false
                val bodyStream = resp.body?.byteStream() ?: return@withContext false
                val stream: InputStream = if (epgUrl.endsWith(".gz", ignoreCase = true)) {
                    GZIPInputStream(bodyStream)
                } else {
                    bodyStream
                }
                val parsed = parseXmlTv(stream)
                if (parsed.isNotEmpty()) {
                    applyPrograms(parsed)
                    lastUpdatedMs = System.currentTimeMillis()
                    saveCache(parsed)
                    true
                } else {
                    false
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun saveCache(data: Map<String, List<EpgProgram>>) {
        val file = cacheFile() ?: return
        try {
            file.writeText(json.encodeToString(data), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    private fun applyPrograms(data: Map<String, List<EpgProgram>>) {
        programsByChannel = data
        val norm = HashMap<String, List<EpgProgram>>(data.size * 2)
        for ((k, v) in data) {
            val base = normalizeKey(k.substringBefore("@").substringBefore("."))
            if (base.isNotEmpty() && !norm.containsKey(base)) {
                norm[base] = v
            }
            val fullNorm = normalizeKey(k)
            if (fullNorm.isNotEmpty() && !norm.containsKey(fullNorm)) {
                norm[fullNorm] = v
            }
        }
        normalizedIndex = norm
    }

    fun getProgramsFor(epgId: String, channelName: String): List<EpgProgram> {
        val rawId = epgId.lowercase().trim()
        if (rawId.isNotEmpty()) {
            programsByChannel[rawId]?.let { return it }
            val prefix = rawId.substringBefore("@")
            programsByChannel[prefix]?.let { return it }
            val normId = normalizeKey(prefix.substringBefore("."))
            if (normId.isNotEmpty()) {
                normalizedIndex[normId]?.let { return it }
            }
        }

        val normName = normalizeKey(channelName)
        if (normName.isNotEmpty()) {
            programsByChannel[normName]?.let { return it }
            normalizedIndex[normName]?.let { return it }
        }
        return emptyList()
    }

    fun getInfoFor(epgId: String, channelName: String): ChannelEpgInfo {
        val list = getProgramsFor(epgId, channelName)
        if (list.isEmpty()) return ChannelEpgInfo()
        val now = System.currentTimeMillis()
        val current = list.firstOrNull { it.startTimeMs <= now && it.endTimeMs > now }
        val next = list.firstOrNull { it.startTimeMs >= now }
        return ChannelEpgInfo(current = current, next = next)
    }

    private fun normalizeKey(raw: String): String {
        val tr = raw.lowercase(Locale("tr", "TR"))
            .replace('ç', 'c')
            .replace('ğ', 'g')
            .replace('ı', 'i')
            .replace('ö', 'o')
            .replace('ş', 's')
            .replace('ü', 'u')
            .replace("[^a-z0-9]".toRegex(), "")
        return tr
            .removeSuffix("fhd")
            .removeSuffix("uhd")
            .removeSuffix("hd")
            .removeSuffix("sd")
            .removeSuffix("turkiye")
            .removeSuffix("canli")
    }

    private fun parseXmlTv(input: InputStream): Map<String, List<EpgProgram>> {
        val map = HashMap<String, MutableList<EpgProgram>>()
        val now = System.currentTimeMillis()
        val windowStart = now - TimeUnit.HOURS.toMillis(6)
        val windowEnd = now + TimeUnit.HOURS.toMillis(24)

        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, "UTF-8")

        var eventType = parser.eventType
        var currentChannel = ""
        var currentStart = 0L
        var currentStop = 0L
        var currentTitle = ""
        var currentDesc = ""
        var inProgramme = false

        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "programme" -> {
                            inProgramme = true
                            currentChannel = parser.getAttributeValue(null, "channel").orEmpty().lowercase().trim()
                            currentStart = parseXmlTvDate(parser.getAttributeValue(null, "start"))
                            currentStop = parseXmlTvDate(parser.getAttributeValue(null, "stop"))
                            currentTitle = ""
                            currentDesc = ""
                        }
                        "title" -> if (inProgramme) {
                            currentTitle = parser.nextText().trim()
                        }
                        "desc" -> if (inProgramme) {
                            currentDesc = parser.nextText().trim()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "programme" && inProgramme) {
                        inProgramme = false
                        if (currentChannel.isNotEmpty() &&
                            currentTitle.isNotEmpty() &&
                            currentStop > windowStart &&
                            currentStart < windowEnd
                        ) {
                            val list = map.getOrPut(currentChannel) { mutableListOf() }
                            list.add(
                                EpgProgram(
                                    channelId = currentChannel,
                                    title = currentTitle,
                                    description = currentDesc,
                                    startTimeMs = currentStart,
                                    endTimeMs = currentStop
                                )
                            )
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        map.values.forEach { it.sortBy { p -> p.startTimeMs } }
        return map
    }

    private fun parseXmlTvDate(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.trim()
        val formats = listOf("yyyyMMddHHmmss Z", "yyyyMMddHHmmss")
        for (fmt in formats) {
            try {
                val sdf = SimpleDateFormat(fmt, Locale.US)
                val date = sdf.parse(cleaned)
                if (date != null) return date.time
            } catch (_: Exception) {
            }
        }
        return 0L
    }
}
