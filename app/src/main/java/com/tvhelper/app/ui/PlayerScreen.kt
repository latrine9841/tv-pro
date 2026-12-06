package com.tvhelper.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import com.tvhelper.app.BuildConfig
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Close
import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.ChannelEpgInfo
import com.tvhelper.app.player.DualEnginePlayer
import com.tvhelper.app.player.PictureMode
import com.tvhelper.app.player.PlayerStatus
import com.tvhelper.app.ui.theme.TvColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PlayerScreen(
    state: TvUiState,
    epgInfo: ChannelEpgInfo,
    onAutoFailover: (Int) -> Unit,
    onAllSourcesFailed: (String) -> Unit,
    onStatusChanged: (PlayerStatus, String?) -> Unit,
    onVideoResolutionChanged: (String) -> Unit,
    onAvailableQualitiesChanged: (List<Int>) -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onSelectCategory: (String) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onCycleSource: () -> Unit,
    onCycleVideoQuality: () -> Unit,
    onCyclePictureMode: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onYoutubeInteractiveNeeded: (Boolean) -> Unit = {},
    onYoutubeProfileSelected: (Int) -> Unit = {},
    onToggleYoutubeInteractive: () -> Unit = {},
    onPrevChannel: () -> Unit = {},
    onNextChannel: () -> Unit = {},
    onOpenChannelDrawer: () -> Unit = {},
    onOpenQuickControls: () -> Unit = {},
    onTapScreen: () -> Unit = {},
    onDismissQuickControls: () -> Unit = {},
    onOpenEpgGuide: () -> Unit = {},
    onOpenDashboard: () -> Unit
) {
    val channel = state.currentChannel

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Fullscreen Max-Quality Dual-Engine Video Player
        if (channel != null) {
            DualEnginePlayer(
                sources = channel.sources,
                activeSourceIndex = state.activeSourceIndex,
                aspectRatioMode = state.aspectRatioMode,
                videoQualityMode = state.settings.videoQualityMode,
                pictureMode = PictureMode.fromId(state.settings.pictureMode),
                youtubeInteractiveMode = state.youtubeInteractiveMode,
                rememberedYoutubeProfileIndex = state.settings.youtubeProfileIndex,
                onAutoFailover = onAutoFailover,
                onAllSourcesFailed = onAllSourcesFailed,
                onStatusChanged = onStatusChanged,
                onVideoResolutionChanged = onVideoResolutionChanged,
                onAvailableQualitiesChanged = onAvailableQualitiesChanged,
                onYoutubeInteractiveNeeded = onYoutubeInteractiveNeeded,
                onYoutubeProfileSelected = onYoutubeProfileSelected,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 1a. Mobile Touch Overlay above AndroidView (PlayerView/WebView) so tapping anywhere toggles controls
        if (BuildConfig.IS_MOBILE && !state.youtubeInteractiveMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTapScreen
                    )
            )
        }

        // 1b. YouTube Profile / Interaction Banner
        if (state.youtubeInteractiveMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(TvColors.Glass)
                    .border(1.5.dp, TvColors.AccentCyan, RoundedCornerShape(999.dp))
                    .padding(horizontal = 22.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "YouTube Kumanda Modu — OK ve Yön tuşlarıyla profili seçin (Çıkmak için GERİ basın)",
                    color = TvColors.AccentCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 2. Number-pad zap HUD (Top-Right)
        if (state.numberBuffer.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(32.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(TvColors.Glass)
                    .border(2.dp, TvColors.AccentCyan, RoundedCornerShape(16.dp))
                    .padding(horizontal = 28.dp, vertical = 14.dp)
            ) {
                Text(
                    text = state.numberBuffer,
                    color = TvColors.AccentCyan,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // 3. Error Overlay (when all sources + auto-heal fail)
        if (state.playerStatus == PlayerStatus.ERROR && !state.showChannelDrawer) {
            val ctx = LocalContext.current
            val ytSource = channel?.sources?.firstOrNull { it.url.contains("youtube.com") }
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(20.dp))
                    .background(TvColors.Glass)
                    .border(1.dp, TvColors.LiveRed.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                    .padding(28.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${channel?.name ?: "Kanal"} şu an açılamadı",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = state.playerMessage ?: "Yayın kaynağı geçici olarak yanıt vermiyor",
                        color = TvColors.TextSecondary,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FocusablePillButton("Kaynak Değiştir", Icons.Default.Refresh, onClick = onCycleSource)
                        if (ytSource != null) {
                            FocusablePillButton("YouTube'da Aç", Icons.Default.PlayArrow, onClick = {
                                try {
                                    ctx.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(ytSource.url))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                } catch (_: Exception) {
                                }
                            })
                        }
                        FocusablePillButton("Ana Ekran", Icons.Default.Home, onClick = onOpenDashboard)
                    }
                }
            }
        }

        // 4. Bottom Glass TV+ Info & EPG Bar (with live resolution badge!)
        AnimatedVisibility(
            visible = state.showInfoBar && !state.showChannelDrawer && channel != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            if (channel != null) {
                BottomChannelInfoBar(
                    channel = channel,
                    activeSourceIndex = state.activeSourceIndex,
                    videoQualityLabel = state.videoQualityLabel,
                    epgInfo = epgInfo
                )
            }
        }

        // 4b. Mobile Touch Top Controls Bar (only shown on Mobile when info bar is visible)
        if (BuildConfig.IS_MOBILE && state.showInfoBar && !state.showChannelDrawer && !state.showQuickControls) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color(0xC8050812))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FocusablePillButton("Kanallar", Icons.Default.List, onClick = onOpenChannelDrawer)
                FocusablePillButton("Yayın Akışı", Icons.AutoMirrored.Filled.EventNote, onClick = onOpenEpgGuide)
                FocusablePillButton("Önceki", Icons.Default.SkipPrevious, onClick = onPrevChannel)
                FocusablePillButton("Sonraki", Icons.Default.SkipNext, onClick = onNextChannel)
                FocusablePillButton("Ayarlar", Icons.Default.Tune, onClick = onOpenQuickControls)
                FocusablePillButton("Ana Ekran", Icons.Default.Home, onClick = onOpenDashboard)
            }
        }

        // 5. Left Slide-in Channel Guide Drawer (auto-scrolls & focuses current channel!)
        AnimatedVisibility(
            visible = state.showChannelDrawer,
            enter = slideInHorizontally { -it } + fadeIn(),
            exit = slideOutHorizontally { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            ChannelGuideDrawer(
                state = state,
                onSelectChannel = onSelectChannel,
                onSelectCategory = onSelectCategory,
                onToggleFavorite = onToggleFavorite,
                onCycleSource = onCycleSource,
                onCycleAspectRatio = onCycleAspectRatio,
                onOpenDashboard = onOpenDashboard
            )
        }
        // 6. Instant Quick Controls Dialog (opened with RIGHT button from ANY channel!)
        if (state.showQuickControls && channel != null) {
            val qualityText = when (val m = state.settings.videoQualityMode) {
                "auto" -> "Otomatik"
                "max" -> "En Yüksek (1080p–4K)"
                else -> "${m}p"
            }
            val picModeText = PictureMode.fromId(state.settings.pictureMode).label
            QuickControlsDialog(
                channel = channel,
                activeSourceIndex = state.activeSourceIndex,
                qualityLabel = qualityText,
                pictureModeLabel = picModeText,
                aspectRatioLabel = state.aspectRatioMode.label,
                onCycleSource = onCycleSource,
                onCycleVideoQuality = onCycleVideoQuality,
                onCyclePictureMode = onCyclePictureMode,
                onCycleAspectRatio = onCycleAspectRatio,
                onToggleYoutubeInteractive = onToggleYoutubeInteractive,
                onToggleFavorite = { onToggleFavorite(channel) },
                onOpenEpgGuide = {
                    onDismissQuickControls()
                    onOpenEpgGuide()
                },
                onOpenDashboard = {
                    onDismissQuickControls()
                    onOpenDashboard()
                },
                onDismiss = onDismissQuickControls
            )
        }
    }
}

