/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.service

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.arslandaim.omegaplayer.MainActivity
import com.arslandaim.omegaplayer.data.ThemePreferences
import com.arslandaim.omegaplayer.media.AudioEffectsController
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@UnstableApi
@AndroidEntryPoint
class PlaybackService : MediaSessionService() {

    companion object {
        const val COMMAND_SET_DECODER_MODE = "com.arslandaim.omegaplayer.SET_DECODER_MODE"
        const val EXTRA_PREFER_SW_DECODER = "prefer_sw_decoder"
        const val EXTRA_MEDIA_TYPE = "omega_media_type"
        const val MEDIA_TYPE_VIDEO = "video"
        const val MEDIA_TYPE_AUDIO = "audio"
    }

    @Inject
    lateinit var audioEffectsController: AudioEffectsController

    @Inject
    lateinit var themePreferences: ThemePreferences

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var preferSoftwareDecoder: Boolean = false

    override fun onCreate() {
        super.onCreate()

        serviceScope.launch {
            preferSoftwareDecoder = themePreferences.playbackPreferences.first().preferSoftwareDecoder
        }

        // Dynamic codec selector supporting instant HW <-> SW decoder switching with fallback
        val dynamicCodecSelector = MediaCodecSelector { mimeType, requiresSecure, requiresTunneling ->
            val defaultDecoders = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecure,
                requiresTunneling
            )
            if (preferSoftwareDecoder) {
                defaultDecoders.sortedByDescending { it.softwareOnly }
            } else {
                defaultDecoders
            }
        }

        val renderersFactory = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setMediaCodecSelector(dynamicCodecSelector)

        // Optimized for crisp local/offline playback and fast seeking
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                8_000,   // minBufferMs
                30_000,  // maxBufferMs
                500,     // bufferForPlaybackMs (fast offline start)
                1_500    // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setLoadControl(loadControl)
            .setSeekParameters(SeekParameters.CLOSEST_SYNC)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        exoPlayer = player

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioEffectsController.attachToSession(audioSessionId)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    audioEffectsController.attachToSession(player.audioSessionId)
                }
            }
        })

        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            audioEffectsController.attachToSession(player.audioSessionId)
        }

        val sessionIntent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("omegaplayer://nowplaying")
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            sessionIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val baseResult = super.onConnect(session, controller)
                val customCommands = baseResult.availableSessionCommands.buildUpon()
                    .add(SessionCommand(COMMAND_SET_DECODER_MODE, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(customCommands)
                    .setAvailablePlayerCommands(baseResult.availablePlayerCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                if (customCommand.customAction == COMMAND_SET_DECODER_MODE) {
                    val preferSw = args.getBoolean(EXTRA_PREFER_SW_DECODER, false)
                    preferSoftwareDecoder = preferSw
                    serviceScope.launch {
                        themePreferences.savePreferSoftwareDecoder(preferSw)
                    }
                    // Force decoder re-selection while preserving exact playback state
                    val currentPos = player.currentPosition
                    val wasPlaying = player.playWhenReady
                    val currentIdx = player.currentMediaItemIndex
                    if (player.mediaItemCount > 0) {
                        val items = (0 until player.mediaItemCount).map { player.getMediaItemAt(it) }
                        player.stop()
                        player.setMediaItems(items, currentIdx, currentPos)
                        player.prepare()
                        player.playWhenReady = wasPlaying
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(pendingIntent)
            .setCallback(callback)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        audioEffectsController.releaseEffects()
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        exoPlayer = null
        super.onDestroy()
    }
}
