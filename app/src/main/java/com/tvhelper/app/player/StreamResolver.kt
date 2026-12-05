package com.tvhelper.app.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.tvhelper.app.data.DefaultChannels
import com.tvhelper.app.data.M3uParser
import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.StreamType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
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
 * Shared OkHttp connection pool + automatic CDN Referer interceptor + 64MB Media3 SimpleCache
 * + 30-minute YouTube live videoId cache + adjacent/recent channel manifest pre-warmer.
 */
object StreamResolver {

    private val refererInterceptor = Interceptor { chain ->
        val orig = chain.request()
        val url = orig.url.toString().lowercase()
        val builder = orig.newBuilder()
        if (orig.header("User-Agent") == null) {
            builder.header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
            )
        }
        if (orig.header("Referer") == null) {
            val referer = when {
                url.contains("turknet.ercdn.net") && url.contains("/aspor") -> "https://www.aspor.com.tr/"
                url.contains("turknet.ercdn.net") && url.contains("/ahaber") -> "https://www.ahaber.com.tr/"
                url.contains("turknet.ercdn.net") && url.contains("/nowtv") -> "https://www.nowtv.com.tr/"
                url.contains("turknet.ercdn.net") -> "https://www.atv.com.tr/"
                url.contains("ciner.daioncdn.net") -> "https://www.showtv.com.tr/"
                url.contains("demiroren.daioncdn.net") -> "https://www.kanald.com.tr/"
                url.contains("dogus.daioncdn.net") && url.contains("/startv") -> "https://www.startv.com.tr/"
                url.contains("dogus.daioncdn.net") && url.contains("/ntv") -> "https://www.ntv.com.tr/"
                url.contains("dogus.daioncdn.net") && url.contains("/tlc") -> "https://www.tlctv.com.tr/"
                url.contains("dogus.daioncdn.net") && url.contains("/dmax") -> "https://www.dmax.com.tr/"
                url.contains("tv8.daioncdn.net") -> "https://www.tv8.com.tr/"
                url.contains("nowtv.daioncdn.net") -> "https://www.nowtv.com.tr/"
                url.contains("dygedge.radyotvonline.net") -> "https://www.kralmuzik.com.tr/"
                else -> null
            }
            if (referer != null) {
                builder.header("Referer", referer)
            }
        }
        chain.proceed(builder.build())
    }

    val sharedClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
        .addInterceptor(refererInterceptor)
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile
    private var mediaCache: SimpleCache? = null

    @OptIn(UnstableApi::class)
    fun getMediaCache(context: Context): SimpleCache {
        mediaCache?.let { return it }
        synchronized(this) {
            mediaCache?.let { return it }
            val cacheDir = File(context.applicationContext.cacheDir, "media_cache")
            val evictor = LeastRecentlyUsedCacheEvictor(64L * 1024L * 1024L)
            val dbProvider = StandaloneDatabaseProvider(context.applicationContext)
            return SimpleCache(cacheDir, evictor, dbProvider).also { mediaCache = it }
        }
    }

    @OptIn(UnstableApi::class)
    fun createCacheDataSourceFactory(context: Context): DataSource.Factory {
        val upstream = OkHttpDataSource.Factory(sharedClient)
        return CacheDataSource.Factory()
            .setCache(getMediaCache(context))
            .setUpstreamDataSourceFactory(upstream)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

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
     * Pre-warms DNS/TLS socket + HLS manifest for fast switching back and forth.
     */
    suspend fun prewarmChannel(channel: Channel?, sourceIndex: Int = 0) = withContext(Dispatchers.IO) {
        val src = channel?.sources?.getOrNull(sourceIndex)
            ?: channel?.sources?.firstOrNull()
            ?: return@withContext
        try {
            when (src.type) {
                StreamType.YOUTUBE_LIVE -> {
                    if (getCachedYouTube(src.url) == null) {
                        resolveYouTubeLive(src.url)
                    }
                }
                StreamType.HLS -> {
                    val req = Request.Builder().url(src.url).build()
                    sharedClient.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        val subPath = body.lineSequence()
                            .map { it.trim() }
                            .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                        if (subPath != null) {
                            val subUrl = if (subPath.startsWith("http")) subPath
                            else src.url.substringBeforeLast("/") + "/" + subPath.trimStart('/')
                            sharedClient.newCall(Request.Builder().url(subUrl).build()).execute().close()
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    suspend fun findFreshHlsFromOpenTr(channel: Channel): String? = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            if (cachedOpenTrChannels.isEmpty() || now - lastOpenTrFetchMs > TimeUnit.MINUTES.toMillis(30)) {
                val req = Request.Builder().url(DefaultChannels.OPEN_TR_M3U_URL).build()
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
