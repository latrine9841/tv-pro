package com.tvhelper.app.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tvhelper.app.data.AppsRepository
import com.tvhelper.app.data.ChannelRepository
import com.tvhelper.app.data.CloudSyncManager
import com.tvhelper.app.data.DefaultChannels
import com.tvhelper.app.data.EpgManager
import com.tvhelper.app.model.AppSettings
import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.ChannelEpgInfo
import com.tvhelper.app.model.EpgProgram
import com.tvhelper.app.model.EpgReminder
import com.tvhelper.app.model.InstalledAppInfo
import com.tvhelper.app.model.OtaUpdateInfo
import com.tvhelper.app.model.RemoteCommand
import com.tvhelper.app.player.AspectRatioMode
import com.tvhelper.app.player.PictureMode
import com.tvhelper.app.player.PlayerStatus
import com.tvhelper.app.player.StreamResolver
import com.tvhelper.app.model.StreamSource
import com.tvhelper.app.model.StreamType
import com.tvhelper.app.server.QrCodeGenerator
import com.tvhelper.app.server.WebAdminServer
import com.tvhelper.app.updater.OtaUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppScreen {
    PLAYER,
    DASHBOARD,
    SETTINGS,
    EPG_GUIDE
}

sealed class ContextMenuTarget {
    data class AppItem(val app: InstalledAppInfo) : ContextMenuTarget()
    data class ChannelItem(val channel: Channel) : ContextMenuTarget()
}

sealed class MovingTarget {
    data class AppItem(val packageName: String, val label: String) : MovingTarget()
    data class ChannelItem(val channelId: String, val name: String) : MovingTarget()
}

