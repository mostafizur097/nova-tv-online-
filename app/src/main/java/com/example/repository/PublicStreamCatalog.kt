package com.example.repository

import com.example.model.Channel
import com.example.model.StreamFormat
import com.google.firebase.Timestamp

/**
 * Curated directory of officially published, publicly accessible, royalty-free
 * adaptive & progressive sample broadcast streams.
 * No DRM-protected, paywalled, or unauthorized IPTV feeds are included.
 */
object PublicStreamCatalog {

    private val baseTimestamp = Timestamp(1735689600L, 0)

    val verifiedPublicChannels: List<Channel> = listOf(
        Channel(
            id = "pub_mux_adaptive_hd",
            name = "NOVA Showcase Live (HLS)",
            logoUrl = "",
            country = "International",
            language = "English",
            category = "Entertainment",
            streamUrl = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
            streamFormat = StreamFormat.HLS.name,
            sourceName = "Mux Public Test Stream",
            sourceAttribution = "Mux Inc. — Open HLS Multi-Bitrate Test Feed",
            active = true,
            featured = true,
            popular = true,
            lastVerifiedAt = baseTimestamp,
            createdAt = baseTimestamp,
            updatedAt = baseTimestamp
        ),
        Channel(
            id = "pub_apple_bipbop_adv",
            name = "BipBop Multi-Audio & Subtitles",
            logoUrl = "",
            country = "United States",
            language = "English",
            category = "Educational TV",
            streamUrl = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8",
            streamFormat = StreamFormat.HLS.name,
            sourceName = "Apple Developer HLS",
            sourceAttribution = "Apple Inc. — Public fMP4 HLS Reference Stream",
            active = true,
            featured = true,
            popular = true,
            lastVerifiedAt = baseTimestamp,
            createdAt = baseTimestamp,
            updatedAt = baseTimestamp
        ),
        Channel(
            id = "pub_unified_dash_tos",
            name = "Cinema Open Stream (DASH)",
            logoUrl = "",
            country = "Netherlands",
            language = "English",
            category = "Movies",
            streamUrl = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.mpd",
            streamFormat = StreamFormat.DASH.name,
            sourceName = "Unified Streaming & Blender",
            sourceAttribution = "Blender Foundation (CC-BY) via Unified Streaming Demo",
            active = true,
            featured = true,
            popular = true,
            lastVerifiedAt = baseTimestamp,
            createdAt = baseTimestamp,
            updatedAt = baseTimestamp
        ),
        Channel(
            id = "pub_unified_hls_tos",
            name = "Sci-Fi Open Cinema (HLS)",
            logoUrl = "",
            country = "International",
            language = "English",
            category = "Movies",
            streamUrl = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
            streamFormat = StreamFormat.HLS.name,
            sourceName = "Unified Streaming Demo",
            sourceAttribution = "Blender Foundation (CC-BY) HLS Public Feed",
            active = true,
            featured = false,
            popular = true,
            lastVerifiedAt = baseTimestamp,
            createdAt = baseTimestamp,
            updatedAt = baseTimestamp
        ),
        Channel(
            id = "pub_apple_bipbop_16x9",
            name = "Broadcast Reference 16:9",
            logoUrl = "",
            country = "International",
            language = "English",
            category = "News",
            streamUrl = "https://devstreaming-cdn.apple.com/videos/streaming/examples/bipbop_16x9/bipbop_16x9_variant.m3u8",
            streamFormat = StreamFormat.HLS.name,
            sourceName = "Apple Developer HLS",
            sourceAttribution = "Apple Inc. — Public 16:9 Multi-Variant HLS Stream",
            active = true,
            featured = false,
            popular = true,
            lastVerifiedAt = baseTimestamp,
            createdAt = baseTimestamp,
            updatedAt = baseTimestamp
        ),
        Channel(
            id = "pub_blender_bbb_mp4",
            name = "Animation Open Theater",
            logoUrl = "",
            country = "Netherlands",
            language = "English",
            category = "Entertainment",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            streamFormat = StreamFormat.MP4.name,
            sourceName = "Blender Open Movie",
            sourceAttribution = "Big Buck Bunny — Blender Foundation (CC-BY 3.0)",
            active = true,
            featured = false,
            popular = true,
            lastVerifiedAt = baseTimestamp,
            createdAt = baseTimestamp,
            updatedAt = baseTimestamp
        ),
        Channel(
            id = "pub_blender_elephants_dream",
            name = "Creative Arts & Documentary",
            logoUrl = "",
            country = "Netherlands",
            language = "English",
            category = "Documentary",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            streamFormat = StreamFormat.MP4.name,
            sourceName = "Blender Open Movie",
            sourceAttribution = "Elephants Dream — Blender Foundation (CC-BY 2.5)",
            active = true,
            featured = false,
            popular = false,
            lastVerifiedAt = baseTimestamp,
            createdAt = baseTimestamp,
            updatedAt = baseTimestamp
        ),
        Channel(
            id = "pub_blender_sintel_mp4",
            name = "Sintel Feature Film",
            logoUrl = "",
            country = "International",
            language = "English",
            category = "Movies",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            streamFormat = StreamFormat.MP4.name,
            sourceName = "Blender Open Movie",
            sourceAttribution = "Sintel — Blender Foundation (CC-BY 3.0)",
            active = true,
            featured = false,
            popular = false,
            lastVerifiedAt = baseTimestamp,
            createdAt = baseTimestamp,
            updatedAt = baseTimestamp
        )
    )
}
