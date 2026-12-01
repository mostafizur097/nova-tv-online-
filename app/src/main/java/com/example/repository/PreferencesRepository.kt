package com.example.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AppLanguage
import com.example.model.Channel
import com.example.model.StreamFormat
import com.example.model.ThemeMode
import com.example.model.UserPreferences
import org.json.JSONArray
import org.json.JSONObject

class PreferencesRepository(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun getThemeMode(): ThemeMode =
        ThemeMode.safeParse(prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name))

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun getLanguage(): AppLanguage =
        AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.ENGLISH.code))

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
    }

    fun isAutoPlayEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_PLAY, true)

    fun setAutoPlayEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_PLAY, enabled).apply()
    }

    fun isHttpsOnlyEnabled(): Boolean = prefs.getBoolean(KEY_HTTPS_ONLY, true)

    fun setHttpsOnlyEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HTTPS_ONLY, enabled).apply()
    }

    fun isGuestModeChosen(): Boolean = prefs.getBoolean(KEY_GUEST_CHOSEN, false)

    fun setGuestModeChosen(chosen: Boolean) {
        prefs.edit().putBoolean(KEY_GUEST_CHOSEN, chosen).apply()
    }

    fun getRecentSearches(): List<String> {
        val raw = prefs.getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val updated = (listOf(trimmed) + getRecentSearches().filterNot {
            it.equals(trimmed, ignoreCase = true)
        }).take(10)
        val arr = JSONArray().apply { updated.forEach { put(it) } }
        prefs.edit().putString(KEY_RECENT_SEARCHES, arr.toString()).apply()
    }

    fun clearRecentSearches() {
        prefs.edit().remove(KEY_RECENT_SEARCHES).apply()
    }

    fun getLocalFavoriteIds(): Set<String> =
        prefs.getStringSet(KEY_LOCAL_FAVORITES, emptySet())?.toSet() ?: emptySet()

    fun toggleLocalFavorite(channelId: String): Set<String> {
        val current = getLocalFavoriteIds().toMutableSet()
        if (!current.add(channelId)) {
            current.remove(channelId)
        }
        prefs.edit().putStringSet(KEY_LOCAL_FAVORITES, current).apply()
        return current
    }

    fun getLocalHistoryIds(): List<String> {
        val raw = prefs.getString(KEY_LOCAL_HISTORY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun recordLocalHistory(channelId: String): List<String> {
        val updated = (listOf(channelId) + getLocalHistoryIds().filterNot { it == channelId }).take(25)
        val arr = JSONArray().apply { updated.forEach { put(it) } }
        prefs.edit().putString(KEY_LOCAL_HISTORY, arr.toString()).apply()
        return updated
    }

    fun clearLocalHistory() {
        prefs.edit().remove(KEY_LOCAL_HISTORY).apply()
    }

    fun getLocalImportedChannels(): List<Channel> {
        val raw = prefs.getString(KEY_IMPORTED_CHANNELS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val streamUrl = obj.optString("streamUrl")
                    if (streamUrl.isBlank()) continue
                    add(
                        Channel(
                            id = obj.optString("id"),
                            name = obj.optString("name", "Imported Stream"),
                            logoUrl = obj.optString("logoUrl", ""),
                            country = obj.optString("country", "International"),
                            language = obj.optString("language", "English"),
                            category = obj.optString("category", "Entertainment"),
                            streamUrl = streamUrl,
                            streamFormat = obj.optString("streamFormat", StreamFormat.HLS.name),
                            sourceName = obj.optString("sourceName", "User M3U Playlist"),
                            sourceAttribution = obj.optString("sourceAttribution", "User-imported M3U"),
                            active = true,
                            userImported = true
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveLocalImportedChannels(channels: List<Channel>) {
        val existing = getLocalImportedChannels()
        val mergedByUrl = linkedMapOf<String, Channel>()
        existing.forEach { mergedByUrl[it.streamUrl] = it }
        channels.forEach { mergedByUrl[it.streamUrl] = it }
        val arr = JSONArray()
        mergedByUrl.values.take(300).forEach { ch ->
            arr.put(
                JSONObject().apply {
                    put("id", ch.id)
                    put("name", ch.name)
                    put("logoUrl", ch.logoUrl)
                    put("country", ch.country)
                    put("language", ch.language)
                    put("category", ch.category)
                    put("streamUrl", ch.streamUrl)
                    put("streamFormat", ch.streamFormat)
                    put("sourceName", ch.sourceName)
                    put("sourceAttribution", ch.sourceAttribution)
                }
            )
        }
        prefs.edit().putString(KEY_IMPORTED_CHANNELS, arr.toString()).apply()
    }

    fun clearLocalImportedChannels() {
        prefs.edit().remove(KEY_IMPORTED_CHANNELS).apply()
    }

    fun toUserPreferences(userId: String): UserPreferences = UserPreferences(
        id = "default",
        userId = userId,
        themeMode = getThemeMode().name,
        languageCode = getLanguage().code,
        autoPlay = isAutoPlayEnabled(),
        preferHttpsOnly = isHttpsOnlyEnabled()
    )

    companion object {
        private const val PREFS_NAME = "nova_tv_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LANGUAGE = "language_code"
        private const val KEY_AUTO_PLAY = "auto_play"
        private const val KEY_HTTPS_ONLY = "https_only"
        private const val KEY_GUEST_CHOSEN = "guest_chosen"
        private const val KEY_RECENT_SEARCHES = "recent_searches"
        private const val KEY_LOCAL_FAVORITES = "local_favorites"
        private const val KEY_LOCAL_HISTORY = "local_history"
        private const val KEY_IMPORTED_CHANNELS = "imported_channels"
    }
}
