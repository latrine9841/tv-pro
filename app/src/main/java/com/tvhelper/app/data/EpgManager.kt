package com.tvhelper.app.data

import android.util.Xml
import com.tvhelper.app.model.ChannelEpgInfo
import com.tvhelper.app.model.EpgProgram
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

class EpgManager {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var programsByChannel: Map<String, List<EpgProgram>> = emptyMap()

    @Volatile
    var lastUpdatedMs: Long = 0L
        private set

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
                    programsByChannel = parsed
                    lastUpdatedMs = System.currentTimeMillis()
                    true
                } else {
                    false
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    fun getInfoFor(epgId: String, channelName: String): ChannelEpgInfo {
        val now = System.currentTimeMillis()
        val key = epgId.lowercase().trim()
        val list = programsByChannel[key]
            ?: programsByChannel[channelName.lowercase().replace(" ", "").trim()]
            ?: return ChannelEpgInfo()

        val current = list.firstOrNull { it.startTimeMs <= now && it.endTimeMs > now }
        val next = list.firstOrNull { it.startTimeMs >= now }
        return ChannelEpgInfo(current = current, next = next)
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