data class TvUiState(
    val screen: AppScreen = AppScreen.PLAYER,
    val channels: List<Channel> = emptyList(),
    val visibleChannels: List<Channel> = emptyList(),
    val recentChannels: List<Channel> = emptyList(),
    val favoriteChannels: List<Channel> = emptyList(),
    val categories: List<String> = listOf("Tümü", "Favoriler"),
    val settings: AppSettings = AppSettings(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val appIcons: Map<String, ImageBitmap> = emptyMap(),
    val currentChannel: Channel? = null,
    val activeSourceIndex: Int = 0,
    val playerStatus: PlayerStatus = PlayerStatus.LOADING,
    val playerMessage: String? = null,
    val videoQualityLabel: String = "",
    val availableQualities: List<Int> = emptyList(),
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val showInfoBar: Boolean = true,
    val showChannelDrawer: Boolean = false,
    val showQuickControls: Boolean = false,
    val youtubeInteractiveMode: Boolean = false,
    val selectedCategory: String = "Tümü",
    val numberBuffer: String = "",
    val epgTick: Int = 0,
    val epgLoading: Boolean = false,
    val epgReturnScreen: AppScreen = AppScreen.DASHBOARD,
    val reminders: List<EpgReminder> = emptyList(),
    val dueReminder: EpgReminder? = null,
    val webPanelUrl: String = "",
    val qrBitmap: Bitmap? = null,
    val toastMessage: String? = null,
    // Long-press context menu & live reorder mode
    val contextMenuTarget: ContextMenuTarget? = null,
    val movingTarget: MovingTarget? = null,
    // OTA Update & Cloud Sync states
    val availableUpdate: OtaUpdateInfo? = null,
    val isDownloadingUpdate: Boolean = false,
    val updateDownloadProgress: Int = 0,
    val isCheckingUpdate: Boolean = false,
    val isSyncingCloud: Boolean = false
)

class TvViewModel(application: Application) : AndroidViewModel(application) {

    private val channelRepo = ChannelRepository(application)
    val appsRepo = AppsRepository(application)
    private val epgManager = EpgManager(application)
    private val otaUpdater = OtaUpdater(application)
    private val cloudSyncManager = CloudSyncManager(channelRepo)

    private val _uiState = MutableStateFlow(TvUiState())
    val uiState: StateFlow<TvUiState> = _uiState.asStateFlow()

    private var webServer: WebAdminServer? = null
    private var infoBarJob: Job? = null
    private var numberBufferJob: Job? = null
    private var toastJob: Job? = null
    private var prewarmJob: Job? = null

    init {
        loadInitialData()
        startWebServer()
        viewModelScope.launch {
            if (epgManager.loadCache()) {
                _uiState.update { it.copy(epgTick = it.epgTick + 1) }
            }
            refreshEpg(silent = true)
        }
        startReminderWatcher()
        runStartupCloudSyncAndOtaCheck()
    }

    private fun runStartupCloudSyncAndOtaCheck() {
        viewModelScope.launch {
            delay(2000)
            val synced = cloudSyncManager.syncFromCloud(force = false)
            if (synced > 0) {
                reloadFromStorage()
                showToast("Buluttan $synced kanal senkronize edildi")
            }
            val settings = _uiState.value.settings
            if (settings.autoCheckUpdates && settings.effectiveUpdateUrl().isNotBlank()) {
                checkForOtaUpdate(silent = true)
            }
        }
    }

    private fun buildDerivedState(
        base: TvUiState,
        channels: List<Channel>,
        settings: AppSettings,
        apps: List<InstalledAppInfo>,
        currentChannel: Channel?
    ): TvUiState {
        val visible = channels.filter { !it.isHidden }
        val byId = visible.associateBy { it.id }
        val recents = settings.recentChannelIds.mapNotNull { byId[it] }.ifEmpty { visible.take(5) }.take(5)
        val favorites = visible.filter { it.isFavorite }
        val cats = listOf("Tümü", "Favoriler") + visible.map { it.category }.distinct()
        return base.copy(
            channels = channels,
            visibleChannels = visible,
            recentChannels = recents,
            favoriteChannels = favorites,
            categories = cats,
            settings = settings,
            installedApps = apps,
            currentChannel = currentChannel
        )
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            val (channels, settings) = withContext(Dispatchers.IO) {
                channelRepo.loadChannels() to channelRepo.loadSettings()
            }
            val startChannel = channels.firstOrNull { it.id == settings.lastChannelId && !it.isHidden }
                ?: channels.firstOrNull { !it.isHidden }

            val startScreen = if (settings.startInFullscreenPlayer && startChannel != null) {
                AppScreen.PLAYER
            } else {
                AppScreen.DASHBOARD
            }

            val savedSourceIdx = startChannel?.let { ch ->
                settings.preferredSourceByChannel[ch.id]?.coerceIn(0, (ch.sources.size - 1).coerceAtLeast(0))
            } ?: 0

            _uiState.update {
                buildDerivedState(it, channels, settings, it.installedApps, startChannel).copy(
                    screen = startScreen,
                    activeSourceIndex = savedSourceIdx,
                    showInfoBar = true
                )
            }
            scheduleHideInfoBar()
            if (startChannel != null) {
                prewarmAdjacentChannels(startChannel)
            }

            // Load installed apps & icons off the Main Thread after player/UI is already live
            val apps = withContext(Dispatchers.IO) { appsRepo.loadAllApps(settings) }
            val icons = appsRepo.loadIconsMap(apps)
            _uiState.update {
                it.copy(installedApps = apps, appIcons = icons)
            }
        }
    }

    private fun preloadAppIconsAsync(apps: List<InstalledAppInfo>) {
        viewModelScope.launch {
            val icons = appsRepo.loadIconsMap(apps)
            _uiState.update { it.copy(appIcons = icons) }
        }
    }

    fun refreshInstalledApps() {
        val settings = channelRepo.loadSettings()
        val apps = appsRepo.loadAllApps(settings)
        _uiState.update { it.copy(installedApps = apps, settings = settings) }
        preloadAppIconsAsync(apps)
    }

    private fun startWebServer() {
        viewModelScope.launch(Dispatchers.IO) {
            val ip = WebAdminServer.getLocalIpAddress()
            val url = "http://$ip:${WebAdminServer.DEFAULT_PORT}"
            val qr = QrCodeGenerator.generate(url, 320)
            _uiState.update { it.copy(webPanelUrl = url, qrBitmap = qr) }

            try {
                webServer = WebAdminServer(
                    context = getApplication(),
                    channelRepo = channelRepo,
                    appsRepo = appsRepo,
                    onRemoteCommand = { cmd ->
                        viewModelScope.launch { handleRemoteCommand(cmd) }
                    }
                ).also { it.start() }
            } catch (_: Exception) {
            }
        }
    }

    private fun handleRemoteCommand(cmd: RemoteCommand) {
        when (cmd) {
            is RemoteCommand.PlayChannel -> {
                val ch = _uiState.value.visibleChannels.firstOrNull { it.id == cmd.channelId }
                if (ch != null) playChannel(ch)
            }
            RemoteCommand.NextChannel -> nextChannel()
            RemoteCommand.PrevChannel -> prevChannel()
            RemoteCommand.ShowDashboard -> openDashboard()
            RemoteCommand.ShowPlayer -> openPlayer()
            is RemoteCommand.LaunchApp -> launchInstalledApp(cmd.packageName)
            RemoteCommand.RefreshData -> reloadFromStorage()
            RemoteCommand.CheckUpdate -> checkForOtaUpdate(silent = false)
            RemoteCommand.SyncCloudNow -> syncCloudNow()
        }
    }

    fun reloadFromStorage() {
        val channels = channelRepo.loadChannels()
        val settings = channelRepo.loadSettings()
        val apps = appsRepo.loadAllApps(settings)
        val currentId = _uiState.value.currentChannel?.id
        val updatedCurrent = channels.firstOrNull { it.id == currentId && !it.isHidden }
            ?: channels.firstOrNull { !it.isHidden }
        _uiState.update {
            buildDerivedState(it, channels, settings, apps, updatedCurrent)
        }
        preloadAppIconsAsync(apps)
    }

    // --- Long-press Context Menu & Live Reorder Mode ---

    fun openAppContextMenu(app: InstalledAppInfo) {
        _uiState.update { it.copy(contextMenuTarget = ContextMenuTarget.AppItem(app), movingTarget = null) }
    }

    fun openChannelContextMenu(channel: Channel) {
        _uiState.update { it.copy(contextMenuTarget = ContextMenuTarget.ChannelItem(channel), movingTarget = null) }
    }

    fun dismissContextMenu() {
        _uiState.update { it.copy(contextMenuTarget = null) }
    }

    fun startMovingApp(app: InstalledAppInfo) {
        _uiState.update {
            it.copy(
                contextMenuTarget = null,
                movingTarget = MovingTarget.AppItem(app.packageName, app.label)
            )
        }
        showToast("Sol/Sağ oklarıyla taşı, OK ile kaydet")
    }

    fun startMovingChannel(channel: Channel) {
        _uiState.update {
            it.copy(
                contextMenuTarget = null,
                movingTarget = MovingTarget.ChannelItem(channel.id, channel.name)
            )
        }
        showToast("Sol/Sağ oklarıyla taşı, OK ile kaydet")
    }

    fun finishMovingMode() {
        if (_uiState.value.movingTarget != null) {
            _uiState.update { it.copy(movingTarget = null) }
            showToast("Sıralama kaydedildi")
        }
    }

    fun moveActiveTargetBy(delta: Int) {
        when (val target = _uiState.value.movingTarget) {
            is MovingTarget.AppItem -> {
                val list = _uiState.value.installedApps.map { it.packageName }.toMutableList()
                val idx = list.indexOf(target.packageName)
                val newIdx = (idx + delta).coerceIn(0, list.lastIndex)
                if (idx >= 0 && newIdx != idx) {
                    val pkg = list.removeAt(idx)
                    list.add(newIdx, pkg)
                    val nextSettings = _uiState.value.settings.copy(customAppOrder = list)
                    channelRepo.saveSettings(nextSettings)
                    val reorderedApps = appsRepo.loadAllApps(nextSettings)
                    _uiState.update { it.copy(settings = nextSettings, installedApps = reorderedApps) }
                }
            }
            is MovingTarget.ChannelItem -> {
                val list = _uiState.value.channels.toMutableList()
                val idx = list.indexOfFirst { it.id == target.channelId }
                val newIdx = (idx + delta).coerceIn(0, list.lastIndex)
                if (idx >= 0 && newIdx != idx) {
                    val item = list.removeAt(idx)
                    list.add(newIdx, item)
                    channelRepo.saveChannels(list)
                    val saved = channelRepo.loadChannels()
                    _uiState.update {
                        buildDerivedState(it, saved, it.settings, it.installedApps, it.currentChannel)
                    }
                }
            }
            null -> Unit
        }
    }

    fun togglePinApp(packageName: String) {
        val s = _uiState.value.settings
        val pinned = s.pinnedAppPackages.toMutableList()
        val nowPinned = if (packageName in pinned) {
            pinned.remove(packageName)
            false
        } else {
            pinned.add(0, packageName)
            true
        }
        val next = s.copy(pinnedAppPackages = pinned)
        channelRepo.saveSettings(next)
        val apps = appsRepo.loadAllApps(next)
        _uiState.update { it.copy(settings = next, installedApps = apps, contextMenuTarget = null) }
        showToast(if (nowPinned) "Uygulama başa sabitlendi" else "Sabitleme kaldırıldı")
    }

    fun hideApp(packageName: String) {
        val s = _uiState.value.settings
        val hidden = (s.hiddenAppPackages + packageName).distinct()
        val next = s.copy(hiddenAppPackages = hidden)
        channelRepo.saveSettings(next)
        val apps = appsRepo.loadAllApps(next)
        _uiState.update { it.copy(settings = next, installedApps = apps, contextMenuTarget = null) }
        showToast("Uygulama gizlendi (Ayarlar'dan geri açılabilir)")
    }

    fun uninstallApp(packageName: String) {
        _uiState.update { it.copy(contextMenuTarget = null) }
        appsRepo.uninstallApp(packageName)
    }

    fun openAppInfo(packageName: String) {
        _uiState.update { it.copy(contextMenuTarget = null) }
        appsRepo.openAppInfo(packageName)
    }

    fun hideChannel(channel: Channel) {
        val updated = _uiState.value.channels.map {
            if (it.id == channel.id) it.copy(isHidden = true) else it
        }
        channelRepo.saveChannels(updated)
        val saved = channelRepo.loadChannels()
        _uiState.update {
            buildDerivedState(it, saved, it.settings, it.installedApps, it.currentChannel)
                .copy(contextMenuTarget = null)
        }
        showToast("${channel.name} gizlendi")
    }

    fun deleteChannel(channel: Channel) {
        val updated = _uiState.value.channels.filterNot { it.id == channel.id }
        channelRepo.saveChannels(updated)
        val saved = channelRepo.loadChannels()
        _uiState.update {
            buildDerivedState(it, saved, it.settings, it.installedApps, saved.firstOrNull())
                .copy(contextMenuTarget = null)
        }
        showToast("${channel.name} silindi")
    }

    fun unhideAllAppsAndChannels() {
        val nextSettings = _uiState.value.settings.copy(hiddenAppPackages = emptyList())
        channelRepo.saveSettings(nextSettings)
        val unhiddenChannels = _uiState.value.channels.map { it.copy(isHidden = false) }
        channelRepo.saveChannels(unhiddenChannels)
        reloadFromStorage()
        showToast("Gizlenen tüm uygulama ve kanallar geri getirildi")
    }

    // --- OTA & Cloud Sync ---

    fun checkForOtaUpdate(silent: Boolean = false) {
        viewModelScope.launch {
            val url = _uiState.value.settings.effectiveUpdateUrl()
            if (url.isBlank()) {
                if (!silent) showToast("Önce Web Panel'den GitHub repo adresini gir")
                return@launch
            }
            _uiState.update { it.copy(isCheckingUpdate = true) }
            val info = otaUpdater.checkForUpdate(url)
            _uiState.update { it.copy(isCheckingUpdate = false, availableUpdate = info) }
            if (info == null && !silent) {
                showToast("TV PRO zaten en güncel sürümde")
            }
        }
    }

    fun startOtaDownloadAndInstall() {
        val update = _uiState.value.availableUpdate ?: return
        if (!otaUpdater.canInstallPackages()) {
            showToast("İlk güncelleme için 'Bilinmeyen Kaynaklar' iznini aç")
            otaUpdater.openInstallPermissionSettings()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isDownloadingUpdate = true, updateDownloadProgress = 0) }
            val file = otaUpdater.downloadApk(update.apkUrl) { pct ->
                _uiState.update { it.copy(updateDownloadProgress = pct) }
            }
            _uiState.update { it.copy(isDownloadingUpdate = false) }
            if (file != null) {
                val launched = otaUpdater.launchApkInstaller(file)
                if (!launched) showToast("Kurulum ekranı açılamadı")
            } else {
                showToast("APK indirilemedi, internet bağlantını kontrol et")
            }
        }
    }

    fun dismissUpdateDialog() {
        if (!_uiState.value.isDownloadingUpdate) {
            _uiState.update { it.copy(availableUpdate = null) }
        }
    }

    fun syncCloudNow() {
        viewModelScope.launch {
            val url = _uiState.value.settings.effectiveCloudSyncUrl()
            if (url.isBlank()) {
                showToast("Önce Web Panel'den GitHub repo adresini gir")
                return@launch
            }
            _uiState.update { it.copy(isSyncingCloud = true) }
            val count = cloudSyncManager.syncFromCloud(force = true)
            _uiState.update { it.copy(isSyncingCloud = false) }
            if (count > 0) {
                reloadFromStorage()
                showToast("Buluttan $count kanal senkronize edildi")
            } else {
                showToast("Bulut kanal listesi alınamadı")
            }
        }
    }

    // --- Player & Navigation ---

    fun playChannel(channel: Channel) {
        val updatedSettings = channelRepo.recordWatchedChannel(channel.id)
        val savedSourceIdx = updatedSettings.preferredSourceByChannel[channel.id]
            ?.coerceIn(0, (channel.sources.size - 1).coerceAtLeast(0)) ?: 0
        _uiState.update {
            buildDerivedState(it, it.channels, updatedSettings, it.installedApps, channel).copy(
                screen = AppScreen.PLAYER,
                activeSourceIndex = savedSourceIdx,
                playerStatus = PlayerStatus.LOADING,
                playerMessage = null,
                showChannelDrawer = false,
                showQuickControls = false,
                youtubeInteractiveMode = false,
                contextMenuTarget = null,
                movingTarget = null,
                showInfoBar = true
            )
        }
        scheduleHideInfoBar()
        prewarmAdjacentChannels(channel)
    }

    private fun prewarmAdjacentChannels(current: Channel) {
        prewarmJob?.cancel()
        if (!StreamResolver.isUnmeteredNetwork(getApplication())) return
        val list = _uiState.value.visibleChannels
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == current.id }
        val prefs = _uiState.value.settings.preferredSourceByChannel
        val targets = linkedSetOf<Channel>()
        if (idx >= 0 && list.size >= 2) {
            targets.add(list[(idx + 1).mod(list.size)])
            targets.add(list[if (idx == 0) list.lastIndex else idx - 1])
        }
        // Also keep user's top 3 recent channels warm so switching back is fast!
        _uiState.value.recentChannels.take(3).forEach {
            if (it.id != current.id) targets.add(it)
        }
        prewarmJob = viewModelScope.launch(Dispatchers.IO) {
            StreamResolver.prewarmChannelsParallel(targets.toList(), prefs)
        }
    }

    fun nextChannel() {
        val list = _uiState.value.visibleChannels
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == _uiState.value.currentChannel?.id }
        val next = list[(currentIdx + 1).mod(list.size)]
        playChannel(next)
    }

    fun prevChannel() {
        val list = _uiState.value.visibleChannels
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == _uiState.value.currentChannel?.id }
        val prev = list[(if (currentIdx <= 0) list.size - 1 else currentIdx - 1)]
        playChannel(prev)
    }

    fun onDigitPressed(digit: Int) {
        val newBuf = (_uiState.value.numberBuffer + digit.toString()).take(3)
        _uiState.update { it.copy(numberBuffer = newBuf) }
        numberBufferJob?.cancel()
        numberBufferJob = viewModelScope.launch {
            delay(1300)
            val num = newBuf.toIntOrNull()
            _uiState.update { it.copy(numberBuffer = "") }
            if (num != null) {
                val target = _uiState.value.visibleChannels.firstOrNull { it.number == num }
                if (target != null) {
                    playChannel(target)
                } else {
                    showToast("Kanal $num bulunamadı")
                }
            }
        }
    }

    fun onAutoFailover(nextIndex: Int) {
        // Temporary failover does NOT permanently overwrite user's saved preferred source
        _uiState.update { it.copy(activeSourceIndex = nextIndex, showInfoBar = true) }
        scheduleHideInfoBar()
    }

    fun setYoutubeInteractiveMode(enabled: Boolean) {
        _uiState.update {
            it.copy(
                youtubeInteractiveMode = enabled,
                showQuickControls = if (enabled) false else it.showQuickControls,
                showChannelDrawer = if (enabled) false else it.showChannelDrawer
            )
        }
    }

    fun setYouTubeSignedIn(signedIn: Boolean) {
        val next = _uiState.value.settings.copy(
            youtubeSignedInFlag = signedIn,
            youtubeProfileIndex = if (signedIn) _uiState.value.settings.youtubeProfileIndex else -1
        )
        channelRepo.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
    }

    fun saveYoutubeProfileIndex(index: Int) {
        val safeIdx = index.coerceAtLeast(0)
        val next = _uiState.value.settings.copy(
            youtubeSignedInFlag = true,
            youtubeProfileIndex = safeIdx
        )
        channelRepo.saveSettings(next)
        _uiState.update { it.copy(settings = next, youtubeInteractiveMode = false) }
        showToast("YouTube profili kaydedildi — bir daha sorulmayacak")
    }

    private var healedChannelIds = mutableSetOf<String>()

    fun onAllSourcesFailed(reason: String) {
        val ch = _uiState.value.currentChannel
        if (ch != null && ch.id !in healedChannelIds) {
            healedChannelIds.add(ch.id)
            _uiState.update {
                it.copy(
                    playerStatus = PlayerStatus.LOADING,
                    playerMessage = "Güncel yayın kaynağı aranıyor..."
                )
            }
            viewModelScope.launch {
                val freshUrl = StreamResolver.findFreshHlsFromOpenTr(ch)
                if (freshUrl != null) {
                    val newSource = StreamSource(freshUrl, StreamType.HLS, "Otomatik HLS")
                    val updatedCh = ch.copy(sources = ch.sources + newSource)
                    val updatedList = _uiState.value.channels.map {
                        if (it.id == ch.id) updatedCh else it
                    }
                    channelRepo.saveChannels(updatedList)
                    _uiState.update {
                        buildDerivedState(it, updatedList, it.settings, it.installedApps, updatedCh).copy(
                            activeSourceIndex = updatedCh.sources.lastIndex,
                            playerStatus = PlayerStatus.LOADING,
                            playerMessage = "Güncel yayın bulundu",
                            showInfoBar = true
                        )
                    }
                    scheduleHideInfoBar()
                } else {
                    _uiState.update { it.copy(playerStatus = PlayerStatus.ERROR, playerMessage = reason) }
                }
            }
        } else {
            _uiState.update { it.copy(playerStatus = PlayerStatus.ERROR, playerMessage = reason) }
        }
    }

    fun onVideoResolutionChanged(label: String) {
        _uiState.update { it.copy(videoQualityLabel = label) }
    }

    fun onAvailableQualitiesChanged(heights: List<Int>) {
        _uiState.update { it.copy(availableQualities = heights) }
    }

    fun videoQualityDisplayLabel(): String {
        return when (val m = _uiState.value.settings.videoQualityMode) {
            "auto" -> "Otomatik"
            "max" -> "En Yüksek (1080p–4K)"
            else -> "${m}p Sabit"
        }
    }

    fun cycleVideoQuality() {
        val options = mutableListOf("auto", "max")
        _uiState.value.availableQualities.forEach { h ->
            val s = h.toString()
            if (s !in options) options.add(s)
        }
        val current = _uiState.value.settings.videoQualityMode
        val idx = options.indexOf(current)
        val next = options[(idx + 1) % options.size]
        val nextSettings = _uiState.value.settings.copy(videoQualityMode = next)
        channelRepo.saveSettings(nextSettings)
        _uiState.update { it.copy(settings = nextSettings) }
        val label = when (next) {
            "auto" -> "Otomatik (Hızlı)"
            "max" -> "En Yüksek (1080p–4K)"
            else -> "${next}p"
        }
        showToast("Yayın Kalitesi: $label")
    }

    fun cyclePictureMode() {
        val current = PictureMode.fromId(_uiState.value.settings.pictureMode)
        val next = current.next()
        val nextSettings = _uiState.value.settings.copy(pictureMode = next.id)
        channelRepo.saveSettings(nextSettings)
        _uiState.update { it.copy(settings = nextSettings) }
        showToast("Görüntü Modu: ${next.label}")
    }

    fun cycleAspectRatio() {
        val next = _uiState.value.aspectRatioMode.next()
        _uiState.update { it.copy(aspectRatioMode = next) }
        showToast("Ekran Oranı: ${next.label}")
    }

    fun cycleSourceManually() {
        val ch = _uiState.value.currentChannel ?: return
        if (ch.sources.size <= 1) {
            showToast("Bu kanalın tek kaynağı var")
            return
        }
        val next = (_uiState.value.activeSourceIndex + 1) % ch.sources.size
        val updatedSettings = _uiState.value.settings.copy(
            preferredSourceByChannel = _uiState.value.settings.preferredSourceByChannel + (ch.id to next)
        )
        channelRepo.saveSettings(updatedSettings)
        _uiState.update {
            it.copy(
                settings = updatedSettings,
                activeSourceIndex = next,
                playerStatus = PlayerStatus.LOADING,
                playerMessage = "Kaynak kaydedildi: ${ch.sources[next].label}",
                showInfoBar = true
            )
        }
        showToast("${ch.name} → ${ch.sources[next].label} kaydedildi")
        scheduleHideInfoBar()
    }

    fun onPlayerStatusChanged(status: PlayerStatus, message: String?) {
        _uiState.update { it.copy(playerStatus = status, playerMessage = message) }
    }

    fun toggleChannelDrawer(show: Boolean? = null) {
        _uiState.update {
            val next = show ?: !it.showChannelDrawer
            it.copy(showChannelDrawer = next, showQuickControls = false, showInfoBar = if (next) false else it.showInfoBar)
        }
    }

    fun toggleQuickControls(show: Boolean? = null) {
        _uiState.update {
            val next = show ?: !it.showQuickControls
            it.copy(showQuickControls = next, showChannelDrawer = if (next) false else it.showChannelDrawer)
        }
    }

    fun showInfoBarTemporarily() {
        _uiState.update { it.copy(showInfoBar = true) }
        scheduleHideInfoBar()
    }

    fun toggleInfoBarTemporarily() {
        val current = _uiState.value
        if (current.showChannelDrawer) {
            toggleChannelDrawer(false)
            return
        }
        if (current.showInfoBar) {
            infoBarJob?.cancel()
            _uiState.update { it.copy(showInfoBar = false) }
        } else {
            showInfoBarTemporarily()
        }
    }

    private fun scheduleHideInfoBar() {
        infoBarJob?.cancel()
        infoBarJob = viewModelScope.launch {
            delay(4500)
            _uiState.update { it.copy(showInfoBar = false) }
        }
    }

    fun selectCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun toggleFavorite(channel: Channel) {
        val updated = _uiState.value.channels.map {
            if (it.id == channel.id) it.copy(isFavorite = !it.isFavorite) else it
        }
        channelRepo.saveChannels(updated)
        val saved = channelRepo.loadChannels()
        val current = saved.firstOrNull { it.id == _uiState.value.currentChannel?.id }
        _uiState.update {
            buildDerivedState(it, saved, it.settings, it.installedApps, current)
                .copy(contextMenuTarget = null)
        }
        showToast(if (!channel.isFavorite) "${channel.name} favorilere eklendi" else "${channel.name} favorilerden çıkarıldı")
    }

    fun openDashboard() {
        _uiState.update {
            it.copy(
                screen = AppScreen.DASHBOARD,
                showChannelDrawer = false,
                contextMenuTarget = null,
                movingTarget = null
            )
        }
    }

    fun openPlayer() {
        _uiState.update { it.copy(screen = AppScreen.PLAYER, showInfoBar = true, contextMenuTarget = null, movingTarget = null) }
        scheduleHideInfoBar()
    }

    fun openSettings() {
        val ip = WebAdminServer.getLocalIpAddress()
        val url = "http://$ip:${WebAdminServer.DEFAULT_PORT}"
        val qr = QrCodeGenerator.generate(url, 320)
        _uiState.update {
            it.copy(
                screen = AppScreen.SETTINGS,
                webPanelUrl = url,
                qrBitmap = qr,
                contextMenuTarget = null,
                movingTarget = null
            )
        }
    }

    fun launchInstalledApp(packageName: String) {
        val ok = appsRepo.launchApp(packageName)
        if (!ok) showToast("Uygulama başlatılamadı")
    }

    fun updateAutoStartOnBoot(enabled: Boolean) {
        val next = _uiState.value.settings.copy(autoStartOnBoot = enabled)
        channelRepo.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
    }

    fun updateStartInPlayer(enabled: Boolean) {
        val next = _uiState.value.settings.copy(startInFullscreenPlayer = enabled)
        channelRepo.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
    }

    fun updateAutoCheckUpdates(enabled: Boolean) {
        val next = _uiState.value.settings.copy(autoCheckUpdates = enabled)
        channelRepo.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
    }

    fun updateOverrideHomeButton(enabled: Boolean) {
        val next = _uiState.value.settings.copy(overrideHomeButton = enabled)
        channelRepo.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
    }

    fun updateLauncherTheme(themeId: String) {
        val next = _uiState.value.settings.copy(launcherTheme = themeId)
        channelRepo.saveSettings(next)
        _uiState.update { it.copy(settings = next) }
    }

    fun refreshEpg(silent: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(epgLoading = true) }
            val ok = epgManager.refresh(_uiState.value.settings.epgUrl)
            _uiState.update { it.copy(epgLoading = false, epgTick = it.epgTick + 1) }
            if (ok && !silent) showToast("Yayın akışı (EPG) güncellendi")
        }
    }

    fun openEpgGuide() {
        val current = _uiState.value.screen
        val ret = if (current == AppScreen.EPG_GUIDE) _uiState.value.epgReturnScreen else current
        _uiState.update {
            it.copy(
                screen = AppScreen.EPG_GUIDE,
                epgReturnScreen = ret,
                showChannelDrawer = false,
                showQuickControls = false
            )
        }
    }

    fun closeEpgGuide() {
        val ret = _uiState.value.epgReturnScreen
        val target = if (ret == AppScreen.PLAYER && _uiState.value.currentChannel == null) {
            AppScreen.DASHBOARD
        } else if (ret == AppScreen.EPG_GUIDE) {
            AppScreen.DASHBOARD
        } else {
            ret
        }
        _uiState.update { it.copy(screen = target) }
    }

    fun getProgramsFor(channel: Channel): List<EpgProgram> {
        return epgManager.getProgramsFor(channel.epgId, channel.name)
    }

    fun toggleReminder(channel: Channel, program: EpgProgram) {
        val exists = _uiState.value.reminders.any {
            it.channelId == channel.id && it.startTimeMs == program.startTimeMs
        }
        val nextList = if (exists) {
            _uiState.value.reminders.filterNot {
                it.channelId == channel.id && it.startTimeMs == program.startTimeMs
            }
        } else {
            _uiState.value.reminders + EpgReminder(
                channelId = channel.id,
                channelName = channel.name,
                programTitle = program.title,
                startTimeMs = program.startTimeMs
            )
        }
        _uiState.update { it.copy(reminders = nextList) }
        showToast(if (exists) "Hatırlatıcı kaldırıldı" else "Hatırlatıcı kuruldu: ${program.title}")
    }

    fun dismissDueReminder() {
        _uiState.update { it.copy(dueReminder = null) }
    }

    fun acceptDueReminder() {
        val due = _uiState.value.dueReminder ?: return
        _uiState.update { it.copy(dueReminder = null) }
        val ch = _uiState.value.channels.firstOrNull { it.id == due.channelId }
        if (ch != null) playChannel(ch)
    }

    private fun startReminderWatcher() {
        viewModelScope.launch {
            while (true) {
                delay(15_000)
                val now = System.currentTimeMillis()
                val list = _uiState.value.reminders
                if (list.isEmpty()) continue
                val due = list.firstOrNull { it.startTimeMs <= now + 30_000L }
                if (due != null) {
                    _uiState.update {
                        it.copy(
                            reminders = it.reminders.filterNot { r ->
                                r.channelId == due.channelId && r.startTimeMs == due.startTimeMs
                            },
                            dueReminder = due
                        )
                    }
                }
            }
        }
    }

    fun syncOpenTurkishM3u() {
        viewModelScope.launch {
            showToast("Açık TR listesi indiriliyor...")
            val count = try {
                channelRepo.importM3uFromUrl(DefaultChannels.OPEN_TR_M3U_URL, replaceExisting = false)
            } catch (_: Exception) {
                0
            }
            reloadFromStorage()
            showToast(if (count > 0) "$count yeni kanal eklendi" else "Yeni kanal bulunamadı")
        }
    }

    fun resetDefaults() {
        val (channels, settings) = channelRepo.resetToDefaults()
        val apps = appsRepo.loadAllApps(settings)
        _uiState.update {
            buildDerivedState(it, channels, settings, apps, channels.firstOrNull())
        }
        preloadAppIconsAsync(apps)
        showToast("Varsayılan kanallar geri yüklendi")
    }

    fun getEpgFor(channel: Channel?): ChannelEpgInfo {
        if (channel == null) return ChannelEpgInfo()
        return epgManager.getInfoFor(channel.epgId, channel.name)
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2800)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        try {
            webServer?.stop()
        } catch (_: Exception) {
        }
    }
}
