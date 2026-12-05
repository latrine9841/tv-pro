package com.tvhelper.app.player

import com.tvhelper.app.data.DefaultChannels
import com.tvhelper.app.data.M3uParser
import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.StreamType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed class ResolvedYouTube {
    data class DirectHls(val hlsUrl: String) : ResolvedYouTube()
    data class EmbedVideo(val videoId: String) : ResolvedYouTube()
    data object Unavailable : ResolvedYouTube()
}

private data class CachedYouTubeEntry(
    val result: ResolvedYouTube,
    val expiresAtMs: Long
)

/**
 * Shared HTTP connection pool + 30-minute YouTube live videoId cache + lightweight
 * adjacent-channel pre-warming (DNS/TLS & videoId only — zero video RAM).
 */
object StreamResolver {

    val sharedClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val hlsRegex = Regex(""""hlsManifestUrl":"(https:[^"]+\.m3u8[^"]*)"""")
    private val canonicalVidRegex = Regex("""<link rel="canonical" href="https://www\.youtube\.com/watch\?v=([a-zA-Z0-9_-]{11})">""")
    private val directVidRegex = Regex("""(?:v=|youtu\.be/|embed/)([a-zA-Z0-9_-]{11})""")

    private val youtubeCache = ConcurrentHashMap<String, CachedYouTubeEntry>()
    private val CACHE_TTL_MS = TimeUnit.MINUTES.toMillis(30)

    @Volatile
    private var cachedOpenTrChannels: List<Channel> = emptyList()

    @Volatile
    private var lastOpenTrFetchMs: Long = 0L

    fun getCachedYouTube(url: String): ResolvedYouTube? {
        val entry = youtubeCache[url] ?: return null
        return if (System.currentTimeMillis() < entry.expiresAtMs) entry.result else null
    }

    suspend fun resolveYouTubeLive(url: String, forceRefresh: Boolean = false): ResolvedYouTube =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) {
                getCachedYouTube(url)?.let { return@withContext it }
            }
            try {
                val directMatch = directVidRegex.find(url)
                if (directMatch != null && !url.contains("/@")) {
                    val res = ResolvedYouTube.EmbedVideo(directMatch.groupValues[1])
                    youtubeCache[url] = CachedYouTubeEntry(res, System.currentTimeMillis() + CACHE_TTL_MS)
                    return@withContext res
                }

                val req = Request.Builder()
                    .url(url)
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
                    )
                    .header("Accept-Language", "tr-TR,tr;q=0.9,en;q=0.8")
                    .header("Cookie", "CONSENT=PENDING+999; SOCS=CAESEwgDEgk2ODE3MTY5NjQaAmVuIAEaBgiA_LyaBg")
                    .build()

                sharedClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext ResolvedYouTube.Unavailable
                    val html = resp.body?.string().orEmpty()

                    val hlsMatch = hlsRegex.find(html)
                    if (hlsMatch != null) {
                        val hlsUrl = hlsMatch.groupValues[1]
                            .replace("\\u0026", "&")
                            .replace("\\/", "/")
                        val res = ResolvedYouTube.DirectHls(hlsUrl)
                        youtubeCache[url] = CachedYouTubeEntry(res, System.currentTimeMillis() + CACHE_TTL_MS)
                        return@withContext res
                    }

                    val canonVid = canonicalVidRegex.find(html)?.groupValues?.get(1)
                    if (canonVid != null) {
                        val res = ResolvedYouTube.EmbedVideo(canonVid)
                        youtubeCache[url] = CachedYouTubeEntry(res, System.currentTimeMillis() + CACHE_TTL_MS)
                        return@withContext res
                    }
                    ResolvedYouTube.Unavailable
                }
            } catch (_: Exception) {
                ResolvedYouTube.Unavailable
            }
        }

    /**
     * Lightweight pre-warmer for adjacent channels: resolves YouTube videoId into cache
     * OR warms DNS + TLS connection pool for HLS manifests (~2 KB, zero video RAM).
     */
    suspend fun prewarmChannel(channel: Channel?) = withContext(Dispatchers.IO) {
        val src = channel?.sources?.firstOrNull() ?: return@withContext
        try {
            when (src.type) {
                StreamType.YOUTUBE_LIVE -> {
                    if (getCachedYouTube(src.url) == null) {
                        resolveYouTubeLive(src.url)
                    }
                }
                StreamType.HLS -> {
                    val req = Request.Builder()
                        .url(src.url)
                        .head()
                        .header("User-Agent", "Mozilla/5.0")
                        .build()
                    sharedClient.newCall(req).execute().close()
                }
            }
        } catch (_: Exception) {
        }
    }

    suspend fun findFreshHlsFromOpenTr(channel: Channel): String? = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            if (cachedOpenTrChannels.isEmpty() || now - lastOpenTrFetchMs > TimeUnit.MINUTES.toMillis(30)) {
                val req = Request.Builder()
                    .url(DefaultChannels.OPEN_TR_M3U_URL)
                    .header("User-Agent", "TVPRO/2.5")
                    .build()
                sharedClient.newCall(req).execute().use { resp ->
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
