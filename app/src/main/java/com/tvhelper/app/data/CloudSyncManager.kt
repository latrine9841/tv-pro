package com.tvhelper.app.data

import com.tvhelper.app.model.CloudChannelsPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class CloudSyncManager(private val channelRepo: ChannelRepository) {

    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /**
     * Pulls channels-sync.json from GitHub (or custom URL).
     * If force=true or remote updatedAt > local lastCloudSyncMs, replaces local channel list.
     * Returns number of synced channels, or -1 if no update / failed.
     */
    suspend fun syncFromCloud(force: Boolean = false): Int = withContext(Dispatchers.IO) {
        val settings = channelRepo.loadSettings()
        val url = settings.effectiveCloudSyncUrl()
        if (url.isBlank()) return@withContext -1

        try {
            val sep = if (url.contains("?")) "&t=" else "?t="
            val req = Request.Builder()
                .url("$url$sep${System.currentTimeMillis()}")
                .header("User-Agent", "TVPRO/1.0")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext -1
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@withContext -1

                val payload = json.decodeFromString<CloudChannelsPayload>(body)
                if (payload.channels.isEmpty()) return@withContext -1

                if (force || payload.updatedAt > settings.lastCloudSyncMs) {
                    channelRepo.saveChannels(payload.channels)
                    channelRepo.saveSettings(
                        settings.copy(lastCloudSyncMs = maxOf(payload.updatedAt, System.currentTimeMillis()))
                    )
                    payload.channels.size
                } else {
                    0
                }
            }
        } catch (_: Exception) {
            -1
        }
    }
}
