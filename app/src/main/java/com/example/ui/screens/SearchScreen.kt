package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppErrorType
import com.example.model.Channel
import com.example.ui.components.ChannelCard
import com.example.ui.components.StatusStateCard
import com.example.ui.theme.NovaEmerald
import com.example.utils.ChannelSearchQuery

@Composable
fun SearchScreen(
    allChannels: List<Channel>,
    filteredResults: List<Channel>,
    favoriteIds: Set<String>,
    searchQuery: ChannelSearchQuery,
    recentSearches: List<String>,
    onSearchTextChange: (String) -> Unit,
    onCommitSearch: (String) -> Unit,
    onSetFilters: (
        country: String?,
        language: String?,
        category: String?,
        favoritesOnly: Boolean,
        sortAlphabetically: Boolean
    ) -> Unit,
    onClearFilters: () -> Unit,
    onClearRecentSearches: () -> Unit,
    onPlayChannel: (Channel, List<Channel>) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    modifier: Modifier = Modifier
) {
    val countries = remember(allChannels) { allChannels.map { it.country }.distinct().sorted() }
    val categories = remember(allChannels) { allChannels.map { it.category }.distinct().sorted() }
    val suggestedTerms = remember { listOf("HLS", "DASH", "News", "Movies", "Educational", "Bangladesh") }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 720.dp) 2 else 1

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("search_screen_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.nav_search),
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery.text,
                    onValueChange = onSearchTextChange,
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.text.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchTextChange("") },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = stringResource(R.string.search_clear)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onCommitSearch(searchQuery.text) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input")
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = searchQuery.favoritesOnly,
                            onClick = {
                                onSetFilters(
                                    searchQuery.country,
                                    searchQuery.language,
                                    searchQuery.category,
                                    !searchQuery.favoritesOnly,
                                    searchQuery.sortAlphabetically
                                )
                            },
                            label = { Text(stringResource(R.string.search_filter_favorites)) },
                            leadingIcon = {
                                Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NovaEmerald,
                                selectedLabelColor = Color(0xFF07111F)
                            )
                        )
                    }
                    item {
                        FilterChip(
                            selected = searchQuery.sortAlphabetically,
                            onClick = {
                                onSetFilters(
                                    searchQuery.country,
                                    searchQuery.language,
                                    searchQuery.category,
                                    searchQuery.favoritesOnly,
                                    !searchQuery.sortAlphabetically
                                )
                            },
                            label = { Text(stringResource(R.string.sort_az)) },
                            leadingIcon = {
                                Icon(Icons.Filled.SortByAlpha, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    items(categories) { category ->
                        FilterChip(
                            selected = searchQuery.category == category,
                            onClick = {
                                val nextCat = if (searchQuery.category == category) null else category
                                onSetFilters(
                                    searchQuery.country,
                                    searchQuery.language,
                                    nextCat,
                                    searchQuery.favoritesOnly,
                                    searchQuery.sortAlphabetically
                                )
                            },
                            label = { Text(category) }
                        )
                    }
                    items(countries) { country ->
                        FilterChip(
                            selected = searchQuery.country == country,
                            onClick = {
                                val nextCountry = if (searchQuery.country == country) null else country
                                onSetFilters(
                                    nextCountry,
                                    searchQuery.language,
                                    searchQuery.category,
                                    searchQuery.favoritesOnly,
                                    searchQuery.sortAlphabetically
                                )
                            },
                            label = { Text(country) }
                        )
                    }
                }
            }

            if (recentSearches.isNotEmpty() && searchQuery.text.isBlank()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.search_recent),
                                style = MaterialTheme.typography.titleSmall
                            )
                            TextButton(onClick = onClearRecentSearches) {
                                Text(stringResource(R.string.search_clear))
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(recentSearches) { recent ->
                                AssistChip(
                                    onClick = { onSearchTextChange(recent) },
                                    label = { Text(recent) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (searchQuery.text.isBlank()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.search_suggestions),
                            style = MaterialTheme.typography.titleSmall
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(suggestedTerms) { term ->
                                AssistChip(
                                    onClick = {
                                        onSearchTextChange(term)
                                        onCommitSearch(term)
                                    },
                                    label = { Text(term) }
                                )
                            }
                        }
                    }
                }
            }

            if (filteredResults.isEmpty()) {
                item {
                    StatusStateCard(
                        errorType = AppErrorType.NO_SEARCH_RESULTS,
                        primaryActionLabel = stringResource(R.string.search_clear),
                        onPrimaryAction = onClearFilters
                    )
                }
            } else {
                val rows = filteredResults.chunked(columns)
                items(rows) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { channel ->
                            ChannelCard(
                                channel = channel,
                                isFavorite = channel.id in favoriteIds,
                                onClick = {
                                    onCommitSearch(searchQuery.text)
                                    onPlayChannel(channel, filteredResults)
                                },
                                onToggleFavorite = { onToggleFavorite(channel) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size < columns) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
