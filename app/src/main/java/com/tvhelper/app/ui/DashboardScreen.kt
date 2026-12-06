package com.tvhelper.app.ui

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.tvhelper.app.BuildConfig
import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.ChannelEpgInfo
import com.tvhelper.app.model.InstalledAppInfo
import com.tvhelper.app.ui.theme.LauncherThemes
import com.tvhelper.app.ui.theme.TvColors
import com.tvhelper.app.ui.theme.channelBrandColor
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    state: TvUiState,
    epgLookup: (Channel) -> ChannelEpgInfo,
    onSelectChannel: (Channel) -> Unit,
    onLongPressChannel: (Channel) -> Unit,
    onLaunchApp: (String) -> Unit,
    onLongPressApp: (InstalledAppInfo) -> Unit,
    onReturnToPlayer: () -> Unit,
    onOpenEpgGuide: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissContextMenu: () -> Unit,
    onPinApp: (String) -> Unit,
    onStartMoveApp: (InstalledAppInfo) -> Unit,
    onHideApp: (String) -> Unit,
    onAppInfo: (String) -> Unit,
    onUninstallApp: (String) -> Unit,
    onToggleFavChannel: (Channel) -> Unit,
    onStartMoveChannel: (Channel) -> Unit,
    onHideChannel: (Channel) -> Unit,
    onDeleteChannel: (Channel) -> Unit
) {
    val context = LocalContext.current
    val firstFocus = remember { FocusRequester() }
    val theme = remember(state.settings.launcherTheme) { LauncherThemes.byId(state.settings.launcherTheme) }
    val bgBrush = remember(state.settings.launcherTheme) { LauncherThemes.backgroundBrush(state.settings.launcherTheme) }
    var clockText by remember { mutableStateOf("") }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var editMode by remember { mutableStateOf(false) }
    var isNetworkConnected by remember { mutableStateOf(true) }
    var isEthernet by remember { mutableStateOf(false) }

    fun refreshNetworkState() {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            val connected = caps != null && (
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                )
            isNetworkConnected = connected
            isEthernet = caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        } catch (_: Exception) {
        }
    }

    DisposableEffect(context) {
        refreshNetworkState()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = refreshNetworkState()
            override fun onLost(network: Network) = refreshNetworkState()
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                refreshNetworkState()
            }
        }
        try {
            cm?.registerNetworkCallback(NetworkRequest.Builder().build(), callback)
        } catch (_: Exception) {
        }
        onDispose {
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
            }
        }
    }

    fun openDeviceSettings(primaryAction: String) {
        val pm = context.packageManager
        val candidates = listOf(primaryAction, Settings.ACTION_SETTINGS)
        for (action in candidates) {
            try {
                val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(pm) != null) {
                    context.startActivity(intent)
                    return
                }
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            firstFocus.requestFocus()
        } catch (_: Exception) {
        }
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            nowMs = System.currentTimeMillis()
            clockText = fmt.format(Date(nowMs))
            delay(20_000)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        val gridColumns = if (BuildConfig.IS_MOBILE) 2 else 5
        val channelGridRows = remember(state.visibleChannels, gridColumns) {
            state.visibleChannels.chunked(gridColumns)
        }
        val sectionGap = if (BuildConfig.IS_MOBILE) 20.dp else 28.dp
        val gridRowGap = if (BuildConfig.IS_MOBILE) 10.dp else 14.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = if (BuildConfig.IS_MOBILE) {
                PaddingValues(horizontal = 16.dp, vertical = 18.dp)
            } else {
                PaddingValues(horizontal = 44.dp, vertical = 28.dp)
            },
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // Minimal Projectivy / Apple TV Top Bar (NO IP address!)
            item(key = "header") {
                if (BuildConfig.IS_MOBILE) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "TV",
                                    color = Color.White,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp
                                )
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(TvColors.LiveRed)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "PRO",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            SystemStatusCluster(
                                clockText = clockText,
                                isNetworkConnected = isNetworkConnected,
                                isEthernet = isEthernet,
                                compact = true,
                                onOpenWifiSettings = { openDeviceSettings(Settings.ACTION_WIFI_SETTINGS) },
                                onOpenDeviceSettings = { openDeviceSettings(Settings.ACTION_SETTINGS) }
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FocusablePillButton("Canlı TV", Icons.Default.LiveTv, onClick = onReturnToPlayer)
                            FocusablePillButton("Yayın Akışı", Icons.AutoMirrored.Filled.EventNote, onClick = onOpenEpgGuide)
                            FocusablePillButton(
                                text = if (editMode) "Düzenle: AÇIK" else "Düzenle",
                                icon = Icons.Default.Edit,
                                onClick = { editMode = !editMode }
                            )
                            FocusablePillButton("Uygulama Ayarları", Icons.Default.Tune, onClick = onOpenSettings)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "TV",
                                color = Color.White,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(TvColors.LiveRed)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "PRO",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FocusablePillButton("Canlı TV", Icons.Default.LiveTv, onClick = onReturnToPlayer)
                            FocusablePillButton("Yayın Akışı", Icons.AutoMirrored.Filled.EventNote, onClick = onOpenEpgGuide)
                            FocusablePillButton(
                                text = if (editMode) "Düzenle: AÇIK" else "Düzenle",
                                icon = Icons.Default.Edit,
                                onClick = { editMode = !editMode }
                            )
                            FocusablePillButton("Uygulama Ayarları", Icons.Default.Tune, onClick = onOpenSettings)
                            Spacer(Modifier.width(6.dp))
                            SystemStatusCluster(
                                clockText = clockText,
                                isNetworkConnected = isNetworkConnected,
                                isEthernet = isEthernet,
                                compact = false,
                                onOpenWifiSettings = { openDeviceSettings(Settings.ACTION_WIFI_SETTINGS) },
                                onOpenDeviceSettings = { openDeviceSettings(Settings.ACTION_SETTINGS) }
                            )
                        }
                    }
                }
            }

            // ROW 1: SON İZLENEN 5 KANAL
            item(key = "recent_row") {
                Column(modifier = Modifier.padding(top = sectionGap)) {
                    SectionHeader(
                        title = "Son İzlenenler",
                        accent = TvColors.LiveRed,
                        hint = if (BuildConfig.IS_MOBILE) "Düzenlemek için basılı tut" else "Düzenlemek için OK basılı tut"
                    )
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        itemsIndexed(state.recentChannels, key = { _, ch -> "rec_${ch.id}" }) { idx, ch ->
                            val isMoving = (state.movingTarget as? MovingTarget.ChannelItem)?.channelId == ch.id
                            RecentChannelTile(
                                channel = ch,
                                epg = epgLookup(ch),
                                isPrimary = idx == 0,
                                isMoving = isMoving,
                                accent = theme.accent,
                                onClick = { if (editMode) onLongPressChannel(ch) else onSelectChannel(ch) },
                                onLongClick = { onLongPressChannel(ch) },
                                modifier = if (idx == 0) Modifier.focusRequester(firstFocus) else Modifier
                            )
                        }
                    }
                }
            }

            // ROW 2: UYGULAMALARIM (Only on TV Launcher, hidden on Mobile!)
            if (!BuildConfig.IS_MOBILE) {
                item(key = "apps_row") {
                    Column(modifier = Modifier.padding(top = sectionGap)) {
                        SectionHeader(title = "Uygulamalarım", accent = theme.accent, hint = "Sabitle / Taşı / Sil için OK basılı tut")
                        Spacer(Modifier.height(12.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            items(state.installedApps, key = { it.packageName }) { app ->
                                val isMoving = (state.movingTarget as? MovingTarget.AppItem)?.packageName == app.packageName
                                LauncherAppTile(
                                    app = app,
                                    iconBitmap = state.appIcons[app.packageName],
                                    isMoving = isMoving,
                                    accent = theme.accent,
                                    onClick = { if (editMode) onLongPressApp(app) else onLaunchApp(app.packageName) },
                                    onLongClick = { onLongPressApp(app) }
                                )
                            }
                        }
                    }
                }
            }

            // ROW 3: TÜM KANALLAR (Sıralı 5-sütunlu TV / 2-sütunlu Mobil ızgara)
            item(key = "all_channels_header") {
                Column(modifier = Modifier.padding(top = sectionGap, bottom = 12.dp)) {
                    SectionHeader(
                        title = "Tüm Kanallar (${state.visibleChannels.size})",
                        accent = theme.accent,
                        hint = if (BuildConfig.IS_MOBILE) {
                            "Kanal sırasına göre • Düzenlemek için basılı tut"
                        } else {
                            "Kanal sırasına göre • Düzenlemek için OK basılı tut"
                        }
                    )
                }
            }

            itemsIndexed(
                items = channelGridRows,
                key = { _, row -> "all_grid_${row.first().id}" }
            ) { rowIndex, rowChannels ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (rowIndex < channelGridRows.lastIndex) gridRowGap else 0.dp),
                    horizontalArrangement = Arrangement.spacedBy(gridRowGap)
                ) {
                    rowChannels.forEach { ch ->
                        val isMoving = (state.movingTarget as? MovingTarget.ChannelItem)?.channelId == ch.id
                        ChannelGridCard(
                            channel = ch,
                            epg = epgLookup(ch),
                            nowMs = nowMs,
                            isMoving = isMoving,
                            accent = theme.accent,
                            onClick = { if (editMode) onLongPressChannel(ch) else onSelectChannel(ch) },
                            onLongClick = { onLongPressChannel(ch) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(gridColumns - rowChannels.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

        }

        // Live Move Mode Top Banner
        state.movingTarget?.let { target ->
            val label = when (target) {
                is MovingTarget.AppItem -> target.label
                is MovingTarget.ChannelItem -> target.name
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(TvColors.AccentCyan)
                    .padding(horizontal = 24.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "◀  $label taşınıyor  ▶   •   Kaydetmek için OK bas",
                    color = Color(0xFF04101A),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Long-Press Context Menu Overlay
        state.contextMenuTarget?.let { target ->
            ContextMenuOverlay(
                target = target,
                onDismiss = onDismissContextMenu,
                onPinApp = onPinApp,
                onStartMoveApp = onStartMoveApp,
                onHideApp = onHideApp,
                onAppInfo = onAppInfo,
                onUninstallApp = onUninstallApp,
                onToggleFavChannel = onToggleFavChannel,
                onStartMoveChannel = onStartMoveChannel,
                onHideChannel = onHideChannel,
                onDeleteChannel = onDeleteChannel
            )
        }
    }
}

@Composable
private fun SystemStatusCluster(
    clockText: String,
    isNetworkConnected: Boolean,
    isEthernet: Boolean,
    compact: Boolean,
    onOpenWifiSettings: () -> Unit,
    onOpenDeviceSettings: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
    ) {
        var wifiFocused by remember { mutableStateOf(false) }
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (wifiFocused) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f))
                .border(
                    width = if (wifiFocused) 1.5.dp else 1.dp,
                    color = if (wifiFocused) TvColors.AccentCyan else Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp)
                )
                .onFocusChanged { wifiFocused = it.isFocused }
                .focusable()
                .clickable(onClick = onOpenWifiSettings)
                .padding(horizontal = if (compact) 7.dp else 9.dp, vertical = if (compact) 4.dp else 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = when {
                    !isNetworkConnected -> Icons.Default.WifiOff
                    isEthernet -> Icons.Default.SettingsEthernet
                    else -> Icons.Default.Wifi
                },
                contentDescription = if (isNetworkConnected) "Ağ Bağlı" else "Bağlı değil",
                tint = if (isNetworkConnected) Color(0xFF4ADE80) else Color(0xFFF87171),
                modifier = Modifier.size(if (compact) 16.dp else 18.dp)
            )
            Text(
                text = if (isNetworkConnected) "Bağlı" else "Bağlı değil",
                color = if (isNetworkConnected) Color(0xFFBBF7D0) else Color(0xFFFECACA),
                fontSize = if (compact) 8.sp else 9.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }

        Text(
            text = clockText,
            color = Color.White.copy(alpha = 0.94f),
            fontSize = if (compact) 19.sp else 24.sp,
            fontWeight = FontWeight.Light
        )

        var gearFocused by remember { mutableStateOf(false) }
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (gearFocused) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f))
                .border(
                    width = if (gearFocused) 1.5.dp else 1.dp,
                    color = if (gearFocused) TvColors.AccentCyan else Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp)
                )
                .onFocusChanged { gearFocused = it.isFocused }
                .focusable()
                .clickable(onClick = onOpenDeviceSettings)
                .padding(horizontal = if (compact) 7.dp else 9.dp, vertical = if (compact) 4.dp else 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Sistem Ayarları",
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(if (compact) 16.dp else 18.dp)
            )
            Text(
                text = "Sistem",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = if (compact) 8.sp else 9.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, accent: Color, hint: String = "") {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(4.dp, 18.dp).clip(RoundedCornerShape(2.dp)).background(accent))
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (hint.isNotEmpty()) {
            Text(
                text = hint,
                color = TvColors.TextSecondary.copy(alpha = 0.7f),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun RecentChannelTile(
    channel: Channel,
    epg: ChannelEpgInfo,
    isPrimary: Boolean,
    isMoving: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .width(if (isPrimary) 280.dp else 210.dp)
            .height(132.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (focused) Color(0xFF1E2942) else Color(0xCC111829)
            )
            .border(
                width = if (isMoving || focused) 2.5.dp else 1.dp,
                color = when {
                    isMoving -> TvColors.AccentCyan
                    focused -> Color.White
                    else -> Color.White.copy(alpha = 0.10f)
                },
                shape = RoundedCornerShape(16.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .tvRemoteClickable(onClick = onClick, onLongClick = onLongClick)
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
                ChannelLogoBadge(channel = channel, sizeDp = 56)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isPrimary) TvColors.LiveRed else Color.White.copy(alpha = 0.10f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (isPrimary) Color.White else TvColors.LiveRed))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isPrimary) "SON İZLENEN" else "CANLI",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column {
                Text(
                    text = channel.name,
                    color = Color.White,
                    fontSize = if (isPrimary) 18.sp else 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = epg.current?.title ?: "${channel.number} • ${channel.category}",
                    color = if (focused) accent else TvColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ChannelGridCard(
    channel: Channel,
    epg: ChannelEpgInfo,
    nowMs: Long,
    isMoving: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val currentProgram = epg.current
    val progress = remember(currentProgram, nowMs) {
        currentProgram?.progressAt(nowMs) ?: 0f
    }

    Column(
        modifier = modifier
            .height(if (BuildConfig.IS_MOBILE) 114.dp else 124.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (focused) Color(0xFF1D2740) else Color(0xCC0F1627))
            .border(
                width = if (isMoving || focused) 2.5.dp else 1.dp,
                color = when {
                    isMoving -> TvColors.AccentCyan
                    focused -> Color.White
                    channel.isFavorite -> TvColors.Gold.copy(alpha = 0.28f)
                    else -> Color.White.copy(alpha = 0.09f)
                },
                shape = RoundedCornerShape(14.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .tvRemoteClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(if (BuildConfig.IS_MOBILE) 11.dp else 13.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            ChannelLogoBadge(channel = channel, sizeDp = if (BuildConfig.IS_MOBILE) 40 else 44)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (channel.isFavorite) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Favori",
                        tint = TvColors.Gold,
                        modifier = Modifier.size(if (BuildConfig.IS_MOBILE) 14.dp else 15.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (focused) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "#${channel.number}",
                        color = if (focused) Color.White else TvColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = channel.name,
                color = Color.White,
                fontSize = if (BuildConfig.IS_MOBILE) 14.sp else 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = currentProgram?.title ?: channel.category,
                color = if (focused) accent else TvColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = if (currentProgram != null) 0.12f else 0.04f))
            ) {
                if (currentProgram != null && progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (focused) Color.White else accent)
                    )
                }
            }
        }
    }
}

@Composable
private fun LauncherAppTile(
    app: InstalledAppInfo,
    iconBitmap: ImageBitmap?,
    isMoving: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .width(176.dp)
            .height(108.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (focused) Color(0xFF202B46) else Color(0xC211182A))
            .border(
                width = if (isMoving || focused) 2.5.dp else 1.dp,
                color = when {
                    isMoving -> TvColors.AccentCyan
                    focused -> Color.White
                    else -> Color.White.copy(alpha = 0.09f)
                },
                shape = RoundedCornerShape(16.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .tvRemoteClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(12.dp)
    ) {
        if (app.isPinned) {
            Icon(
                Icons.Default.PushPin,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp).align(Alignment.TopStart)
            )
        }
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
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = app.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TvColors.SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Text(app.label.take(2).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = app.label,
                color = if (focused) Color.White else Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Renders a crisp brand-colored monogram badge underneath Coil's AsyncImage so
 * channel tiles ALWAYS look sharp even while PNG logos load or if offline.
 */
@Composable
fun ChannelLogoBadge(channel: Channel, sizeDp: Int) {
    val bgColor = remember(channel.id, channel.category) { channelBrandColor(channel.id, channel.category) }
    val shortLabel = remember(channel.name) {
        val parts = channel.name.split(" ").filter { it.isNotBlank() }
        if (parts.size >= 2) (parts[0].take(2) + parts[1].take(1)).uppercase()
        else channel.name.take(3).uppercase()
    }

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1B243B))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = shortLabel,
                color = Color.White,
                fontSize = (sizeDp / 3).sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        if (channel.logoUrl.isNotBlank()) {
            val ctx = LocalContext.current
            val req = remember(channel.logoUrl) {
                ImageRequest.Builder(ctx)
                    .data(channel.logoUrl)
                    .size(128, 128)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = req,
                contentDescription = channel.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1A2236))
                    .padding(4.dp)
            )
        }
    }
}

