package com.tvhelper.app

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.os.Looper
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.tvhelper.app.player.warmUpWebViewEngine
import com.tvhelper.app.ui.AppScreen
import com.tvhelper.app.ui.DashboardScreen
import com.tvhelper.app.ui.EpgGuideScreen
import com.tvhelper.app.ui.FocusablePillButton
import com.tvhelper.app.ui.PlayerScreen
import com.tvhelper.app.ui.SettingsScreen
import com.tvhelper.app.ui.TvViewModel
import com.tvhelper.app.ui.theme.TvColors
import com.tvhelper.app.ui.theme.TvProTheme

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_DASHBOARD = "open_dashboard"
    }

    private val viewModel: TvViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        if (intent?.getBooleanExtra(EXTRA_OPEN_DASHBOARD, false) == true) {
            viewModel.openDashboard()
        }

        Looper.myQueue().addIdleHandler {
            warmUpWebViewEngine(this@MainActivity)
            false
        }

        setContent {
            TvProTheme {
                val state by viewModel.uiState.collectAsState()

                if (BuildConfig.IS_MOBILE) {
                    LaunchedEffect(state.screen) {
                        requestedOrientation = when (state.screen) {
                            AppScreen.PLAYER -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (state.screen) {
                        AppScreen.PLAYER -> PlayerScreen(
                            state = state,
                            epgInfo = viewModel.getEpgFor(state.currentChannel),
                            onAutoFailover = { viewModel.onAutoFailover(it) },
                            onAllSourcesFailed = { viewModel.onAllSourcesFailed(it) },
                            onStatusChanged = { st, msg -> viewModel.onPlayerStatusChanged(st, msg) },
                            onVideoResolutionChanged = { viewModel.onVideoResolutionChanged(it) },
                            onAvailableQualitiesChanged = { viewModel.onAvailableQualitiesChanged(it) },
                            onSelectChannel = { viewModel.playChannel(it) },
                            onSelectCategory = { viewModel.selectCategory(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onCycleSource = { viewModel.cycleSourceManually() },
                            onCycleVideoQuality = { viewModel.cycleVideoQuality() },
                            onCyclePictureMode = { viewModel.cyclePictureMode() },
                            onCycleAspectRatio = { viewModel.cycleAspectRatio() },
                            onYoutubeInteractiveNeeded = { viewModel.setYoutubeInteractiveMode(it) },
                            onYoutubeProfileSelected = { viewModel.saveYoutubeProfileIndex(it) },
                            onToggleYoutubeInteractive = { viewModel.setYoutubeInteractiveMode(true) },
                            onPrevChannel = { viewModel.prevChannel() },
                            onNextChannel = { viewModel.nextChannel() },
                            onOpenChannelDrawer = { viewModel.toggleChannelDrawer(true) },
                            onOpenQuickControls = { viewModel.toggleQuickControls(true) },
                            onTapScreen = { viewModel.toggleInfoBarTemporarily() },
                            onDismissQuickControls = { viewModel.toggleQuickControls(false) },
                            onOpenEpgGuide = { viewModel.openEpgGuide() },
                            onOpenDashboard = { viewModel.openDashboard() }
                        )

                        AppScreen.DASHBOARD -> DashboardScreen(
                            state = state,
                            epgLookup = { viewModel.getEpgFor(it) },
                            onSelectChannel = { viewModel.playChannel(it) },
                            onLongPressChannel = { viewModel.openChannelContextMenu(it) },
                            onLaunchApp = { viewModel.launchInstalledApp(it) },
                            onLongPressApp = { viewModel.openAppContextMenu(it) },
                            onReturnToPlayer = { viewModel.openPlayer() },
                            onOpenEpgGuide = { viewModel.openEpgGuide() },
                            onOpenSettings = { viewModel.openSettings() },
                            onDismissContextMenu = { viewModel.dismissContextMenu() },
                            onPinApp = { viewModel.togglePinApp(it) },
                            onStartMoveApp = { viewModel.startMovingApp(it) },
                            onHideApp = { viewModel.hideApp(it) },
                            onAppInfo = { viewModel.openAppInfo(it) },
                            onUninstallApp = { viewModel.uninstallApp(it) },
                            onToggleFavChannel = { viewModel.toggleFavorite(it) },
                            onStartMoveChannel = { viewModel.startMovingChannel(it) },
                            onHideChannel = { viewModel.hideChannel(it) },
                            onDeleteChannel = { viewModel.deleteChannel(it) }
                        )

                        AppScreen.SETTINGS -> SettingsScreen(
                            state = state,
                            onBack = { viewModel.openDashboard() },
                            onToggleAutoBoot = { viewModel.updateAutoStartOnBoot(it) },
                            onToggleStartInPlayer = { viewModel.updateStartInPlayer(it) },
                            onToggleAutoUpdates = { viewModel.updateAutoCheckUpdates(it) },
                            onToggleOverrideHome = { viewModel.updateOverrideHomeButton(it) },
                            onSelectTheme = { viewModel.updateLauncherTheme(it) },
                            onUnhideAll = { viewModel.unhideAllAppsAndChannels() },
                            onCheckUpdate = { viewModel.checkForOtaUpdate(silent = false) },
                            onSyncCloud = { viewModel.syncCloudNow() },
                            onRefreshEpg = { viewModel.refreshEpg() },
                            onSyncOpenTr = { viewModel.syncOpenTurkishM3u() },
                            onResetDefaults = { viewModel.resetDefaults() },
                            onYoutubeSessionChanged = { viewModel.setYouTubeSignedIn(it) },
                            onShowToast = { viewModel.showToast(it) }
                        )

                        AppScreen.EPG_GUIDE -> EpgGuideScreen(
                            state = state,
                            programsLookup = { viewModel.getProgramsFor(it) },
                            onBack = { viewModel.closeEpgGuide() },
                            onSelectChannel = { viewModel.playChannel(it) },
                            onRefreshEpg = { viewModel.refreshEpg() },
                            onToggleReminder = { ch, prog -> viewModel.toggleReminder(ch, prog) }
                        )
                    }

                    // In-app Program Reminder Alert Dialog
                    state.dueReminder?.let { reminder ->
                        val openBtnFocus = remember { FocusRequester() }
                        LaunchedEffect(reminder) {
                            try {
                                openBtnFocus.requestFocus()
                            } catch (_: Exception) {
                            }
                        }
                        Dialog(
                            onDismissRequest = { viewModel.dismissDueReminder() },
                            properties = DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xA8040710)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth(if (BuildConfig.IS_MOBILE) 0.88f else 0.44f)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(TvColors.Surface)
                                        .border(1.5.dp, TvColors.Gold, RoundedCornerShape(20.dp))
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        androidx.compose.material3.Icon(
                                            imageVector = Icons.Default.NotificationsActive,
                                            contentDescription = null,
                                            tint = TvColors.Gold
                                        )
                                        Text(
                                            text = "Program Hatırlatıcısı",
                                            color = TvColors.Gold,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "${reminder.channelName} • ${reminder.programTitle}",
                                        color = Color.White,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Program başlamak üzere. Kanalı açmak ister misiniz?",
                                        color = TvColors.TextSecondary,
                                        fontSize = 13.sp
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        FocusablePillButton(
                                            text = "Kanalı Aç",
                                            icon = Icons.Default.PlayArrow,
                                            onClick = { viewModel.acceptDueReminder() },
                                            modifier = Modifier.weight(1f).focusRequester(openBtnFocus)
                                        )
                                        FocusablePillButton(
                                            text = "Kapat",
                                            icon = Icons.Default.Close,
                                            onClick = { viewModel.dismissDueReminder() },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // OTA Update Modal Dialog (focus strictly trapped inside Dialog!)
                    state.availableUpdate?.let { update ->
                        val updateBtnFocus = remember { FocusRequester() }
                        LaunchedEffect(update) {
                            try {
                                updateBtnFocus.requestFocus()
                            } catch (_: Exception) {
                            }
                        }
                        Dialog(
                            onDismissRequest = { viewModel.dismissUpdateDialog() },
                            properties = DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xB8040710)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    modifier = Modifier
                                        .width(520.dp)
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(TvColors.Surface)
                                        .border(2.dp, TvColors.AccentCyan, RoundedCornerShape(22.dp))
                                        .padding(28.dp)
                                ) {
                                    Text(
                                        text = "TV PRO — Yeni Güncelleme Hazır!",
                                        color = TvColors.AccentCyan,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Sürüm v${update.versionName} (Mevcut: v${BuildConfig.VERSION_NAME})",
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (update.releaseNotes.isNotBlank()) {
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            text = update.releaseNotes,
                                            color = TvColors.TextSecondary,
                                            fontSize = 14.sp
                                        )
                                    }
                                    Spacer(Modifier.height(20.dp))
                                    if (state.isDownloadingUpdate) {
                                        Text(
                                            text = "Yeni APK indiriliyor... %${state.updateDownloadProgress}",
                                            color = Color.White,
                                            fontSize = 14.sp
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        LinearProgressIndicator(
                                            progress = { state.updateDownloadProgress / 100f },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(6.dp)),
                                            color = TvColors.AccentCyan,
                                            trackColor = Color.White.copy(alpha = 0.15f)
                                        )
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                            FocusablePillButton(
                                                text = "Şimdi İndir ve Kur",
                                                icon = Icons.Default.SystemUpdate,
                                                onClick = { viewModel.startOtaDownloadAndInstall() },
                                                modifier = Modifier.focusRequester(updateBtnFocus)
                                            )
                                            FocusablePillButton(
                                                text = "Sonra",
                                                icon = Icons.Default.Close,
                                                onClick = { viewModel.dismissUpdateDialog() }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Toast Pill Overlay
                    state.toastMessage?.let { msg ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 24.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(TvColors.Glass)
                                .border(1.dp, TvColors.AccentCyan, RoundedCornerShape(999.dp))
                                .padding(horizontal = 22.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = msg,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_DASHBOARD, false) ||
            intent.hasCategory(Intent.CATEGORY_HOME)
        ) {
            viewModel.openDashboard()
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh app list when returning from uninstalling an app on TV
        viewModel.refreshInstalledApps()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val state = viewModel.uiState.value
            val keyCode = event.keyCode

            // OTA Dialog takes priority
            if (state.availableUpdate != null) {
                if (keyCode == KeyEvent.KEYCODE_BACK && !state.isDownloadingUpdate) {
                    viewModel.dismissUpdateDialog()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }

            // Long-press context menu
            if (state.contextMenuTarget != null) {
                if (keyCode == KeyEvent.KEYCODE_BACK) {
                    viewModel.dismissContextMenu()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }

            // Live Reorder Mode (Left/Right moves the card, OK/Back saves)
            if (state.movingTarget != null) {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        viewModel.moveActiveTargetBy(-1)
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        viewModel.moveActiveTargetBy(1)
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BACK -> {
                        viewModel.finishMovingMode()
                        return true
                    }
                }
            }

            if (state.screen == AppScreen.PLAYER && !state.showChannelDrawer &&
                keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9
            ) {
                viewModel.onDigitPressed(keyCode - KeyEvent.KEYCODE_0)
                return true
            }

            if (state.screen == AppScreen.PLAYER) {
                if (state.showQuickControls) {
                    if (keyCode == KeyEvent.KEYCODE_BACK) {
                        viewModel.toggleQuickControls(false)
                        return true
                    }
                    return super.dispatchKeyEvent(event)
                } else if (state.youtubeInteractiveMode) {
                    // Let DPAD & OK reach the YouTube TV profile picker WebView!
                    if (keyCode == KeyEvent.KEYCODE_BACK) {
                        viewModel.setYoutubeInteractiveMode(false)
                        return true
                    }
                    return super.dispatchKeyEvent(event)
                } else if (state.showChannelDrawer) {
                    if (keyCode == KeyEvent.KEYCODE_BACK) {
                        viewModel.toggleChannelDrawer(false)
                        return true
                    }
                    if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                        viewModel.toggleQuickControls(true)
                        return true
                    }
                } else {
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> {
                            viewModel.nextChannel()
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                            viewModel.prevChannel()
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT,
                        KeyEvent.KEYCODE_DPAD_CENTER,
                        KeyEvent.KEYCODE_ENTER -> {
                            viewModel.toggleChannelDrawer(true)
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MENU -> {
                            viewModel.toggleQuickControls(true)
                            return true
                        }
                        KeyEvent.KEYCODE_INFO -> {
                            viewModel.showInfoBarTemporarily()
                            return true
                        }
                        KeyEvent.KEYCODE_BACK -> {
                            viewModel.openDashboard()
                            return true
                        }
                    }
                }
            } else if (state.screen == AppScreen.SETTINGS) {
                if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
                    viewModel.openDashboard()
                    return true
                }
            } else if (state.screen == AppScreen.EPG_GUIDE) {
                if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
                    viewModel.closeEpgGuide()
                    return true
                }
            } else if (state.screen == AppScreen.DASHBOARD) {
                if (keyCode == KeyEvent.KEYCODE_BACK && state.currentChannel != null) {
                    viewModel.openPlayer()
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
