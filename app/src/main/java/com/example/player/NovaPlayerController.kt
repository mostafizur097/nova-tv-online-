package com.example.player

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.example.model.AppErrorType
import com.example.model.Channel
import com.example.model.StreamFormat
import com.example.utils.StreamUrlValidator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VideoQualityOption(
    val id: String,
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean
)

data class AudioTrackOption(
    val id: String,
    val label: String,
    val language: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean
)

data class SubtitleTrackOption(
    val id: String,
    val label: String,
    val language: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val isSelected: Boolean
)

data class PlayerUiState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isMuted: Boolean = false,
    val volume: Float = 1.0f,
    val isAutoQuality: Boolean = true,
    val subtitlesDisabled: Boolean = true,
    val videoQualities: List<VideoQualityOption> = emptyList(),
    val audioTracks: List<AudioTrackOption> = emptyList(),
    val subtitleTracks: List<SubtitleTrackOption> = emptyList(),
    val retryAttempt: Int = 0,
    val maxRetries: Int = 3,
    val errorType: AppErrorType? = null,
    val errorMessage: String? = null
)

@OptIn(UnstableApi::class)
class NovaPlayerController(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val trackSelector = DefaultTrackSelector(appContext).apply {
        setParameters(
            buildUponParameters()
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
        )
    }

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(appContext)
        .setTrackSelector(trackSelector)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            /* handleAudioFocus = */ true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var currentChannel: Channel? = null
    private var currentAllowHttp: Boolean = false
    private var retryJob: Job? = null
    private var savedVolumeBeforeMute: Float = 1.0f
    private var latestTracks: Tracks = Tracks.EMPTY

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> _state.update {
                    it.copy(isBuffering = true, errorType = null, errorMessage = null)
                }
                Player.STATE_READY -> {
                    retryJob?.cancel()
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            retryAttempt = 0,
                            errorType = null,
                            errorMessage = null
                        )
                    }
                }
                Player.STATE_ENDED, Player.STATE_IDLE -> _state.update {
                    it.copy(isBuffering = false)
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            latestTracks = tracks
            extractTracks(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.w(TAG, "Playback error code=${error.errorCodeName}")
            handlePlaybackError(error)
        }
    }

    init {
        exoPlayer.addListener(listener)
    }

    fun playChannel(channel: Channel, allowHttpException: Boolean, autoPlay: Boolean = true) {
        retryJob?.cancel()
        currentChannel = channel
        currentAllowHttp = allowHttpException

        val validation = StreamUrlValidator.validate(channel.streamUrl, allowHttpException = allowHttpException)
        if (!validation.isValid) {
            exoPlayer.stop()
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorType = AppErrorType.UNAUTHORIZED_STREAM,
                    errorMessage = validation.rejectionReason
                )
            }
            return
        }

        val mimeType = when (channel.parsedFormat) {
            StreamFormat.HLS -> MimeTypes.APPLICATION_M3U8
            StreamFormat.DASH -> MimeTypes.APPLICATION_MPD
            StreamFormat.MP4 -> MimeTypes.VIDEO_MP4
            StreamFormat.MPEG_TS -> MimeTypes.VIDEO_MP2T
            StreamFormat.UNKNOWN -> when (validation.detectedFormat) {
                StreamFormat.HLS -> MimeTypes.APPLICATION_M3U8
                StreamFormat.DASH -> MimeTypes.APPLICATION_MPD
                StreamFormat.MP4 -> MimeTypes.VIDEO_MP4
                StreamFormat.MPEG_TS -> MimeTypes.VIDEO_MP2T
                StreamFormat.UNKNOWN -> null
            }
        }

        val mediaItemBuilder = MediaItem.Builder()
            .setMediaId(channel.id)
            .setUri(validation.normalizedUrl)
        if (mimeType != null) {
            mediaItemBuilder.setMimeType(mimeType)
        }

        _state.update {
            it.copy(
                isBuffering = true,
                retryAttempt = 0,
                errorType = null,
                errorMessage = null,
                videoQualities = emptyList(),
                audioTracks = emptyList(),
                subtitleTracks = emptyList()
            )
        }

        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        exoPlayer.setMediaItem(mediaItemBuilder.build())
        exoPlayer.playWhenReady = autoPlay
        exoPlayer.prepare()
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_IDLE && currentChannel != null) {
                retry()
            } else {
                exoPlayer.play()
            }
        }
    }

    fun retry() {
        val channel = currentChannel ?: return
        playChannel(channel, currentAllowHttp, autoPlay = true)
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        exoPlayer.volume = clamped
        if (clamped > 0f) savedVolumeBeforeMute = clamped
        _state.update {
            it.copy(volume = clamped, isMuted = clamped == 0f)
        }
    }

    fun toggleMute() {
        if (_state.value.isMuted) {
            val restored = savedVolumeBeforeMute.takeIf { it > 0.05f } ?: 1.0f
            exoPlayer.volume = restored
            _state.update { it.copy(isMuted = false, volume = restored) }
        } else {
            savedVolumeBeforeMute = _state.value.volume
            exoPlayer.volume = 0f
            _state.update { it.copy(isMuted = true, volume = 0f) }
        }
    }

    fun selectAutoVideoQuality() {
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .build()
        _state.update { it.copy(isAutoQuality = true) }
    }

    fun selectVideoQuality(option: VideoQualityOption) {
        val groups = latestTracks.groups
        if (option.groupIndex !in groups.indices) return
        val group = groups[option.groupIndex]
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        _state.update { it.copy(isAutoQuality = false) }
    }

    fun selectAudioTrack(option: AudioTrackOption) {
        val groups = latestTracks.groups
        if (option.groupIndex !in groups.indices) return
        val group = groups[option.groupIndex]
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
    }

    fun disableSubtitles() {
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        _state.update { it.copy(subtitlesDisabled = true) }
    }

    fun selectSubtitleTrack(option: SubtitleTrackOption) {
        val groups = latestTracks.groups
        if (option.groupIndex !in groups.indices) return
        val group = groups[option.groupIndex]
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        _state.update { it.copy(subtitlesDisabled = false) }
    }

    fun onNetworkRestored() {
        val st = _state.value
        if (st.errorType != null && currentChannel != null) {
            retry()
        }
    }

    fun pauseForBackground() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        }
    }

    fun release() {
        retryJob?.cancel()
        exoPlayer.removeListener(listener)
        exoPlayer.release()
    }

    private fun extractTracks(tracks: Tracks) {
        val qualities = mutableListOf<VideoQualityOption>()
        val audios = mutableListOf<AudioTrackOption>()
        val subtitles = mutableListOf<SubtitleTrackOption>()

        tracks.groups.forEachIndexed { gIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    for (tIdx in 0 until group.length) {
                        if (!group.isTrackSupported(tIdx)) continue
                        val fmt = group.getTrackFormat(tIdx)
                        val height = fmt.height
                        val bitrateKbps = if (fmt.bitrate > 0) fmt.bitrate / 1000 else 0
                        val label = buildString {
                            if (height > 0) append("${height}p") else append("Video")
                            if (bitrateKbps > 0) append(" (${bitrateKbps} kbps)")
                        }
                        qualities.add(
                            VideoQualityOption(
                                id = "${gIdx}_$tIdx",
                                label = label,
                                groupIndex = gIdx,
                                trackIndex = tIdx,
                                isSelected = group.isTrackSelected(tIdx)
                            )
                        )
                    }
                }
                C.TRACK_TYPE_AUDIO -> {
                    for (tIdx in 0 until group.length) {
                        if (!group.isTrackSupported(tIdx)) continue
                        val fmt = group.getTrackFormat(tIdx)
                        val lang = fmt.language ?: "und"
                        val label = fmt.label ?: lang.uppercase()
                        audios.add(
                            AudioTrackOption(
                                id = "${gIdx}_$tIdx",
                                label = label,
                                language = lang,
                                groupIndex = gIdx,
                                trackIndex = tIdx,
                                isSelected = group.isTrackSelected(tIdx)
                            )
                        )
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (tIdx in 0 until group.length) {
                        if (!group.isTrackSupported(tIdx)) continue
                        val fmt = group.getTrackFormat(tIdx)
                        val lang = fmt.language ?: "und"
                        val label = fmt.label ?: lang.uppercase()
                        subtitles.add(
                            SubtitleTrackOption(
                                id = "${gIdx}_$tIdx",
                                label = label,
                                language = lang,
                                groupIndex = gIdx,
                                trackIndex = tIdx,
                                isSelected = group.isTrackSelected(tIdx)
                            )
                        )
                    }
                }
            }
        }

        val hasTextOverride = !exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) &&
            subtitles.any { it.isSelected }
        val hasVideoOverride = exoPlayer.trackSelectionParameters.overrides.keys.any {
            it.type == C.TRACK_TYPE_VIDEO
        }

        _state.update {
            it.copy(
                videoQualities = qualities.distinctBy { q -> q.label },
                audioTracks = audios,
                subtitleTracks = subtitles,
                isAutoQuality = !hasVideoOverride,
                subtitlesDisabled = !hasTextOverride
            )
        }
    }

    private fun handlePlaybackError(error: PlaybackException) {
        val mappedType = mapPlaybackError(error)
        val currentRetry = _state.value.retryAttempt
        val maxRetries = _state.value.maxRetries
        val canRetry = mappedType == AppErrorType.STREAM_UNAVAILABLE || mappedType == AppErrorType.PLAYBACK_FAILED

        if (canRetry && currentRetry < maxRetries && currentChannel != null) {
            val nextAttempt = currentRetry + 1
            _state.update {
                it.copy(
                    isBuffering = true,
                    retryAttempt = nextAttempt,
                    errorType = null,
                    errorMessage = null
                )
            }
            retryJob?.cancel()
            retryJob = scope.launch {
                delay(1800L * nextAttempt)
                val channel = currentChannel ?: return@launch
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
            }
        } else {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorType = mappedType,
                    errorMessage = error.localizedMessage ?: "Stream playback interrupted"
                )
            }
        }
    }

    companion object {
        private const val TAG = "NovaPlayerController"

        fun mapPlaybackError(error: PlaybackException): AppErrorType =
            mapPlaybackErrorCode(error.errorCode)

        fun mapPlaybackErrorCode(errorCode: Int): AppErrorType {
            return when (errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> AppErrorType.STREAM_UNAVAILABLE
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> AppErrorType.STREAM_UNAVAILABLE
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> AppErrorType.UNSUPPORTED_FORMAT
                else -> AppErrorType.PLAYBACK_FAILED
            }
        }
    }
}
