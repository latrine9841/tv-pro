package com.tvhelper.app.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tvhelper.app.BuildConfig
import com.tvhelper.app.HomeAccessibilityService
import com.tvhelper.app.ui.theme.LauncherThemes
import com.tvhelper.app.ui.theme.TvColors

@Composable
fun SettingsScreen(
    state: TvUiState,
    onBack: () -> Unit,
    onToggleAutoBoot: (Boolean) -> Unit,
    onToggleStartInPlayer: (Boolean) -> Unit,
    onToggleAutoUpdates: (Boolean) -> Unit,
    onToggleOverrideHome: (Boolean) -> Unit,
    onSelectTheme: (String) -> Unit,
    onUnhideAll: () -> Unit,
    onCheckUpdate: () -> Unit,
    onSyncCloud: () -> Unit,
    onRefreshEpg: () -> Unit,
    onSyncOpenTr: () -> Unit,
    onResetDefaults: () -> Unit,
    onYoutubeSessionChanged: (Boolean) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    var showYouTubeLogin by remember { mutableStateOf(false) }
    var showHomeInfoDialog by remember { mutableStateOf(false) }
    var sessionTick by remember { mutableStateOf(0) }
    val backButtonFocus = remember { FocusRequester() }

    BackHandler(enabled = !showYouTubeLogin && !showHomeInfoDialog) {
        onBack()
    }

    LaunchedEffect(Unit) {
        if (!BuildConfig.IS_MOBILE) {
            try {
                backButtonFocus.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TvColors.Background)
            .padding(
                horizontal = if (BuildConfig.IS_MOBILE) 16.dp else 44.dp,
                vertical = if (BuildConfig.IS_MOBILE) 16.dp else 24.dp
            )
    ) {
        if (BuildConfig.IS_MOBILE) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FocusablePillButton("Geri", Icons.AutoMirrored.Filled.ArrowBack, onClick = onBack)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "TV PRO — Ayarlar",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "TV PRO v${BuildConfig.VERSION_NAME}  •  Geliştirici: Efe",
                    color = TvColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FocusablePillButton(
                        text = "Geri",
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        onClick = onBack,
                        modifier = Modifier.focusRequester(backButtonFocus)
                    )
                    Spacer(Modifier.width(18.dp))
                    Text(
                        text = "TV PRO — Ayarlar",
                        color = Color.White,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "TV PRO v${BuildConfig.VERSION_NAME}  •  Geliştirici: Efe",
                    color = TvColors.TextSecondary,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(Modifier.height(if (BuildConfig.IS_MOBILE) 14.dp else 20.dp))

        val qrPanelCard: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod
                    .clip(RoundedCornerShape(20.dp))
                    .background(TvColors.Surface)
                    .border(1.dp, TvColors.AccentCyan.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Mac / Windows / Telefon Paneli",
                    color = TvColors.AccentCyan,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Aynı Wi-Fi'dan bu adresi aç veya QR okut; kanalları, uygulamaları ve kumandayı uzaktan yönet.",
                    color = TvColors.TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(14.dp))
                if (state.qrBitmap != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .padding(8.dp)
                    ) {
                        Image(
                            bitmap = state.qrBitmap.asImageBitmap(),
                            contentDescription = "Wi-Fi Panel QR",
                            modifier = Modifier.size(168.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = state.webPanelUrl,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                if (state.settings.githubRepo.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "OTA/Bulut: ${state.settings.githubRepo}",
                        color = TvColors.AccentCyan,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(if (BuildConfig.IS_MOBILE) 0.dp else 26.dp)
        ) {
            if (!BuildConfig.IS_MOBILE) {
                // Left: QR Code & Wi-Fi Panel card (ONLY side-by-side on TV!)
                qrPanelCard(Modifier.width(320.dp))
            }

            // Right (or full-width on Mobile): Scrollable settings list
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .let {
                        if (!BuildConfig.IS_MOBILE) it.focusProperties { left = backButtonFocus } else it
                    },
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Theme Selector
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(TvColors.Surface)
                            .border(1.dp, TvColors.BorderSubtle, RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Text("Launcher Teması (Arka Plan)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(LauncherThemes.all) { theme ->
                                var focused by remember { mutableStateOf(false) }
                                val selected = state.settings.launcherTheme == theme.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (focused) TvColors.AccentCyan else theme.colors.first())
                                        .border(
                                            width = if (focused || selected) 2.dp else 1.dp,
                                            color = if (focused) Color.White else if (selected) TvColors.AccentCyan else TvColors.BorderSubtle,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .onFocusChanged { focused = it.isFocused }
                                        .focusable()
                                        .clickable { onSelectTheme(theme.id) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = theme.label,
                                        color = if (focused) Color(0xFF04101A) else Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                // Home Button Override + Accessibility Shortcut (TV only)
                if (!BuildConfig.IS_MOBILE) {
                    item {
                        SettingsToggleRow(
                            title = "Kumanda Home tuşu her zaman TV PRO'yu açsın",
                            subtitle = "Aşağıdaki 'Erişilebilirlik İznini Aç' butonundan TV PRO'yu 1 kez aktif etmen yeterli",
                            checked = state.settings.overrideHomeButton,
                            onCheckedChange = onToggleOverrideHome
                        )
                    }

                    item {
                        val accessibilityActive = remember(state.screen) {
                            HomeAccessibilityService.isServiceEnabled(context)
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FocusablePillButton(
                                text = if (accessibilityActive) "Home Erişilebilirlik: AKTİF ✓" else "Home Tuşu İznini Aç (KAPALI)",
                                icon = Icons.Default.AccessibilityNew,
                                onClick = {
                                    openAccessibilitySettingsSafely(context, onShowToast)
                                }
                            )
                            FocusablePillButton(
                                text = "Varsayılan Ana Ekran",
                                icon = Icons.Default.Home,
                                onClick = {
                                    if (!openHomeSettingsDirectly(context)) {
                                        showHomeInfoDialog = true
                                    }
                                }
                            )
                            FocusablePillButton(
                                text = "Uygulama İzni / Pil",
                                icon = Icons.Default.Home,
                                onClick = {
                                    val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    if (!launchSafely(context, appDetails)) {
                                        openTvSettingsRoot(context, onShowToast, "Ayarlar → Uygulamalar → TV PRO'yu açın")
                                    }
                                }
                            )
                        }
                    }

                    item {
                        SettingsToggleRow(
                            title = "TV açılınca TV PRO otomatik başlasın",
                            subtitle = "Televizyon açıldığında uygulama otomatik olarak ekrana gelir",
                            checked = state.settings.autoStartOnBoot,
                            onCheckedChange = onToggleAutoBoot
                        )
                    }
                }

                item {
                    SettingsToggleRow(
                        title = "Açılışta direkt son izlenen kanalı aç",
                        subtitle = "Kapalıysa önce TV PRO Launcher (Son 5 Kanal + Uygulamalarım) açılır",
                        checked = state.settings.startInFullscreenPlayer,
                        onCheckedChange = onToggleStartInPlayer
                    )
                }

                item {
                    SettingsToggleRow(
                        title = "Açılışta otomatik OTA güncelleme kontrolü",
                        subtitle = "Yeni APK yayınlandığında USB gerekmeden ekranda güncelleme uyarısı çıkar",
                        checked = state.settings.autoCheckUpdates,
                        onCheckedChange = onToggleAutoUpdates
                    )
                }

                item {
                    Row(
                        modifier = if (BuildConfig.IS_MOBILE) Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()) else Modifier,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FocusablePillButton(
                            text = if (state.isCheckingUpdate) "Kontrol Ediliyor..." else "Güncelleme Kontrol Et",
                            icon = Icons.Default.SystemUpdate,
                            onClick = onCheckUpdate
                        )
                        FocusablePillButton(
                            text = if (state.isSyncingCloud) "Senkronize Ediliyor..." else "Buluttan Çek",
                            icon = Icons.Default.CloudSync,
                            onClick = onSyncCloud
                        )
                        FocusablePillButton(
                            text = if (state.epgLoading) "Yükleniyor..." else "EPG Güncelle",
                            icon = Icons.Default.Refresh,
                            onClick = onRefreshEpg
                        )
                    }
                }

                item {
                    var ytSignedIn by remember(showYouTubeLogin, sessionTick, state.settings.youtubeSignedInFlag) {
                        mutableStateOf(YouTubeSessionHelper.isSignedIn(state.settings))
                    }
                    Row(
                        modifier = if (BuildConfig.IS_MOBILE) Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()) else Modifier,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FocusablePillButton(
                            text = if (ytSignedIn) "YouTube Oturumu: AÇIK ✓" else "YouTube Premium Giriş (KAPALI)",
                            icon = Icons.Default.AccountCircle,
                            onClick = { showYouTubeLogin = true }
                        )
                        FocusablePillButton(
                            text = "YouTube Çıkış Yap",
                            icon = Icons.Default.Logout,
                            onClick = {
                                YouTubeSessionHelper.clearAllSessionCookies()
                                onYoutubeSessionChanged(false)
                                ytSignedIn = false
                                sessionTick++
                                onShowToast("YouTube oturumu ve çerezler tamamen temizlendi")
                            }
                        )
                    }
                }

                item {
                    Row(
                        modifier = if (BuildConfig.IS_MOBILE) Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()) else Modifier,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FocusablePillButton(
                            text = "Gizlenenleri Geri Göster",
                            icon = Icons.Default.Visibility,
                            onClick = onUnhideAll
                        )
                        FocusablePillButton(
                            text = "Açık TR Listeyi Ekle",
                            icon = Icons.Default.CloudDownload,
                            onClick = onSyncOpenTr
                        )
                        FocusablePillButton(
                            text = "Sıfırla",
                            icon = Icons.Default.RestartAlt,
                            onClick = onResetDefaults
                        )
                    }
                }

                if (BuildConfig.IS_MOBILE) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        qrPanelCard(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }

    if (showHomeInfoDialog) {
        Dialog(
            onDismissRequest = { showHomeInfoDialog = false },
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
                        .let { if (BuildConfig.IS_MOBILE) it.fillMaxWidth(0.92f) else it.width(500.dp) }
                        .clip(RoundedCornerShape(20.dp))
                        .background(TvColors.Surface)
                        .border(1.5.dp, TvColors.AccentCyan, RoundedCornerShape(20.dp))
                        .padding(24.dp)
                ) {
                    Text(
                        text = "Varsayılan Ana Ekran (Android TV 10)",
                        color = TvColors.AccentCyan,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Bu TV kutusunda Android TV 10 'Varsayılan Ana Ekran' menüsünü gizler. Home tuşunun TV PRO'yu açması için:\n\n1) 'Home Erişilebilirlik' izninin AKTİF olması yeterlidir.\n2) Eğer buna rağmen açılmıyorsa kutuda Geliştirici Seçenekleri → Ağ Hata Ayıklama üzerinden varsayılan yapılabilir.",
                        color = Color.White,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FocusablePillButton(
                            text = "Erişilebilirliği Aç",
                            icon = Icons.Default.AccessibilityNew,
                            onClick = {
                                showHomeInfoDialog = false
                                openAccessibilitySettingsSafely(context, onShowToast)
                            }
                        )
                        FocusablePillButton(
                            text = "Kapat",
                            icon = Icons.Default.Close,
                            onClick = { showHomeInfoDialog = false }
                        )
                    }
                }
            }
        }
    }

    if (showYouTubeLogin) {
        YouTubeLoginDialog(
            onSessionDetected = {
                onYoutubeSessionChanged(true)
                sessionTick++
            },
            onDismiss = {
                showYouTubeLogin = false
                sessionTick++
                onShowToast(
                    if (YouTubeSessionHelper.isSignedIn(state.settings)) "YouTube oturumu aktif ✓"
                    else "YouTube penceresi kapatıldı"
                )
            }
        )
    }
}

private fun launchSafely(context: Context, intent: Intent): Boolean {
    return try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val resolved = intent.resolveActivity(context.packageManager) ?: return false
        val cls = resolved.className
        // Android TV 10 (e.g. KM1) maps unsupported actions to TvSettings EmptyStubActivity,
        // which opens and immediately toasts "No application can handle this action".
        if (cls.contains("Stub", ignoreCase = true) || cls.contains("Empty", ignoreCase = true)) {
            return false
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

private fun openTvSettingsRoot(context: Context, onShowToast: (String) -> Unit, hint: String) {
    val pm = context.packageManager
    val candidates = listOfNotNull(
        pm.getLeanbackLaunchIntentForPackage("com.android.tv.settings"),
        pm.getLaunchIntentForPackage("com.android.tv.settings"),
        Intent(Settings.ACTION_SETTINGS)
    )
    for (intent in candidates) {
        if (launchSafely(context, intent)) {
            onShowToast(hint)
            return
        }
    }
    onShowToast(hint)
}

/**
 * Android TV 10 boxes (like KM1) route ACTION_ACCESSIBILITY_SETTINGS to EmptyStubActivity.
 * Probe real Accessibility activities first, then fall back cleanly to TV Settings root.
 */
private fun openAccessibilitySettingsSafely(context: Context, onShowToast: (String) -> Unit) {
    val candidates = listOf(
        Intent().setComponent(ComponentName("com.android.tv.settings", "com.android.tv.settings.system.AccessibilityActivity")),
        Intent().setComponent(ComponentName("com.android.tv.settings", "com.android.tv.settings.accessibility.AccessibilityActivity")),
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
        Intent().setComponent(ComponentName("com.android.tv.settings", "com.android.tv.settings.device.DevicePrefActivity"))
    )
    for (intent in candidates) {
        if (launchSafely(context, intent)) return
    }
    openTvSettingsRoot(context, onShowToast, "Cihaz Tercihleri → Erişilebilirlik → TV PRO'yu açın")
}

private fun openHomeSettingsDirectly(context: Context): Boolean {
    val candidates = listOf(
        Intent(Settings.ACTION_HOME_SETTINGS),
        Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
    )
    for (intent in candidates) {
        if (launchSafely(context, intent)) return true
    }
    return false
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(TvColors.Surface)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) TvColors.AccentCyan else TvColors.BorderSubtle,
                shape = RoundedCornerShape(14.dp)
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = TvColors.TextSecondary, fontSize = 11.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF04101A),
                checkedTrackColor = TvColors.AccentCyan
            )
        )
    }
}
