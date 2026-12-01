package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppErrorType
import com.example.model.Channel
import com.example.model.HomeSection
import com.example.model.HomeSectionType
import com.example.model.UiState
import com.example.ui.components.ChannelCard
import com.example.ui.components.ChannelCardSkeleton
import com.example.ui.components.ChannelLogoAvatar
import com.example.ui.components.FormatBadge
import com.example.ui.components.HeroBannerBackdrop
import com.example.ui.components.LiveBadge
import com.example.ui.components.OfflineBanner
import com.example.ui.components.StatusStateCard
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaPrimaryNavy

@Composable
fun HomeScreen(
    sectionsState: UiState<List<HomeSection>>,
    favoriteIds: Set<String>,
    isOnline: Boolean,
    isAuthenticated: Boolean,
    onPlayChannel: (Channel, List<Channel>) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToExplore: () -> Unit,
    onOpenPlaylistImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }

    val quickCategories = remember {
        listOf(
            null to R.string.search_filter_all,
            "News" to R.string.section_news,
            "Sports" to R.string.section_sports,
            "Entertainment" to R.string.section_entertainment,
            "Movies" to R.string.section_movies,
            "Documentary" to R.string.section_documentary,
            "Educational" to R.string.section_educational
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            HomeTopHeader(
                isAuthenticated = isAuthenticated,
                onSearchClick = onNavigateToSearch,
                onImportClick = onOpenPlaylistImport
            )
        }

        if (!isOnline) {
            item {
                OfflineBanner(modifier = Modifier.padding(horizontal = 16.dp))
            }
        }

        when (sectionsState) {
            is UiState.Loading -> {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(4) { ChannelCardSkeleton() }
                    }
                }
            }

            is UiState.Error -> {
                item {
                    StatusStateCard(
                        errorType = sectionsState.type,
                        customMessage = sectionsState.message,
                        primaryActionLabel = stringResource(R.string.action_import_playlist),
                        onPrimaryAction = onOpenPlaylistImport,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            is UiState.Success -> {
                val sections = sectionsState.data
                val featuredChannels = sections
                    .firstOrNull { it.type == HomeSectionType.FEATURED_LIVE_TV }
                    ?.channels
                    .orEmpty()

                if (featuredChannels.isNotEmpty()) {
                    item {
                        FeaturedHeroCarousel(
                            channels = featuredChannels,
                            onPlayChannel = { ch -> onPlayChannel(ch, featuredChannels) }
                        )
                    }
                }

                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(quickCategories) { (categoryKey, labelRes) ->
                            val isSelected = selectedCategoryFilter == categoryKey
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedCategoryFilter = categoryKey },
                                label = { Text(stringResource(labelRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NovaEmerald,
                                    selectedLabelColor = Color(0xFF07111F)
                                )
                            )
                        }
                    }
                }

                val filteredSections = if (selectedCategoryFilter == null) {
                    sections.filter { it.type != HomeSectionType.FEATURED_LIVE_TV }
                } else {
                    sections
                        .filter { it.type != HomeSectionType.FEATURED_LIVE_TV }
                        .map { sec ->
                            sec.copy(
                                channels = sec.channels.filter {
                                    it.category.contains(selectedCategoryFilter!!, ignoreCase = true)
                                }
                            )
                        }
                }

                items(filteredSections, key = { it.type.name }) { section ->
                    DashboardSectionBlock(
                        section = section,
                        favoriteIds = favoriteIds,
                        onPlayChannel = onPlayChannel,
                        onToggleFavorite = onToggleFavorite,
                        onExploreMore = onNavigateToExplore,
                        onImportPlaylist = onOpenPlaylistImport
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeTopHeader(
    isAuthenticated: Boolean,
    onSearchClick: () -> Unit,
    onImportClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(12.dp),
                color = NovaPrimaryNavy,
                border = BorderStroke(1.dp, NovaEmerald)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.LiveTv,
                        contentDescription = null,
                        tint = NovaEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isAuthenticated) {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = NovaEmerald,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = stringResource(
                            if (isAuthenticated) R.string.sync_active_badge else R.string.guest_mode_label
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAuthenticated) NovaEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onImportClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_import_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.PlaylistAdd,
                    contentDescription = stringResource(R.string.action_import_playlist)
                )
            }
            IconButton(
                onClick = onSearchClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("home_search_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.nav_search)
                )
            }
        }
    }
}

@Composable
private fun FeaturedHeroCarousel(
    channels: List<Channel>,
    onPlayChannel: (Channel) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = stringResource(R.string.section_featured_live),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(channels, key = { "featured_${it.id}" }) { channel ->
                Card(
                    modifier = Modifier
                        .width(320.dp)
                        .height(194.dp)
                        .testTag("featured_card_${channel.id}")
                        .clickable { onPlayChannel(channel) },
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, NovaEmerald.copy(alpha = 0.45f))
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        HeroBannerBackdrop(modifier = Modifier.fillMaxSize())

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LiveBadge()
                                    FormatBadge(format = channel.parsedFormat.name)
                                }
                                ChannelLogoAvatar(
                                    channelName = channel.name,
                                    logoUrl = channel.logoUrl,
                                    size = 38.dp
                                )
                            }

                            Column {
                                Text(
                                    text = channel.name,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${channel.country} • ${channel.category} • ${channel.sourceName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFBED0E8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { onPlayChannel(channel) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NovaEmerald,
                                        contentColor = Color(0xFF07111F)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.watch_now),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardSectionBlock(
    section: HomeSection,
    favoriteIds: Set<String>,
    onPlayChannel: (Channel, List<Channel>) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onExploreMore: () -> Unit,
    onImportPlaylist: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(section.type.titleRes),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            TextButton(onClick = onExploreMore) {
                Text(stringResource(R.string.see_all))
            }
        }

        if (section.channels.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.error_empty_directory_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = onImportPlaylist) {
                        Text(stringResource(R.string.action_import_playlist))
                    }
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(section.channels, key = { "${section.type.name}_${it.id}" }) { channel ->
                    ChannelCard(
                        channel = channel,
                        isFavorite = channel.id in favoriteIds,
                        onClick = { onPlayChannel(channel, section.channels) },
                        onToggleFavorite = { onToggleFavorite(channel) },
                        modifier = Modifier.width(204.dp)
                    )
                }
            }
        }
    }
}
