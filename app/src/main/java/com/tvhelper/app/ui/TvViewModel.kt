package com.tvhelper.app.ui

import android.app.Application
import android.graphics.Bitmap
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
import com.tvhelper.app.model.InstalledAppInfo
import com.tvhelper.app.model.OtaUpdateInfo
import com.tvhelper.app.model.RemoteCommand
import com.tvhelper.app.player.PlayerStatus
import com.tvhelper.app.server.QrCodeGenerator
import com.tvhelper.app.server.WebAdminServer
import com.tvhelper.app.updater.OtaUpdater
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen {
    PLAYER,
    DASHBOARD,
    SETTINGS
}

data class TvUiState(
    val screen: AppScreen = AppScreen.PLAYER,
    val channels: List<Channel> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val currentChannel: Channel? = null,
    val activeSourceIndex: Int = 0,
    val playerStatus: PlayerStatus = PlayerStatus.LOADING,
    val playerMessage: String? = null,
    val showInfoBar: Boolean = true,
    val showChannelDrawer: Boolean = false,
    val selectedCategory: String = "Tümü",
    val numberBuffer: String = "",
    val epgTick: Int = 0,
    val epgLoading: Boolean = false,
    val webPanelUrl: String = "",
    val qrBitmap: Bitmap? = null,
    val toastMessage: String? = null,
    // OTA Update & Cloud Sync states
    val availableUpdate: OtaUpdateInfo? = null,
    val isDownloadingUpdate: Boolean = false,
    val updateDownloadProgress: Int = 0,
    val isCheckingUpdate: Boolean = false,
    val isSyncingCloud: Boolean = false
) {
    val recentChannels: List<Channel>
        get() {
            val byId = channels.associateBy { it.id }
            val list = settings.recentChannelIds.mapNotNull { byId[it] }
            return if (list.isNotEmpty()) list.take(5) else channels.take(5)
        }

    val favoriteChannels: List<Channel>
        get() = channels.filter { it.isFavorite && !it.isHidden }

    val visibleChannels: List<Channel>
        get() = channels.filter { !it.isHidden }

    val categories: List<String>
        get() = listOf("Tümü", "Favoriler") + visibleChannels.map { it.category }.distinct()
}

class TvViewModel(application: Application) : AndroidViewModel(application) {

    private val channelRepo = ChannelRepository(application)
    val appsRepo = AppsRepository(application)
    private val epgManager = EpgManager()
    private val otaUpdater = OtaUpdater(application)
    private val cloudSyncManager = CloudSyncManager(channelRepo)

    private val _uiState = MutableStateFlow(TvUiState())
    val uiState: StateFlow<TvUiState> = _uiState.asStateFlow()

    private var webServer: WebAdminServer? = null
    private var infoBarJob: Job? = null
    private var numberBufferJob: Job? = null
    private var toastJob: Job? = null

    init {
        loadInitialData()
        startWebServer()
        refreshEpg()
        runStartupCloudSyncAndOtaCheck()
    }

    private fun runStartupCloudSyncAndOtaCheck() {
        viewModelScope.launch {
            delay(2000)
            // 1. Pull newer cloud channels from GitHub if configured
            val synced = cloudSyncManager.syncFromCloud(force = false)
            if (synced > 0) {
                reloadFromStorage()
                showToast("Buluttan $synced kanal senkronize edildi")
            }
            // 2. Check free GitHub Releases OTA update if enabled
            val settings = _uiState.value.settings
            if (settings.autoCheckUpdates && settings.effectiveUpdateUrl().isNotBlank()) {
                checkForOtaUpdate(silent = true)
            }
        }
    }