/**
 * Reliable Android TV D-Pad click + hardware long-press modifier.
 * Holding OK/Enter (repeatCount >= 3 or isLongPress) OR pressing Menu opens onLongClick.
 */
@Composable
private fun Modifier.tvRemoteClickable(
    onClick: () -> Unit,
    onLongClick: () -> Unit
): Modifier {
    var longPressConsumed by remember { mutableStateOf(false) }
    return this
        .onPreviewKeyEvent { keyEvent ->
            val native = keyEvent.nativeKeyEvent
            val code = native.keyCode
            val isOk = code == AndroidKeyEvent.KEYCODE_DPAD_CENTER || code == AndroidKeyEvent.KEYCODE_ENTER
            when {
                code == AndroidKeyEvent.KEYCODE_MENU && native.action == AndroidKeyEvent.ACTION_DOWN -> {
                    onLongClick()
                    true
                }
                isOk && native.action == AndroidKeyEvent.ACTION_DOWN -> {
                    if (native.isLongPress || native.repeatCount >= 3) {
                        if (!longPressConsumed) {
                            longPressConsumed = true
                            onLongClick()
                        }
                        true
                    } else {
                        false
                    }
                }
                isOk && native.action == AndroidKeyEvent.ACTION_UP -> {
                    if (longPressConsumed) {
                        longPressConsumed = false
                        true
                    } else {
                        onClick()
                        true
                    }
                }
                else -> false
            }
        }
        .clickable(onClick = onClick)
}

