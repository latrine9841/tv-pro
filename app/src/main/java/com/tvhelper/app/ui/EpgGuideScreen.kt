package com.tvhelper.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tvhelper.app.BuildConfig
import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.EpgProgram
import com.tvhelper.app.model.EpgReminder
import com.tvhelper.app.ui.theme.LauncherThemes
import com.tvhelper.app.ui.theme.TvColors
import com.tvhelper.app.ui.theme.channelBrandColor
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val DP_PER_MINUTE = 3.6f
private const val TIMELINE_HOURS = 12

@Composable
fun EpgGuideScreen(
    state: TvUiState,
    programsLookup: (Channel) -> List<EpgProgram>,
    onBack: () -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onRefreshEpg: () -> Unit,
    onToggleReminder: (Channel, EpgProgram) -> Unit
) {
    BackHandler(onBack = onBack)

    val bgBrush = remember(state.settings.launcherTheme) {
        LauncherThemes.backgroundBrush(state.settings.launcherTheme)
    }
    var selectedCategory by remember { mutableStateOf("Tümü") }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    var clockText by remember { mutableStateOf("") }
    var detailTarget by remember { mutableStateOf<Pair<Channel, EpgProgram>?>(null) }

    val filteredChannels = remember(state.visibleChannels, state.favoriteChannels, selectedCategory) {
        when (selectedCategory) {
            "Tümü" -> state.visibleChannels
            "Favoriler" -> state.favoriteChannels
            else -> state.visibleChannels.filter { it.category == selectedCategory }
        }
    }

    LaunchedEffect(Unit) {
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
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown &&
                    (ev.key == Key.Back || ev.key == Key.Escape)
                ) {
                    if (detailTarget != null) {
                        detailTarget = null
                    } else {
                        onBack()
                    }
                    true
                } else {
                    false
                }
            }
    ) {
        if (BuildConfig.IS_MOBILE) {
            MobileEpgGuideContent(
                state = state,
                filteredChannels = filteredChannels,
                selectedCategory = selectedCategory,
                nowMs = nowMs,
                clockText = clockText,
                programsLookup = programsLookup,
                onSelectCategory = { selectedCategory = it },
                onBack = onBack,
                onSelectChannel = onSelectChannel,
                onRefreshEpg = onRefreshEpg,
                onOpenFutureDetail = { ch, prog -> detailTarget = ch to prog }
            )
        } else {
            TvEpgGuideContent(
                state = state,
                filteredChannels = filteredChannels,
                selectedCategory = selectedCategory,
                nowMs = nowMs,
                clockText = clockText,
                programsLookup = programsLookup,
                onSelectCategory = { selectedCategory = it },
                onBack = onBack,
                onSelectChannel = onSelectChannel,
                onRefreshEpg = onRefreshEpg,
                onOpenFutureDetail = { ch, prog -> detailTarget = ch to prog }
            )
        }

        detailTarget?.let { (channel, program) ->
            val hasReminder = state.reminders.any {
                it.channelId == channel.id && it.startTimeMs == program.startTimeMs
            }
            ProgramDetailDialog(
                channel = channel,
                program = program,
                hasReminder = hasReminder,
                onWatchNow = {
                    detailTarget = null
                    onSelectChannel(channel)
                },
                onToggleReminder = { onToggleReminder(channel, program) },
                onDismiss = { detailTarget = null }
            )
        }
    }
}

