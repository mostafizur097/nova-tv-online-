package com.example.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.utils.M3uPlaylistParser
import com.example.utils.PlaylistParseResult
import com.example.utils.StreamUrlValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class ChannelSourceManager(
    private val context: Context
) {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun importFromUrl(
        playlistUrl: String,
        allowHttpException: Boolean
    ): PlaylistParseResult = withContext(Dispatchers.IO) {
        val validation = StreamUrlValidator.validate(playlistUrl, allowHttpException = allowHttpException)
        if (!validation.isValid) {
            return@withContext PlaylistParseResult(
                channels = emptyList(),
                rejectedCount = 0,
                errorMessage = validation.rejectionReason
            )
        }

        try {
            val request = Request.Builder()
                .url(validation.normalizedUrl)
                .header("User-Agent", "NOVA-TV-Android/1.0")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext PlaylistParseResult(
                        channels = emptyList(),
                        rejectedCount = 0,
                        errorMessage = "HTTP ${response.code}: Unable to fetch playlist"
                    )
                }
                val body = response.body ?: return@withContext PlaylistParseResult(
                    channels = emptyList(),
                    rejectedCount = 0,
                    errorMessage = "Empty playlist response"
                )

                val bytes = body.source().readByteArray().take(MAX_PLAYLIST_BYTES).toByteArray()
                val text = bytes.toString(Charsets.UTF_8)
                M3uPlaylistParser.parse(
                    rawContent = text,
                    sourceName = "Imported M3U (${StreamUrlValidator.sanitizeLogUrl(validation.normalizedUrl)})",
                    allowHttpException = allowHttpException
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch M3U URL ${StreamUrlValidator.sanitizeLogUrl(playlistUrl)}: ${e.message}")
            PlaylistParseResult(
                channels = emptyList(),
                rejectedCount = 0,
                errorMessage = e.localizedMessage ?: "Failed to load M3U playlist"
            )
        }
    }

    suspend fun importFromUri(
        uri: Uri,
        allowHttpException: Boolean
    ): PlaylistParseResult = withContext(Dispatchers.IO) {
        try {
            val contentResolver = context.applicationContext.contentResolver
            val text = contentResolver.openInputStream(uri)?.use { stream ->
                val builder = StringBuilder()
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                    var totalChars = 0
                    var line = reader.readLine()
                    while (line != null && totalChars < MAX_PLAYLIST_CHARS) {
                        builder.append(line).append('\n')
                        totalChars += line.length + 1
                        line = reader.readLine()
                    }
                }
                builder.toString()
            } ?: return@withContext PlaylistParseResult(
                channels = emptyList(),
                rejectedCount = 0,
                errorMessage = "Could not open selected playlist file"
            )

            M3uPlaylistParser.parse(
                rawContent = text,
                sourceName = "Local M3U File",
                allowHttpException = allowHttpException
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read M3U file: ${e.message}")
            PlaylistParseResult(
                channels = emptyList(),
                rejectedCount = 0,
                errorMessage = e.localizedMessage ?: "Invalid playlist file"
            )
        }
    }

    suspend fun verifyStreamReachable(
        streamUrl: String,
        allowHttpException: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val validation = StreamUrlValidator.validate(streamUrl, allowHttpException = allowHttpException)
        if (!validation.isValid) return@withContext false

        try {
            val request = Request.Builder()
                .url(validation.normalizedUrl)
                .head()
                .build()
            httpClient.newCall(request).execute().use { resp ->
                resp.isSuccessful || resp.code in 200..399 || resp.code == 405
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val TAG = "ChannelSourceManager"
        private const val MAX_PLAYLIST_BYTES = 2 * 1024 * 1024
        private const val MAX_PLAYLIST_CHARS = 1_000_000
    }
}
