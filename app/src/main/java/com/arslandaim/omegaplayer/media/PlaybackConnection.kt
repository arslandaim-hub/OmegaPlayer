/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.media

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.arslandaim.omegaplayer.service.PlaybackService
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackConnection @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _mediaController = MutableStateFlow<MediaController?>(null)
    val mediaController = _mediaController.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _currentMediaItem = MutableStateFlow<MediaItem?>(null)
    val currentMediaItem = _currentMediaItem.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed = _playbackSpeed.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode = _repeatMode.asStateFlow()

    private val _shuffleModeEnabled = MutableStateFlow(false)
    val shuffleModeEnabled = _shuffleModeEnabled.asStateFlow()

    private val _currentTracks = MutableStateFlow(Tracks.EMPTY)
    val currentTracks = _currentTracks.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _currentMediaItem.value = mediaItem
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _playbackSpeed.value = playbackParameters.speed
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = repeatMode
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _shuffleModeEnabled.value = shuffleModeEnabled
        }

        override fun onTracksChanged(tracks: Tracks) {
            _currentTracks.value = tracks
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            val ctrl = _mediaController.value ?: return
            if (ctrl.mediaItemCount == 0) {
                _currentMediaItem.value = null
            }
        }
    }

    init {
        initializeController()
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    fun ensureConnected() {
        val existing = _mediaController.value
        if (existing != null && existing.isConnected) return
        initializeController()
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun initializeController() {
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken)
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(controller: MediaController) {
                    Log.w("PlaybackConnection", "MediaController disconnected")
                    _mediaController.value = null
                    _isPlaying.value = false
                    _currentMediaItem.value = null
                    controllerFuture = null
                }
            })
            .buildAsync()
        controllerFuture = future

        // Always execute on MainExecutor — MediaController must be accessed on Main Looper
        future.addListener({
            try {
                val controller = future.get()
                _mediaController.value = controller
                _isPlaying.value = controller.isPlaying
                _currentMediaItem.value = controller.currentMediaItem
                _playbackSpeed.value = controller.playbackParameters.speed
                _repeatMode.value = controller.repeatMode
                _shuffleModeEnabled.value = controller.shuffleModeEnabled
                _currentTracks.value = controller.currentTracks
                controller.addListener(playerListener)
            } catch (e: Exception) {
                Log.e("PlaybackConnection", "Failed to connect to MediaController", e)
                controllerFuture = null
            }
        }, ContextCompat.getMainExecutor(context))
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    fun setPreferSoftwareDecoder(preferSw: Boolean) {
        val controller = _mediaController.value ?: return
        val args = Bundle().apply {
            putBoolean(PlaybackService.EXTRA_PREFER_SW_DECODER, preferSw)
        }
        controller.sendCustomCommand(
            SessionCommand(PlaybackService.COMMAND_SET_DECODER_MODE, Bundle.EMPTY),
            args
        )
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    fun isVideoItem(mediaItem: MediaItem?): Boolean {
        if (mediaItem == null) return false
        val extraType = mediaItem.mediaMetadata.extras?.getString(PlaybackService.EXTRA_MEDIA_TYPE)
        if (extraType == PlaybackService.MEDIA_TYPE_VIDEO) return true
        if (extraType == PlaybackService.MEDIA_TYPE_AUDIO) return false

        val mimeType = mediaItem.localConfiguration?.mimeType?.lowercase() ?: ""
        if (mimeType.startsWith("video/")) return true
        if (mimeType.startsWith("audio/")) return false

        val uriStr = mediaItem.localConfiguration?.uri?.toString()?.lowercase() ?: ""
        if (uriStr.contains("/video/")) return true
        if (uriStr.contains("/audio/")) return false

        val videoExtensions = listOf(".mp4", ".mkv", ".webm", ".avi", ".mov", ".3gp", ".m4v", ".flv", ".ts", ".wmv")
        return videoExtensions.any { uriStr.endsWith(it) }
    }

    fun play() = _mediaController.value?.play()
    fun pause() = _mediaController.value?.pause()
    fun stopAndClear() {
        _mediaController.value?.let {
            it.stop()
            it.clearMediaItems()
        }
        _currentMediaItem.value = null
        _isPlaying.value = false
    }
}
