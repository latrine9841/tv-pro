package com.tvhelper.app.data

import android.content.Context
import android.util.Xml
import com.tvhelper.app.model.ChannelEpgInfo
import com.tvhelper.app.model.EpgProgram
import com.tvhelper.app.player.StreamResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.InputStream
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

class EpgManager(private val context: Context? = null) {

    companion object {
        private val NORMALIZE_REGEX = Regex("[^a-z0-9]")
        private val TR_LOCALE = Locale("tr", "TR")
    }

    private val client get() = StreamResolver.sharedClient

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
        val tr = raw.lowercase(TR_LOCALE)
            .replace('ç', 'c')
            .replace('ğ', 'g')
            .replace('ı', 'i')
            .replace('ö', 'o')
            .replace('ş', 's')
            .replace('ü', 'u')
            .replace(NORMALIZE_REGEX, "")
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

    private fun parseDigits(s: String, start: Int, len: Int): Int {
        var v = 0
        for (i in start until start + len) {
            val d = s[i] - '0'
            if (d !in 0..9) return -1
            v = v * 10 + d
        }
        return v
    }

    private fun parseXmlTvDate(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val s = raw.trim()
        if (s.length < 14) return 0L
        return try {
            val year = parseDigits(s, 0, 4)
            val month = parseDigits(s, 4, 2)
            val day = parseDigits(s, 6, 2)
            val hour = parseDigits(s, 8, 2)
            val min = parseDigits(s, 10, 2)
            val sec = parseDigits(s, 12, 2)
            if (year < 0 || month !in 1..12 || day !in 1..31 || hour !in 0..23 || min !in 0..59 || sec !in 0..59) {
                return 0L
            }
            val tzIdx = s.indexOfFirst { it == '+' || it == '-' }
            if (tzIdx >= 14 && tzIdx + 5 <= s.length) {
                val sign = if (s[tzIdx] == '-') -1 else 1
                val offH = parseDigits(s, tzIdx + 1, 2)
                val offM = parseDigits(s, tzIdx + 3, 2)
                if (offH in 0..18 && offM in 0..59) {
                    val offset = ZoneOffset.ofHoursMinutes(sign * offH, sign * offM)
                    return OffsetDateTime.of(year, month, day, hour, min, sec, 0, offset)
                        .toInstant()
                        .toEpochMilli()
                }
            }
            LocalDateTime.of(year, month, day, hour, min, sec)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } catch (_: Exception) {
            0L
        }
    }
}
