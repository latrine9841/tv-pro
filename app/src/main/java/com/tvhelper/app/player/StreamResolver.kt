package com.tvhelper.app.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.tvhelper.app.data.DefaultChannels
import com.tvhelper.app.data.M3uParser
import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.StreamType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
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
                (url.contains("trkvz.daioncdn.net") || url.contains("trkvz-live.ercdn.net")) && url.contains("/aspor") -> "https://www.aspor.com.tr/"
                (url.contains("trkvz.daioncdn.net") || url.contains("trkvz-live.ercdn.net")) && url.contains("/ahaber") -> "https://www.ahaber.com.tr/"
                url.contains("trkvz.daioncdn.net") || url.contains("trkvz-live.ercdn.net") -> "https://www.atv.com.tr/"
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
                url.contains("nowtv.daioncdn.net") || url.contains("nowtv-live-ad.ercdn.net") -> "https://www.nowtv.com.tr/"
                url.contains("dygedge.radyotvonline.net") -> "https://www.kralmuzik.com.tr/"
                url.contains("duhnet.tv") -> "https://www.kanald.com.tr/"
                else -> null
            }
            if (referer != null) {
                builder.header("Referer", referer)
                if (url.contains("duhnet.tv") && orig.header("Origin") == null) {
                    builder.header("Origin", referer.trimEnd('/'))
                }
            }
        }
        chain.proceed(builder.build())
    }

    private data class CachedDnsEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long
    )

    private val dnsCache = ConcurrentHashMap<String, CachedDnsEntry>()
    private val DNS_TTL_MS = TimeUnit.MINUTES.toMillis(5)

    private val cachedDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val now = System.currentTimeMillis()
            val cached = dnsCache[hostname]
            if (cached != null && now < cached.expiresAtMs && cached.addresses.isNotEmpty()) {
                return cached.addresses
            }
            val resolved = Dns.SYSTEM.lookup(hostname)
            if (resolved.isNotEmpty()) {
                dnsCache[hostname] = CachedDnsEntry(resolved, now + DNS_TTL_MS)
            }
            return resolved
        }
    }

    val sharedClient: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 12
        })
        .dns(cachedDns)
        .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
        .addInterceptor(refererInterceptor)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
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

    private val nowTvHlsRegex = Regex("""https://nowtv-live-ad\.ercdn\.net/nowtv/playlist\.m3u8\?[^"'\s<>]+""")
    private val webHlsCache = ConcurrentHashMap<String, Pair<String, Long>>()
    private val WEB_HLS_TTL_MS = TimeUnit.MINUTES.toMillis(15)

    fun getCachedWebHls(url: String): String? {
        val entry = webHlsCache[url] ?: return null
        return if (System.currentTimeMillis() < entry.second) entry.first else null
    }

    fun invalidateWebHls(url: String) {
        webHlsCache.remove(url)
    }

    fun canResolveWebPageHls(url: String): Boolean =
        url.contains("nowtv.com.tr/canli-yayin") ||
            url.contains("atv.com.tr/canli-yayin") ||
            url.contains("aspor.com.tr/video/canli-yayin") ||
            url.contains("ahaber.com.tr/video/canli-yayin") ||
            url.contains("ahaber.com.tr/canli-yayin")

    private fun resolveTurkuvazToken(videoUrl: String, referer: String): String? {
        val rand = (1..999_999).random()
        val encoded = java.net.URLEncoder.encode(videoUrl, "UTF-8")
        val apiUrl = "https://securevideotoken.tmgrup.com.tr/webtv/secure?$rand&url=$encoded"
        val req = Request.Builder()
            .url(apiUrl)
            .header("Referer", referer)
            .header("Origin", referer.trimEnd('/'))
            .header("X-isApp", "false")
            .header("X-Rand", System.currentTimeMillis().toString())
            .build()
        return sharedClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            val obj = org.json.JSONObject(body)
            if (obj.optBoolean("Success")) obj.optString("Url").takeIf { it.startsWith("http") } else null
        }
    }

    private fun fetchWebPageHlsUncached(url: String): String? = when {
        url.contains("nowtv.com.tr/canli-yayin") -> {
            val req = Request.Builder().url(url).build()
            sharedClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null
                else nowTvHlsRegex.find(resp.body?.string().orEmpty())?.value
            }
        }
        url.contains("atv.com.tr/canli-yayin") ->
            resolveTurkuvazToken("https://trkvz-live.ercdn.net/atvhd/atvhd.m3u8", "https://www.atv.com.tr/")
        url.contains("aspor.com.tr/video/canli-yayin") ->
            resolveTurkuvazToken("https://trkvz-live.ercdn.net/asporhd/asporhd.m3u8", "https://www.aspor.com.tr/")
        url.contains("ahaber.com.tr/") ->
            resolveTurkuvazToken("https://trkvz-live.ercdn.net/ahaberhd/ahaberhd.m3u8", "https://www.ahaber.com.tr/")
        else -> null
    }

    suspend fun resolveWebPageHls(url: String, forceRefresh: Boolean = false): String? =
        withContext(Dispatchers.IO) {
            if (!canResolveWebPageHls(url)) return@withContext null
            if (!forceRefresh) {
                getCachedWebHls(url)?.let { return@withContext it }
            }
            try {
                val resolved = fetchWebPageHlsUncached(url) ?: return@withContext null
                webHlsCache[url] = resolved to (System.currentTimeMillis() + WEB_HLS_TTL_MS)
                resolved
            } catch (_: Throwable) {
                null
            }
        }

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
                            val res = ResolvedYouTube.EmbedVideo(directMatch.groupValues[1])
                            youtubeCache[src.url] = CachedYouTubeEntry(res, System.currentTimeMillis() + CACHE_TTL_MS)
                        }
                    }
                }
                StreamType.HLS -> {
                    // Warm DNS/TLS sockets only — never cache .m3u8 responses to avoid live loop bugs
                    val req = Request.Builder().url(src.url).build()
                    sharedClient.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        val subPath = body.lineSequence()
                            .map { it.trim() }
                            .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                        if (subPath != null) {
                            val subUrl = if (subPath.startsWith("http")) subPath
                            else src.url.substringBeforeLast("/") + "/" + subPath.trimStart('/')
                            sharedClient.newCall(Request.Builder().url(subUrl).build()).execute().use { subResp ->
                                val subBody = subResp.body?.string().orEmpty()
                                val segPath = subBody.lineSequence()
                                    .map { it.trim() }
                                    .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                                if (segPath != null) {
                                    val segUrl = if (segPath.startsWith("http")) segPath
                                    else subUrl.substringBeforeLast("/") + "/" + segPath.trimStart('/')
                                    sharedClient.newCall(Request.Builder().url(segUrl).head().build()).execute().close()
                                }
                            }
                        }
                    }
                }
                StreamType.WEB_PAGE -> {
                    if (canResolveWebPageHls(src.url) && getCachedWebHls(src.url) == null) {
                        fetchWebPageHlsUncached(src.url)?.let { resolved ->
                            webHlsCache[src.url] = resolved to (System.currentTimeMillis() + WEB_HLS_TTL_MS)
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    fun isUnmeteredNetwork(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return true
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        } catch (_: Exception) {
            true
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

    /**
     * Pre-warms multiple adjacent/recent channels concurrently on Dispatchers.IO.
     */
    suspend fun prewarmChannelsParallel(
        channels: List<Channel>,
        preferredSources: Map<String, Int>
    ) = withContext(Dispatchers.IO) {
        if (channels.isEmpty()) return@withContext
        coroutineScope {
            channels.map { ch ->
                async {
                    val srcIdx = preferredSources[ch.id] ?: 0
                    prewarmChannel(ch, srcIdx)
                }
            }.awaitAll()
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
