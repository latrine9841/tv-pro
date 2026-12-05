package com.tvhelper.app.server

import android.content.Context
import com.tvhelper.app.BuildConfig
import com.tvhelper.app.data.AppsRepository
import com.tvhelper.app.data.ChannelRepository
import com.tvhelper.app.data.DefaultChannels
import com.tvhelper.app.data.M3uParser
import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.InstalledAppDto
import com.tvhelper.app.model.RemoteCommand
import com.tvhelper.app.model.StreamSource
import com.tvhelper.app.model.StreamType
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.UUID

class WebAdminServer(
    private val context: Context,
    private val channelRepo: ChannelRepository,
    private val appsRepo: AppsRepository,
    private val onRemoteCommand: (RemoteCommand) -> Unit,
    port: Int = DEFAULT_PORT
) : NanoHTTPD(port) {

    companion object {
        const val DEFAULT_PORT = 8080

        fun getLocalIpAddress(): String {
            return try {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                while (interfaces.hasMoreElements()) {
                    val intf = interfaces.nextElement()
                    if (!intf.isUp || intf.isLoopback) continue
                    val addrs = intf.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (!addr.isLoopbackAddress && addr is Inet4Address) {
                            val ip = addr.hostAddress ?: continue
                            if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                                return ip
                            }
                        }
                    }
                }
                "127.0.0.1"
            } catch (_: Exception) {
                "127.0.0.1"
            }
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Serializable
    private data class AddOrEditChannelReq(
        val id: String = "",
        val name: String,
        val url: String,
        val backupUrl: String = "",
        val category: String = "Ulusal",
        val logoUrl: String = ""
    )

    @Serializable
    private data class ReorderReq(val ids: List<String>)

    @Serializable
    private data class MoveChannelReq(val id: String, val direction: String)

    @Serializable
    private data class IdReq(val id: String)

    @Serializable
    private data class M3uUrlReq(val url: String, val replace: Boolean = false)

    @Serializable
    private data class M3uTextReq(val content: String, val replace: Boolean = false)

    @Serializable
    private data class AppToggleReq(val packageName: String, val action: String)

    @Serializable
    private data class RemoteReq(val action: String, val target: String = "")

    @Serializable
    private data class SyncSettingsReq(
        val githubRepo: String = "",
        val updateJsonUrl: String = "",
        val cloudSyncUrl: String = "",
        val autoCheckUpdates: Boolean = true
    )

    @Serializable
    private data class StatusDto(
        val appName: String,
        val versionName: String,
        val versionCode: Int,
        val githubRepo: String,
        val updateJsonUrl: String,
        val cloudSyncUrl: String,
        val autoCheckUpdates: Boolean,
        val channelCount: Int
    )

    @Serializable
    private data class ApiMessage(val ok: Boolean, val message: String, val count: Int = 0)

    override fun serve(session: IHTTPSession): Response {
        val uri = session.uri ?: "/"
        val method = session.method

        // Support CORS preflight so Mac/Windows PWA hosted on GitHub Pages can control TV directly on Wi-Fi
        if (method == Method.OPTIONS) {
            return addCors(newFixedLengthResponse(Response.Status.OK, "text/plain", ""))
        }

        val response = try {
            when {
                uri == "/" || uri == "/index.html" -> serveAssetHtml("webpanel/index.html")
                uri == "/api/status" && method == Method.GET -> {
                    val s = channelRepo.loadSettings()
                    jsonResponse(
                        json.encodeToString(
                            StatusDto(
                                appName = "TV PRO",
                                versionName = BuildConfig.VERSION_NAME,
                                versionCode = BuildConfig.VERSION_CODE,
                                githubRepo = s.githubRepo,
                                updateJsonUrl = s.updateJsonUrl,
                                cloudSyncUrl = s.cloudSyncUrl,
                                autoCheckUpdates = s.autoCheckUpdates,
                                channelCount = channelRepo.loadChannels().size
                            )
                        )
                    )
                }
                uri == "/api/settings/sync" && method == Method.POST -> {
                    val req = json.decodeFromString<SyncSettingsReq>(readBody(session))
                    val cur = channelRepo.loadSettings()
                    channelRepo.saveSettings(
                        cur.copy(
                            githubRepo = req.githubRepo.trim(),
                            updateJsonUrl = req.updateJsonUrl.trim(),
                            cloudSyncUrl = req.cloudSyncUrl.trim(),
                            autoCheckUpdates = req.autoCheckUpdates
                        )
                    )
                    onRemoteCommand(RemoteCommand.RefreshData)
                    jsonResponse(json.encodeToString(ApiMessage(true, "Sync ve OTA ayarları kaydedildi")))
                }
                uri == "/api/sync/cloud" && method == Method.POST -> {
                    onRemoteCommand(RemoteCommand.SyncCloudNow)
                    jsonResponse(json.encodeToString(ApiMessage(true, "TV bulut senkronizasyonu başlatıldı")))
                }
                uri == "/api/update/check" && method == Method.POST -> {
                    onRemoteCommand(RemoteCommand.CheckUpdate)
                    jsonResponse(json.encodeToString(ApiMessage(true, "TV güncelleme kontrolü başlatıldı")))
                }
                uri == "/api/channels" && method == Method.GET -> {
                    jsonResponse(json.encodeToString(channelRepo.loadChannels()))
                }
                uri == "/api/channels/add" && method == Method.POST -> {
                    val req = json.decodeFromString<AddOrEditChannelReq>(readBody(session))
                    val channels = channelRepo.loadChannels().toMutableList()
                    val sources = buildSources(req.url, req.backupUrl)
                    val newChannel = Channel(
                        id = "ch_${UUID.randomUUID().toString().take(8)}",
                        number = channels.size + 1,
                        name = req.name.trim().ifBlank { "Yeni Kanal" },
                        category = req.category.trim().ifBlank { "Genel" },
                        logoUrl = req.logoUrl.trim(),
                        sources = sources
                    )
                    channels.add(newChannel)
                    channelRepo.saveChannels(channels)
                    onRemoteCommand(RemoteCommand.RefreshData)
                    jsonResponse(json.encodeToString(ApiMessage(true, "Kanal eklendi")))
                }
                uri == "/api/channels/update" && method == Method.POST -> {
                    val req = json.decodeFromString<AddOrEditChannelReq>(readBody(session))
                    val sources = buildSources(req.url, req.backupUrl)
                    val updated = channelRepo.loadChannels().map { ch ->
                        if (ch.id == req.id) {
                            ch.copy(
                                name = req.name.trim().ifBlank { ch.name },
                                category = req.category.trim().ifBlank { ch.category },
                                logoUrl = req.logoUrl.trim(),
                                sources = if (sources.isNotEmpty()) sources else ch.sources
                            )
                        } else ch
                    }
                    channelRepo.saveChannels(updated)
                    onRemoteCommand(RemoteCommand.RefreshData)
                    jsonResponse(json.encodeToString(ApiMessage(true, "Kanal güncellendi")))
                }
                uri == "/api/channels/replace-all" && method == Method.POST -> {
                    val incoming = json.decodeFromString<List<Channel>>(readBody(session))
                    if (incoming.isNotEmpty()) {
                        channelRepo.saveChannels(incoming)
                        onRemoteCommand(RemoteCommand.RefreshData)
                        jsonResponse(json.encodeToString(ApiMessage(true, "${incoming.size} kanal senkronize edildi", incoming.size)))
                    } else {
                        jsonResponse(json.encodeToString(ApiMessage(false, "Kanal listesi boş")))
                    }
                }
                uri == "/api/channels/reorder" && method == Method.POST -> {
                    val req = json.decodeFromString<ReorderReq>(readBody(session))
                    val current = channelRepo.loadChannels()
                    val byId = current.associateBy { it.id }
                    val ordered = req.ids.mapNotNull { byId[it] } + current.filterNot { it.id in req.ids }
                    channelRepo.saveChannels(ordered)
                    onRemoteCommand(RemoteCommand.RefreshData)
                    jsonResponse(json.encodeToString(ApiMessage(true, "Sıralama kaydedildi")))
                }
                uri == "/api/channels/delete" && method == Method.POST -> {
                    val req = json.decodeFromString<IdReq>(readBody(session))
                    val updated = channelRepo.loadChannels().filterNot { it.id == req.id }
                    channelRepo.saveChannels(updated)
                    onRemoteCommand(RemoteCommand.RefreshData)
                    jsonResponse(json.encodeToString(ApiMessage(true, "Kanal silindi")))
                }
                uri == "/api/channels/favorite" && method == Method.POST -> {
                    val req = json.decodeFromString<IdReq>(readBody(session))
                    val updated = channelRepo.loadChannels().map {
                        if (it.id == req.id) it.copy(isFavorite = !it.isFavorite) else it
                    }
                    channelRepo.saveChannels(updated)
                    onRemoteCommand(RemoteCommand.RefreshData)
                    jsonResponse(json.encodeToString(ApiMessage(true, "Favori güncellendi")))
                }
                uri == "/api/channels/move" && method == Method.POST -> {
                    val req = json.decodeFromString<MoveChannelReq>(readBody(session))
                    val list = channelRepo.loadChannels().toMutableList()
                    val idx = list.indexOfFirst { it.id == req.id }
                    if (idx >= 0) {
                        val target = if (req.direction == "up") idx - 1 else idx + 1
                        if (target in list.indices) {
                            val item = list.removeAt(idx)
                            list.add(target, item)
                            channelRepo.saveChannels(list)
                            onRemoteCommand(RemoteCommand.RefreshData)
                        }
                    }
                    jsonResponse(json.encodeToString(ApiMessage(true, "Sıra güncellendi")))
                }
                uri == "/api/m3u/import-url" && method == Method.POST -> {
                    val req = json.decodeFromString<M3uUrlReq>(readBody(session))
                    val count = runBlocking { channelRepo.importM3uFromUrl(req.url.trim(), req.replace) }
                    onRemoteCommand(RemoteCommand.RefreshData)
                    jsonResponse(json.encodeToString(ApiMessage(true, "$count yeni kanal eklendi", count)))
                }
                uri == "/api/m3u/import-open-tr" && method == Method.POST -> {
                    val count = runBlocking { channelRepo.importM3uFromUrl(DefaultChannels.OPEN_TR_M3U_URL, false) }
                    onRemoteCommand(RemoteCommand.RefreshData)
                    jsonResponse(json.encodeToString(ApiMessage(true, "$count açık TR kanalı eklendi", count)))
                }
                uri == "/api/m3u/import-text" && method == Method.POST -> {
                    val req = json.decodeFromString<M3uTextReq>(readBody(session))
                    val count = channelRepo.importM3uContent(req.content, req.replace)
                    onRemoteCommand(RemoteCommand.RefreshData)
                    jsonResponse(json.encodeToString(ApiMessage(true, "$count yeni kanal eklendi", count)))
                }
                uri == "/api/apps" && method == Method.GET -> {
                    val settings = channelRepo.loadSettings()
                    val apps = appsRepo.loadAllApps(settings, includeHidden = true).map {
                        InstalledAppDto(
                            packageName = it.packageName,
                            label = it.label,
                            isSideloaded = it.isSideloaded,
                            isPinned = it.isPinned,
                            isHidden = it.isHidden
                        )
                    }
                    jsonResponse(json.encodeToString(apps))
                }
                uri == "/api/apps/action" && method == Method.POST -> {
                    val req = json.decodeFromString<AppToggleReq>(readBody(session))
                    val settings = channelRepo.loadSettings()
                    when (req.action) {
                        "pin" -> {
                            val pinned = settings.pinnedAppPackages.toMutableList()
                            if (req.packageName in pinned) pinned.remove(req.packageName) else pinned.add(req.packageName)
                            channelRepo.saveSettings(settings.copy(pinnedAppPackages = pinned))
                            onRemoteCommand(RemoteCommand.RefreshData)
                        }
                        "hide" -> {
                            val hidden = settings.hiddenAppPackages.toMutableList()
                            if (req.packageName in hidden) hidden.remove(req.packageName) else hidden.add(req.packageName)
                            channelRepo.saveSettings(settings.copy(hiddenAppPackages = hidden))
                            onRemoteCommand(RemoteCommand.RefreshData)
                        }
                        "launch" -> {
                            onRemoteCommand(RemoteCommand.LaunchApp(req.packageName))
                        }
                    }
                    jsonResponse(json.encodeToString(ApiMessage(true, "Uygulama işlemi tamamlandı")))
                }
                uri == "/api/remote" && method == Method.POST -> {
                    val req = json.decodeFromString<RemoteReq>(readBody(session))
                    when (req.action) {
                        "play" -> onRemoteCommand(RemoteCommand.PlayChannel(req.target))
                        "next" -> onRemoteCommand(RemoteCommand.NextChannel)
                        "prev" -> onRemoteCommand(RemoteCommand.PrevChannel)
                        "dashboard" -> onRemoteCommand(RemoteCommand.ShowDashboard)
                        "player" -> onRemoteCommand(RemoteCommand.ShowPlayer)
                        "app" -> onRemoteCommand(RemoteCommand.LaunchApp(req.target))
                        "text" -> com.tvhelper.app.ui.RemoteTextBus.sendText(req.target)
                    }
                    jsonResponse(json.encodeToString(ApiMessage(true, "Komut TV'ye gönderildi")))
                }
                uri == "/api/export/json" && method == Method.GET -> {
                    newFixedLengthResponse(
                        Response.Status.OK,
                        "application/json; charset=utf-8",
                        channelRepo.exportBackupJson()
                    ).apply {
                        addHeader("Content-Disposition", "attachment; filename=\"tvpro-yedek.json\"")
                    }
                }
                uri == "/api/export/m3u" && method == Method.GET -> {
                    newFixedLengthResponse(
                        Response.Status.OK,
                        "audio/x-mpegurl; charset=utf-8",
                        M3uParser.export(channelRepo.loadChannels())
                    ).apply {
                        addHeader("Content-Disposition", "attachment; filename=\"tvpro-kanallar.m3u\"")
                    }
                }
                uri == "/api/import/json" && method == Method.POST -> {
                    val ok = channelRepo.importBackupJson(readBody(session))
                    if (ok) onRemoteCommand(RemoteCommand.RefreshData)
                    jsonResponse(
                        json.encodeToString(
                            ApiMessage(ok, if (ok) "Yedek geri yüklendi" else "Geçersiz yedek dosyası")
                        )
                    )
                }
                else -> newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Bulunamadı")
            }
        } catch (e: Exception) {
            newFixedLengthResponse(
                Response.Status.INTERNAL_ERROR,
                "application/json; charset=utf-8",
                json.encodeToString(ApiMessage(false, e.message ?: "Sunucu hatası"))
            )
        }
        return addCors(response)
    }

    private fun buildSources(url: String, backupUrl: String): List<StreamSource> {
        val sources = mutableListOf<StreamSource>()
        if (url.isNotBlank()) {
            val type = if (M3uParser.isYouTubeUrl(url)) StreamType.YOUTUBE_LIVE else StreamType.HLS
            sources.add(StreamSource(url.trim(), type, "Ana Yayın"))
        }
        if (backupUrl.isNotBlank()) {
            val type = if (M3uParser.isYouTubeUrl(backupUrl)) StreamType.YOUTUBE_LIVE else StreamType.HLS
            sources.add(StreamSource(backupUrl.trim(), type, "Yedek Yayın"))
        }
        return sources
    }

    private fun addCors(resp: Response): Response {
        resp.addHeader("Access-Control-Allow-Origin", "*")
        resp.addHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        resp.addHeader("Access-Control-Allow-Headers", "Content-Type")
        return resp
    }

    private fun readBody(session: IHTTPSession): String {
        val map = HashMap<String, String>()
        session.parseBody(map)
        return map["postData"].orEmpty()
    }

    private fun jsonResponse(body: String): Response {
        return newFixedLengthResponse(Response.Status.OK, "application/json; charset=utf-8", body)
    }

    private fun serveAssetHtml(assetPath: String): Response {
        val html = context.assets.open(assetPath).bufferedReader().use { it.readText() }
        return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", html)
    }
}
