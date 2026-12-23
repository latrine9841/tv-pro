package com.tvhelper.app.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import java.io.ByteArrayInputStream
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.tvhelper.app.model.StreamSource
import com.tvhelper.app.model.StreamType
import kotlinx.coroutines.delay

enum class PlayerStatus {
    LOADING,
    PLAYING,
    ERROR
}

enum class AspectRatioMode(val label: String, val resizeMode: Int) {
    FIT("Sığdır", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    ZOOM("Doldur", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    FILL("Uzat", AspectRatioFrameLayout.RESIZE_MODE_FILL);

    fun next(): AspectRatioMode = entries[(ordinal + 1) % entries.size]
}

enum class PictureMode(val id: String, val label: String) {
    NORMAL("normal", "Normal"),
    SHARP_HD("sharp_hd", "Keskin HD"),
    VIVID("vivid", "Sinema Canlı");

    fun next(): PictureMode = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromId(id: String): PictureMode = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

@Composable
fun DualEnginePlayer(
    sources: List<StreamSource>,
    activeSourceIndex: Int,
    aspectRatioMode: AspectRatioMode,
    videoQualityMode: String,
    pictureMode: PictureMode,
    youtubeInteractiveMode: Boolean,
    rememberedYoutubeProfileIndex: Int,
    onAutoFailover: (nextIndex: Int) -> Unit,
    onAllSourcesFailed: (String) -> Unit,
    onStatusChanged: (PlayerStatus, String?) -> Unit,
    onVideoResolutionChanged: (String) -> Unit,
    onAvailableQualitiesChanged: (List<Int>) -> Unit,
    onYoutubeInteractiveNeeded: (Boolean) -> Unit,
    onYoutubeProfileSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val source = sources.getOrNull(activeSourceIndex)

    if (source == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color(0xFF060913)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Bu kanal için yayın kaynağı bulunamadı",
                color = androidx.compose.ui.graphics.Color(0xFFB0BEC5),
                fontSize = 18.sp
            )
        }
        return
    }

    val handleError: (String) -> Unit = { reason ->
        val nextIdx = activeSourceIndex + 1
        if (nextIdx < sources.size) {
            onStatusChanged(PlayerStatus.LOADING, "Yedek kaynağa geçiliyor...")
            onAutoFailover(nextIdx)
        } else {
            onAllSourcesFailed(reason)
        }
    }

    when (source.type) {
        StreamType.HLS -> HlsExoPlayerView(
            url = source.url,
            aspectRatioMode = aspectRatioMode,
            videoQualityMode = videoQualityMode,
            pictureMode = pictureMode,
            onPlaying = { onStatusChanged(PlayerStatus.PLAYING, null) },
            onBuffering = { onStatusChanged(PlayerStatus.LOADING, null) },
            onVideoResolutionChanged = onVideoResolutionChanged,
            onAvailableQualitiesChanged = onAvailableQualitiesChanged,
            onError = handleError,
            modifier = modifier
        )

        StreamType.YOUTUBE_LIVE -> SmartYouTubeLivePlayer(
            url = source.url,
            aspectRatioMode = aspectRatioMode,
            videoQualityMode = videoQualityMode,
            pictureMode = pictureMode,
            youtubeInteractiveMode = youtubeInteractiveMode,
            rememberedYoutubeProfileIndex = rememberedYoutubeProfileIndex,
            onPlaying = { onStatusChanged(PlayerStatus.PLAYING, null) },
            onBuffering = { onStatusChanged(PlayerStatus.LOADING, null) },
            onVideoResolutionChanged = onVideoResolutionChanged,
            onAvailableQualitiesChanged = onAvailableQualitiesChanged,
            onYoutubeInteractiveNeeded = onYoutubeInteractiveNeeded,
            onYoutubeProfileSelected = onYoutubeProfileSelected,
            onError = handleError,
            modifier = modifier
        )

        StreamType.WEB_PAGE -> SmartWebPagePlayer(
            url = source.url,
            aspectRatioMode = aspectRatioMode,
            videoQualityMode = videoQualityMode,
            pictureMode = pictureMode,
            onPlaying = { onStatusChanged(PlayerStatus.PLAYING, null) },
            onBuffering = { onStatusChanged(PlayerStatus.LOADING, null) },
            onVideoResolutionChanged = onVideoResolutionChanged,
            onAvailableQualitiesChanged = onAvailableQualitiesChanged,
            onError = handleError,
            modifier = modifier
        )
    }
}

@Composable
private fun SmartWebPagePlayer(
    url: String,
    aspectRatioMode: AspectRatioMode,
    videoQualityMode: String,
    pictureMode: PictureMode,
    onPlaying: () -> Unit,
    onBuffering: () -> Unit,
    onVideoResolutionChanged: (String) -> Unit,
    onAvailableQualitiesChanged: (List<Int>) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var resolvedHls by remember(url) { mutableStateOf(StreamResolver.getCachedWebHls(url)) }
    var useWebFallback by remember(url) { mutableStateOf(false) }
    val canResolve = remember(url) { StreamResolver.canResolveWebPageHls(url) }
    var isResolving by remember(url) { mutableStateOf(canResolve && resolvedHls == null) }

    LaunchedEffect(url) {
        if (canResolve && resolvedHls == null && !useWebFallback) {
            isResolving = true
            onBuffering()
            val hls = StreamResolver.resolveWebPageHls(url)
            if (hls != null) {
                resolvedHls = hls
            } else {
                useWebFallback = true
            }
            isResolving = false
        }
    }

    when {
        isResolving -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color(0xFF060913)),
                contentAlignment = Alignment.Center
            ) {
                LoadingIndicatorOverlay("Canlı yayın akışı alınıyor...")
            }
        }
        resolvedHls != null && !useWebFallback -> {
            HlsExoPlayerView(
                url = resolvedHls!!,
                aspectRatioMode = aspectRatioMode,
                videoQualityMode = videoQualityMode,
                pictureMode = pictureMode,
                onPlaying = onPlaying,
                onBuffering = onBuffering,
                onVideoResolutionChanged = onVideoResolutionChanged,
                onAvailableQualitiesChanged = onAvailableQualitiesChanged,
                onError = {
                    StreamResolver.invalidateWebHls(url)
                    useWebFallback = true
                },
                modifier = modifier
            )
        }
        else -> {
            OfficialWebChannelPlayer(
                url = url,
                onPlaying = onPlaying,
                onBuffering = onBuffering,
                onVideoResolutionChanged = onVideoResolutionChanged,
                onError = onError,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun SmartYouTubeLivePlayer(
    url: String,
    aspectRatioMode: AspectRatioMode,
    videoQualityMode: String,
    pictureMode: PictureMode,
    youtubeInteractiveMode: Boolean,
    rememberedYoutubeProfileIndex: Int,
    onPlaying: () -> Unit,
    onBuffering: () -> Unit,
    onVideoResolutionChanged: (String) -> Unit,
    onAvailableQualitiesChanged: (List<Int>) -> Unit,
    onYoutubeInteractiveNeeded: (Boolean) -> Unit,
    onYoutubeProfileSelected: (Int) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var resolved by remember(url) { mutableStateOf<ResolvedYouTube?>(StreamResolver.getCachedYouTube(url)) }

    LaunchedEffect(url) {
        onAvailableQualitiesChanged(emptyList())
        onYoutubeInteractiveNeeded(false)
        val cached = StreamResolver.getCachedYouTube(url)
        if (cached != null) {
            resolved = cached
            return@LaunchedEffect
        }
        resolved = null
        onBuffering()
        val result = StreamResolver.resolveYouTubeLive(url)
        if (result is ResolvedYouTube.Unavailable) {
            onError("YouTube canlı yayını şu an aktif değil")
        } else {
            resolved = result
        }
    }

    when (val r = resolved) {
        null -> LoadingIndicatorOverlay("Canlı akış çözülüyor...")
        is ResolvedYouTube.DirectHls -> HlsExoPlayerView(
            url = r.hlsUrl,
            aspectRatioMode = aspectRatioMode,
            videoQualityMode = videoQualityMode,
            pictureMode = pictureMode,
            onPlaying = onPlaying,
            onBuffering = onBuffering,
            onVideoResolutionChanged = onVideoResolutionChanged,
            onAvailableQualitiesChanged = onAvailableQualitiesChanged,
            onError = onError,
            modifier = modifier
        )
        is ResolvedYouTube.EmbedVideo -> OfficialYouTubeIframePlayer(
            videoId = r.videoId,
            youtubeInteractiveMode = youtubeInteractiveMode,
            rememberedProfileIndex = rememberedYoutubeProfileIndex,
            onPlaying = onPlaying,
            onBuffering = onBuffering,
            onVideoResolutionChanged = onVideoResolutionChanged,
            onYoutubeInteractiveNeeded = onYoutubeInteractiveNeeded,
            onYoutubeProfileSelected = onYoutubeProfileSelected,
            onError = onError,
            modifier = modifier
        )
        ResolvedYouTube.Unavailable -> {
            LaunchedEffect(url, r) {
                onError("Bu kanalda canlı yayın şu an aktif değil")
            }
        }
    }
}

private fun buildLiveMediaItem(url: String): MediaItem =
    MediaItem.fromUri(url)

@OptIn(UnstableApi::class)
@Composable
private fun HlsExoPlayerView(
    url: String,
    aspectRatioMode: AspectRatioMode,
    videoQualityMode: String,
    pictureMode: PictureMode,
    onPlaying: () -> Unit,
    onBuffering: () -> Unit,
    onVideoResolutionChanged: (String) -> Unit,
    onAvailableQualitiesChanged: (List<Int>) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isBuffering by remember(url) { mutableStateOf(true) }
    var hasPlayedOnce by remember(url) { mutableStateOf(false) }
    var hasAppliedEffects by remember { mutableStateOf(false) }
    var midStreamRetries by remember(url) { mutableStateOf(0) }

    val trackSelector = remember(context) {
        val adaptiveFactory = AdaptiveTrackSelection.Factory(
            /* minDurationForQualityIncreaseMs = */ 2_000,
            /* maxDurationForQualityDecreaseMs = */ 5_000,
            /* minDurationToRetainAfterDiscardMs = */ 4_000,
            /* bandwidthFraction = */ 0.8f
        )
        DefaultTrackSelector(context, adaptiveFactory)
    }

    val exoPlayer = remember(context, trackSelector) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(9_000, 30_000, 350, 2_000)
            .setBackBuffer(4_000, true)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val bandwidthMeter = DefaultBandwidthMeter.Builder(context)
            .setInitialBitrateEstimate(1_200_000L)
            .build()

        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .setAllowedVideoJoiningTimeMs(5_000L)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val liveDataSourceFactory = StreamResolver.createLiveDataSourceFactory(context)
        val hlsMediaSourceFactory = HlsMediaSource.Factory(liveDataSourceFactory)
            .setAllowChunklessPreparation(true)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(4))

        ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setBandwidthMeter(bandwidthMeter)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(hlsMediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .build()
            .apply {
                playWhenReady = true
            }
    }

    // Watchdog:
    // - Initial open: failover after 9s if stream never starts
    // - Mid-stream rebuffer: silently retry/re-prepare same HLS at 8s, failover only at ~16s
    LaunchedEffect(isBuffering, url) {
        if (isBuffering) {
            if (!hasPlayedOnce) {
                delay(9_000)
                onError("Yayın yanıt vermiyor")
            } else {
                delay(8_000)
                // Silent same-HLS reconnect attempt before giving up to backup
                exoPlayer.setMediaItem(buildLiveMediaItem(url))
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
                delay(8_000)
                onError("Yayın yanıt vermiyor")
            }
        }
    }

    // Apply quality preference dynamically
    LaunchedEffect(trackSelector, videoQualityMode) {
        val params = trackSelector.buildUponParameters()
        when (videoQualityMode) {
            "auto" -> {
                params.setMaxVideoSize(3840, 2160)
                    .setForceHighestSupportedBitrate(false)
            }
            "max" -> {
                params.setMaxVideoSize(3840, 2160)
                    .setForceHighestSupportedBitrate(true)
            }
            else -> {
                val targetHeight = videoQualityMode.toIntOrNull()
                if (targetHeight != null && targetHeight > 0) {
                    params.setMaxVideoSize(Int.MAX_VALUE, targetHeight)
                        .setForceHighestSupportedBitrate(true)
                } else {
                    params.setMaxVideoSize(3840, 2160)
                        .setForceHighestSupportedBitrate(false)
                }
            }
        }
        trackSelector.setParameters(params)
    }

    // Apply real-time GPU picture enhancement effects only when non-NORMAL
    // (never initialize VideoFrameProcessor in NORMAL mode to avoid MStar/TV A/V desync)
    LaunchedEffect(exoPlayer, pictureMode) {
        if (pictureMode == PictureMode.NORMAL && !hasAppliedEffects) return@LaunchedEffect
        val effects: List<Effect> = when (pictureMode) {
            PictureMode.NORMAL -> emptyList()
            PictureMode.SHARP_HD -> listOf(
                Contrast(0.14f),
                HslAdjustment.Builder().adjustSaturation(10f).build()
            )
            PictureMode.VIVID -> listOf(
                Contrast(0.22f),
                HslAdjustment.Builder().adjustSaturation(22f).build()
            )
        }
        try {
            exoPlayer.setVideoEffects(effects)
            hasAppliedEffects = pictureMode != PictureMode.NORMAL
        } catch (_: Exception) {
        }
    }

    DisposableEffect(exoPlayer, url) {
        onVideoResolutionChanged("")
        onAvailableQualitiesChanged(emptyList())
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        isBuffering = true
                        onBuffering()
                    }
                    Player.STATE_READY -> {
                        isBuffering = false
                        hasPlayedOnce = true
                        midStreamRetries = 0
                        onPlaying()
                    }
                    Player.STATE_ENDED -> {
                        onError("Yayın sonlandı")
                    }
                    else -> Unit
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val heights = mutableSetOf<Int>()
                for (group in tracks.groups) {
                    if (group.type == C.TRACK_TYPE_VIDEO) {
                        for (i in 0 until group.length) {
                            val h = group.getTrackFormat(i).height
                            if (h >= 360) heights.add(h)
                        }
                    }
                }
                if (heights.isNotEmpty()) {
                    onAvailableQualitiesChanged(heights.sortedDescending())
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0) {
                    val label = when {
                        videoSize.height >= 2160 -> "4K UHD"
                        videoSize.height >= 1440 -> "1440p QHD"
                        videoSize.height >= 1000 -> "1080p FHD"
                        videoSize.height >= 700 -> "720p HD"
                        else -> "${videoSize.height}p"
                    }
                    onVideoResolutionChanged(label)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val isBehindLiveWindow = error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
                if ((isBehindLiveWindow || hasPlayedOnce) && midStreamRetries < 2) {
                    midStreamRetries++
                    isBuffering = true
                    onBuffering()
                    exoPlayer.seekToDefaultPosition()
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                    return
                }
                isBuffering = false
                onError(error.message ?: "Yayın bağlantısı kurulamadı")
            }
        }
        exoPlayer.addListener(listener)
        exoPlayer.setMediaItem(buildLiveMediaItem(url))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true

        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    exoPlayer.playWhenReady = false
                    exoPlayer.pause()
                    exoPlayer.stop()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (exoPlayer.playbackState == Player.STATE_IDLE) {
                        exoPlayer.prepare()
                    }
                    exoPlayer.playWhenReady = true
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.playWhenReady = false
            exoPlayer.volume = 0f
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.release()
        }
    }

    Box(modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = aspectRatioMode.resizeMode
                    setBackgroundColor(Color.BLACK)
                    isFocusable = false
                    isFocusableInTouchMode = false
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
                if (view.resizeMode != aspectRatioMode.resizeMode) {
                    view.resizeMode = aspectRatioMode.resizeMode
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering) {
            LoadingIndicatorOverlay("Yayın yükleniyor...")
        }
    }
}

