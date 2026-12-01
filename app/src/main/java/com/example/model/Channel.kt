package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StreamFormat {
    HLS,
    DASH,
    MP4,
    MPEG_TS,
    UNKNOWN;

    companion object {
        fun safeParse(raw: String?): StreamFormat {
            if (raw.isNullOrBlank()) return UNKNOWN
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: UNKNOWN
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Channel(
    @DocumentId val id: String = "",
    val name: String = "",
    val logoUrl: String = "",
    val country: String = "International",
    val language: String = "English",
    val category: String = "News",
    val streamUrl: String = "",
    val streamFormat: String = StreamFormat.HLS.name,
    val sourceName: String = "Public Broadcast",
    val sourceAttribution: String = "",
    val active: Boolean = true,
    val featured: Boolean = false,
    val popular: Boolean = false,
    val userImported: Boolean = false,
    @ServerTimestamp val lastVerifiedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedFormat: StreamFormat
        get() = StreamFormat.safeParse(streamFormat)
}
