package com.example.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.os.Build
import android.util.Rational
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.model.Channel
import com.example.player.PlayerUiState
import com.example.ui.components.ChannelLogoAvatar
import com.example.ui.components.FormatBadge
import com.example.ui.components.LiveBadge
import com.example.ui.components.StatusStateCard
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaLiveRed
import kotlinx.coroutines.delay

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    channel: Channel,
    playlist: List<Channel>,
    playerState: PlayerUiState,
    exoPlayer: androidx.media3.exoplayer.ExoPlayer,
    isFavorite: Boolean,
    isOnline: Boolean,
    isFullscreen: Boolean,
    isInPictureInPicture: Boolean,
    onToggleFullscreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextChannel: () -> Unit,
    onPrevChannel: () -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onToggleFavorite: () -> Unit,
    onRetry: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onSelectAutoQuality: () -> Unit,
    onSelectVideoQuality: (com.example.player.VideoQualityOption) -> Unit,
    onSelectAudioTrack: (com.example.player.AudioTrackOption) -> Unit,
    onDisableSubtitles: () -> Unit,
    onSelectSubtitleTrack: (com.example.player.SubtitleTrackOption) -> Unit,
    onNetworkRestored: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var controlsVisible by remember { mutableStateOf(true) }
    var showChannelDrawer by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableStateOf(0) }

    // Auto-hide controls after 4 seconds when playing
    LaunchedEffect(controlsVisible, playerState.isPlaying, interactionTick) {
        if (controlsVisible && playerState.isPlaying && !showChannelDrawer && !showQualityDialog && !showAudioDialog && !showSubtitleDialog) {
            delay(4000L)
            controlsVisible = false
        }
    }

    // Recover automatically when network is restored
    LaunchedEffect(isOnline) {
        if (isOnline && playerState.errorType != null) {
            onNetworkRestored()
        }
    }

    // Manage landscape orientation and system bars in fullscreen
    DisposableEffect(isFullscreen, activity) {
        if (activity != null) {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null && isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val window = activity.window
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        if (isFullscreen) {
            onToggleFullscreen()
        } else {
            onBack()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
                interactionTick++
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    keepScreenOn = true
                    player = exoPlayer
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("exo_player_view")
        )

        // Buffering / Reconnecting indicator
        if (playerState.isBuffering && playerState.errorType == null && !isInPictureInPicture) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = NovaEmerald, strokeWidth = 3.dp)
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (playerState.retryAttempt > 0) {
                            stringResource(
                                R.string.player_reconnecting,
                                playerState.retryAttempt,
                                playerState.maxRetries
                            )
                        } else {
                            stringResource(R.string.player_buffering)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Error overlay
        if (playerState.errorType != null && !isInPictureInPicture) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                StatusStateCard(
                    errorType = playerState.errorType,
                    customMessage = playerState.errorMessage,
                    primaryActionLabel = stringResource(R.string.player_retry),
                    onPrimaryAction = onRetry,
                    secondaryActionLabel = stringResource(R.string.player_channel_list),
                    onSecondaryAction = { showChannelDrawer = true }
                )
            }
        }

        // Auto-hiding HUD controls
        AnimatedVisibility(
            visible = controlsVisible && !isInPictureInPicture,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.75f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
                    .safeDrawingPadding()
                    .padding(14.dp)
            ) {
                // Top Bar: Back, Channel info, Network indicator, Favorite, PiP
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = {
                                if (isFullscreen) onToggleFullscreen() else onBack()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.player_back),
                                tint = Color.White
                            )
                        }
                        ChannelLogoAvatar(
                            channelName = channel.name,
                            logoUrl = channel.logoUrl,
                            size = 38.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = channel.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                LiveBadge()
                                FormatBadge(format = channel.parsedFormat.name)
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isOnline) NovaEmerald.copy(alpha = 0.2f) else NovaLiveRed.copy(alpha = 0.25f)
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (isOnline) R.string.player_network_online else R.string.player_network_offline
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOnline) NovaEmerald else NovaLiveRed,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                interactionTick++
                                onToggleFavorite()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = stringResource(
                                    if (isFavorite) R.string.player_unfavorite else R.string.player_favorite
                                ),
                                tint = if (isFavorite) NovaLiveRed else Color.White
                            )
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                            IconButton(
                                onClick = {
                                    interactionTick++
                                    val params = PictureInPictureParams.Builder()
                                        .setAspectRatio(Rational(16, 9))
                                        .build()
                                    activity.enterPictureInPictureMode(params)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("player_pip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PictureInPictureAlt,
                                    contentDescription = stringResource(R.string.player_pip),
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                // Center Play/Pause + Prev/Next Channel
                if (playerState.errorType == null) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                interactionTick++
                                onPrevChannel()
                            },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .testTag("player_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipPrevious,
                                contentDescription = stringResource(R.string.player_prev_channel),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                interactionTick++
                                onTogglePlayPause()
                            },
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(NovaEmerald)
                                .testTag("player_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(
                                    if (playerState.isPlaying) R.string.player_pause else R.string.player_play
                                ),
                                tint = Color(0xFF07111F),
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                interactionTick++
                                onNextChannel()
                            },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .testTag("player_next_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = stringResource(R.string.player_next_channel),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                // Bottom Control Bar: Volume/Mute, Retry, Quality, Audio, Subtitles, Channel List, Fullscreen
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Volume row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                interactionTick++
                                onToggleMute()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("player_mute_button")
                        ) {
                            Icon(
                                imageVector = if (playerState.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = stringResource(
                                    if (playerState.isMuted) R.string.player_unmute else R.string.player_mute
                                ),
                                tint = Color.White
                            )
                        }
                        Slider(
                            value = playerState.volume,
                            onValueChange = {
                                interactionTick++
                                onVolumeChange(it)
                            },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = NovaEmerald,
                                activeTrackColor = NovaEmerald
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("player_volume_slider")
                        )
                    }

                    // Action Buttons Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(
                                onClick = {
                                    interactionTick++
                                    onRetry()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("player_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.player_retry),
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    interactionTick++
                                    showQualityDialog = true
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("player_quality_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.HighQuality,
                                    contentDescription = stringResource(R.string.player_quality),
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    interactionTick++
                                    showAudioDialog = true
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("player_audio_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AudioFile,
                                    contentDescription = stringResource(R.string.player_audio_tracks),
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    interactionTick++
                                    showSubtitleDialog = true
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("player_subtitle_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ClosedCaption,
                                    contentDescription = stringResource(R.string.player_subtitles),
                                    tint = Color.White
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    interactionTick++
                                    showChannelDrawer = true
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("player_channel_list_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.List,
                                    contentDescription = stringResource(R.string.player_channel_list),
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    interactionTick++
                                    onToggleFullscreen()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("player_fullscreen_button")
                            ) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                    contentDescription = stringResource(
                                        if (isFullscreen) R.string.player_exit_fullscreen else R.string.player_fullscreen
                                    ),
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Channel List Bottom Sheet
    if (showChannelDrawer) {
        ModalBottomSheet(onDismissRequest = { showChannelDrawer = false }) {
            Text(
                text = stringResource(R.string.player_channel_list),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(340.dp)
            ) {
                items(playlist, key = { "drawer_${it.id}" }) { item ->
                    val isCurrent = item.id == channel.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isCurrent) NovaEmerald.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (isCurrent) BorderStroke(1.dp, NovaEmerald) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectChannel(item)
                                showChannelDrawer = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ChannelLogoAvatar(
                                channelName = item.name,
                                logoUrl = item.logoUrl,
                                size = 36.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.country} • ${item.parsedFormat.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isCurrent) {
                                LiveBadge()
                            }
                        }
                    }
                }
            }
        }
    }

    // Quality Selector Dialog
    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            title = { Text(stringResource(R.string.player_quality)) },
            text = {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectAutoQuality()
                                showQualityDialog = false
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = playerState.isAutoQuality,
                            onClick = {
                                onSelectAutoQuality()
                                showQualityDialog = false
                            }
                        )
                        Text(stringResource(R.string.player_auto_quality))
                    }
                    playerState.videoQualities.forEach { q ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectVideoQuality(q)
                                    showQualityDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = !playerState.isAutoQuality && q.isSelected,
                                onClick = {
                                    onSelectVideoQuality(q)
                                    showQualityDialog = false
                                }
                            )
                            Text(q.label)
                        }
                    }
                    if (playerState.videoQualities.isEmpty()) {
                        Text(
                            text = stringResource(R.string.no_tracks_available),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQualityDialog = false }) {
                    Text(stringResource(R.string.action_dismiss))
                }
            }
        )
    }

    // Audio Track Selector Dialog
    if (showAudioDialog) {
        AlertDialog(
            onDismissRequest = { showAudioDialog = false },
            title = { Text(stringResource(R.string.player_audio_tracks)) },
            text = {
                Column {
                    if (playerState.audioTracks.isEmpty()) {
                        Text(
                            text = stringResource(R.string.no_tracks_available),
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        playerState.audioTracks.forEach { audio ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectAudioTrack(audio)
                                        showAudioDialog = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = audio.isSelected,
                                    onClick = {
                                        onSelectAudioTrack(audio)
                                        showAudioDialog = false
                                    }
                                )
                                Text("${audio.label} (${audio.language})")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioDialog = false }) {
                    Text(stringResource(R.string.action_dismiss))
                }
            }
        )
    }

    // Subtitle Selector Dialog
    if (showSubtitleDialog) {
        AlertDialog(
            onDismissRequest = { showSubtitleDialog = false },
            title = { Text(stringResource(R.string.player_subtitles)) },
            text = {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDisableSubtitles()
                                showSubtitleDialog = false
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = playerState.subtitlesDisabled,
                            onClick = {
                                onDisableSubtitles()
                                showSubtitleDialog = false
                            }
                        )
                        Text(stringResource(R.string.player_subtitles_off))
                    }
                    playerState.subtitleTracks.forEach { sub ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectSubtitleTrack(sub)
                                    showSubtitleDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = !playerState.subtitlesDisabled && sub.isSelected,
                                onClick = {
                                    onSelectSubtitleTrack(sub)
                                    showSubtitleDialog = false
                                }
                            )
                            Text("${sub.label} (${sub.language})")
                        }
                    }
                    if (playerState.subtitleTracks.isEmpty()) {
                        Text(
                            text = stringResource(R.string.no_tracks_available),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSubtitleDialog = false }) {
                    Text(stringResource(R.string.action_dismiss))
                }
            }
        )
    }
}
