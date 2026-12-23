/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.arslandaim.omegaplayer.media.PlaybackConnection

@Composable
fun NowPlayingBar(
    playbackConnection: PlaybackConnection,
    onAudioClick: (String) -> Unit,
    onVideoClick: (String) -> Unit
) {
    val currentMediaItem by playbackConnection.currentMediaItem.collectAsState()
    val isPlaying by playbackConnection.isPlaying.collectAsState()
    val controller by playbackConnection.mediaController.collectAsState()

    val item = currentMediaItem
    val isVideo = playbackConnection.isVideoItem(item)

    AnimatedVisibility(
        visible = item != null,
        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
    ) {
        val activeItem = item ?: return@AnimatedVisibility
        val uriString = activeItem.localConfiguration?.uri?.toString().orEmpty()
        if (uriString.isEmpty()) return@AnimatedVisibility

        if (isVideo) {
            VideoMiniPlayer(
                mediaItem = activeItem,
                isPlaying = isPlaying,
                controller = controller,
                onClick = { onVideoClick(uriString) },
                onPlayPause = {
                    if (isPlaying) playbackConnection.pause() else playbackConnection.play()
                },
                onClose = { playbackConnection.stopAndClear() }
            )
        } else {
            AudioMiniPlayer(
                mediaItem = activeItem,
                isPlaying = isPlaying,
                controller = controller,
                onClick = { onAudioClick(uriString) },
                onPlayPause = {
                    if (isPlaying) playbackConnection.pause() else playbackConnection.play()
                },
                onNext = { controller?.seekToNextMediaItem() },
                onClose = { playbackConnection.stopAndClear() }
            )
        }
    }
}
