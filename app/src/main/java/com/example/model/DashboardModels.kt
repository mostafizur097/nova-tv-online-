package com.example.model

import androidx.annotation.Keep
import androidx.annotation.StringRes
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class HomeSectionType(@StringRes val titleRes: Int) {
    FEATURED_LIVE_TV(R.string.section_featured_live),
    CONTINUE_WATCHING(R.string.section_continue_watching),
    POPULAR_CHANNELS(R.string.section_popular),
    BANGLADESH_TV(R.string.section_bangladesh),
    INTERNATIONAL_TV(R.string.section_international),
    SPORTS(R.string.section_sports),
    NEWS(R.string.section_news),
    ENTERTAINMENT(R.string.section_entertainment),
    MOVIES(R.string.section_movies),
    MUSIC(R.string.section_music),
    DOCUMENTARY(R.string.section_documentary),
    EDUCATIONAL_TV(R.string.section_educational),
    RELIGIOUS_CULTURAL_TV(R.string.section_religious_cultural),
    RECENTLY_ADDED(R.string.section_recently_added),
    FAVORITE_CHANNELS(R.string.section_favorites)
}

data class HomeSection(
    val type: HomeSectionType,
    val channels: List<Channel>
)

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM;

    companion object {
        fun safeParse(raw: String?): ThemeMode {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DARK
        }
    }
}

enum class AppLanguage(val code: String) {
    ENGLISH("en"),
    BENGALI("bn");

    companion object {
        fun fromCode(code: String?): AppLanguage {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CategoryInfo(
    @DocumentId val id: String = "",
    val name: String = "",
    val slug: String = "",
    val sortOrder: Long = 0L,
    val active: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class CountryInfo(
    @DocumentId val id: String = "",
    val name: String = "",
    val code: String = "",
    val active: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class StreamSourceInfo(
    @DocumentId val id: String = "",
    val name: String = "",
    val attribution: String = "",
    val licenseType: String = "",
    val active: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "",
    val enabled: Boolean = true,
    val minSupportedVersion: Long = 1L,
    val allowHttpExceptions: Boolean = false,
    val noticeMessage: String = ""
)

@Keep
@IgnoreExtraProperties
data class FavoriteRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val logoUrl: String = "",
    val country: String = "",
    val language: String = "",
    val category: String = "",
    val streamUrl: String = "",
    val streamFormat: String = StreamFormat.HLS.name,
    val sourceName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toChannel(): Channel = Channel(
        id = channelId.ifBlank { id },
        name = channelName,
        logoUrl = logoUrl,
        country = country.ifBlank { "International" },
        language = language.ifBlank { "English" },
        category = category.ifBlank { "General" },
        streamUrl = streamUrl,
        streamFormat = streamFormat,
        sourceName = sourceName.ifBlank { "Saved Favorite" },
        active = true
    )
}

@Keep
@IgnoreExtraProperties
data class HistoryRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val channelId: String = "",
    val channelName: String = "",
    val logoUrl: String = "",
    val country: String = "",
    val category: String = "",
    val streamUrl: String = "",
    val streamFormat: String = StreamFormat.HLS.name,
    @ServerTimestamp val watchedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toChannel(): Channel = Channel(
        id = channelId.ifBlank { id },
        name = channelName,
        logoUrl = logoUrl,
        country = country.ifBlank { "International" },
        category = category.ifBlank { "General" },
        streamUrl = streamUrl,
        streamFormat = streamFormat,
        sourceName = "Recently Watched",
        active = true
    )
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val themeMode: String = ThemeMode.DARK.name,
    val languageCode: String = AppLanguage.ENGLISH.code,
    val autoPlay: Boolean = true,
    val preferHttpsOnly: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