@Composable
private fun TvEpgGuideContent(
    state: TvUiState,
    filteredChannels: List<Channel>,
    selectedCategory: String,
    nowMs: Long,
    clockText: String,
    programsLookup: (Channel) -> List<EpgProgram>,
    onSelectCategory: (String) -> Unit,
    onBack: () -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onRefreshEpg: () -> Unit,
    onOpenFutureDetail: (Channel, EpgProgram) -> Unit
) {
    val backFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try {
            backFocus.requestFocus()
        } catch (_: Exception) {
        }
    }

    // Timeline window starts at the nearest 30-minute mark <= now - 30 min
    val windowStartMs = remember(nowMs / 1_800_000L) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs - 30 * 60_000L
            val min = get(Calendar.MINUTE)
            set(Calendar.MINUTE, if (min < 30) 0 else 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        cal.timeInMillis
    }
    val windowEndMs = windowStartMs + TIMELINE_HOURS * 3_600_000L
    val totalMinutes = ((windowEndMs - windowStartMs) / 60_000L).toInt()
    val totalWidthDp = (totalMinutes * DP_PER_MINUTE).dp
    val hScrollState = rememberScrollState()

    var focusedChannel by remember(filteredChannels) {
        mutableStateOf(
            filteredChannels.firstOrNull { it.id == state.currentChannel?.id }
                ?: filteredChannels.firstOrNull()
        )
    }
    var focusedProgram by remember { mutableStateOf<EpgProgram?>(null) }

    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FocusablePillButton(
                    text = "Geri",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = onBack,
                    modifier = Modifier.focusRequester(backFocus)
                )
                Text(
                    text = "Yayın Akışı Rehberi",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FocusablePillButton(
                    text = if (state.epgLoading) "Yükleniyor..." else "EPG Yenile",
                    icon = Icons.Default.Refresh,
                    onClick = onRefreshEpg
                )
                Text(
                    text = clockText,
                    color = TvColors.AccentCyan,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Top Detail Banner
        SelectedProgramBanner(
            channel = focusedChannel,
            program = focusedProgram,
            nowMs = nowMs,
            timeFmt = timeFmt
        )

        // Category Filter Row
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.categories) { cat ->
                CategoryFilterChip(
                    label = cat,
                    selected = cat == selectedCategory,
                    onClick = { onSelectCategory(cat) }
                )
            }
        }

        // Time Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x99101829))
                .border(1.dp, TvColors.BorderSubtle, RoundedCornerShape(10.dp)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(190.dp)
                    .fillMaxHeight()
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = "KANAL (${filteredChannels.size})",
                    color = TvColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .horizontalScroll(hScrollState)
            ) {
                Row(modifier = Modifier.width(totalWidthDp).fillMaxHeight()) {
                    val slotCount = TIMELINE_HOURS * 2
                    for (i in 0 until slotCount) {
                        val slotMs = windowStartMs + i * 30 * 60_000L
                        val slotWidth = (30 * DP_PER_MINUTE).dp
                        Box(
                            modifier = Modifier
                                .width(slotWidth)
                                .fillMaxHeight()
                                .border(0.5.dp, Color(0x28FFFFFF))
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = timeFmt.format(Date(slotMs)),
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                // Live "NOW" vertical marker
                val nowOffsetMin = ((nowMs - windowStartMs) / 60_000f).coerceIn(0f, totalMinutes.toFloat())
                Box(
                    modifier = Modifier
                        .padding(start = (nowOffsetMin * DP_PER_MINUTE).dp)
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(TvColors.LiveRed)
                )
            }
        }

        // Channel + Timeline Rows
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredChannels, key = { it.id }) { channel ->
                val programs = remember(channel.id, state.epgTick, windowStartMs) {
                    programsLookup(channel).filter {
                        it.endTimeMs > windowStartMs && it.startTimeMs < windowEndMs
                    }
                }
                TvEpgChannelRow(
                    channel = channel,
                    isCurrentChannel = channel.id == state.currentChannel?.id,
                    programs = programs,
                    reminders = state.reminders,
                    windowStartMs = windowStartMs,
                    windowEndMs = windowEndMs,
                    totalWidthDp = totalWidthDp,
                    nowMs = nowMs,
                    hScrollState = hScrollState,
                    onFocusChannel = { ch, prog ->
                        focusedChannel = ch
                        focusedProgram = prog
                    },
                    onClickChannel = { onSelectChannel(channel) },
                    onClickProgram = { prog ->
                        val isLive = prog.startTimeMs <= nowMs && prog.endTimeMs > nowMs
                        if (isLive) {
                            onSelectChannel(channel)
                        } else {
                            onOpenFutureDetail(channel, prog)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun TvEpgChannelRow(
    channel: Channel,
    isCurrentChannel: Boolean,
    programs: List<EpgProgram>,
    reminders: List<EpgReminder>,
    windowStartMs: Long,
    windowEndMs: Long,
    totalWidthDp: Dp,
    nowMs: Long,
    hScrollState: ScrollState,
    onFocusChannel: (Channel, EpgProgram?) -> Unit,
    onClickChannel: () -> Unit,
    onClickProgram: (EpgProgram) -> Unit
) {
    var channelFocused by remember { mutableStateOf(false) }
    val brandColor = remember(channel.id, channel.category) { channelBrandColor(channel.id, channel.category) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Pinned Channel Cell
        Row(
            modifier = Modifier
                .width(190.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    when {
                        channelFocused -> Color(0x3838BDF8)
                        isCurrentChannel -> Color(0x28EF4444)
                        else -> TvColors.SurfaceElevated
                    }
                )
                .border(
                    width = if (channelFocused) 2.dp else 1.dp,
                    color = if (channelFocused) TvColors.AccentCyan else TvColors.BorderSubtle,
                    shape = RoundedCornerShape(10.dp)
                )
                .onFocusChanged {
                    channelFocused = it.isFocused
                    if (it.isFocused) {
                        val cur = programs.firstOrNull { p -> p.startTimeMs <= nowMs && p.endTimeMs > nowMs }
                        onFocusChannel(channel, cur)
                    }
                }
                .focusable()
                .clickable(onClick = onClickChannel)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(brandColor.copy(alpha = 0.25f))
                    .border(1.dp, brandColor.copy(alpha = 0.6f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = channel.number.toString(),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = channel.category,
                    color = TvColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isCurrentChannel) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(TvColors.LiveRed)
                )
            }
        }

        Spacer(Modifier.width(6.dp))

        // Horizontal Timeline Blocks
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(hScrollState)
        ) {
            if (programs.isEmpty()) {
                var emptyFocused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .width(totalWidthDp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (emptyFocused) Color(0x3038BDF8) else Color(0x40111827))
                        .border(
                            width = if (emptyFocused) 2.dp else 1.dp,
                            color = if (emptyFocused) TvColors.AccentCyan else TvColors.BorderSubtle,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .onFocusChanged {
                            emptyFocused = it.isFocused
                            if (it.isFocused) onFocusChannel(channel, null)
                        }
                        .focusable()
                        .clickable(onClick = onClickChannel)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "Bu kanal için yayın akışı bilgisi bulunamadı — İzlemek için tıklayın",
                        color = TvColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            } else {
                Box(modifier = Modifier.width(totalWidthDp).fillMaxHeight()) {
                    programs.forEach { prog ->
                        val clampedStart = prog.startTimeMs.coerceAtLeast(windowStartMs)
                        val clampedEnd = prog.endTimeMs.coerceAtMost(windowEndMs)
                        val offsetMin = ((clampedStart - windowStartMs) / 60_000f).coerceAtLeast(0f)
                        val durMin = ((clampedEnd - clampedStart) / 60_000f).coerceAtLeast(1f)
                        val blockWidthDp = (durMin * DP_PER_MINUTE - 3f).coerceAtLeast(8f).dp
                        val isLive = prog.startTimeMs <= nowMs && prog.endTimeMs > nowMs
                        val hasReminder = reminders.any {
                            it.channelId == channel.id && it.startTimeMs == prog.startTimeMs
                        }
                        var focused by remember { mutableStateOf(false) }

                        Box(
                            modifier = Modifier
                                .padding(start = (offsetMin * DP_PER_MINUTE).dp)
                                .width(blockWidthDp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        focused -> Color(0x4538BDF8)
                                        isLive -> Color(0x320EA5E9)
                                        else -> TvColors.SurfaceElevated
                                    }
                                )
                                .border(
                                    width = if (focused) 2.dp else 1.dp,
                                    color = when {
                                        focused -> TvColors.AccentCyan
                                        isLive -> TvColors.AccentCyan.copy(alpha = 0.65f)
                                        else -> TvColors.BorderSubtle
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .onFocusChanged {
                                    focused = it.isFocused
                                    if (it.isFocused) onFocusChannel(channel, prog)
                                }
                                .focusable()
                                .clickable { onClickProgram(prog) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = prog.title,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = if (isLive) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (hasReminder) {
                                        Icon(
                                            imageVector = Icons.Default.NotificationsActive,
                                            contentDescription = "Hatırlatıcı",
                                            tint = TvColors.Gold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                if (isLive) {
                                    LinearProgressIndicator(
                                        progress = { prog.progressAt(nowMs) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(2.dp)),
                                        color = TvColors.AccentCyan,
                                        trackColor = Color(0x33FFFFFF)
                                    )
                                } else {
                                    Text(
                                        text = timeFmt.format(Date(prog.startTimeMs)),
                                        color = TvColors.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedProgramBanner(
    channel: Channel?,
    program: EpgProgram?,
    nowMs: Long,
    timeFmt: SimpleDateFormat
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TvColors.Surface)
            .border(1.dp, TvColors.BorderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        if (channel == null) {
            Text("Kanal bulunamadı", color = TvColors.TextSecondary, fontSize = 14.sp)
        } else if (program == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "${channel.number}. ${channel.name}",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Bu kanal için program açıklaması yok — OK tuşuyla kanalı açabilirsiniz.",
                        color = TvColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            val isLive = program.startTimeMs <= nowMs && program.endTimeMs > nowMs
            val startStr = timeFmt.format(Date(program.startTimeMs))
            val endStr = timeFmt.format(Date(program.endTimeMs))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isLive) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(TvColors.LiveRed)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("CANLI", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            text = "${channel.number}. ${channel.name}  •  ${program.title}",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "$startStr – $endStr",
                        color = TvColors.AccentCyan,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (program.description.isNotBlank()) {
                    Text(
                        text = program.description,
                        color = TvColors.TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (isLive) "OK: Kanalı Aç" else "OK: Program Detayı & Hatırlatıcı",
                    color = TvColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun MobileEpgGuideContent(
    state: TvUiState,
    filteredChannels: List<Channel>,
    selectedCategory: String,
    nowMs: Long,
    clockText: String,
    programsLookup: (Channel) -> List<EpgProgram>,
    onSelectCategory: (String) -> Unit,
    onBack: () -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onRefreshEpg: () -> Unit,
    onOpenFutureDetail: (Channel, EpgProgram) -> Unit
) {
    var selectedChannel by remember(filteredChannels) {
        mutableStateOf(
            filteredChannels.firstOrNull { it.id == state.currentChannel?.id }
                ?: filteredChannels.firstOrNull()
        )
    }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FocusablePillButton("Geri", Icons.AutoMirrored.Filled.ArrowBack, onClick = onBack)
                Text(
                    text = "Yayın Akışı",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FocusablePillButton(
                    text = if (state.epgLoading) "..." else "Yenile",
                    icon = Icons.Default.Refresh,
                    onClick = onRefreshEpg
                )
                Text(clockText, color = TvColors.AccentCyan, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.categories) { cat ->
                CategoryFilterChip(
                    label = cat,
                    selected = cat == selectedCategory,
                    onClick = { onSelectCategory(cat) }
                )
            }
        }

        // Channel selector pills
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(filteredChannels, key = { it.id }) { ch ->
                val isSelected = ch.id == selectedChannel?.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) TvColors.AccentCyan.copy(alpha = 0.25f) else TvColors.SurfaceElevated)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) TvColors.AccentCyan else TvColors.BorderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { selectedChannel = ch }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "${ch.number}. ${ch.name}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        val activeCh = selectedChannel
        if (activeCh != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${activeCh.number}. ${activeCh.name} Programları",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                FocusablePillButton(
                    text = "Kanalı İzle",
                    icon = Icons.Default.PlayArrow,
                    onClick = { onSelectChannel(activeCh) }
                )
            }

            val programs = remember(activeCh.id, state.epgTick, nowMs / 60_000L) {
                programsLookup(activeCh).filter { it.endTimeMs > nowMs - 3_600_000L }
            }

            if (programs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(TvColors.SurfaceElevated)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Bu kanal için yayın akışı bilgisi bulunamadı.",
                        color = TvColors.TextSecondary,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(programs, key = { "${it.channelId}_${it.startTimeMs}" }) { prog ->
                        val isLive = prog.startTimeMs <= nowMs && prog.endTimeMs > nowMs
                        val isPast = prog.endTimeMs <= nowMs
                        val hasReminder = state.reminders.any {
                            it.channelId == activeCh.id && it.startTimeMs == prog.startTimeMs
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        isLive -> Color(0x280EA5E9)
                                        isPast -> Color(0x55111827)
                                        else -> TvColors.SurfaceElevated
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isLive) TvColors.AccentCyan else TvColors.BorderSubtle,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    if (isLive) {
                                        onSelectChannel(activeCh)
                                    } else {
                                        onOpenFutureDetail(activeCh, prog)
                                    }
                                }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${timeFmt.format(Date(prog.startTimeMs))} – ${timeFmt.format(Date(prog.endTimeMs))}",
                                        color = if (isLive) TvColors.AccentCyan else TvColors.TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (isLive) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(TvColors.LiveRed)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("CANLI", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                if (hasReminder) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = "Hatırlatıcı",
                                        tint = TvColors.Gold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = prog.title,
                                color = if (isPast) TvColors.TextSecondary else Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (prog.description.isNotBlank()) {
                                Text(
                                    text = prog.description,
                                    color = TvColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isLive) {
                                LinearProgressIndicator(
                                    progress = { prog.progressAt(nowMs) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp)),
                                    color = TvColors.AccentCyan,
                                    trackColor = Color(0x33FFFFFF)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    focused -> Color(0x3838BDF8)
                    selected -> TvColors.AccentCyan.copy(alpha = 0.25f)
                    else -> TvColors.SurfaceElevated
                }
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = when {
                    focused -> TvColors.AccentCyan
                    selected -> TvColors.AccentCyan
                    else -> TvColors.BorderSubtle
                },
                shape = RoundedCornerShape(10.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = if (selected || focused) Color.White else TvColors.TextSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun ProgramDetailDialog(
    channel: Channel,
    program: EpgProgram,
    hasReminder: Boolean,
    onWatchNow: () -> Unit,
    onToggleReminder: () -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try {
            firstFocus.requestFocus()
        } catch (_: Exception) {
        }
    }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xB8040710))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (BuildConfig.IS_MOBILE) 0.90f else 0.48f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(TvColors.Surface)
                    .border(1.5.dp, TvColors.AccentCyan.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                    .clickable(enabled = false, onClick = {})
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "${channel.number}. ${channel.name}",
                    color = TvColors.AccentCyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = program.title,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${timeFmt.format(Date(program.startTimeMs))} – ${timeFmt.format(Date(program.endTimeMs))}",
                    color = TvColors.TextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (program.description.isNotBlank()) {
                    Text(
                        text = program.description,
                        color = TvColors.TextSecondary,
                        fontSize = 14.sp
                    )
                }
                Spacer(Modifier.height(4.dp))
                FocusablePillButton(
                    text = if (hasReminder) "Hatırlatıcıyı Kaldır" else "Hatırlatıcı Kur",
                    icon = if (hasReminder) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                    onClick = onToggleReminder,
                    modifier = Modifier.fillMaxWidth().focusRequester(firstFocus)
                )
                FocusablePillButton(
                    text = "Kanalı Şimdi İzle",
                    icon = Icons.Default.PlayArrow,
                    onClick = onWatchNow,
                    modifier = Modifier.fillMaxWidth()
                )
                FocusablePillButton(
                    text = "Kapat",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
