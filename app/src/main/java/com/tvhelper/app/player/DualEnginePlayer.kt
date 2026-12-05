package com.tvhelper.app.player

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.KeyEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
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

    val trackSelector = remember(context) { DefaultTrackSelector(context) }

    val exoPlayer = remember(context, trackSelector) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(4_000, 16_000, 300, 700)
            .build()

        val liveDataSourceFactory = StreamResolver.createLiveDataSourceFactory(context)

        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(liveDataSourceFactory))
            .build()
            .apply {
                playWhenReady = true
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

    // Apply real-time GPU picture enhancement effects (emptyList = zero-overhead native SurfaceView)
    LaunchedEffect(exoPlayer, pictureMode) {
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
    var autoPickAttempts by remember(videoId) { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val ytTvUrl = remember(videoId) { "https://www.youtube.com/tv#/watch?v=$videoId" }

    LaunchedEffect(videoId) {
        isLoading = true
        autoPickAttempts = 0
        onVideoResolutionChanged("YouTube HD")
        onBuffering()
        delay(2000)
        isLoading = false
        onPlaying()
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
                            "Mozilla/5.0 (SMART-TV; LINUX; Tizen 6.5) AppleWebKit/537.36 (KHTML, like Gecko) 85.0.4183.93/6.5 TV Safari/537.36"
                    }
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onInteractiveState(needed: Boolean) {
                                post {
                                    if (needed && rememberedProfileIndex >= 0 && autoPickAttempts < 3) {
                                        // Automatically pick the user's remembered profile via real KeyEvents + DOM click
                                        autoPickAttempts++
                                        isFocusable = true
                                        requestFocus()
                                        postDelayed({
                                            repeat(rememberedProfileIndex.coerceAtMost(6)) {
                                                dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT))
                                                dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT))
                                            }
                                            dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER))
                                            dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER))
                                            evaluateJavascript(
                                                """
                                                (function(){
                                                  var c = window._tvproProfileCards ? window._tvproProfileCards() : [];
                                                  if (c.length > 0) {
                                                    var t = c[Math.min($rememberedProfileIndex, c.length - 1)];
                                                    if (t) { t.focus(); t.click(); }
                                                  }
                                                })();
                                                """.trimIndent(),
                                                null
                                            )
                                            isFocusable = false
                                            clearFocus()
                                        }, 250L)
                                    } else {
                                        onYoutubeInteractiveNeeded(needed)
                                    }
                                }
                            }

                            @JavascriptInterface
                            fun onProfileChosen(idx: Int) {
                                post { onYoutubeProfileSelected(idx) }
                            }
                        },
                        "TvProYtBridge"
                    )
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                            super.onPageFinished(view, finishedUrl)
                            isLoading = false
                            onPlaying()
                            // Monitor profile picker AND track which profile index the user picks once
                            view?.evaluateJavascript(
                                """
                                (function(){
                                  window._tvproProfileCards = function() {
                                    var sels = [
                                      'ytlr-who-is-watching ytlr-account-item-renderer',
                                      'ytlr-who-is-watching ytlr-tile-renderer',
                                      'ytlr-select-account-renderer ytlr-account-item-renderer',
                                      'ytlr-who-is-watching [role="button"]',
                                      'ytlr-account-item-renderer'
                                    ];
                                    for (var i = 0; i < sels.length; i++) {
                                      var els = document.querySelectorAll(sels[i]);
                                      if (els && els.length > 0) return Array.from(els);
                                    }
                                    return [];
                                  };
                                  window._tvproSelectedOffset = 0;
                                  if (!window._tvproKeyBound) {
                                    window._tvproKeyBound = true;
                                    document.addEventListener('keydown', function(ev) {
                                      try {
                                        var cards = window._tvproProfileCards();
                                        if (!window._tvproPickerVisible && cards.length === 0) return;
                                        if (ev.keyCode === 39 || ev.key === 'ArrowRight') window._tvproSelectedOffset++;
                                        else if ((ev.keyCode === 37 || ev.key === 'ArrowLeft') && window._tvproSelectedOffset > 0) window._tvproSelectedOffset--;
                                        else if (ev.keyCode === 13 || ev.key === 'Enter') {
                                          var idx = window._tvproSelectedOffset;
                                          for (var i = 0; i < cards.length; i++) {
                                            if (cards[i] === document.activeElement || cards[i].contains(document.activeElement)) {
                                              idx = i;
                                              break;
                                            }
                                          }
                                          if (window.TvProYtBridge) window.TvProYtBridge.onProfileChosen(idx);
                                        }
                                      } catch(_) {}
                                    }, true);
                                    document.addEventListener('click', function(ev) {
                                      try {
                                        if (!window._tvproPickerVisible) return;
                                        var cards = window._tvproProfileCards();
                                        var idx = window._tvproSelectedOffset;
                                        for (var i = 0; i < cards.length; i++) {
                                          if (cards[i] === ev.target || cards[i].contains(ev.target)) {
                                            idx = i;
                                            break;
                                          }
                                        }
                                        if (window.TvProYtBridge) window.TvProYtBridge.onProfileChosen(idx);
                                      } catch(_) {}
                                    }, true);
                                  }
                                  if (window._tvproMon) clearInterval(window._tvproMon);
                                  var lastState = null;
                                  window._tvproMon = setInterval(function(){
                                    try {
                                      var v = document.querySelector('video');
                                      var playing = v && v.readyState >= 2 && !v.paused && v.videoWidth > 0;
                                      var h = (location.hash || '').toLowerCase();
                                      var cards = window._tvproProfileCards();
                                      var hasPicker = cards.length > 0 ||
                                        h.indexOf('who_is_watching') !== -1 ||
                                        h.indexOf('select_account') !== -1 ||
                                        !!document.querySelector('ytlr-who-is-watching, ytlr-select-account-renderer, [idomkey="who_is_watching"]') ||
                                        (document.body && /Kim izliyor|Who.?s watching|Hesap se|Profil se/i.test(document.body.innerText || ''));
                                      window._tvproPickerVisible = !!hasPicker && !playing;
                                      var need = window._tvproPickerVisible;
                                      if (need !== lastState && window.TvProYtBridge) {
                                        lastState = need;
                                        window.TvProYtBridge.onInteractiveState(need);
                                      }
                                    } catch(_) {}
                                  }, 500);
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
                    loadUrl(ytTvUrl)
                }
            },
            update = { webView ->
                if (webView.tag != videoId) {
                    webView.tag = videoId
                    webView.loadUrl(ytTvUrl)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isLoading) {
            LoadingIndicatorOverlay("YouTube TV 1080p açılıyor...")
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
