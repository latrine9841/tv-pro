package com.tvhelper.app.data

import android.content.Context
import com.tvhelper.app.model.AppSettings
import com.tvhelper.app.model.BackupPayload
import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.StreamType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

class ChannelRepository(private val context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val channelsFile: File get() = File(context.filesDir, "channels.json")
    private val settingsFile: File get() = File(context.filesDir, "settings.json")

    fun loadChannels(): List<Channel> {
        if (!channelsFile.exists()) {
            saveChannels(DefaultChannels.list)
            return DefaultChannels.list
        }
        return try {
            val text = channelsFile.readText()
            val list = json.decodeFromString<List<Channel>>(text)
            if (list.isEmpty()) return DefaultChannels.list

            // Auto-migrate broken logos AND outdated v1/v2 stream URLs to verified streams
            var migrated = false
            val filteredList = list.filter { it.id != "beyaztv" }
            if (filteredList.size != list.size) {
                migrated = true
            }
            val updated = filteredList.map { ch ->
                val fresh = DefaultChannels.byId[ch.id]
                if (fresh != null) {
                    var nextCh = ch
                    if (ch.logoUrl.isBlank() ||
                        ch.logoUrl.contains("wikimedia.org") ||
                        ch.logoUrl.endsWith("/show-tv-tr.png") ||
                        ch.logoUrl.endsWith("/trt-1-tr.png") ||
                        ch.logoUrl.endsWith("/24-tv-tr.png") ||
                        ch.logoUrl.endsWith("/tlc-tr.png") ||
                        ch.logoUrl.endsWith("/dmax-tr.png") ||
                        ch.logoUrl.endsWith("/tv-8-5-tr.png") ||
                        ch.logoUrl.endsWith("/sozcu-tv-tr.png") ||
                        ch.logoUrl.endsWith("/power-turk-tr.png")
                    ) {
                        nextCh = nextCh.copy(logoUrl = fresh.logoUrl)
                        migrated = true
                    }
                    val firstUrl = ch.sources.firstOrNull()?.url.orEmpty()
                    val needsStreamUpgrade =
                        (ch.id == "cnnturk" && ch.sources.none { it.type == StreamType.WEB_PAGE }) ||
                            (ch.id == "ahaber" && (firstUrl.contains("turknet.ercdn.net") || ch.sources.none { it.type == StreamType.WEB_PAGE } || ch.sources.any { it.url.contains("@ahaber/live") })) ||
                            (ch.id == "startv" && (firstUrl.contains("sid=8l4w3lst4co5") || ch.sources.any { it.url.contains("@startv/live") })) ||
                            (ch.id == "kanald" && ch.sources.any { it.url.contains("@kanald/live") || it.url.contains("kanald.com.tr/canli-yayin") }) ||
                            (ch.id == "aspor" && ch.sources.none { it.type == StreamType.WEB_PAGE }) ||
                            (ch.id == "nowtv" && (firstUrl.contains("nowtv.daioncdn.net") || firstUrl.contains("uycyyuuzyh.turknet.ercdn.net") || ch.sources.none { it.type == StreamType.WEB_PAGE } || ch.sources.any { it.url.contains("@nowtvturkiye/live") })) ||
                            (ch.id == "atv" && (firstUrl.contains("turknet.ercdn.net") || ch.sources.any { it.url.endsWith("/atv_1080p.m3u8") || it.url.contains("@atv/live") || it.url.contains("@atvturkiye/live") })) ||
                            (ch.id == "trtspor" && ch.sources.any { it.url.contains("corestream.siteyaptim.live") }) ||
                            firstUrl.contains("youtube.com") && ch.id != "haberglobal" && ch.id != "bloomberght" && ch.id != "tv100" && ch.id != "ulketv" ||
                            firstUrl.contains("ciner-live.daioncdn.net") ||
                            firstUrl.contains("turkmedya-live.ercdn.net") ||
                            firstUrl == "https://rmtftbjlne.turknet.ercdn.net/bpeytmnqyp/showtv/showtv_1080p.m3u8" ||
                            firstUrl == "https://uycyyuuzyh.turknet.ercdn.net/nphindgytw/nowtv/nowtv_720p.m3u8" ||
                            firstUrl == "https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/atv/atv_1080p.m3u8" ||
                            firstUrl == "https://tv.ensonhaber.com/haberglobal/haberglobal.m3u8" ||
                            firstUrl == "https://kanal7.blutv.com/blutv_kanal7_live/live.m3u8" ||
                            firstUrl == "https://demiroren-live.daioncdn.net/kanald/kanald.m3u8" ||
                            firstUrl == "https://dogus-live.daioncdn.net/startv/startv.m3u8" ||
                            firstUrl == "https://dogus-live.daioncdn.net/ntv/ntv.m3u8" ||
                            firstUrl == "https://tv8-live.daioncdn.net/tv8/tv8.m3u8" ||
                            firstUrl == "https://kanal7-live.daioncdn.net/kanal7/kanal7.m3u8"
                    if (needsStreamUpgrade) {
                        nextCh = nextCh.copy(sources = fresh.sources)
                        migrated = true
                    }
                    nextCh
                } else {
                    ch
                }
            }
            // Add newly added channels if not present yet
            val existingIds = updated.map { it.id }.toSet()
            val newChannels = listOf(
                "tlc", "dmax", "tv85", "tv360",
                "tv24", "bloomberght", "tv100", "ulketv",
                "cnbce", "tgrthaber", "trtmuzik", "kralpop", "powerturk"
            )
                .filter { it !in existingIds }
                .mapNotNull { DefaultChannels.byId[it] }
            // Also fix Kral Pop broken daioncdn URL
            val updatedKral = updated.map { ch ->
                if (ch.id == "kralpop" && ch.sources.firstOrNull()?.url?.contains("daioncdn.net") == true) {
                    migrated = true
                    ch.copy(sources = DefaultChannels.byId["kralpop"]!!.sources)
                } else ch
            }
            val finalChannels = if (newChannels.isNotEmpty()) {
                migrated = true
                updatedKral + newChannels
            } else {
                updatedKral
            }
            if (migrated) saveChannels(finalChannels)
            finalChannels
        } catch (_: Exception) {
            DefaultChannels.list
        }
    }

    fun saveChannels(channels: List<Channel>) {
        val renumbered = channels.mapIndexed { idx, ch ->
            ch.copy(number = idx + 1)
        }
        channelsFile.writeText(json.encodeToString(renumbered))
    }

    fun loadSettings(): AppSettings {
        if (!settingsFile.exists()) {
            val def = AppSettings()
            saveSettings(def)
            return def
        }
        val loaded = try {
            json.decodeFromString<AppSettings>(settingsFile.readText())
        } catch (_: Exception) {
            AppSettings()
        }
        // Clear stale auto-failover YouTube selections once (v2.5.2) so CNN Turk, ATV, Show TV, A Spor use fixed fast HLS
        if (loaded.streamMigrationVersion < 2) {
            val cleanedPrefs = loaded.preferredSourceByChannel.filterKeys {
                it !in setOf("cnnturk", "atv", "showtv", "nowtv", "aspor", "kralpop")
            }
            val migrated = loaded.copy(
                preferredSourceByChannel = cleanedPrefs,
                streamMigrationVersion = 2
            )
            saveSettings(migrated)
            return migrated
        }
        return loaded
    }

    fun saveSettings(settings: AppSettings) {
        settingsFile.writeText(json.encodeToString(settings))
    }

    fun recordWatchedChannel(channelId: String): AppSettings {
        val current = loadSettings()
        val updatedRecents = (listOf(channelId) + current.recentChannelIds.filterNot { it == channelId })
            .take(5)
        val next = current.copy(
            lastChannelId = channelId,
            recentChannelIds = updatedRecents
        )
        saveSettings(next)
        return next
    }

    fun resetToDefaults(): Pair<List<Channel>, AppSettings> {
        val channels = DefaultChannels.list
        val settings = AppSettings()
        saveChannels(channels)
        saveSettings(settings)
        return channels to settings
    }

    fun exportBackupJson(): String {
        val payload = BackupPayload(
            channels = loadChannels(),
            settings = loadSettings()
        )
        return json.encodeToString(payload)
    }

    fun importBackupJson(rawJson: String): Boolean {
        return try {
            val payload = json.decodeFromString<BackupPayload>(rawJson)
            if (payload.channels.isNotEmpty()) {
                saveChannels(payload.channels)
            }
            saveSettings(payload.settings)
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun importM3uFromUrl(url: String, replaceExisting: Boolean = false): Int =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "TVHelper/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext 0
                val body = resp.body?.string().orEmpty()
                importM3uContent(body, replaceExisting)
            }
        }

    fun importM3uContent(content: String, replaceExisting: Boolean = false): Int {
        val existing = if (replaceExisting) emptyList() else loadChannels()
        val parsed = M3uParser.parse(content, startNumber = existing.size + 1)
        if (parsed.isEmpty()) return 0
        val existingUrls = existing.flatMap { it.sources }.map { it.url }.toSet()
        val uniqueNew = parsed.filter { ch ->
            ch.sources.none { it.url in existingUrls }
        }
        saveChannels(existing + uniqueNew)
        return uniqueNew.size
    }
}
