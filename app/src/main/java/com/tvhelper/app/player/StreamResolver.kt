package com.tvhelper.app.player

import com.tvhelper.app.data.DefaultChannels
import com.tvhelper.app.data.M3uParser
import com.tvhelper.app.model.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

sealed class ResolvedYouTube {
    data class DirectHls(val hlsUrl: String) : ResolvedYouTube()
    data class WatchPage(val url: String) : ResolvedYouTube()
    data object Unavailable : ResolvedYouTube()
}

/**
 * Resolves official YouTube Live URLs into direct native HLS manifests for ExoPlayer
 * (so YouTube backups play smoothly without WebView embed blocks) and supports
 * auto-healing broken channel streams from the open legal Turkey M3U list.
 */
object StreamResolver {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val hlsRegex = Regex(""""hlsManifestUrl":"(https:[^"]+\.m3u8[^"]*)"""")
    private val videoIdRegex = Regex(""""videoId":"([a-zA-Z0-9_-]{11})"""")

    @Volatile
    private var cachedOpenTrChannels: List<Channel> = emptyList()

    @Volatile
    private var lastOpenTrFetchMs: Long = 0L

    suspend fun resolveYouTubeLive(url: String): ResolvedYouTube = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
                )
                .header("Accept-Language", "tr-TR,tr;q=0.9,en;q=0.8")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext ResolvedYouTube.Unavailable
                val html = resp.body?.string().orEmpty()

                val hlsMatch = hlsRegex.find(html)
                if (hlsMatch != null) {
                    val hlsUrl = hlsMatch.groupValues[1]
                        .replace("\\u0026", "&")
                        .replace("\\/", "/")
                    return@withContext ResolvedYouTube.DirectHls(hlsUrl)
                }

                val isLive = html.contains("\"isLive\":true") || html.contains("\"isLiveContent\":true")
                val vidMatch = videoIdRegex.find(html)
                if (isLive && vidMatch != null) {
                    val vid = vidMatch.groupValues[1]
                    return@withContext ResolvedYouTube.WatchPage("https://m.youtube.com/watch?v=$vid")
                }
                ResolvedYouTube.Unavailable
            }
        } catch (_: Exception) {
            ResolvedYouTube.Unavailable
        }
    }

    /**
     * Auto-heal: looks up a fresh legal HLS .m3u8 URL from iptv-org Turkey list
     * when a channel's primary URL temporarily breaks.
     */
    suspend fun findFreshHlsFromOpenTr(channel: Channel): String? = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            if (cachedOpenTrChannels.isEmpty() || now - lastOpenTrFetchMs > TimeUnit.MINUTES.toMillis(30)) {
                val req = Request.Builder()
                    .url(DefaultChannels.OPEN_TR_M3U_URL)
                    .header("User-Agent", "TVPRO/2.1")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        cachedOpenTrChannels = M3uParser.parse(body)
                        lastOpenTrFetchMs = now
                    }
                }
            }
            val epgPrefix = channel.epgId.substringBefore("@").lowercase().trim()
            val normName = normalize(channel.name)
            val existingUrls = channel.sources.map { it.url }.toSet()

            val match = cachedOpenTrChannels.firstOrNull { candidate ->
                val candUrl = candidate.sources.firstOrNull()?.url.orEmpty()
                if (candUrl.isBlank() || candUrl in existingUrls) return@firstOrNull false
                val candEpg = candidate.epgId.substringBefore("@").lowercase().trim()
                val candName = normalize(candidate.name.substringBefore("("))
                (epgPrefix.isNotEmpty() && candEpg == epgPrefix) || candName == normName
            }
            match?.sources?.firstOrNull()?.url
        } catch (_: Exception) {
            null
        }
    }

    private fun normalize(s: String): String {
        return s.lowercase()
            .replace("ı", "i")
            .replace("ğ", "g")
            .replace("ü", "u")
            .replace("ş", "s")
            .replace("ö", "o")
            .replace("ç", "c")
            .replace(Regex("[^a-z0-9]"), "")
    }
}