    private fun loadInitialData() {
        val channels = channelRepo.loadChannels()
        val settings = channelRepo.loadSettings()
        val apps = appsRepo.loadAllApps(settings)
        val startChannel = channels.firstOrNull { it.id == settings.lastChannelId }
            ?: channels.firstOrNull()

        val startScreen = if (settings.startInFullscreenPlayer && startChannel != null) {
            AppScreen.PLAYER
        } else {
            AppScreen.DASHBOARD
        }

        _uiState.update {
            it.copy(
                screen = startScreen,
                channels = channels,
                settings = settings,
                installedApps = apps,
                currentChannel = startChannel,
                activeSourceIndex = 0,
                showInfoBar = true
            )
        }
        scheduleHideInfoBar()
    }

    private fun startWebServer() {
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

    private fun handleRemoteCommand(cmd: RemoteCommand) {
        when (cmd) {
            is RemoteCommand.PlayChannel -> {
                val ch = _uiState.value.channels.firstOrNull { it.id == cmd.channelId }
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
        val updatedCurrent = channels.firstOrNull { it.id == currentId } ?: channels.firstOrNull()
        _uiState.update {
            it.copy(
                channels = channels,
                settings = settings,
                installedApps = apps,
                currentChannel = updatedCurrent
            )
        }
    }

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

    fun playChannel(channel: Channel) {
        val updatedSettings = channelRepo.recordWatchedChannel(channel.id)
        _uiState.update {
            it.copy(
                screen = AppScreen.PLAYER,
                currentChannel = channel,
                activeSourceIndex = 0,
                playerStatus = PlayerStatus.LOADING,
                playerMessage = null,
                settings = updatedSettings,
                showChannelDrawer = false,
                showInfoBar = true
            )
        }
        scheduleHideInfoBar()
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
        _uiState.update { it.copy(activeSourceIndex = nextIndex, showInfoBar = true) }
        scheduleHideInfoBar()
    }

    fun cycleSourceManually() {
        val ch = _uiState.value.currentChannel ?: return
        if (ch.sources.size <= 1) {
            showToast("Bu kanalın tek kaynağı var")
            return
        }
        val next = (_uiState.value.activeSourceIndex + 1) % ch.sources.size
        _uiState.update {
            it.copy(
                activeSourceIndex = next,
                playerStatus = PlayerStatus.LOADING,
                playerMessage = "Kaynak değiştirildi: ${ch.sources[next].label}",
                showInfoBar = true
            )
        }
        scheduleHideInfoBar()
    }

    fun onPlayerStatusChanged(status: PlayerStatus, message: String?) {
        _uiState.update { it.copy(playerStatus = status, playerMessage = message) }
    }

    fun toggleChannelDrawer(show: Boolean? = null) {
        _uiState.update {
            val next = show ?: !it.showChannelDrawer
            it.copy(showChannelDrawer = next, showInfoBar = if (next) false else it.showInfoBar)
        }
    }

    fun showInfoBarTemporarily() {
        _uiState.update { it.copy(showInfoBar = true) }
        scheduleHideInfoBar()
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
        val current = updated.firstOrNull { it.id == _uiState.value.currentChannel?.id }
        _uiState.update { it.copy(channels = updated, currentChannel = current) }
        showToast(if (!channel.isFavorite) "${channel.name} favorilere eklendi" else "${channel.name} favorilerden çıkarıldı")
    }

    fun openDashboard() {
        _uiState.update {
            it.copy(
                screen = AppScreen.DASHBOARD,
                showChannelDrawer = false,
                installedApps = appsRepo.loadAllApps(it.settings)
            )
        }
    }

    fun openPlayer() {
        _uiState.update { it.copy(screen = AppScreen.PLAYER, showInfoBar = true) }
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
                qrBitmap = qr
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

    fun refreshEpg() {
        viewModelScope.launch {
            _uiState.update { it.copy(epgLoading = true) }
            val ok = epgManager.refresh(_uiState.value.settings.epgUrl)
            _uiState.update { it.copy(epgLoading = false, epgTick = it.epgTick + 1) }
            if (ok) showToast("Yayın akışı (EPG) güncellendi")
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
        _uiState.update {
            it.copy(
                channels = channels,
                settings = settings,
                currentChannel = channels.firstOrNull(),
                installedApps = appsRepo.loadAllApps(settings)
            )
        }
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
