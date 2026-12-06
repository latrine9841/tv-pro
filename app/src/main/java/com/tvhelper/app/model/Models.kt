package com.tvhelper.app.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class StreamType {
    HLS,          // .m3u8 / .mpd / direct stream played by Media3 ExoPlayer
    YOUTUBE_LIVE, // Official YouTube channel live URL played via WebView / live embed
    WEB_PAGE      // Official broadcaster live web page played via WebView fullscreen
}

@Immutable
@Serializable
data class StreamSource(
    val url: String,
    val type: StreamType = StreamType.HLS,
    val label: String = "Ana Yayın"
)

@Immutable
@Serializable
data class Channel(
    val id: String,
    val number: Int,
    val name: String,
    val category: String = "Ulusal",
    val logoUrl: String = "",
    val epgId: String = "",
    val sources: List<StreamSource> = emptyList(),
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false
)

@Immutable
@Serializable
data class EpgProgram(
    val channelId: String,
    val title: String,
    val description: String = "",
    val startTimeMs: Long,
    val endTimeMs: Long
) {
    fun progressAt(nowMs: Long): Float {
        if (endTimeMs <= startTimeMs) return 0f
        return ((nowMs - startTimeMs).toFloat() / (endTimeMs - startTimeMs).toFloat()).coerceIn(0f, 1f)
    }
}

@Immutable
data class ChannelEpgInfo(
    val current: EpgProgram? = null,
    val next: EpgProgram? = null
)

@Immutable
data class EpgReminder(
    val channelId: String,
    val channelName: String,
    val programTitle: String,
    val startTimeMs: Long
)

@Immutable
@Serializable
data class AppSettings(
    val autoStartOnBoot: Boolean = false,
    val startInFullscreenPlayer: Boolean = true,
    val epgUrl: String = "https://iptv-org.github.io/epg/guides/tr/digiturk.com.tr.epg.xml",
    val lastChannelId: String = "trt1",
    val recentChannelIds: List<String> = listOf("trt1", "trthaber", "atv", "kanald", "trtspor"),
    val pinnedAppPackages: List<String> = emptyList(),
    val hiddenAppPackages: List<String> = emptyList(),
    val customAppOrder: List<String> = emptyList(),
    val preferredSourceByChannel: Map<String, Int> = emptyMap(),
    val videoQualityMode: String = "auto",  // "auto", "max", or height like "1080", "720"
    val pictureMode: String = "normal",     // "normal", "sharp_hd", "vivid"
    val launcherTheme: String = "aurora",  // aurora, oled, ocean, graphite, crimson
    val overrideHomeButton: Boolean = true,
    // Free GitHub OTA & Cloud Sync settings (editable anytime from Web Panel / Mac / Windows!)
    val githubRepo: String = "latrine9841/tv-pro",
    val updateJsonUrl: String = "",       // optional custom update.json URL; auto-derived from githubRepo if blank
    val cloudSyncUrl: String = "",        // optional custom channels-sync.json URL; auto-derived from githubRepo if blank
    val autoCheckUpdates: Boolean = true,
    val lastCloudSyncMs: Long = 0L,
    val youtubeSignedInFlag: Boolean = false,
    val youtubeProfileIndex: Int = -1,
    val streamMigrationVersion: Int = 0
) {
    fun effectiveUpdateUrl(): String {
        if (updateJsonUrl.isNotBlank()) return updateJsonUrl.trim()
        val repo = githubRepo.trim().trim('/')
        return if (repo.contains("/")) {
            "https://raw.githubusercontent.com/$repo/main/update.json"
        } else {
            ""
        }
    }

    fun effectiveCloudSyncUrl(): String {
        if (cloudSyncUrl.isNotBlank()) return cloudSyncUrl.trim()
        val repo = githubRepo.trim().trim('/')
        return if (repo.contains("/")) {
            "https://raw.githubusercontent.com/$repo/main/channels-sync.json"
        } else {
            ""
        }
    }
}

@Serializable
data class OtaUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String = ""
)

@Serializable
data class CloudChannelsPayload(
    val updatedAt: Long = 0L,
    val channels: List<Channel> = emptyList()
)

@Serializable
data class InstalledAppDto(
    val packageName: String,
    val label: String,
    val isSideloaded: Boolean,
    val isPinned: Boolean,
    val isHidden: Boolean
)

@Immutable
data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isSideloaded: Boolean,
    val isPinned: Boolean,
    val isHidden: Boolean
)

@Serializable
data class BackupPayload(
    val channels: List<Channel>,
    val settings: AppSettings
)

sealed class RemoteCommand {
    data class PlayChannel(val channelId: String) : RemoteCommand()
    data object NextChannel : RemoteCommand()
    data object PrevChannel : RemoteCommand()
    data object ShowDashboard : RemoteCommand()
    data object ShowPlayer : RemoteCommand()
    data class LaunchApp(val packageName: String) : RemoteCommand()
    data object RefreshData : RemoteCommand()
    data object CheckUpdate : RemoteCommand()
    data object SyncCloudNow : RemoteCommand()
}