@Composable
private fun ContextMenuOverlay(
    target: ContextMenuTarget,
    onDismiss: () -> Unit,
    onPinApp: (String) -> Unit,
    onStartMoveApp: (InstalledAppInfo) -> Unit,
    onHideApp: (String) -> Unit,
    onAppInfo: (String) -> Unit,
    onUninstallApp: (String) -> Unit,
    onToggleFavChannel: (Channel) -> Unit,
    onStartMoveChannel: (Channel) -> Unit,
    onHideChannel: (Channel) -> Unit,
    onDeleteChannel: (Channel) -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    val openedAtMs = remember(target) { SystemClock.uptimeMillis() }
    val safeClick: (() -> Unit) -> () -> Unit = { action ->
        {
            if (SystemClock.uptimeMillis() - openedAtMs > 380L) {
                action()
            }
        }
    }
    LaunchedEffect(target) {
        try {
            firstFocus.requestFocus()
        } catch (_: Exception) {
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xAD040710)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .let { if (BuildConfig.IS_MOBILE) it.fillMaxWidth(0.90f) else it.width(400.dp) }
                    .clip(RoundedCornerShape(20.dp))
                    .background(TvColors.Surface)
                    .border(1.5.dp, TvColors.AccentCyan.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            when (target) {
                is ContextMenuTarget.AppItem -> {
                    val app = target.app
                    Text(app.label, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(app.packageName, color = TvColors.TextSecondary, fontSize = 11.sp, maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    ContextMenuAction(
                        label = if (app.isPinned) "Sabitlemeyi Kaldır" else "En Üste Sabitle",
                        icon = Icons.Default.PushPin,
                        onClick = safeClick { onPinApp(app.packageName) },
                        modifier = Modifier.focusRequester(firstFocus)
                    )
                    ContextMenuAction(
                        label = "Sırayı Değiştir (Taşı)",
                        icon = Icons.Default.OpenWith,
                        onClick = safeClick { onStartMoveApp(app) }
                    )
                    ContextMenuAction(
                        label = "Launcher'dan Gizle",
                        icon = Icons.Default.VisibilityOff,
                        onClick = safeClick { onHideApp(app.packageName) }
                    )
                    ContextMenuAction(
                        label = "Uygulama Bilgisi",
                        icon = Icons.Default.Info,
                        onClick = safeClick { onAppInfo(app.packageName) }
                    )
                    ContextMenuAction(
                        label = "Uygulamayı Kaldır (TV'den Sil)",
                        icon = Icons.Default.Delete,
                        isDanger = true,
                        onClick = safeClick { onUninstallApp(app.packageName) }
                    )
                }

                is ContextMenuTarget.ChannelItem -> {
                    val ch = target.channel
                    Text("${ch.number}. ${ch.name}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(ch.category, color = TvColors.TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    ContextMenuAction(
                        label = if (ch.isFavorite) "Favorilerden Çıkar" else "Favorilere Ekle",
                        icon = Icons.Default.Star,
                        onClick = safeClick { onToggleFavChannel(ch) },
                        modifier = Modifier.focusRequester(firstFocus)
                    )
                    ContextMenuAction(
                        label = "Sırayı Değiştir (Taşı)",
                        icon = Icons.Default.OpenWith,
                        onClick = safeClick { onStartMoveChannel(ch) }
                    )
                    ContextMenuAction(
                        label = "Kanalı Gizle",
                        icon = Icons.Default.VisibilityOff,
                        onClick = safeClick { onHideChannel(ch) }
                    )
                    ContextMenuAction(
                        label = "Kanalı Sil",
                        icon = Icons.Default.Delete,
                        isDanger = true,
                        onClick = safeClick { onDeleteChannel(ch) }
                    )
                }
            }

            ContextMenuAction(
                label = "Kapat",
                icon = Icons.Default.Close,
                onClick = safeClick(onDismiss)
            )
            }
        }
    }
}

@Composable
private fun ContextMenuAction(
    label: String,
    icon: ImageVector,
    isDanger: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }

    // Only trigger on a FRESH ACTION_DOWN (repeatCount == 0) so releasing a long-pressed OK NEVER auto-clicks!
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    focused && isDanger -> TvColors.LiveRed
                    focused -> TvColors.AccentCyan
                    else -> TvColors.SurfaceElevated
                }
            )
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { keyEvent ->
                val native = keyEvent.nativeKeyEvent
                val isOk = native.keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
                    native.keyCode == AndroidKeyEvent.KEYCODE_ENTER
                if (isOk) {
                    if (native.action == AndroidKeyEvent.ACTION_DOWN && native.repeatCount == 0) {
                        onClick()
                    }
                    true // Consume repeats and ACTION_UP from prior long-press!
                } else {
                    false
                }
            }
            .focusable()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = when {
                focused && isDanger -> Color.White
                focused -> Color(0xFF04101A)
                isDanger -> TvColors.LiveRed
                else -> Color.White
            },
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            color = when {
                focused && isDanger -> Color.White
                focused -> Color(0xFF04101A)
                isDanger -> Color(0xFFFF7A93)
                else -> Color.White
            },
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
