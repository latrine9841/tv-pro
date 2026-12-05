package com.tvhelper.app.ui

import android.graphics.drawable.Drawable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.ChannelEpgInfo
import com.tvhelper.app.model.InstalledAppInfo
import com.tvhelper.app.ui.theme.TvColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    state: TvUiState,
    epgLookup: (Channel) -> ChannelEpgInfo,
    appIconLookup: (String) -> Drawable?,
    onSelectChannel: (Channel) -> Unit,
    onLaunchApp: (String) -> Unit,
    onReturnToPlayer: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val firstCardFocus = remember { FocusRequester() }
    var currentTime by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        try {
            firstCardFocus.requestFocus()
        } catch (_: Exception) {
        }
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            currentTime = fmt.format(Date())
            delay(15_000)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1124), Color(0xFF060913), Color(0xFF04060D))
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 40.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            // Top Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "TV",
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(TvColors.LiveRed)
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "PRO",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Spacer(Modifier.width(18.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(TvColors.SurfaceElevated)
                                .border(1.dp, TvColors.BorderSubtle, RoundedCornerShape(999.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Wifi,
                                contentDescription = null,
                                tint = TvColors.AccentCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = state.webPanelUrl,
                                color = TvColors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FocusablePillButton("Canlı TV", Icons.Default.LiveTv, onClick = onReturnToPlayer)
                        FocusablePillButton("Ayarlar / QR", Icons.Default.Settings, onClick = onOpenSettings)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = currentTime,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // ROW 1 (EN ÜST): SON İZLENEN 5 KANAL (Hero Row)
            item {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(TvColors.LiveRed))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Son İzlenen 5 Kanal",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        itemsIndexed(state.recentChannels, key = { _, ch -> "recent_${ch.id}" }) { index, ch ->
                            val isLastWatched = index == 0
                            RecentChannelCard(
                                channel = ch,
                                epgInfo = epgLookup(ch),
                                isLastWatched = isLastWatched,
                                onClick = { onSelectChannel(ch) },
                                modifier = if (index == 0) Modifier.focusRequester(firstCardFocus) else Modifier
                            )
                        }
                    }
                }
            }

            // ROW 2: FAVORİ KANALLARIM
            if (state.favoriteChannels.isNotEmpty()) {
                item {
                    Column {
                        Text(
                            text = "Favori Kanallarım",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(12.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(state.favoriteChannels, key = { "fav_${it.id}" }) { ch ->
                                CompactChannelCard(channel = ch, onClick = { onSelectChannel(ch) })
                            }
                        }
                    }
                }
            }

            // ROW 3: UYGULAMALARIM (Sideload dahil tüm kurulu APK'lar!)
            item {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Apps,
                            contentDescription = null,
                            tint = TvColors.AccentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Uygulamalarım (Tüm Kurulu Uygulamalar)",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(state.installedApps, key = { it.packageName }) { app ->
                            InstalledAppCard(
                                app = app,
                                iconDrawable = appIconLookup(app.packageName),
                                onClick = { onLaunchApp(app.packageName) }
                            )
                        }
                    }
                }
            }

            // ROW 4: TÜM KANALLAR
            item {
                Column {
                    Text(
                        text = "Tüm Kanallar (${state.visibleChannels.size})",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(state.visibleChannels, key = { "all_${it.id}" }) { ch ->
                            CompactChannelCard(channel = ch, onClick = { onSelectChannel(ch) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentChannelCard(
    channel: Channel,
    epgInfo: ChannelEpgInfo,
    isLastWatched: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "recentScale")

    Box(
        modifier = modifier
            .scale(scale)
            .width(if (isLastWatched) 290.dp else 210.dp)
            .height(145.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (isLastWatched) {
                    Brush.linearGradient(listOf(Color(0xFF15254A), Color(0xFF0E162B)))
                } else {
                    Brush.linearGradient(listOf(Color(0xFF131C33), Color(0xFF0B1120)))
                }
            )
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) TvColors.AccentCyan else if (isLastWatched) TvColors.LiveRed.copy(alpha = 0.55f) else TvColors.BorderSubtle,
                shape = RoundedCornerShape(18.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (channel.logoUrl.isNotBlank()) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(5.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(TvColors.AccentCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = channel.number.toString(),
                            color = TvColors.AccentCyan,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isLastWatched) TvColors.LiveRed else TvColors.SurfaceElevated)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = if (isLastWatched) "SON İZLENEN" else "CANLI",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Column {
                Text(
                    text = "${channel.number}. ${channel.name}",
                    color = Color.White,
                    fontSize = if (isLastWatched) 19.sp else 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = epgInfo.current?.title ?: channel.category,
                    color = TvColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CompactChannelCard(
    channel: Channel,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "compactScale")

    Column(
        modifier = Modifier
            .scale(scale)
            .width(156.dp)
            .height(108.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(TvColors.Surface)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) TvColors.AccentCyan else TvColors.BorderSubtle,
                shape = RoundedCornerShape(14.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (channel.logoUrl.isNotBlank()) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(4.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TvColors.SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Text(channel.name.take(2).uppercase(), color = TvColors.AccentCyan, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text = "#${channel.number}",
                color = TvColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Column {
            Text(
                text = channel.name,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = channel.category,
                color = TvColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun InstalledAppCard(
    app: InstalledAppInfo,
    iconDrawable: Drawable?,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.07f else 1f, label = "appScale")
    val iconBitmap = remember(app.packageName) {
        try {
            iconDrawable?.toBitmap(128, 128)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    Column(
        modifier = Modifier
            .scale(scale)
            .width(150.dp)
            .height(126.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(TvColors.Surface)
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = if (focused) TvColors.AccentCyan else TvColors.BorderSubtle,
                shape = RoundedCornerShape(16.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (app.isSideloaded) {
                Text(
                    text = "APK",
                    color = TvColors.LiveRed,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(4.dp))
                        .background(TvColors.LiveRed.copy(alpha = 0.18f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = app.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(56.dp)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TvColors.SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Text(app.label.take(2).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        Text(
            text = app.label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
