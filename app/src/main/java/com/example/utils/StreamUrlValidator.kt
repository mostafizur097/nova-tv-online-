package com.example.utils

import com.example.model.StreamFormat
import java.net.URI
import java.util.Locale

data class StreamValidationResult(
    val isValid: Boolean,
    val normalizedUrl: String = "",
    val detectedFormat: StreamFormat = StreamFormat.UNKNOWN,
    val rejectionReason: String = ""
)

object StreamUrlValidator {

    private const val MAX_URL_LENGTH = 1000
    private val ALLOWED_PORTS = setOf(-1, 80, 443, 8080, 8443, 1935)

    fun validate(rawUrl: String?, allowHttpException: Boolean = false): StreamValidationResult {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return StreamValidationResult(false, rejectionReason = "Stream URL is empty")
        }
        if (trimmed.length > MAX_URL_LENGTH) {
            return StreamValidationResult(false, rejectionReason = "Stream URL exceeds maximum length")
        }
        if (trimmed.any { it.isWhitespace() || it.code < 32 }) {
            return StreamValidationResult(false, rejectionReason = "Stream URL contains invalid whitespace or control characters")
        }

        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return StreamValidationResult(false, rejectionReason = "Malformed stream URL")
        }

        val scheme = uri.scheme?.lowercase(Locale.US).orEmpty()
        when (scheme) {
            "https" -> Unit
            "http" -> {
                if (!allowHttpException) {
                    return StreamValidationResult(
                        false,
                        rejectionReason = "HTTPS is required by default. Enable approved HTTP exceptions to allow HTTP."
                    )
                }
            }
            else -> {
                return StreamValidationResult(
                    false,
                    rejectionReason = "Unsupported or unsafe URL scheme: $scheme"
                )
            }
        }

        if (!uri.userInfo.isNullOrBlank()) {
            return StreamValidationResult(
                false,
                rejectionReason = "Embedded credentials in URL are not permitted"
            )
        }

        val host = uri.host?.lowercase(Locale.US)?.trim().orEmpty()
        if (host.isEmpty() || !host.contains('.')) {
            return StreamValidationResult(false, rejectionReason = "Invalid or missing stream host")
        }

        if (isPrivateOrLocalHost(host)) {
            return StreamValidationResult(
                false,
                rejectionReason = "Local or private network hosts are blocked by security policy"
            )
        }

        if (uri.port !in ALLOWED_PORTS && uri.port <= 0) {
            return StreamValidationResult(false, rejectionReason = "Invalid port in stream URL")
        }

        val format = detectFormat(trimmed)
        return StreamValidationResult(
            isValid = true,
            normalizedUrl = trimmed,
            detectedFormat = format
        )
    }

    fun detectFormat(url: String): StreamFormat {
        val cleanPath = url.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        return when {
            cleanPath.endsWith(".m3u8") || cleanPath.contains("/hls/") || cleanPath.endsWith(".m3u") -> StreamFormat.HLS
            cleanPath.endsWith(".mpd") || cleanPath.contains("/dash/") -> StreamFormat.DASH
            cleanPath.endsWith(".mp4") || cleanPath.endsWith(".m4v") -> StreamFormat.MP4
            cleanPath.endsWith(".ts") -> StreamFormat.MPEG_TS
            else -> StreamFormat.UNKNOWN
        }
    }

    fun sanitizeLogUrl(url: String): String {
        return try {
            val uri = URI(url)
            "${uri.scheme ?: "?"}://${uri.host ?: "?"}${uri.path ?: ""}"
        } catch (_: Exception) {
            "[invalid-url]"
        }
    }

    private fun isPrivateOrLocalHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) return true
        if (host == "::1" || host == "[::1]") return true
        val ipv4Parts = host.split('.')
        if (ipv4Parts.size == 4 && ipv4Parts.all { part -> part.toIntOrNull()?.let { it in 0..255 } == true }) {
            val a = ipv4Parts[0].toInt()
            val b = ipv4Parts[1].toInt()
            return a == 10 ||
                a == 127 ||
                a == 0 ||
                (a == 169 && b == 254) ||
                (a == 172 && b in 16..31) ||
                (a == 192 && b == 168)
        }
        return false
    }
}
