package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppErrorType
import com.example.model.Channel
import com.example.ui.components.ChannelCard
import com.example.ui.components.StatusStateCard
import com.example.ui.theme.NovaEmerald
import com.example.viewmodel.PlaylistImportState

@Composable
fun ExploreScreen(
    channels: List<Channel>,
    favoriteIds: Set<String>,
    importState: PlaylistImportState,
    preferHttpsOnly: Boolean,
    onPlayChannel: (Channel, List<Channel>) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onImportFromUrl: (String, Boolean) -> Unit,
    onImportFromUri: (Uri, Boolean) -> Unit,
    onImportFromText: (String, Boolean) -> Unit,
    onClearImported: () -> Unit,
    onResetImportState: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCountry by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var showImporter by remember { mutableStateOf(false) }

    val countries = remember(channels) {
        channels.map { it.country }.distinct().sorted()
    }
    val categories = remember(channels) {
        channels.map { it.category }.distinct().sorted()
    }
    val filtered = remember(channels, selectedCountry, selectedCategory) {
        channels.filter { ch ->
            (selectedCountry == null || ch.country.equals(selectedCountry, ignoreCase = true)) &&
                (selectedCategory == null || ch.category.equals(selectedCategory, ignoreCase = true))
        }
    }
    val hasImported = remember(channels) { channels.any { it.userImported } }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 720.dp) 2 else 1

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("explore_screen_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Public,
                            contentDescription = null,
                            tint = NovaEmerald
                        )
                        Text(
                            text = stringResource(R.string.nav_browse),
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }
                    Button(
                        onClick = { showImporter = !showImporter },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("toggle_m3u_importer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlaylistAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_import_playlist))
                    }
                }
            }

            if (showImporter || importState !is PlaylistImportState.Idle) {
                item {
                    M3uImportCard(
                        importState = importState,
                        defaultAllowHttp = !preferHttpsOnly,
                        hasImportedChannels = hasImported,
                        onImportFromUrl = onImportFromUrl,
                        onImportFromUri = onImportFromUri,
                        onImportFromText = onImportFromText,
                        onClearImported = onClearImported,
                        onDismissState = {
                            onResetImportState()
                            showImporter = false
                        }
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.country_label),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCountry == null,
                            onClick = { selectedCountry = null },
                            label = { Text(stringResource(R.string.all_countries)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NovaEmerald,
                                selectedLabelColor = Color(0xFF07111F)
                            )
                        )
                    }
                    items(countries) { country ->
                        FilterChip(
                            selected = selectedCountry == country,
                            onClick = {
                                selectedCountry = if (selectedCountry == country) null else country
                            },
                            label = { Text(country) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NovaEmerald,
                                selectedLabelColor = Color(0xFF07111F)
                            )
                        )
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.category_label),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text(stringResource(R.string.all_categories)) }
                        )
                    }
                    items(categories) { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = {
                                selectedCategory = if (selectedCategory == category) null else category
                            },
                            label = { Text(category) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    StatusStateCard(
                        errorType = AppErrorType.EMPTY_DIRECTORY,
                        primaryActionLabel = stringResource(R.string.action_browse_all),
                        onPrimaryAction = {
                            selectedCountry = null
                            selectedCategory = null
                        },
                        secondaryActionLabel = stringResource(R.string.action_import_playlist),
                        onSecondaryAction = { showImporter = true }
                    )
                }
            } else {
                val rows = filtered.chunked(columns)
                items(rows) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { channel ->
                            ChannelCard(
                                channel = channel,
                                isFavorite = channel.id in favoriteIds,
                                onClick = { onPlayChannel(channel, filtered) },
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

@Composable
fun M3uImportCard(
    importState: PlaylistImportState,
    defaultAllowHttp: Boolean,
    hasImportedChannels: Boolean,
    onImportFromUrl: (String, Boolean) -> Unit,
    onImportFromUri: (Uri, Boolean) -> Unit,
    onImportFromText: (String, Boolean) -> Unit,
    onClearImported: () -> Unit,
    onDismissState: () -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var urlInput by remember { mutableStateOf("") }
    var textInput by remember { mutableStateOf("") }
    var allowHttpException by remember(defaultAllowHttp) { mutableStateOf(defaultAllowHttp) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportFromUri(uri, allowHttpException)
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, NovaEmerald.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.import_m3u_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismissState) {
                    Text(stringResource(R.string.action_dismiss))
                }
            }

            Text(
                text = stringResource(R.string.import_m3u_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            TabRow(selectedTabIndex = tabIndex) {
                Tab(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    text = { Text(stringResource(R.string.import_from_url), maxLines = 1) },
                    icon = { Icon(Icons.Filled.Link, contentDescription = null) }
                )
                Tab(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    text = { Text(stringResource(R.string.import_from_file), maxLines = 1) },
                    icon = { Icon(Icons.Filled.FileOpen, contentDescription = null) }
                )
                Tab(
                    selected = tabIndex == 2,
                    onClick = { tabIndex = 2 },
                    text = { Text(stringResource(R.string.import_from_text), maxLines = 1) },
                    icon = { Icon(Icons.Filled.PlaylistAdd, contentDescription = null) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (tabIndex) {
                0 -> {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        placeholder = { Text(stringResource(R.string.m3u_url_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("m3u_url_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onImportFromUrl(urlInput, allowHttpException) },
                        enabled = urlInput.isNotBlank() && importState !is PlaylistImportState.Validating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("m3u_import_url_submit"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(stringResource(R.string.import_button))
                    }
                }
                1 -> {
                    OutlinedButton(
                        onClick = {
                            filePickerLauncher.launch(arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "text/plain", "*/*"))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("m3u_pick_file_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.FileOpen, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.import_from_file))
                    }
                }
                else -> {
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = { Text(stringResource(R.string.m3u_text_hint)) },
                        minLines = 4,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("m3u_text_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onImportFromText(textInput, allowHttpException) },
                        enabled = textInput.isNotBlank() && importState !is PlaylistImportState.Validating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("m3u_import_text_submit"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(stringResource(R.string.import_button))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = NovaEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.allow_http_exception),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = allowHttpException,
                    onCheckedChange = { allowHttpException = it }
                )
            }

            when (importState) {
                is PlaylistImportState.Idle -> Unit
                is PlaylistImportState.Validating -> {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.validating_streams),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                is PlaylistImportState.Success -> {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = NovaEmerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NovaEmerald)
                            Text(
                                text = stringResource(R.string.import_success_count, importState.count),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = NovaEmerald
                            )
                        }
                    }
                }
                is PlaylistImportState.Error -> {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = importState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }

            if (hasImportedChannels) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onClearImported,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.clear_imported_channels))
                }
            }
        }
    }
}