/**
 * Direct 1920x1080 YouTube TV player inside TV PRO:
 * - Zero IFrame 152 hop / zero black-screen delay
 * - Sets 1920x1080 logical scale on Android TV so YouTube serves 1080p FHD instead of 480p
 * - Uses the user's own locally-signed-in YouTube Premium session (zero ads)
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun OfficialYouTubeIframePlayer(
    videoId: String,
    youtubeInteractiveMode: Boolean,
    rememberedProfileIndex: Int,
    onPlaying: () -> Unit,
    onBuffering: () -> Unit,
    onVideoResolutionChanged: (String) -> Unit,
    onYoutubeInteractiveNeeded: (Boolean) -> Unit,
    onYoutubeProfileSelected: (Int) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isLoading by remember(videoId) { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val ytWatchUrl = remember(videoId) {
        "https://m.youtube.com/watch?v=$videoId"
    }

    LaunchedEffect(videoId) {
        isLoading = true
        onYoutubeInteractiveNeeded(false)
        onVideoResolutionChanged("YouTube HD")
        onBuffering()
        // Safety fallback only: onPageFinished / onEmbedReady clears isLoading immediately when ready
        delay(3_500)
        if (isLoading) {
            isLoading = false
            onPlaying()
        }
    }

    LaunchedEffect(youtubeInteractiveMode, webViewRef) {
        webViewRef?.let { wv ->
            wv.isFocusable = youtubeInteractiveMode
            wv.isFocusableInTouchMode = youtubeInteractiveMode
            if (youtubeInteractiveMode) {
                wv.requestFocus()
            } else {
                wv.clearFocus()
            }
        }
    }

    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    webViewRef?.onPause()
                    webViewRef?.pauseTimers()
                }
                Lifecycle.Event.ON_RESUME -> {
                    webViewRef?.resumeTimers()
                    webViewRef?.onResume()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onYoutubeInteractiveNeeded(false)
            try {
                customViewCallback?.onCustomViewHidden()
            } catch (_: Exception) {
            }
            customFullscreenView = null
            customViewCallback = null
            webViewRef?.apply {
                onPause()
                loadUrl("about:blank")
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Box(modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewRef = this
                    setBackgroundColor(Color.BLACK)
                    isFocusable = youtubeInteractiveMode
                    isFocusableInTouchMode = youtubeInteractiveMode
                    val density = ctx.resources.displayMetrics.density
                    if (density >= 1.5f) {
                        setInitialScale((100f / density).toInt().coerceIn(45, 100))
                    }
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        userAgentString =
                            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
                    }
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onEmbedReady() {
                                post {
                                    isLoading = false
                                    onPlaying()
                                }
                            }

                            @JavascriptInterface
                            fun onEmbedError() {
                                post { onError("YouTube oynatılamadı") }
                            }

                            @JavascriptInterface
                            fun tapAt(normX: Float, normY: Float) {
                                post {
                                    if (width <= 0 || height <= 0) return@post
                                    val px = (normX.coerceIn(0.01f, 0.99f)) * width
                                    val py = (normY.coerceIn(0.01f, 0.99f)) * height
                                    val now = SystemClock.uptimeMillis()
                                    dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, px, py, 0))
                                    dispatchTouchEvent(MotionEvent.obtain(now, now + 45, MotionEvent.ACTION_UP, px, py, 0))
                                }
                            }
                        },
                        "TvProYtBridge"
                    )
                    addJavascriptInterface(
                        object {
                            @android.webkit.JavascriptInterface
                            fun tapAt(nx: Float, ny: Float) {
                                post {
                                    val w = width.toFloat()
                                    val h = height.toFloat()
                                    if (w <= 0f || h <= 0f) return@post
                                    val tx = (nx * w).coerceIn(1f, w - 1f)
                                    val ty = (ny * h).coerceIn(1f, h - 1f)
                                    val now = android.os.SystemClock.uptimeMillis()
                                    val down = android.view.MotionEvent.obtain(now, now, android.view.MotionEvent.ACTION_DOWN, tx, ty, 0)
                                    val up = android.view.MotionEvent.obtain(now, now + 40, android.view.MotionEvent.ACTION_UP, tx, ty, 0)
                                    dispatchTouchEvent(down)
                                    dispatchTouchEvent(up)
                                    down.recycle()
                                    up.recycle()
                                }
                            }
                        },
                        "TvProWebBridge"
                    )
                    webChromeClient = object : WebChromeClient() {
                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            if (view == null) {
                                callback?.onCustomViewHidden()
                                return
                            }
                            customViewCallback?.onCustomViewHidden()
                            customFullscreenView = view
                            customViewCallback = callback
                        }

                        override fun onHideCustomView() {
                            customFullscreenView = null
                            customViewCallback?.onCustomViewHidden()
                            customViewCallback = null
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                            super.onPageFinished(view, finishedUrl)
                            isLoading = false
                            onPlaying()
                            view?.evaluateJavascript(
                                """
                                (function(){
                                  if (!document.getElementById('tvpro-fs-css')) {
                                    var st = document.createElement('style');
                                    st.id = 'tvpro-fs-css';
                                    st.innerHTML = [
                                      'html,body{background:#000!important;overflow:hidden!important;margin:0!important;padding:0!important;width:100vw!important;height:100vh!important;}',
                                      'ytm-mobile-topbar-renderer,ytm-item-section-renderer,ytm-single-column-watch-next-results-renderer,ytm-two-column-watch-next-results-renderer,.watch-below-the-player,#header-bar,.ytm-autonav-bar,ytm-slim-video-metadata-section-renderer,ytm-engagement-panel-section-list-renderer{display:none!important;opacity:0!important;}',
                                      '.player-container,#player-container-id,#player,ytm-player,.player-size,.html5-video-player{position:fixed!important;top:0!important;left:0!important;right:0!important;bottom:0!important;width:100vw!important;height:100vh!important;max-width:100vw!important;max-height:100vh!important;padding-bottom:0!important;margin:0!important;padding:0!important;background:#000!important;z-index:2147483640!important;}',
                                      '.html5-video-container,video.html5-main-video{position:fixed!important;top:0!important;left:0!important;width:100vw!important;height:100vh!important;object-fit:contain!important;background:#000!important;z-index:2147483647!important;}'
                                    ].join(' ');
                                    document.head.appendChild(st);
                                  }
                                  if (window._tvproWatchMon) clearInterval(window._tvproWatchMon);
                                  var tries = 0;
                                  var fsTapped = false;
                                  var unmuteTapped = false;
                                  function realTap(el) {
                                    if (!el || !window.TvProYtBridge) return false;
                                    var r = el.getBoundingClientRect();
                                    if (r.width <= 0 || r.height <= 0) return false;
                                    var nx = (r.left + r.width * 0.5) / Math.max(1, window.innerWidth);
                                    var ny = (r.top + r.height * 0.5) / Math.max(1, window.innerHeight);
                                    window.TvProYtBridge.tapAt(nx, ny);
                                    return true;
                                  }
                                  window._tvproWatchMon = setInterval(function(){
                                    tries++;
                                    try {
                                      var v = document.querySelector('video');
                                      if (v) {
                                        if (v.muted && !unmuteTapped) {
                                          var unmuteBtn = document.querySelector('.ytp-unmute, .ytm-unmute-button, button[aria-label*="Sesi"], button[aria-label*="Unmute"], button[aria-label*="Mute"], [class*="unmute"]');
                                          if (unmuteBtn && realTap(unmuteBtn)) {
                                            unmuteTapped = true;
                                          } else {
                                            v.muted = false;
                                          }
                                        }
                                        if (!v.muted && v.volume < 1) v.volume = 1.0;
                                        if (v.paused) {
                                          var playBtn = document.querySelector('.ytp-large-play-button, .ytp-play-button, button[aria-label*="Play"], button[aria-label*="Oynat"]');
                                          if (playBtn) realTap(playBtn);
                                          else v.play().catch(function(){});
                                        }
                                        if (!fsTapped && v.readyState >= 2) {
                                          var fsBtn = document.querySelector('.fullscreen-icon, .icon-button.fullscreen-icon, .ytp-fullscreen-button, button[aria-label*="Tam ekran"], button[aria-label*="Fullscreen"]');
                                          if (fsBtn && realTap(fsBtn)) {
                                            fsTapped = true;
                                          }
                                        }
                                        if (!v.paused && !v.muted && v.videoWidth > 0 && fsTapped && tries > 8) {
                                          if (window.TvProYtBridge) window.TvProYtBridge.onEmbedReady();
                                          clearInterval(window._tvproWatchMon);
                                        }
                                      }
                                      if (tries > 35) clearInterval(window._tvproWatchMon);
                                    } catch(_) {}
                                  }, 400);
                                })();
                                """.trimIndent(),
                                null
                            )
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                onError("Canlı yayın açılamadı")
                            }
                        }
                    }
                    tag = videoId
                    loadUrl(ytWatchUrl)
                }
            },
            update = { webView ->
                if (webView.tag != videoId) {
                    webView.tag = videoId
                    webView.loadUrl(ytWatchUrl)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (customFullscreenView != null) {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(Color.BLACK)
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { container ->
                    val fsView = customFullscreenView
                    if (fsView != null && container.getChildAt(0) !== fsView) {
                        container.removeAllViews()
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        container.addView(
                            fsView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    } else if (fsView == null && container.childCount > 0) {
                        container.removeAllViews()
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isLoading) {
            LoadingIndicatorOverlay("YouTube HD açılıyor...")
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun OfficialWebChannelPlayer(
    url: String,
    onPlaying: () -> Unit,
    onBuffering: () -> Unit,
    onVideoResolutionChanged: (String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isLoading by remember(url) { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(url) {
        isLoading = true
        onVideoResolutionChanged("Resmi Web HD")
        onBuffering()
        // Safety fallback only: onPageFinished clears isLoading immediately when ready
        delay(3_500)
        if (isLoading) {
            isLoading = false
            onPlaying()
        }
    }

    DisposableEffect(lifecycleOwner, webViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    webViewRef?.onPause()
                    webViewRef?.pauseTimers()
                }
                Lifecycle.Event.ON_RESUME -> {
                    webViewRef?.resumeTimers()
                    webViewRef?.onResume()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                customViewCallback?.onCustomViewHidden()
            } catch (_: Exception) {
            }
            customFullscreenView = null
            customViewCallback = null
            webViewRef?.apply {
                onPause()
                loadUrl("about:blank")
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Box(modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewRef = this
                    setBackgroundColor(Color.BLACK)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        userAgentString =
                            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
                    }
                    addJavascriptInterface(
                        object {
                            @android.webkit.JavascriptInterface
                            fun tapAt(nx: Float, ny: Float) {
                                post {
                                    val w = width.toFloat()
                                    val h = height.toFloat()
                                    if (w <= 0f || h <= 0f) return@post
                                    val tx = (nx * w).coerceIn(1f, w - 1f)
                                    val ty = (ny * h).coerceIn(1f, h - 1f)
                                    val now = android.os.SystemClock.uptimeMillis()
                                    val down = android.view.MotionEvent.obtain(now, now, android.view.MotionEvent.ACTION_DOWN, tx, ty, 0)
                                    val up = android.view.MotionEvent.obtain(now, now + 40, android.view.MotionEvent.ACTION_UP, tx, ty, 0)
                                    dispatchTouchEvent(down)
                                    dispatchTouchEvent(up)
                                    down.recycle()
                                    up.recycle()
                                }
                            }
                        },
                        "TvProWebBridge"
                    )
                    webChromeClient = object : WebChromeClient() {
                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            if (view == null) {
                                callback?.onCustomViewHidden()
                                return
                            }
                            customViewCallback?.onCustomViewHidden()
                            customFullscreenView = view
                            customViewCallback = callback
                        }

                        override fun onHideCustomView() {
                            customFullscreenView = null
                            customViewCallback?.onCustomViewHidden()
                            customViewCallback = null
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        private val blockedHosts = listOf(
                            "doubleclick.net", "googlesyndication.com", "googletagservices.com",
                            "imasdk.googleapis.com", "adservice.google.com", "pagead2.googlesyndication.com",
                            "ad01.tmgrup.com.tr", "adform.net", "spadsync.com", "consumor.io",
                            "medyanetads.com", "taboola.com", "qovani.com", "useinsider.com",
                            "criteo.net", "4dex.io", "netmera-web.com", "googletagmanager.com",
                            "google-analytics.com", "btloader.com", "cookielaw.org",
                            "fundingchoicesmessages.google.com", "bluekai.com", "bkrtx.com",
                            "facebook.net", "ampproject.org", "yandex", "gemius.pl"
                        )

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val fullUrl = request?.url?.toString()?.lowercase().orEmpty()
                            val host = request?.url?.host?.lowercase().orEmpty()
                            // Never block anti-adblock probe so player skips fallback check
                            if (fullUrl.contains("adblockdetect")) {
                                return super.shouldInterceptRequest(view, request)
                            }
                            // Return empty VAST XML for ad-tag endpoints so player starts content immediately
                            if (fullUrl.contains("gampad/ads") ||
                                fullUrl.contains("gampad/adx") ||
                                fullUrl.contains("vast") ||
                                fullUrl.contains("preroll")
                            ) {
                                return WebResourceResponse(
                                    "application/xml",
                                    "utf-8",
                                    ByteArrayInputStream("<VAST version=\"3.0\"></VAST>".toByteArray())
                                )
                            }
                            if (blockedHosts.any { host.contains(it) }) {
                                return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        private fun injectWebPlayerScript(view: WebView?) {
                            view?.evaluateJavascript(
                                """
                                (function(){
                                  if (!document.getElementById('tvpro-web-fs')) {
                                    var st = document.createElement('style');
                                    st.id = 'tvpro-web-fs';
                                    st.innerHTML = [
                                      'html,body{background:#000!important;overflow:hidden!important;margin:0!important;padding:0!important;width:100vw!important;height:100vh!important;}',
                                      'header,footer,nav,aside,.header,.tmd-siteHeader,.tmd-headerNavGroup,.adv,.adv-block,#onetrust-consent-sdk,.fc-consent-root,.live,.section-live-new,.section-cnnshorts,.category-header{display:none!important;}',
                                      'body.tvpro-isolated *:not(.tvpro-keep){visibility:hidden!important;}',
                                      '.tvpro-keep{visibility:visible!important;transform:none!important;}',
                                      '.tvpro-fs-target,video{position:fixed!important;top:0!important;left:0!important;right:0!important;bottom:0!important;width:100vw!important;height:100vh!important;max-width:100vw!important;max-height:100vh!important;margin:0!important;padding:0!important;z-index:2147483640!important;}',
                                      '.tvpro-fs-target{background:#000!important;}',
                                      'video{background:transparent!important;object-fit:contain!important;z-index:2147483647!important;}'
                                    ].join(' ');
                                    document.head.appendChild(st);
                                  }
                                  function isolateElement(el) {
                                    if (!el) return;
                                    document.body.classList.add('tvpro-isolated');
                                    el.classList.add('tvpro-keep', 'tvpro-fs-target');
                                    var p = el.parentElement;
                                    while (p && p !== document.body && p !== document.documentElement) {
                                      p.classList.add('tvpro-keep');
                                      p = p.parentElement;
                                    }
                                    el.querySelectorAll('*').forEach(function(c){ c.classList.add('tvpro-keep'); });
                                  }
                                  function findVideoDoc() {
                                    var v = document.querySelector('video');
                                    if (v) return { doc: document, v: v, frame: null };
                                    var frames = document.querySelectorAll('iframe');
                                    for (var i = 0; i < frames.length; i++) {
                                      try {
                                        var d = frames[i].contentDocument;
                                        if (d) {
                                          var fv = d.querySelector('video');
                                          if (fv) return { doc: d, v: fv, frame: frames[i] };
                                        }
                                      } catch(_) {}
                                    }
                                    return null;
                                  }
                                  function clickConsent(doc) {
                                    var btn = doc.querySelector('#onetrust-accept-btn-handler, button[aria-label*="Kabul"], .fc-cta-consent');
                                    if (btn) { btn.click(); return; }
                                    var btns = doc.querySelectorAll('button, a');
                                    for (var i = 0; i < btns.length; i++) {
                                      var t = (btns[i].innerText || '').trim().toLowerCase();
                                      if (t === 'kabul et' || t === 'tümünü kabul et' || t === 'anladım') {
                                        btns[i].click();
                                        break;
                                      }
                                    }
                                  }
                                  if (window._tvproWebMon) clearInterval(window._tvproWebMon);
                                  var tries = 0;
                                  var tapped = false;
                                  var triggeredDraw = false;
                                  window._tvproWebMon = setInterval(function(){
                                    tries++;
                                    try {
                                      document.querySelectorAll('[data-withoutads]').forEach(function(el){
                                        el.setAttribute('data-withoutads', 'True');
                                      });
                                      clickConsent(document);
                                      var skipBtn = document.querySelector('.vjs-skip-button, [class*="skip-ad"], [class*="skipAd"], button[aria-label*="Atla"]');
                                      if (skipBtn) skipBtn.click();
                                      var found = findVideoDoc();
                                      if (found) {
                                        var v = found.v;
                                        var doc = found.doc;
                                        isolateElement(found.frame || v);
                                        if (v.muted) v.muted = false;
                                        if (v.volume < 1) v.volume = 1.0;
                                        if (v.paused) {
                                          var playBtn = doc.querySelector('.vjs-big-play-button, .quark-play-btn, [class*="big-play"], [class*="play-btn"], [class*="playBtn"], button[aria-label*="Play"], button[aria-label*="Oynat"], button[aria-label*="Yayını başlat"], .player-container');
                                          if (playBtn) playBtn.click();
                                          v.play().catch(function(){});
                                          if (!tapped && tries >= 4 && window.TvProWebBridge) {
                                            tapped = true;
                                            var r = (found.frame || v).getBoundingClientRect();
                                            var nx = r.width > 10 ? (r.left + r.width * 0.5) / window.innerWidth : 0.5;
                                            var ny = r.height > 10 ? (r.top + r.height * 0.5) / window.innerHeight : 0.5;
                                            window.TvProWebBridge.tapAt(nx, ny);
                                          }
                                        }
                                        if (!v.paused && v.videoWidth > 0 && tries > 8) {
                                          clearInterval(window._tvproWebMon);
                                        }
                                      } else {
                                        if (!triggeredDraw && typeof window.drawIframePlayer === 'function') {
                                          triggeredDraw = true;
                                          try { window.drawIframePlayer(false); } catch(_) {}
                                        }
                                        var pc = document.querySelector('[data-player-trigger="true"], [aria-label*="Yayını başlat"], [class*="PlayButton"], .vjs-big-play-button, .player-container, [data-video-widget]');
                                        if (pc && tries % 2 === 0) {
                                          pc.click();
                                        }
                                      }
                                      if (tries > 45) clearInterval(window._tvproWebMon);
                                    } catch(_) {}
                                  }, 400);
                                })();
                                """.trimIndent(),
                                null
                            )
                        }

                        override fun onPageCommitVisible(view: WebView?, visibleUrl: String?) {
                            super.onPageCommitVisible(view, visibleUrl)
                            injectWebPlayerScript(view)
                        }

                        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                            super.onPageFinished(view, finishedUrl)
                            isLoading = false
                            onPlaying()
                            injectWebPlayerScript(view)
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                onError("Web yayını açılamadı")
                            }
                        }
                    }
                    tag = url
                    loadUrl(url)
                }
            },
            update = { webView ->
                if (webView.tag != url) {
                    webView.tag = url
                    webView.loadUrl(url)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (customFullscreenView != null) {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        setBackgroundColor(Color.BLACK)
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { container ->
                    val fsView = customFullscreenView
                    if (fsView != null && container.getChildAt(0) !== fsView) {
                        container.removeAllViews()
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        container.addView(
                            fsView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    } else if (fsView == null && container.childCount > 0) {
                        container.removeAllViews()
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isLoading) {
            LoadingIndicatorOverlay("Resmi Web TV açılıyor...")
        }
    }
}

@Volatile
private var webViewWarmedUp = false

/**
 * Lightweight Chromium WebView provider & CookieManager warm-up so the first
 * YouTube / Web TV channel opens without cold-init stall, without keeping an
 * extra WebView in RAM.
 */
fun warmUpWebViewEngine(context: Context) {
    if (webViewWarmedUp) return
    webViewWarmedUp = true
    try {
        WebSettings.getDefaultUserAgent(context.applicationContext)
        CookieManager.getInstance().setAcceptCookie(true)
    } catch (_: Throwable) {
    }
}

@Composable
private fun LoadingIndicatorOverlay(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color(0x99060913)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = androidx.compose.ui.graphics.Color(0xFF00E5FF),
                strokeWidth = 3.dp,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = message,
                color = androidx.compose.ui.graphics.Color(0xFFE2E8F0),
                fontSize = 15.sp
            )
        }
    }
}