@Composable
private fun QuickControlsDialog(
    channel: Channel,
    activeSourceIndex: Int,
    qualityLabel: String,
    pictureModeLabel: String,
    aspectRatioLabel: String,
    onCycleSource: () -> Unit,
    onCycleVideoQuality: () -> Unit,
    onCyclePictureMode: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onToggleYoutubeInteractive: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenEpgGuide: () -> Unit,
    onOpenDashboard: () -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try {
            firstFocus.requestFocus()
        } catch (_: Exception) {
        }
    }
    val sourceCount = channel.sources.size.coerceAtLeast(1)
    val currentSourceLabel = channel.sources.getOrNull(activeSourceIndex)?.label ?: "Ana Yayın"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99040710))
                .onPreviewKeyEvent { ev ->
                    if (ev.type == KeyEventType.KeyDown &&
                        (ev.key == Key.Back || ev.key == Key.Escape || ev.key == Key.DirectionLeft)
                    ) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                }
                .let { mod ->
                    if (BuildConfig.IS_MOBILE) {
                        mod.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss
                        )
                    } else {
                        mod
                    }
                },
            contentAlignment = if (BuildConfig.IS_MOBILE) Alignment.Center else Alignment.CenterEnd
        ) {
            val cardModifier = if (BuildConfig.IS_MOBILE) {
                Modifier
                    .fillMaxWidth(0.90f)
                    .widthIn(max = 360.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(TvColors.Surface)
                    .border(1.5.dp, TvColors.AccentCyan.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            } else {
                Modifier
                    .padding(end = 44.dp)
                    .width(340.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(TvColors.Surface)
                    .border(1.5.dp, TvColors.AccentCyan.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                    .padding(22.dp)
            }
            Column(
                modifier = cardModifier,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${channel.number}. ${channel.name}",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (BuildConfig.IS_MOBILE) {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Kapat",
                                tint = Color.White
                            )
                        }
                    }
                }
                Text(
                    text = "Aktif Kaynak: $currentSourceLabel (${activeSourceIndex + 1}/$sourceCount)",
                    color = TvColors.AccentCyan,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(4.dp))
                FocusablePillButton(
                    text = "Kaynak Değiştir (${activeSourceIndex + 1}/$sourceCount)",
                    icon = Icons.Default.SwapHoriz,
                    onClick = onCycleSource,
                    modifier = Modifier.fillMaxWidth().focusRequester(firstFocus)
                )
                FocusablePillButton(
                    text = "Kalite: $qualityLabel",
                    icon = Icons.Default.HighQuality,
                    onClick = onCycleVideoQuality,
                    modifier = Modifier.fillMaxWidth()
                )
                FocusablePillButton(
                    text = "Görüntü Modu: $pictureModeLabel",
                    icon = Icons.Default.Tune,
                    onClick = onCyclePictureMode,
                    modifier = Modifier.fillMaxWidth()
                )
                FocusablePillButton(
                    text = "Ekran Oranı: $aspectRatioLabel",
                    icon = Icons.Default.AspectRatio,
                    onClick = onCycleAspectRatio,
                    modifier = Modifier.fillMaxWidth()
                )
                FocusablePillButton(
                    text = if (channel.isFavorite) "Favorilerden Çıkar" else "Favorilere Ekle",
                    icon = Icons.Filled.Star,
                    onClick = onToggleFavorite,
                    modifier = Modifier.fillMaxWidth()
                )
                val ctx = LocalContext.current
                val ytSource = channel.sources.firstOrNull { it.url.contains("youtube.com") }
                if (ytSource != null) {
                    FocusablePillButton(
                        text = "YouTube Kumanda Modu (Profil Seç)",
                        icon = Icons.Default.TouchApp,
                        onClick = onToggleYoutubeInteractive,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FocusablePillButton(
                        text = "YouTube Uygulamasında Aç",
                        icon = Icons.Default.PlayArrow,
                        onClick = {
                            onDismiss()
                            try {
                                ctx.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(ytSource.url))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (_: Exception) {
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                FocusablePillButton(
                    text = "Yayın Akışı Rehberi",
                    icon = Icons.AutoMirrored.Filled.EventNote,
                    onClick = onOpenEpgGuide,
                    modifier = Modifier.fillMaxWidth()
                )
                FocusablePillButton(
                    text = "Ana Ekran (Launcher)",
                    icon = Icons.Default.Home,
                    onClick = onOpenDashboard,
                    modifier = Modifier.fillMaxWidth()
                )
                FocusablePillButton(
                    text = "Kapat",
                    icon = Icons.Default.Close,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun BottomChannelInfoBar(
    channel: Channel,
    activeSourceIndex: Int,
    videoQualityLabel: String,
    epgInfo: ChannelEpgInfo
) {
    val activeSource = channel.sources.getOrNull(activeSourceIndex)
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    if (BuildConfig.IS_MOBILE) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xEB050812))
                    )
                )
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(TvColors.Glass)
                    .border(1.dp, TvColors.BorderSubtle, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChannelLogoBadge(channel = channel, sizeDp = 38)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = channel.name,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(TvColors.LiveRed)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White))
                            Spacer(Modifier.width(4.dp))
                            Text("CANLI", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        if (videoQualityLabel.isNotBlank()) {
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(TvColors.AccentCyan.copy(alpha = 0.2f))
                                    .border(1.dp, TvColors.AccentCyan.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = videoQualityLabel,
                                    color = TvColors.AccentCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                    if (epgInfo.current != null) {
                        val now = System.currentTimeMillis()
                        val startStr = timeFmt.format(Date(epgInfo.current.startTimeMs))
                        val endStr = timeFmt.format(Date(epgInfo.current.endTimeMs))
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$startStr - $endStr  ${epgInfo.current.title}",
                            color = TvColors.TextPrimary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { epgInfo.current.progressAt(now) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = TvColors.AccentCyan,
                            trackColor = Color.White.copy(alpha = 0.15f)
                        )
                    }
                }
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0xEB050812))
                )
            )
            .padding(horizontal = 40.dp, vertical = 28.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(TvColors.Glass)
                .border(1.dp, TvColors.BorderSubtle, RoundedCornerShape(20.dp))
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Channel Number Badge
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(TvColors.AccentCyan.copy(alpha = 0.16f))
                    .border(1.dp, TvColors.AccentCyan.copy(alpha = 0.6f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = channel.number.toString(),
                    color = TvColors.AccentCyan,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Spacer(Modifier.width(16.dp))

            ChannelLogoBadge(channel = channel, sizeDp = 54)
            Spacer(Modifier.width(16.dp))

            // Channel Name + Resolution + EPG
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = channel.name,
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(10.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(TvColors.LiveRed)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White))
                        Spacer(Modifier.width(5.dp))
                        Text("CANLI", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    if (videoQualityLabel.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(TvColors.AccentCyan.copy(alpha = 0.2f))
                                .border(1.dp, TvColors.AccentCyan.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = videoQualityLabel,
                                color = TvColors.AccentCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${channel.category}  •  ${activeSource?.label ?: ""}",
                        color = TvColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }

                Spacer(Modifier.height(6.dp))

                if (epgInfo.current != null) {
                    val now = System.currentTimeMillis()
                    val startStr = timeFmt.format(Date(epgInfo.current.startTimeMs))
                    val endStr = timeFmt.format(Date(epgInfo.current.endTimeMs))
                    Text(
                        text = "$startStr - $endStr   ${epgInfo.current.title}",
                        color = TvColors.TextPrimary,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { epgInfo.current.progressAt(now) },
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = TvColors.AccentCyan,
                        trackColor = Color.White.copy(alpha = 0.15f)
                    )
                    if (epgInfo.next != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Sonraki: ${timeFmt.format(Date(epgInfo.next.startTimeMs))} ${epgInfo.next.title}",
                            color = TvColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = "▲▼ Kanal   •   OK Rehber   •   SAĞ Kaynak/Oran   •   GERİ Ana Ekran",
                        color = TvColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelGuideDrawer(
    state: TvUiState,
    onSelectChannel: (Channel) -> Unit,
    onSelectCategory: (String) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onCycleSource: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onPrevChannel: () -> Unit = {},
    onNextChannel: () -> Unit = {},
    onOpenChannelDrawer: () -> Unit = {},
    onOpenQuickControls: () -> Unit = {},
    onTapScreen: () -> Unit = {},
    onDismissQuickControls: () -> Unit = {},
    onOpenEpgGuide: () -> Unit = {},
    onOpenDashboard: () -> Unit
) {
    val activeItemFocus = remember { FocusRequester() }
    val filtered = remember(state.visibleChannels, state.selectedCategory) {
        when (state.selectedCategory) {
            "Tümü" -> state.visibleChannels
            "Favoriler" -> state.favoriteChannels
            else -> state.visibleChannels.filter { it.category == state.selectedCategory }
        }
    }

    val currentIdx = remember(filtered, state.currentChannel?.id) {
        filtered.indexOfFirst { it.id == state.currentChannel?.id }
    }

    // Center the currently playing channel in the visible viewport immediately!
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (currentIdx >= 0) (currentIdx - 3).coerceAtLeast(0) else 0
    )

    LaunchedEffect(state.showChannelDrawer, state.selectedCategory, currentIdx) {
        if (currentIdx >= 0) {
            listState.scrollToItem((currentIdx - 3).coerceAtLeast(0))
        }
        try {
            activeItemFocus.requestFocus()
        } catch (_: Exception) {
        }
    }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(440.dp)
            .background(TvColors.Glass)
            .border(1.dp, TvColors.BorderSubtle)
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("TV", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(TvColors.LiveRed)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text("PRO", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            FocusablePillButton("Ana Ekran", Icons.Default.Home, onClick = onOpenDashboard)
        }

        Spacer(Modifier.height(10.dp))

        // Quick Player Controls: Source Switch (A/B/C) & Aspect Ratio (Sığdır/Doldur)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val sourceCount = state.currentChannel?.sources?.size ?: 1
            val sourceLabel = "Kaynak ${state.activeSourceIndex + 1}/$sourceCount"
            FocusablePillButton(
                text = sourceLabel,
                icon = Icons.Default.SwapHoriz,
                onClick = onCycleSource,
                modifier = Modifier.weight(1f)
            )
            FocusablePillButton(
                text = "Oran: ${state.aspectRatioMode.label}",
                icon = Icons.Default.AspectRatio,
                onClick = onCycleAspectRatio,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))

        // Category pills
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.categories) { cat ->
                var focused by remember { mutableStateOf(false) }
                val selected = cat == state.selectedCategory
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                focused -> TvColors.AccentCyan
                                selected -> TvColors.AccentCyan.copy(alpha = 0.22f)
                                else -> TvColors.SurfaceElevated
                            }
                        )
                        .border(
                            1.dp,
                            if (focused || selected) TvColors.AccentCyan else TvColors.BorderSubtle,
                            RoundedCornerShape(10.dp)
                        )
                        .onFocusChanged { focused = it.isFocused }
                        .focusable()
                        .clickable { onSelectCategory(cat) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = cat,
                        color = if (focused) Color(0xFF04101A) else Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(filtered, key = { it.id }) { ch ->
                val isCurrent = ch.id == state.currentChannel?.id
                val shouldFocus = isCurrent || (currentIdx < 0 && ch == filtered.firstOrNull())
                var focused by remember { mutableStateOf(false) }
                val mod = if (shouldFocus) Modifier.focusRequester(activeItemFocus) else Modifier

                Row(
                    modifier = mod
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when {
                                focused -> TvColors.AccentCyan.copy(alpha = 0.24f)
                                isCurrent -> TvColors.SurfaceElevated
                                else -> Color(0x6611192E)
                            }
                        )
                        .border(
                            width = if (focused) 2.dp else 1.dp,
                            color = when {
                                focused -> TvColors.AccentCyan
                                isCurrent -> TvColors.LiveRed.copy(alpha = 0.8f)
                                else -> TvColors.BorderSubtle
                            },
                            shape = RoundedCornerShape(12.dp)
                        )
                        .onFocusChanged { focused = it.isFocused }
                        .focusable()
                        .clickable { onSelectChannel(ch) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ch.number.toString().padStart(2, '0'),
                        color = if (focused || isCurrent) TvColors.AccentCyan else TvColors.TextSecondary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(34.dp)
                    )
                    ChannelLogoBadge(channel = ch, sizeDp = 36)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ch.name,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isCurrent) "Şu an izleniyor • ${ch.category}" else ch.category,
                            color = if (isCurrent) TvColors.AccentCyan else TvColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Icon(
                        imageVector = if (ch.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favori",
                        tint = if (ch.isFavorite) TvColors.Gold else TvColors.TextSecondary,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { onToggleFavorite(ch) }
                    )
                }
            }
        }
    }
}

@Composable
fun FocusablePillButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) TvColors.AccentCyan else TvColors.SurfaceElevated)
            .border(1.dp, if (focused) Color.White else TvColors.BorderSubtle, RoundedCornerShape(10.dp))
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = text,
            tint = if (focused) Color(0xFF04101A) else Color.White,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = if (focused) Color(0xFF04101A) else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
