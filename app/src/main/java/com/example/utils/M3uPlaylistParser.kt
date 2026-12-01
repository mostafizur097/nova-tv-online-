package com.example.utils

import com.example.model.Channel
import java.security.MessageDigest

data class PlaylistParseResult(
    val channels: List<Channel>,
    val rejectedCount: Int,
    val errorMessage: String? = null
) {
    val isSuccess: Boolean
        get() = errorMessage == null && channels.isNotEmpty()
}

object M3uPlaylistParser {

    private const val MAX_PLAYLIST_CHANNELS = 300
    private val ATTR_REGEX = Regex("""([a-zA-Z0-9\-_]+)="([^"]*)"""")

    fun parse(
        rawContent: String,
        sourceName: String = "User M3U Playlist",
        allowHttpException: Boolean = false
    ): PlaylistParseResult {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) {
            return PlaylistParseResult(emptyList(), 0, "Playlist content is empty")
        }

        val lines = trimmed.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        if (lines.isEmpty()) {
            return PlaylistParseResult(emptyList(), 0, "Playlist contains no lines")
        }

        val hasExtM3uHeader = lines.first().startsWith("#EXTM3U", ignoreCase = true)
        val hasAnyStreamLine = lines.any { !it.startsWith("#") }
        if (!hasExtM3uHeader && !hasAnyStreamLine) {
            return PlaylistParseResult(emptyList(), 0, "Invalid M3U playlist format")
        }

        val parsedChannels = mutableListOf<Channel>()
        val seenUrls = hashSetOf<String>()
        var rejectedCount = 0

        var pendingName = ""
        var pendingLogo = ""
        var pendingCountry = "International"
        var pendingLanguage = "English"
        var pendingCategory = "Entertainment"

        for (line in lines) {
            if (parsedChannels.size >= MAX_PLAYLIST_CHANNELS) break

            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val attrs = mutableMapOf<String, String>()
                ATTR_REGEX.findAll(line).forEach { match ->
                    attrs[match.groupValues[1].lowercase()] = match.groupValues[2].trim()
                }
                val commaIdx = line.lastIndexOf(',')
                val rawTitle = if (commaIdx >= 0 && commaIdx < line.length - 1) {
                    line.substring(commaIdx + 1).trim()
                } else ""

                pendingName = rawTitle.ifBlank { attrs["tvg-name"].orEmpty() }.take(100)
                pendingLogo = validateOptionalLogoUrl(attrs["tvg-logo"].orEmpty())
                pendingCountry = attrs["tvg-country"].orEmpty().ifBlank { "International" }.take(80)
                pendingLanguage = attrs["tvg-language"].orEmpty().ifBlank { "English" }.take(60)
                pendingCategory = mapCategory(attrs["group-title"].orEmpty()).take(60)
            } else if (!line.startsWith("#")) {
                val validation = StreamUrlValidator.validate(line, allowHttpException = allowHttpException)
                if (validation.isValid && seenUrls.add(validation.normalizedUrl)) {
                    val channelName = pendingName.ifBlank {
                        inferNameFromUrl(validation.normalizedUrl)
                    }
                    val id = "imp_${sha256Short(validation.normalizedUrl)}"
                    parsedChannels.add(
                        Channel(
                            id = id,
                            name = channelName,
                            logoUrl = pendingLogo,
                            country = pendingCountry,
                            language = pendingLanguage,
                            category = pendingCategory,
                            streamUrl = validation.normalizedUrl,
                            streamFormat = validation.detectedFormat.name,
                            sourceName = sourceName.take(100),
                            sourceAttribution = "User-imported legal M3U stream",
                            active = true,
                            featured = false,
                            popular = false,
                            userImported = true
                        )
                    )
                } else {
                    rejectedCount++
                }
                pendingName = ""
                pendingLogo = ""
                pendingCountry = "International"
                pendingLanguage = "English"
                pendingCategory = "Entertainment"
            }
        }

        if (parsedChannels.isEmpty()) {
            return PlaylistParseResult(
                channels = emptyList(),
                rejectedCount = rejectedCount,
                errorMessage = "No valid HTTPS/authorized stream URLs found in playlist"
            )
        }

        return PlaylistParseResult(
            channels = parsedChannels,
            rejectedCount = rejectedCount,
            errorMessage = null
        )
    }

    private fun validateOptionalLogoUrl(url: String): String {
        if (url.isBlank()) return ""
        val validation = StreamUrlValidator.validate(url, allowHttpException = false)
        return if (validation.isValid) validation.normalizedUrl.take(500) else ""
    }

    private fun mapCategory(rawGroup: String): String {
        val g = rawGroup.trim()
        if (g.isEmpty()) return "Entertainment"
        return when {
            g.contains("news", ignoreCase = true) -> "News"
            g.contains("sport", ignoreCase = true) -> "Sports"
            g.contains("movie", ignoreCase = true) || g.contains("cinema", ignoreCase = true) -> "Movies"
            g.contains("music", ignoreCase = true) -> "Music"
            g.contains("doc", ignoreCase = true) || g.contains("science", ignoreCase = true) -> "Documentary"
            g.contains("edu", ignoreCase = true) -> "Educational TV"
            g.contains("relig", ignoreCase = true) || g.contains("cultur", ignoreCase = true) -> "Religious & Cultural TV"
            g.contains("bangla", ignoreCase = true) || g.contains("bd", ignoreCase = true) -> "Bangladesh TV"
            else -> g
        }
    }

    private fun inferNameFromUrl(url: String): String {
        val segment = url.substringBefore('?').substringAfterLast('/').substringBefore('.')
        return segment.replace('_', ' ').replace('-', ' ').ifBlank { "Live Stream" }.take(100)
    }

    private fun sha256Short(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.take(8).joinToString("") { "%02x".format(it) }
    }
}
