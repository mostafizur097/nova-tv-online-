package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.Channel
import com.example.player.AudioTrackOption
import com.example.player.NovaPlayerController
import com.example.player.PlayerUiState
import com.example.player.SubtitleTrackOption
import com.example.player.VideoQualityOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class PlayerViewModel(
    appContext: Context
) : ViewModel() {

    val playerController = NovaPlayerController(appContext, viewModelScope)
    val playerState: StateFlow<PlayerUiState> = playerController.state

    private val _currentChannel = MutableStateFlow<Channel?>(null)
    val currentChannel: StateFlow<Channel?> = _currentChannel.asStateFlow()

    private val _playlist = MutableStateFlow<List<Channel>>(emptyList())
    val playlist: StateFlow<List<Channel>> = _playlist.asStateFlow()

    private val _isFullscreen = MutableStateFlow(false)
    val isFullscreen: StateFlow<Boolean> = _isFullscreen.asStateFlow()

    fun startChannel(
        channel: Channel,
        channelList: List<Channel>,
        allowHttpException: Boolean,
        autoPlay: Boolean
    ) {
        if (channelList.isNotEmpty()) {
            _playlist.value = channelList
        }
        val alreadyPlayingSame = _currentChannel.value?.id == channel.id &&
            _currentChannel.value?.streamUrl == channel.streamUrl &&
            playerState.value.errorType == null
        _currentChannel.value = channel
        if (!alreadyPlayingSame) {
            playerController.playChannel(channel, allowHttpException = allowHttpException, autoPlay = autoPlay)
        }
    }

    fun playNextChannel(allowHttpException: Boolean, autoPlay: Boolean): Channel? {
        val list = _playlist.value
        val cur = _currentChannel.value ?: return null
        if (list.isEmpty()) return null
        val idx = list.indexOfFirst { it.id == cur.id }
        val next = list[(idx + 1).coerceAtLeast(0) % list.size]
        _currentChannel.value = next
        playerController.playChannel(next, allowHttpException, autoPlay)
        return next
    }

    fun playPreviousChannel(allowHttpException: Boolean, autoPlay: Boolean): Channel? {
        val list = _playlist.value
        val cur = _currentChannel.value ?: return null
        if (list.isEmpty()) return null
        val idx = list.indexOfFirst { it.id == cur.id }.takeIf { it >= 0 } ?: 0
        val prevIdx = if (idx - 1 < 0) list.size - 1 else idx - 1
        val prev = list[prevIdx]
        _currentChannel.value = prev
        playerController.playChannel(prev, allowHttpException, autoPlay)
        return prev
    }

    fun setFullscreen(fullscreen: Boolean) {
        _isFullscreen.value = fullscreen
    }

    fun togglePlayPause() = playerController.togglePlayPause()
    fun retry() = playerController.retry()
    fun setVolume(volume: Float) = playerController.setVolume(volume)
    fun toggleMute() = playerController.toggleMute()
    fun selectAutoQuality() = playerController.selectAutoVideoQuality()
    fun selectVideoQuality(option: VideoQualityOption) = playerController.selectVideoQuality(option)
    fun selectAudioTrack(option: AudioTrackOption) = playerController.selectAudioTrack(option)
    fun disableSubtitles() = playerController.disableSubtitles()
    fun selectSubtitleTrack(option: SubtitleTrackOption) = playerController.selectSubtitleTrack(option)
    fun onNetworkRestored() = playerController.onNetworkRestored()
    fun pauseForBackground() = playerController.pauseForBackground()

    override fun onCleared() {
        super.onCleared()
        playerController.release()
    }
}
