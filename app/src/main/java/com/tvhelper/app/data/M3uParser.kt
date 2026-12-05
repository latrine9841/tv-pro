package com.tvhelper.app.data

import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.StreamSource
import com.tvhelper.app.model.StreamType
import java.util.UUID

object M3uParser {

    private val attrRegex = Regex("""([\w-]+)="([^"]*)"""")

    fun parse(content: String, startNumber: Int = 100): List<Channel> {
        val lines = content.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val result = mutableListOf<Channel>()

        var pendingName: String? = null
        var pendingLogo = ""
        var pendingGroup = "Genel"
        var pendingEpgId = ""
        var nextNum = startNumber

        for (line in lines) {
            when {
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val attrs = mutableMapOf<String, String>()
                    attrRegex.findAll(line).forEach { match ->
                        attrs[match.groupValues[1].lowercase()] = match.groupValues[2]
                    }
                    pendingLogo = attrs["tvg-logo"].orEmpty()
                    pendingGroup = attrs["group-title"].orEmpty().ifBlank { "Genel" }
                    pendingEpgId = attrs["tvg-id"].orEmpty()
                    pendingName = line.substringAfterLast(",", "").trim().ifBlank {
                        attrs["tvg-name"].orEmpty().ifBlank { "Kanal $nextNum" }
                    }
                }
                line.startsWith("#") -> {
                    // Other directive, ignore
                }
                line.startsWith("http://", ignoreCase = true) ||
                    line.startsWith("https://", ignoreCase = true) -> {
                    val name = pendingName ?: "Kanal $nextNum"
                    val type = if (isYouTubeUrl(line)) StreamType.YOUTUBE_LIVE else StreamType.HLS
                    result.add(
                        Channel(
                            id = "m3u_${UUID.randomUUID().toString().take(8)}",
                            number = nextNum++,
                            name = name,
                            category = pendingGroup,
                            logoUrl = pendingLogo,
                            epgId = pendingEpgId,
                            sources = listOf(StreamSource(url = line, type = type, label = "M3U"))
                        )
                    )
                    pendingName = null
                    pendingLogo = ""
                    pendingGroup = "Genel"
                    pendingEpgId = ""
                }
            }
        }
        return result
    }

    fun export(channels: List<Channel>): String {
        val sb = StringBuilder()
        sb.appendLine("#EXTM3U")
        for (ch in channels) {
            val primary = ch.sources.firstOrNull() ?: continue
            sb.append("#EXTINF:-1 ")
            if (ch.epgId.isNotBlank()) sb.append("""tvg-id="${ch.epgId}" """)
            if (ch.logoUrl.isNotBlank()) sb.append("""tvg-logo="${ch.logoUrl}" """)
            sb.append("""group-title="${ch.category}",""")
            sb.appendLine(ch.name)
            sb.appendLine(primary.url)
        }
        return sb.toString()
    }

    fun isYouTubeUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("youtube.com/") || lower.contains("youtu.be/")
    }
}
