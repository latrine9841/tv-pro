package com.tvhelper.app.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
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
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as NpRequest
import org.schabi.newpipe.extractor.downloader.Response as NpResponse
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.StreamInfo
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

    @OptIn(UnstableApi::class)
    fun createLiveDataSourceFactory(context: Context): DataSource.Factory {
        // Direct OkHttpDataSource with shared ConnectionPool + Referer headers (NO SimpleCache so live .m3u8 never loops!)
        return OkHttpDataSource.Factory(sharedClient)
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

    @Volatile
    private var newPipeInitialized = false

    private fun ensureNewPipeInit() {
        if (newPipeInitialized) return
        synchronized(this) {
            if (newPipeInitialized) return
            val downloader = object : Downloader() {
                override fun execute(request: NpRequest): NpResponse {
                    val reqBuilder = Request.Builder().url(request.url())
                    request.headers().forEach { (k, vals) ->
                        vals.forEach { v -> reqBuilder.addHeader(k, v) }
                    }
                    val method = request.httpMethod()
                    val bodyBytes = request.dataToSend()
                    when {
                        method.equals("POST", ignoreCase = true) -> {
                            reqBuilder.post((bodyBytes ?: ByteArray(0)).toRequestBody(null))
                        }
                        method.equals("HEAD", ignoreCase = true) -> reqBuilder.head()
                        else -> reqBuilder.get()
                    }
                    sharedClient.newCall(reqBuilder.build()).execute().use { resp ->
                        val respBody = resp.body?.string().orEmpty()
                        return NpResponse(
                            resp.code,
                            resp.message,
                            resp.headers.toMultimap(),
                            respBody,
                            resp.request.url.toString()
                        )
                    }
                }
            }
            NewPipe.init(downloader, Localization("tr", "TR"))
            newPipeInitialized = true
        }
    }

    private fun extractYouTubeHlsViaNewPipe(videoId: String): String? {
        return try {
            ensureNewPipeInit()
            val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
            info.hlsUrl?.takeIf { it.isNotBlank() }
                ?: info.dashMpdUrl?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun resolveYouTubeLive(url: String, forceRefresh: Boolean = false): ResolvedYouTube =
        withContext(Dispatchers.IO) {
            if (!forceRefresh) {
                getCachedYouTube(url)?.let { return@withContext it }
            }
            try {
                val directMatch = directVidRegex.find(url)
                if (directMatch != null && !url.contains("/@")) {
                    val vid = directMatch.groupValues[1]
                    val hls = extractYouTubeHlsViaNewPipe(vid)
                    val res = if (hls != null) ResolvedYouTube.DirectHls(hls) else ResolvedYouTube.EmbedVideo(vid)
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
                        val hls = extractYouTubeHlsViaNewPipe(canonVid)
                        val res = if (hls != null) ResolvedYouTube.DirectHls(hls) else ResolvedYouTube.EmbedVideo(canonVid)
                        youtubeCache[url] = CachedYouTubeEntry(res, System.currentTimeMillis() + CACHE_TTL_MS)
                        return@withContext res
                    }
                    ResolvedYouTube.Unavailable
                }
            } catch (_: Throwable) {
                ResolvedYouTube.Unavailable
            }
        }

    private fun prewarmSingleSource(src: com.tvhelper.app.model.StreamSource) {
        try {
            when (src.type) {
                StreamType.YOUTUBE_LIVE -> {
                    if (getCachedYouTube(src.url) == null) {
                        val directMatch = directVidRegex.find(src.url)
                        if (directMatch != null && !src.url.contains("/@")) {
                            val vid = directMatch.groupValues[1]
                            val hls = extractYouTubeHlsViaNewPipe(vid)
                            val res = if (hls != null) ResolvedYouTube.DirectHls(hls) else ResolvedYouTube.EmbedVideo(vid)
                            youtubeCache[src.url] = CachedYouTubeEntry(res, System.currentTimeMillis() + CACHE_TTL_MS)
                        }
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

    /**
     * Pre-warms DNS/TLS socket + HLS manifest for both active and backup sources.
     */
    suspend fun prewarmChannel(channel: Channel?, sourceIndex: Int = 0) = withContext(Dispatchers.IO) {
        val sources = channel?.sources ?: return@withContext
        val primary = sources.getOrNull(sourceIndex) ?: sources.firstOrNull() ?: return@withContext
        prewarmSingleSource(primary)
        val backup = sources.getOrNull(sourceIndex + 1)
        if (backup != null) {
            prewarmSingleSource(backup)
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
