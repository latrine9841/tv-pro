package com.tvhelper.app.player

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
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

@Composable
fun DualEnginePlayer(
    sources: List<StreamSource>,
    activeSourceIndex: Int,
    aspectRatioMode: AspectRatioMode,
    onAutoFailover: (nextIndex: Int) -> Unit,
    onAllSourcesFailed: (String) -> Unit,
    onStatusChanged: (PlayerStatus, String?) -> Unit,
    onVideoResolutionChanged: (String) -> Unit,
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
            onPlaying = { onStatusChanged(PlayerStatus.PLAYING, null) },
            onBuffering = { onStatusChanged(PlayerStatus.LOADING, null) },
            onVideoResolutionChanged = onVideoResolutionChanged,
            onError = handleError,
            modifier = modifier
        )

        StreamType.YOUTUBE_LIVE -> SmartYouTubeLivePlayer(
            url = source.url,
            aspectRatioMode = aspectRatioMode,
            onPlaying = { onStatusChanged(PlayerStatus.PLAYING, null) },
            onBuffering = { onStatusChanged(PlayerStatus.LOADING, null) },
            onVideoResolutionChanged = onVideoResolutionChanged,
            onError = handleError,
            modifier = modifier
        )
    }
}

/**
 * Resolves official YouTube Live URLs into direct native HLS manifests for ExoPlayer
 * so YouTube backup sources play smoothly in 1080p without "Video kullanılamıyor" errors.
 */
@Composable
private fun SmartYouTubeLivePlayer(
    url: String,
    aspectRatioMode: AspectRatioMode,
    onPlaying: () -> Unit,
    onBuffering: () -> Unit,
    onVideoResolutionChanged: (String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var resolved by remember(url) { mutableStateOf<ResolvedYouTube?>(null) }

    LaunchedEffect(url) {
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
            onPlaying = onPlaying,
            onBuffering = onBuffering,
            onVideoResolutionChanged = onVideoResolutionChanged,
            onError = onError,
            modifier = modifier
        )
        is ResolvedYouTube.WatchPage,
        ResolvedYouTube.Unavailable -> {
            LaunchedEffect(url, r) {
                onError("Bu kanalda reklamsız canlı HLS akışı şu an aktif değil")
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun HlsExoPlayerView(
    url: String,
    aspectRatioMode: AspectRatioMode,
    onPlaying: () -> Unit,
    onBuffering: () -> Unit,
    onVideoResolutionChanged: (String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isBuffering by remember(url) { mutableStateOf(true) }

    val exoPlayer = remember(context) {
        // Fast-Zap Live TV tuning: start playback in ~600ms, then smoothly ramp up to 1080p/1440p/4K
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setMaxVideoSize(3840, 2160)
            )
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 6_000,
                /* maxBufferMs = */ 20_000,
                /* bufferForPlaybackMs = */ 600,
                /* bufferForPlaybackAfterRebufferMs = */ 1_200
            )
            .build()

        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(6_000)
            .setReadTimeoutMs(8_000)

        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                playWhenReady = true
            }
    }

    DisposableEffect(exoPlayer, url) {
        onVideoResolutionChanged("")
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        isBuffering = true
                        onBuffering()
                    }
                    Player.STATE_READY -> {
                        isBuffering = false
                        onPlaying()
                    }
                    Player.STATE_ENDED -> {
                        onError("Yayın sonlandı")
                    }
                    else -> Unit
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
                isBuffering = false
                onError(error.message ?: "Yayın bağlantısı kurulamadı")
            }
        }
        exoPlayer.addListener(listener)
        exoPlayer.setMediaItem(MediaItem.fromUri(url))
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun YouTubeLiveWebView(
    url: String,
    onPlaying: () -> Unit,
    onBuffering: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var isLoading by remember(url) { mutableStateOf(true) }

    LaunchedEffect(url) {
        isLoading = true
        onBuffering()
        delay(3000)
        isLoading = false
        onPlaying()
    }

    Box(modifier = modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(Color.BLACK)
                    isFocusable = false
                    isFocusableInTouchMode = false
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        userAgentString =
                            "Mozilla/5.0 (Linux; Android 13; TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                            super.onPageFinished(view, finishedUrl)
                            view?.evaluateJavascript(
                                """
                                (function() {
                                  var css = 'html,body{margin:0!important;padding:0!important;overflow:hidden!important;background:#000!important;} ' +
                                    'header,.mobile-topbar-header,ytm-mobile-topbar-renderer,.related-chips-slot-wrapper{display:none!important;} ' +
                                    '#movie_player,.html5-video-player,video{position:fixed!important;top:0!important;left:0!important;width:100vw!important;height:100vh!important;z-index:99999!important;object-fit:contain!important;}';
                                  var style = document.createElement('style');
                                  style.innerHTML = css;
                                  document.head.appendChild(style);
                                  setTimeout(function(){
                                    var v = document.querySelector('video');
                                    if (v) { v.muted = false; v.play().catch(function(){}); }
                                  }, 800);
                                })();
                                """.trimIndent(),
                                null
                            )
                            isLoading = false
                            onPlaying()
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                onError("YouTube canlı yayını açılamadı")
                            }
                        }
                    }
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

        if (isLoading) {
            LoadingIndicatorOverlay("YouTube Canlı açılıyor...")
        }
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
