package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppErrorType
import com.example.model.Channel
import com.example.ui.components.ChannelCard
import com.example.ui.components.StatusStateCard
import com.example.ui.theme.NovaEmerald

@Composable
fun FavoritesScreen(
    favoriteChannels: List<Channel>,
    historyChannels: List<Channel>,
    favoriteIds: Set<String>,
    onPlayChannel: (Channel, List<Channel>) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onClearHistory: () -> Unit,
    onBrowseAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.nav_favorites),
                style = MaterialTheme.typography.headlineMedium
            )
            if (selectedTab == 1 && historyChannels.isNotEmpty()) {
                TextButton(
                    onClick = onClearHistory,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("favorites_clear_history_button")
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.clear_history))
                }
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.section_favorites)) },
                icon = { Icon(Icons.Filled.Favorite, contentDescription = null, tint = NovaEmerald) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.section_continue_watching)) },
                icon = { Icon(Icons.Filled.History, contentDescription = null) }
            )
        }

        val activeList = if (selectedTab == 0) favoriteChannels else historyChannels

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val columns = if (maxWidth >= 720.dp) 2 else 1

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("favorites_screen_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeList.isEmpty()) {
                    item {
                        StatusStateCard(
                            errorType = AppErrorType.EMPTY_DIRECTORY,
                            customMessage = stringResource(
                                if (selectedTab == 0) R.string.empty_favorites_body else R.string.empty_history_body
                            ),
                            primaryActionLabel = stringResource(R.string.action_browse_all),
                            onPrimaryAction = onBrowseAll
                        )
                    }
                } else {
                    val rows = activeList.chunked(columns)
                    items(rows) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { channel ->
                                ChannelCard(
                                    channel = channel,
                                    isFavorite = channel.id in favoriteIds,
                                    onClick = { onPlayChannel(channel, activeList) },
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
}
