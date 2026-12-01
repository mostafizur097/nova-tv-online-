package com.example.utils

import com.example.model.Channel
import com.example.model.HomeSection
import com.example.model.HomeSectionType

data class ChannelSearchQuery(
    val text: String = "",
    val country: String? = null,
    val language: String? = null,
    val category: String? = null,
    val favoritesOnly: Boolean = false,
    val sortAlphabetically: Boolean = false
)

object ChannelFilterEngine {

    fun filterChannels(
        channels: List<Channel>,
        favoriteIds: Set<String>,
        query: ChannelSearchQuery
    ): List<Channel> {
        val searchText = query.text.trim().lowercase()
        val filtered = channels.asSequence()
            .filter { it.active }
            .filter { ch ->
                if (query.favoritesOnly) ch.id in favoriteIds else true
            }
            .filter { ch ->
                query.country.isNullOrBlank() || ch.country.equals(query.country, ignoreCase = true)
            }
            .filter { ch ->
                query.language.isNullOrBlank() || ch.language.equals(query.language, ignoreCase = true)
            }
            .filter { ch ->
                query.category.isNullOrBlank() || ch.category.equals(query.category, ignoreCase = true)
            }
            .filter { ch ->
                if (searchText.isEmpty()) true
                else {
                    ch.name.lowercase().contains(searchText) ||
                        ch.country.lowercase().contains(searchText) ||
                        ch.category.lowercase().contains(searchText) ||
                        ch.language.lowercase().contains(searchText) ||
                        ch.sourceName.lowercase().contains(searchText)
                }
            }
            .toList()

        return if (query.sortAlphabetically) {
            filtered.sortedBy { it.name.lowercase() }
        } else {
            filtered
        }
    }

    fun buildDashboardSections(
        allChannels: List<Channel>,
        historyChannels: List<Channel>,
        favoriteChannels: List<Channel>
    ): List<HomeSection> {
        val active = allChannels.filter { it.active }

        fun byCategory(vararg keywords: String): List<Channel> =
            active.filter { ch ->
                keywords.any { kw -> ch.category.contains(kw, ignoreCase = true) }
            }

        return listOf(
            HomeSection(
                type = HomeSectionType.FEATURED_LIVE_TV,
                channels = active.filter { it.featured }.ifEmpty { active.take(4) }
            ),
            HomeSection(
                type = HomeSectionType.CONTINUE_WATCHING,
                channels = historyChannels
            ),
            HomeSection(
                type = HomeSectionType.POPULAR_CHANNELS,
                channels = active.filter { it.popular }.ifEmpty { active.take(6) }
            ),
            HomeSection(
                type = HomeSectionType.BANGLADESH_TV,
                channels = active.filter {
                    it.country.equals("Bangladesh", ignoreCase = true) ||
                        it.category.contains("Bangladesh", ignoreCase = true) ||
                        it.language.equals("Bengali", ignoreCase = true)
                }
            ),
            HomeSection(
                type = HomeSectionType.INTERNATIONAL_TV,
                channels = active.filter {
                    !it.country.equals("Bangladesh", ignoreCase = true)
                }
            ),
            HomeSection(
                type = HomeSectionType.SPORTS,
                channels = byCategory("Sport")
            ),
            HomeSection(
                type = HomeSectionType.NEWS,
                channels = byCategory("News")
            ),
            HomeSection(
                type = HomeSectionType.ENTERTAINMENT,
                channels = byCategory("Entertainment", "General")
            ),
            HomeSection(
                type = HomeSectionType.MOVIES,
                channels = byCategory("Movie", "Cinema", "Animation")
            ),
            HomeSection(
                type = HomeSectionType.MUSIC,
                channels = byCategory("Music")
            ),
            HomeSection(
                type = HomeSectionType.DOCUMENTARY,
                channels = byCategory("Documentary", "Science", "Nature")
            ),
            HomeSection(
                type = HomeSectionType.EDUCATIONAL_TV,
                channels = byCategory("Educational", "Education", "Tech")
            ),
            HomeSection(
                type = HomeSectionType.RELIGIOUS_CULTURAL_TV,
                channels = byCategory("Religious", "Cultural", "Culture")
            ),
            HomeSection(
                type = HomeSectionType.RECENTLY_ADDED,
                channels = active.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(10)
            ),
            HomeSection(
                type = HomeSectionType.FAVORITE_CHANNELS,
                channels = favoriteChannels
            )
        )
    }
}
