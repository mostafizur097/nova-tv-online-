package com.example

import androidx.media3.common.PlaybackException
import com.example.model.AppErrorType
import com.example.model.Channel
import com.example.model.FavoriteRecord
import com.example.model.HistoryRecord
import com.example.model.HomeSectionType
import com.example.model.StreamFormat
import com.example.player.NovaPlayerController
import com.example.repository.PublicStreamCatalog
import com.example.utils.ChannelFilterEngine
import com.example.utils.ChannelSearchQuery
import com.example.utils.M3uPlaylistParser
import com.example.utils.StreamUrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaTvUnitTests {

    @Test
    fun `channel model parses stream formats safely`() {
        assertEquals(StreamFormat.HLS, StreamFormat.safeParse("hls"))
        assertEquals(StreamFormat.DASH, StreamFormat.safeParse("DASH"))
        assertEquals(StreamFormat.UNKNOWN, StreamFormat.safeParse("INVALID_FMT"))
        assertEquals(StreamFormat.UNKNOWN, StreamFormat.safeParse(null))

        val ch = Channel(id = "c1", name = "News", streamFormat = "MPEG_TS")
        assertEquals(StreamFormat.MPEG_TS, ch.parsedFormat)

        val fav = FavoriteRecord(
            id = "c1",
            userId = "u1",
            channelId = "c1",
            channelName = "News",
            country = "Bangladesh",
            language = "Bengali",
            category = "News",
            streamUrl = "https://example.com/live.m3u8",
            streamFormat = "HLS",
            sourceName = "Official"
        )
        assertEquals("News", fav.toChannel().name)
        assertEquals("Bangladesh", fav.toChannel().country)

        val hist = HistoryRecord(
            id = "c2",
            userId = "u1",
            channelId = "c2",
            channelName = "Sports",
            country = "International",
            category = "Sports",
            streamUrl = "https://example.com/sports.mpd",
            streamFormat = "DASH"
        )
        assertEquals(StreamFormat.DASH, hist.toChannel().parsedFormat)
    }

    @Test
    fun `stream url validator enforces https by default and blocks unsafe or private hosts`() {
        val validHls = StreamUrlValidator.validate("https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8")
        assertTrue(validHls.isValid)
        assertEquals(StreamFormat.HLS, validHls.detectedFormat)

        val validDash = StreamUrlValidator.validate("https://demo.unified-streaming.com/video/stream.mpd")
        assertTrue(validDash.isValid)
        assertEquals(StreamFormat.DASH, validDash.detectedFormat)

        val blockedHttp = StreamUrlValidator.validate("http://example.com/live.m3u8", allowHttpException = false)
        assertFalse(blockedHttp.isValid)

        val allowedHttp = StreamUrlValidator.validate("http://example.com/live.m3u8", allowHttpException = true)
        assertTrue(allowedHttp.isValid)

        assertFalse(StreamUrlValidator.validate("file:///etc/passwd").isValid)
        assertFalse(StreamUrlValidator.validate("javascript:alert(1)").isValid)
        assertFalse(StreamUrlValidator.validate("https://127.0.0.1/live.m3u8").isValid)
        assertFalse(StreamUrlValidator.validate("https://192.168.1.10/live.m3u8").isValid)
        assertFalse(StreamUrlValidator.validate("https://10.0.0.5/live.m3u8").isValid)
        assertFalse(StreamUrlValidator.validate("https://user:secret@example.com/live.m3u8").isValid)
    }

    @Test
    fun `m3u playlist parser extracts metadata, deduplicates, and rejects invalid entries`() {
        val sampleM3u = """
            #EXTM3U
            #EXTINF:-1 tvg-logo="https://example.com/logo.png" tvg-country="Bangladesh" tvg-language="Bengali" group-title="News",Public News BD
            https://example.com/news.m3u8
            #EXTINF:-1 group-title="Sports",Insecure Channel
            http://example.com/insecure.m3u8
            #EXTINF:-1 group-title="Movies",Open Cinema DASH
            https://example.com/cinema.mpd
            #EXTINF:-1 group-title="Movies",Duplicate Cinema
            https://example.com/cinema.mpd
        """.trimIndent()

        val result = M3uPlaylistParser.parse(sampleM3u, allowHttpException = false)
        assertTrue(result.isSuccess)
        assertEquals(2, result.channels.size)
        assertEquals(2, result.rejectedCount)

        val first = result.channels[0]
        assertEquals("Public News BD", first.name)
        assertEquals("Bangladesh", first.country)
        assertEquals("Bengali", first.language)
        assertEquals("News", first.category)
        assertEquals(StreamFormat.HLS.name, first.streamFormat)

        val emptyResult = M3uPlaylistParser.parse("   ")
        assertFalse(emptyResult.isSuccess)
    }

    @Test
    fun `channel filter engine supports search, favorites, sorting, and 15 dashboard sections`() {
        val catalog = PublicStreamCatalog.verifiedPublicChannels
        val favIds = setOf(catalog.first().id)

        val filtered = ChannelFilterEngine.filterChannels(
            channels = catalog,
            favoriteIds = favIds,
            query = ChannelSearchQuery(favoritesOnly = true, sortAlphabetically = true)
        )
        assertEquals(1, filtered.size)
        assertEquals(catalog.first().id, filtered.first().id)

        val sections = ChannelFilterEngine.buildDashboardSections(
            allChannels = catalog,
            historyChannels = listOf(catalog.first()),
            favoriteChannels = listOf(catalog.first())
        )
        assertEquals(15, sections.size)
        assertEquals(HomeSectionType.FEATURED_LIVE_TV, sections.first().type)
        assertEquals(HomeSectionType.FAVORITE_CHANNELS, sections.last().type)

        val emptySections = ChannelFilterEngine.buildDashboardSections(
            allChannels = emptyList(),
            historyChannels = emptyList(),
            favoriteChannels = emptyList()
        )
        assertEquals(15, emptySections.size)
        assertTrue(emptySections.all { it.channels.isEmpty() })
    }

    @Test
    fun `player error mapper categorizes network and unsupported format errors`() {
        assertEquals(
            AppErrorType.STREAM_UNAVAILABLE,
            NovaPlayerController.mapPlaybackErrorCode(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)
        )
        assertEquals(
            AppErrorType.UNSUPPORTED_FORMAT,
            NovaPlayerController.mapPlaybackErrorCode(PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED)
        )
        assertEquals(
            AppErrorType.PLAYBACK_FAILED,
            NovaPlayerController.mapPlaybackErrorCode(PlaybackException.ERROR_CODE_UNSPECIFIED)
        )
    }
}
