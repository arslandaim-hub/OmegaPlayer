/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.ui.feature.player

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.arslandaim.omegaplayer.R
import com.arslandaim.omegaplayer.ui.common.EqualizerBottomSheet
import com.arslandaim.omegaplayer.ui.common.SleepTimerDialog
import com.arslandaim.omegaplayer.ui.theme.CinemaGold
import com.arslandaim.omegaplayer.ui.theme.PlayerScrimBottom
import com.arslandaim.omegaplayer.ui.theme.PlayerScrimTop
import com.arslandaim.omegaplayer.util.FormatUtils
import com.arslandaim.omegaplayer.util.findActivity
import com.arslandaim.omegaplayer.viewmodel.VideoViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(UnstableApi::class)
private enum class AspectRatioOption(val label: String, val resizeMode: Int, val aspectOverride: Float? = null) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    CROP("Crop", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    STRETCH("Stretch", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    RATIO_16_9("16:9", AspectRatioFrameLayout.RESIZE_MODE_FIT, 16f / 9f),
    RATIO_4_3("4:3", AspectRatioFrameLayout.RESIZE_MODE_FIT, 4f / 3f)
}

private enum class GestureMode { NONE, BRIGHTNESS, VOLUME, SEEK }

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    videoUri: String,
    viewModel: VideoViewModel,
    isInPipMode: Boolean,
    onEnterPip: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val controller by viewModel.mediaController.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val playbackSpeed by viewModel.playbackSpeed.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()
    val currentTracks by viewModel.currentTracks.collectAsState()
    val playbackPrefs by viewModel.playbackPreferences.collectAsState()
    val isBackgroundPlay by viewModel.isBackgroundPlayEnabled.collectAsState()
    val sleepTimerActive by viewModel.sleepTimerActive.collectAsState()
    val sleepTimerLeft by viewModel.sleepTimerTimeLeft.collectAsState()
    val videos by viewModel.videos.collectAsState()

    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxStreamVolume = remember(audioManager) {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }

    // Core UI state
    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockPill by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }

    // Timeline state
    var currentPosition by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var bufferedPosition by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableLongStateOf(0L) }
    var showRemainingTime by remember { mutableStateOf(false) }

    // Auto-resume banner
    var resumedFromMs by remember { mutableLongStateOf(0L) }
    var showResumePill by remember { mutableStateOf(false) }

    // Aspect ratio & Pinch-to-Zoom
    var aspectOption by remember { mutableStateOf(AspectRatioOption.FIT) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Gesture feedback HUDs
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var gestureHudIcon by remember { mutableStateOf<ImageVector?>(null) }
    var gestureHudProgress by remember { mutableFloatStateOf(-1f) } // 0..1 or 0..2 for boost
    var gestureHudIsBoost by remember { mutableStateOf(false) }
    var doubleTapFeedback by remember { mutableStateOf<Pair<Boolean, Int>?>(null) } // isForward to cumulativeSeconds
    var isSpeedBoostActive by remember { mutableStateOf(false) }
    var preBoostSpeed by remember { mutableFloatStateOf(1f) }

    // A-B Loop
    var loopStartMs by remember { mutableLongStateOf(-1L) }
    var loopEndMs by remember { mutableLongStateOf(-1L) }

    // Sheets & Dialogs
    var showTracksSheet by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    // Brightness state (0..1)
    var currentBrightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it in 0.01f..1f } ?: 0.5f
        )
    }

    // Combined volume (0f..2f: 0..1 hardware, 1..2 software LoudnessEnhancer)
    val initialBoost by viewModel.audioEffectsController.volumeBoostPercent.collectAsState()
    var combinedVolume by remember {
        mutableFloatStateOf(
            (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxStreamVolume) +
                (initialBoost / 100f)
        )
    }

    // Subtitle picker launcher
    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val attached = viewModel.attachExternalSubtitle(uri)
            Toast.makeText(
                context,
                if (attached) "External subtitle loaded" else "Unable to attach subtitle",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // Ensure MediaController is connected and start playing requested video
    LaunchedEffect(videoUri, controller) {
        viewModel.playbackConnection.ensureConnected()
        val ctrl = controller ?: return@LaunchedEffect
        val targetUri = FormatUtils.normalizeMediaUri(videoUri)
        if (targetUri == Uri.EMPTY) return@LaunchedEffect

        val activeUri = ctrl.currentMediaItem?.localConfiguration?.uri
        if (activeUri?.toString() != targetUri.toString()) {
            val resumePos = viewModel.getResumePosition(targetUri.toString())
            if (resumePos > 3_000L) {
                resumedFromMs = resumePos
                showResumePill = true
            }
            viewModel.playVideoQueue(targetUri = targetUri, startPositionMs = resumePos)
        }
    }

    // Auto-hide resume pill after 5 seconds
    LaunchedEffect(showResumePill) {
        if (showResumePill) {
            delay(5000L)
            showResumePill = false
        }
    }

    // Observe player events (buffering, errors, auto-play next behavior)
    DisposableEffect(controller) {
        val ctrl = controller
        if (ctrl == null) return@DisposableEffect onDispose {}

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playerError = null
                    duration = ctrl.duration.coerceAtLeast(0L)
                }
                if (playbackState == Player.STATE_ENDED) {
                    viewModel.savePlaybackProgress()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                playerError = error.localizedMessage ?: "Unable to decode or play this video file."
            }

            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                playerError = null
                loopStartMs = -1L
                loopEndMs = -1L
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && !playbackPrefs.autoPlayNext) {
                    ctrl.pause()
                }
            }
        }
        ctrl.addListener(listener)
        onDispose {
            ctrl.removeListener(listener)
        }
    }

    // Timeline polling + A-B loop enforcement + periodic progress save
    LaunchedEffect(controller, isPlaying, loopStartMs, loopEndMs) {
        var tickCount = 0
        while (true) {
            val ctrl = controller
            if (ctrl != null) {
                val pos = ctrl.currentPosition.coerceAtLeast(0L)
                val dur = ctrl.duration.coerceAtLeast(0L)
                if (!isScrubbing) currentPosition = pos
                if (dur > 0L) duration = dur
                bufferedPosition = ctrl.bufferedPosition.coerceAtLeast(0L)

                if (loopStartMs >= 0L && loopEndMs > loopStartMs && pos >= loopEndMs) {
                    ctrl.seekTo(loopStartMs)
                }
                if (isPlaying && tickCount % 16 == 0 && pos > 0L) {
                    viewModel.savePlaybackProgress()
                }
            }
            tickCount++
            delay(300L)
        }
    }

    // Auto-hide controls after 3.5s when playing
    val anyOverlayOpen = showTracksSheet || showToolsSheet || showQueueSheet || showSleepDialog || showEqualizerSheet || showInfoDialog
    LaunchedEffect(showControls, isPlaying, isScrubbing, anyOverlayOpen) {
        if (showControls && isPlaying && !isScrubbing && !anyOverlayOpen) {
            delay(3500L)
            showControls = false
        }
    }

    // Keep screen on ONLY while actively playing video
    DisposableEffect(activity, isPlaying) {
        if (isPlaying) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Fullscreen immersive bars & lifecycle pause/save handling
    DisposableEffect(activity, lifecycleOwner) {
        val window = activity?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        insetsController?.apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                viewModel.savePlaybackProgress()
                if (!isBackgroundPlay && !isInPipMode && activity?.isInPictureInPictureMode != true) {
                    controller?.pause()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.savePlaybackProgress()
            viewModel.audioEffectsController.setVolumeBoostPercent(0)
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                act.window?.let { win ->
                    val lp = win.attributes
                    lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    win.attributes = lp
                }
            }
        }
    }

    // Back handler respects lock state
    val unlockPrompt = stringResource(R.string.unlock_player_prompt)
    BackHandler {
        if (isLocked) {
            showUnlockPill = true
            Toast.makeText(context, unlockPrompt, Toast.LENGTH_SHORT).show()
        } else {
            viewModel.savePlaybackProgress()
            if (!isBackgroundPlay) controller?.pause()
            onBack()
        }
    }

    // Auto-hide lock prompt pill
    LaunchedEffect(showUnlockPill) {
        if (showUnlockPill) {
            delay(2500L)
            showUnlockPill = false
        }
    }

    // Active video metadata
    val activeMediaItem = controller?.currentMediaItem
    val activeUriStr = activeMediaItem?.localConfiguration?.uri?.toString() ?: videoUri
    val matchedVideo = remember(videos, activeUriStr) {
        videos.find { it.uri.toString() == activeUriStr }
    }
    val displayTitle = activeMediaItem?.mediaMetadata?.title?.toString()
        ?: matchedVideo?.name
        ?: FormatUtils.resolveDisplayName(context, FormatUtils.normalizeMediaUri(activeUriStr))
        ?: stringResource(R.string.video_playback_default_title)

    val resolutionText = remember(matchedVideo, currentTracks) {
        val fromModel = matchedVideo?.let { FormatUtils.formatResolutionBadge(it.width, it.height) }
        if (fromModel != null) fromModel
        else {
            val videoFormat = currentTracks.groups
                .firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.isSelected }
                ?.let { group ->
                    (0 until group.length).firstOrNull { group.isTrackSelected(it) }?.let { group.getTrackFormat(it) }
                }
            if (videoFormat != null && videoFormat.width > 0 && videoFormat.height > 0) {
                FormatUtils.formatResolutionBadge(videoFormat.width, videoFormat.height)
            } else null
        }
    }

    val seekStepMs = playbackPrefs.seekStepSeconds * 1000L

    // Double-tap & long-press tracking refs
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapX by remember { mutableFloatStateOf(0f) }
    var cumulativeDoubleTapSec by remember { mutableIntStateOf(0) }
    var singleTapJob by remember { mutableStateOf<Job?>(null) }
    var doubleTapClearJob by remember { mutableStateOf<Job?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Hardware-Accelerated PlayerView with Pinch-to-Zoom & Styled Subtitles
        var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
        AndroidView(
            factory = { ctx ->
                val view = LayoutInflater.from(ctx).inflate(R.layout.player_view, null) as PlayerView
                view.useController = false
                view.subtitleView?.apply {
                    setStyle(
                        CaptionStyleCompat(
                            AndroidColor.WHITE,
                            AndroidColor.argb(140, 0, 0, 0),
                            AndroidColor.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                            AndroidColor.BLACK,
                            null
                        )
                    )
                    setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                }
                playerViewRef = view
                view
            },
            update = { view ->
                if (view.player !== controller) {
                    view.player = controller
                }
                view.resizeMode = aspectOption.resizeMode
                val contentFrame = view.findViewById<AspectRatioFrameLayout?>(androidx.media3.ui.R.id.exo_content_frame)
                if (aspectOption.aspectOverride != null) {
                    contentFrame?.setAspectRatio(aspectOption.aspectOverride!!)
                }
            },
            onRelease = { view ->
                view.player = null
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = panOffset.x
                    translationY = panOffset.y
                }
        )

        DisposableEffect(Unit) {
            onDispose {
                playerViewRef?.player = null
                playerViewRef = null
            }
        }

        // 2. Unified Gesture Surface (Single-Tap, Double-Tap Seek, Long-Press 2x, Brightness, Volume+200% Boost, Seek Scrub, Pinch-to-Zoom)
        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked, seekStepMs, duration, controller) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            if (isLocked) {
                                // Only flash unlock pill on tap when locked
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.all { !it.pressed }) {
                                        showUnlockPill = true
                                        break
                                    }
                                }
                                return@awaitEachGesture
                            }

                            val viewWidth = size.width.toFloat().coerceAtLeast(1f)
                            val viewHeight = size.height.toFloat().coerceAtLeast(1f)
                            val startPos = firstDown.position
                            val touchSlop = viewConfiguration.touchSlop

                            var mode = GestureMode.NONE
                            var multiTouch = false
                            var movedBeyondSlop = false
                            var dragStartSeekPos = controller?.currentPosition?.coerceAtLeast(0L) ?: currentPosition
                            var pendingSeekTarget = dragStartSeekPos
                            var speedBoostTriggered = false

                            // Launch long-press 2x speed boost watcher
                            val longPressJob = scope.launch {
                                delay(420L)
                                if (!movedBeyondSlop && !multiTouch) {
                                    controller?.let { ctrl ->
                                        preBoostSpeed = ctrl.playbackParameters.speed
                                        ctrl.setPlaybackSpeed(2.0f)
                                        isSpeedBoostActive = true
                                        speedBoostTriggered = true
                                        showControls = false
                                    }
                                }
                            }

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break

                                    // Multi-finger Pinch-to-Zoom
                                    if (pressed.size >= 2) {
                                        multiTouch = true
                                        movedBeyondSlop = true
                                        longPressJob.cancel()
                                        val zoomDelta = event.calculateZoom()
                                        val panDelta = event.calculatePan()
                                        val centroidSize = event.calculateCentroidSize(useCurrent = false)
                                        if (centroidSize > 0f) {
                                            val newScale = (zoomScale * zoomDelta).coerceIn(1f, 3f)
                                            zoomScale = newScale
                                            if (newScale > 1.01f) {
                                                val maxPanX = (viewWidth * (newScale - 1f)) / 2f
                                                val maxPanY = (viewHeight * (newScale - 1f)) / 2f
                                                panOffset = Offset(
                                                    x = (panOffset.x + panDelta.x).coerceIn(-maxPanX, maxPanX),
                                                    y = (panOffset.y + panDelta.y).coerceIn(-maxPanY, maxPanY)
                                                )
                                            } else {
                                                panOffset = Offset.Zero
                                            }
                                            event.changes.forEach { it.consume() }
                                        }
                                        continue
                                    }

                                    if (multiTouch || speedBoostTriggered) continue

                                    val change = pressed.first()
                                    val delta = change.position - startPos
                                    if (!movedBeyondSlop && delta.getDistance() > touchSlop) {
                                        movedBeyondSlop = true
                                        longPressJob.cancel()
                                        mode = if (abs(delta.x) > abs(delta.y)) {
                                            dragStartSeekPos = controller?.currentPosition?.coerceAtLeast(0L) ?: currentPosition
                                            pendingSeekTarget = dragStartSeekPos
                                            GestureMode.SEEK
                                        } else {
                                            if (startPos.x < viewWidth * 0.5f) GestureMode.BRIGHTNESS
                                            else GestureMode.VOLUME
                                        }
                                    }

                                    if (movedBeyondSlop) {
                                        val frameDelta = change.position - change.previousPosition
                                        change.consume()
                                        when (mode) {
                                            GestureMode.BRIGHTNESS -> {
                                                val step = -frameDelta.y / (viewHeight * 0.65f)
                                                currentBrightness = (currentBrightness + step).coerceIn(0.01f, 1f)
                                                activity?.window?.let { win ->
                                                    val lp = win.attributes
                                                    lp.screenBrightness = currentBrightness
                                                    win.attributes = lp
                                                }
                                                gestureHudIcon = Icons.Default.Brightness6
                                                gestureHudProgress = currentBrightness
                                                gestureHudIsBoost = false
                                                gestureHudText = "${(currentBrightness * 100).toInt()}%"
                                            }
                                            GestureMode.VOLUME -> {
                                                val step = -frameDelta.y / (viewHeight * 0.6f)
                                                combinedVolume = (combinedVolume + step * 1.4f).coerceIn(0f, 2f)
                                                val hwRatio = combinedVolume.coerceAtMost(1f)
                                                val hwVol = (hwRatio * maxStreamVolume).toInt().coerceIn(0, maxStreamVolume)
                                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, hwVol, 0)
                                                val boostPct = ((combinedVolume - 1f).coerceAtLeast(0f) * 100f).toInt().coerceIn(0, 100)
                                                viewModel.audioEffectsController.setVolumeBoostPercent(boostPct)

                                                gestureHudIcon = Icons.AutoMirrored.Filled.VolumeUp
                                                gestureHudProgress = combinedVolume / 2f
                                                gestureHudIsBoost = boostPct > 0
                                                gestureHudText = "${(combinedVolume * 100).toInt()}%"
                                            }
                                            GestureMode.SEEK -> {
                                                val deltaMs = ((change.position.x - startPos.x) / viewWidth * 90_000L).toLong()
                                                val maxDur = duration.coerceAtLeast(1L)
                                                pendingSeekTarget = (dragStartSeekPos + deltaMs).coerceIn(0L, maxDur)
                                                val diffSec = ((pendingSeekTarget - dragStartSeekPos) / 1000L).toInt()
                                                val sign = if (diffSec >= 0) "+" else "-"
                                                gestureHudIcon = if (diffSec >= 0) Icons.Default.FastForward else Icons.Default.FastRewind
                                                gestureHudProgress = -1f
                                                gestureHudIsBoost = false
                                                gestureHudText = "${FormatUtils.formatDuration(pendingSeekTarget)}  (${sign}${abs(diffSec)}s)"
                                            }
                                            GestureMode.NONE -> Unit
                                        }
                                    }
                                }
                            } finally {
                                longPressJob.cancel()
                                if (speedBoostTriggered) {
                                    controller?.setPlaybackSpeed(preBoostSpeed)
                                    isSpeedBoostActive = false
                                }
                                if (mode == GestureMode.SEEK && movedBeyondSlop) {
                                    controller?.seekTo(pendingSeekTarget)
                                    currentPosition = pendingSeekTarget
                                }
                                if (mode != GestureMode.NONE) {
                                    gestureHudText = null
                                    gestureHudIcon = null
                                    gestureHudProgress = -1f
                                }
                            }

                            // Handle Tap / Double-Tap when finger lifts without dragging or speed-boost
                            if (!movedBeyondSlop && !multiTouch && !speedBoostTriggered) {
                                val now = System.currentTimeMillis()
                                val isDoubleTap = (now - lastTapTimeMs) < 300L && abs(startPos.x - lastTapX) < viewWidth * 0.45f
                                if (isDoubleTap) {
                                    singleTapJob?.cancel()
                                    val isForward = startPos.x >= viewWidth * 0.5f
                                    controller?.let { ctrl ->
                                        val delta = if (isForward) seekStepMs else -seekStepMs
                                        val maxDur = ctrl.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                                        val target = (ctrl.currentPosition + delta).coerceIn(0L, maxDur)
                                        ctrl.seekTo(target)
                                        currentPosition = target
                                    }
                                    val prevDir = doubleTapFeedback?.first
                                    cumulativeDoubleTapSec = if (prevDir == isForward) {
                                        cumulativeDoubleTapSec + playbackPrefs.seekStepSeconds
                                    } else {
                                        playbackPrefs.seekStepSeconds
                                    }
                                    doubleTapFeedback = isForward to cumulativeDoubleTapSec
                                    doubleTapClearJob?.cancel()
                                    doubleTapClearJob = scope.launch {
                                        delay(750L)
                                        doubleTapFeedback = null
                                        cumulativeDoubleTapSec = 0
                                    }
                                    lastTapTimeMs = now
                                } else {
                                    lastTapTimeMs = now
                                    lastTapX = startPos.x
                                    singleTapJob?.cancel()
                                    singleTapJob = scope.launch {
                                        delay(260L)
                                        showControls = !showControls
                                    }
                                }
                            }
                        }
                    }
            )
        }

        // 3. Buffering Spinner
        if (isBuffering && playerError == null) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 4. Floating Feedback Pills (2x Speed Boost, Gesture HUD, Double-Tap Seek, Reset Zoom, Auto-Resume)
        if (!isInPipMode) {
            // 2.0x Long-Press Speed Boost Pill
            AnimatedVisibility(
                visible = isSpeedBoostActive,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 18.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FastForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("2.0x Speed", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Gesture HUD (Brightness / Volume+Boost / Horizontal Seek)
            gestureHudText?.let { hudText ->
                Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.dp,
                        if (gestureHudIsBoost) CinemaGold.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            gestureHudIcon?.let { icon ->
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (gestureHudIsBoost) CinemaGold else Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = hudText,
                                color = if (gestureHudIsBoost) CinemaGold else Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (gestureHudProgress >= 0f) {
                            LinearProgressIndicator(
                                progress = { gestureHudProgress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .width(136.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = if (gestureHudIsBoost) CinemaGold else MaterialTheme.colorScheme.primary,
                                trackColor = Color.White.copy(alpha = 0.25f)
                            )
                        }
                    }
                }
            }

            // Double-Tap Seek Feedback
            doubleTapFeedback?.let { (isForward, seconds) ->
                Surface(
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .align(if (isForward) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(horizontal = 36.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isForward) Icons.Default.FastForward else Icons.Default.FastRewind,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isForward) "+${seconds}s" else "-${seconds}s",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }

            // Auto-Resume Pill with Start Over CTA
            AnimatedVisibility(
                visible = showResumePill && !isLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 18.dp, bottom = 124.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Resumed at ${FormatUtils.formatDuration(resumedFromMs)}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(
                            onClick = {
                                controller?.seekTo(0L)
                                currentPosition = 0L
                                showResumePill = false
                            }
                        ) {
                            Text("Start Over", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Reset Zoom Pill
            AnimatedVisibility(
                visible = zoomScale > 1.03f && !isLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 64.dp, end = 16.dp)
            ) {
                Surface(
                    onClick = {
                        zoomScale = 1f
                        panOffset = Offset.Zero
                    },
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = "${stringResource(R.string.reset_zoom)} (${String.format(java.util.Locale.getDefault(), "%.1fx", zoomScale)})",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Locked Screen Floating Unlock Pill
            AnimatedVisibility(
                visible = isLocked && showUnlockPill,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 32.dp)
            ) {
                Surface(
                    onClick = {
                        isLocked = false
                        showUnlockPill = false
                        showControls = true
                    },
                    color = Color.Black.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = "Unlock",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tap to Unlock Controls",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // 5. Cinema Controls HUD
        AnimatedVisibility(
            visible = showControls && !isLocked && !isInPipMode && playerError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val hudWidth = maxWidth
                val isCompactHud = hudWidth < 400.dp
                val isUltraNarrowHud = hudWidth < 340.dp
                var hudOverflowOpen by remember { mutableStateOf(false) }

                val hasQueue = (controller?.mediaItemCount ?: 0) > 1
                val supportsPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

                // Top Scrim + Adaptive Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(PlayerScrimTop, Color.Transparent)))
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        viewModel.savePlaybackProgress()
                        if (!isBackgroundPlay) controller?.pause()
                        onBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = Color.White
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayTitle,
                            color = Color.White,
                            style = if (isUltraNarrowHud) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (resolutionText != null) {
                                Text(
                                    text = resolutionText,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (playbackSpeed != 1f) {
                                Text(
                                    text = "${playbackSpeed}x",
                                    color = Color.White.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (loopStartMs >= 0L && loopEndMs > loopStartMs) {
                                Text(
                                    text = "A–B Loop",
                                    color = CinemaGold,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (sleepTimerActive) {
                                Text(
                                    text = "Sleep ${FormatUtils.formatDuration(sleepTimerLeft)}",
                                    color = Color.White.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    if (!isCompactHud) {
                        if (supportsPip) {
                            IconButton(onClick = onEnterPip) {
                                Icon(
                                    imageVector = Icons.Default.PictureInPictureAlt,
                                    contentDescription = stringResource(R.string.pip_mode),
                                    tint = Color.White
                                )
                            }
                        }
                        IconButton(onClick = { showTracksSheet = true }) {
                            Icon(
                                imageVector = Icons.Default.Subtitles,
                                contentDescription = stringResource(R.string.tracks_title),
                                tint = Color.White
                            )
                        }
                        if (hasQueue) {
                            IconButton(onClick = { showQueueSheet = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                    contentDescription = stringResource(R.string.queue),
                                    tint = Color.White
                                )
                            }
                        }
                        IconButton(onClick = { showToolsSheet = true }) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = stringResource(R.string.playback_tools),
                                tint = Color.White
                            )
                        }
                    } else {
                        if (!isUltraNarrowHud) {
                            IconButton(onClick = { showTracksSheet = true }) {
                                Icon(
                                    imageVector = Icons.Default.Subtitles,
                                    contentDescription = stringResource(R.string.tracks_title),
                                    tint = Color.White
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { hudOverflowOpen = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.action_more),
                                    tint = Color.White
                                )
                            }
                            DropdownMenu(
                                expanded = hudOverflowOpen,
                                onDismissRequest = { hudOverflowOpen = false }
                            ) {
                                if (isUltraNarrowHud) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.tracks_title)) },
                                        leadingIcon = { Icon(Icons.Default.Subtitles, contentDescription = null) },
                                        onClick = {
                                            hudOverflowOpen = false
                                            showTracksSheet = true
                                        }
                                    )
                                }
                                if (supportsPip) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.pip_mode)) },
                                        leadingIcon = { Icon(Icons.Default.PictureInPictureAlt, contentDescription = null) },
                                        onClick = {
                                            hudOverflowOpen = false
                                            onEnterPip()
                                        }
                                    )
                                }
                                if (hasQueue) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.queue)) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                                        onClick = {
                                            hudOverflowOpen = false
                                            showQueueSheet = true
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.playback_tools)) },
                                    leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null) },
                                    onClick = {
                                        hudOverflowOpen = false
                                        showToolsSheet = true
                                    }
                                )
                            }
                        }
                    }
                }

                // Responsive Center Transport Deck
                val deckSpacing = when {
                    isUltraNarrowHud -> 6.dp
                    isCompactHud -> 12.dp
                    else -> 22.dp
                }
                val playButtonSize = if (isUltraNarrowHud) 54.dp else if (isCompactHud) 60.dp else 66.dp
                val deckIconSize = if (isUltraNarrowHud) 26.dp else 32.dp
                val seekIconSize = if (isUltraNarrowHud) 28.dp else 34.dp
                val secondaryBtnSize = if (isUltraNarrowHud) 40.dp else 48.dp

                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(deckSpacing),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val hasPrev = controller?.hasPreviousMediaItem() == true
                    val hasNext = controller?.hasNextMediaItem() == true

                    if (hasPrev || hasNext) {
                        IconButton(
                            onClick = { controller?.seekToPreviousMediaItem() },
                            enabled = hasPrev,
                            modifier = Modifier.size(secondaryBtnSize)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipPrevious,
                                contentDescription = "Previous video",
                                tint = if (hasPrev) Color.White else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(deckIconSize)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            controller?.let { ctrl ->
                                val target = (ctrl.currentPosition - seekStepMs).coerceAtLeast(0L)
                                ctrl.seekTo(target)
                                currentPosition = target
                            }
                        },
                        modifier = Modifier.size(secondaryBtnSize)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FastRewind,
                            contentDescription = "Rewind",
                            tint = Color.White,
                            modifier = Modifier.size(seekIconSize)
                        )
                    }

                    Surface(
                        onClick = {
                            controller?.let { ctrl ->
                                if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
                            }
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                        modifier = Modifier.size(playButtonSize)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(if (isUltraNarrowHud) 32.dp else 38.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            controller?.let { ctrl ->
                                val maxDur = ctrl.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                                val target = (ctrl.currentPosition + seekStepMs).coerceAtMost(maxDur)
                                ctrl.seekTo(target)
                                currentPosition = target
                            }
                        },
                        modifier = Modifier.size(secondaryBtnSize)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FastForward,
                            contentDescription = "Forward",
                            tint = Color.White,
                            modifier = Modifier.size(seekIconSize)
                        )
                    }

                    if (hasPrev || hasNext) {
                        IconButton(
                            onClick = { controller?.seekToNextMediaItem() },
                            enabled = hasNext,
                            modifier = Modifier.size(secondaryBtnSize)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = "Next video",
                                tint = if (hasNext) Color.White else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(deckIconSize)
                            )
                        }
                    }
                }

                // Bottom Scrim + Scrubber + Quick Action Pills
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, PlayerScrimBottom)))
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    val displayedPos = if (isScrubbing) scrubPosition else currentPosition
                    val safeMax = duration.coerceAtLeast(1L).toFloat()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = FormatUtils.formatDuration(displayedPos),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (showRemainingTime && duration > 0L) {
                                "-${FormatUtils.formatDuration((duration - displayedPos).coerceAtLeast(0L))}"
                            } else {
                                FormatUtils.formatDuration(duration)
                            },
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.clickable { showRemainingTime = !showRemainingTime }
                        )
                    }

                    Slider(
                        value = displayedPos.toFloat().coerceIn(0f, safeMax),
                        onValueChange = { value ->
                            isScrubbing = true
                            scrubPosition = value.toLong()
                        },
                        onValueChangeFinished = {
                            controller?.seekTo(scrubPosition)
                            currentPosition = scrubPosition
                            isScrubbing = false
                        },
                        valueRange = 0f..safeMax,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerQuickChip(
                            icon = Icons.Default.Lock,
                            label = "Lock",
                            onClick = {
                                isLocked = true
                                showControls = false
                                showUnlockPill = true
                            }
                        )
                        PlayerQuickChip(
                            icon = Icons.Default.Speed,
                            label = "${playbackSpeed}x",
                            highlighted = playbackSpeed != 1f,
                            onClick = { showToolsSheet = true }
                        )
                        PlayerQuickChip(
                            icon = Icons.Default.AspectRatio,
                            label = aspectOption.label,
                            onClick = {
                                val all = AspectRatioOption.entries
                                aspectOption = all[(aspectOption.ordinal + 1) % all.size]
                            }
                        )
                        PlayerQuickChip(
                            icon = Icons.Default.ScreenRotation,
                            label = "Rotate",
                            onClick = {
                                activity?.let { act ->
                                    val isLandscape = act.resources.configuration.orientation ==
                                        android.content.res.Configuration.ORIENTATION_LANDSCAPE
                                    act.requestedOrientation = if (isLandscape) {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                    } else {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    }
                                }
                            }
                        )
                        PlayerQuickChip(
                            icon = Icons.Default.Headphones,
                            label = "BG Play",
                            highlighted = isBackgroundPlay,
                            onClick = {
                                val next = !isBackgroundPlay
                                viewModel.toggleBackgroundPlay(next)
                                Toast.makeText(
                                    context,
                                    if (next) "Background audio enabled" else "Background audio disabled",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                        PlayerQuickChip(
                            icon = Icons.Default.GraphicEq,
                            label = "EQ",
                            onClick = { showEqualizerSheet = true }
                        )
                    }
                }
            }
        }

        // 6. Error Recovery Overlay (Never trapped on black screen)
        playerError?.let { errMsg ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.88f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(42.dp)
                        )
                        Text(
                            text = stringResource(R.string.playback_error),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = errMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = onBack) {
                                Text(stringResource(R.string.action_back))
                            }
                            Button(onClick = {
                                playerError = null
                                controller?.prepare()
                                controller?.play()
                            }) {
                                Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Modal Bottom Sheets & Dialogs ---

    if (showTracksSheet) {
        TracksSelectionSheet(
            tracks = currentTracks,
            onSelectTrack = { group, trackIndex ->
                controller?.let { ctrl ->
                    val params = ctrl.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(group.type, false)
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(trackIndex)))
                        .build()
                    ctrl.trackSelectionParameters = params
                }
            },
            onDisableSubtitles = {
                controller?.let { ctrl ->
                    ctrl.trackSelectionParameters = ctrl.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                }
            },
            onLoadExternalSubtitle = {
                showTracksSheet = false
                subtitlePickerLauncher.launch(arrayOf("*/*"))
            },
            onDismiss = { showTracksSheet = false }
        )
    }

    if (showToolsSheet) {
        PlaybackToolsSheet(
            currentSpeed = playbackSpeed,
            currentAspect = aspectOption,
            repeatMode = repeatMode,
            preferSwDecoder = playbackPrefs.preferSoftwareDecoder,
            loopStartMs = loopStartMs,
            loopEndMs = loopEndMs,
            currentPositionMs = currentPosition,
            onSpeedChange = { speed -> controller?.setPlaybackSpeed(speed) },
            onAspectChange = { aspectOption = it },
            onRepeatModeCycle = {
                controller?.let { ctrl ->
                    ctrl.repeatMode = when (ctrl.repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
                        Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
                        else -> Player.REPEAT_MODE_OFF
                    }
                }
            },
            onSetLoopA = { loopStartMs = currentPosition; loopEndMs = -1L },
            onSetLoopB = {
                if (loopStartMs >= 0L && currentPosition > loopStartMs + 500L) {
                    loopEndMs = currentPosition
                }
            },
            onClearLoop = { loopStartMs = -1L; loopEndMs = -1L },
            onDecoderToggle = { preferSw ->
                viewModel.setPreferSoftwareDecoder(preferSw)
                Toast.makeText(
                    context,
                    if (preferSw) "Switched to Software Decoder" else "Switched to Hardware Decoder",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onOpenSleepTimer = {
                showToolsSheet = false
                showSleepDialog = true
            },
            onOpenInfo = {
                showToolsSheet = false
                showInfoDialog = true
            },
            onDismiss = { showToolsSheet = false }
        )
    }

    if (showQueueSheet && controller != null) {
        val ctrl = controller!!
        val count = ctrl.mediaItemCount
        val activeIdx = ctrl.currentMediaItemIndex
        val itemsList = remember(count, activeIdx) {
            (0 until count).map { idx -> ctrl.getMediaItemAt(idx) }
        }
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "${stringResource(R.string.queue)} ($count)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                LazyColumn {
                    itemsIndexed(itemsList) { index, item ->
                        val isCurrent = index == activeIdx
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = item.mediaMetadata.title?.toString() ?: "Video ${index + 1}",
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingContent = {
                                if (isCurrent) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable {
                                ctrl.seekTo(index, 0L)
                                ctrl.play()
                                showQueueSheet = false
                            }
                        )
                    }
                }
            }
        }
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            isActive = sleepTimerActive,
            timeLeftMs = sleepTimerLeft,
            onSetMinutes = { viewModel.setSleepTimer(it) },
            onDismiss = { showSleepDialog = false }
        )
    }

    if (showEqualizerSheet) {
        EqualizerBottomSheet(
            audioEffectsController = viewModel.audioEffectsController,
            onDismiss = { showEqualizerSheet = false }
        )
    }

    if (showInfoDialog) {
        val videoFormat = currentTracks.groups
            .firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.isSelected }
            ?.let { g -> (0 until g.length).firstOrNull { g.isTrackSelected(it) }?.let { g.getTrackFormat(it) } }
        val audioFormat = currentTracks.groups
            .firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
            ?.let { g -> (0 until g.length).firstOrNull { g.isTrackSelected(it) }?.let { g.getTrackFormat(it) } }

        val resString = when {
            videoFormat != null && videoFormat.width > 0 -> FormatUtils.formatResolutionFull(videoFormat.width, videoFormat.height)
            matchedVideo != null && matchedVideo.width > 0 -> FormatUtils.formatResolutionFull(matchedVideo.width, matchedVideo.height)
            else -> "Unknown"
        }
        val codecsString = listOfNotNull(
            videoFormat?.sampleMimeType?.substringAfter('/'),
            audioFormat?.sampleMimeType?.substringAfter('/')
        ).joinToString(" / ").ifBlank { "Unknown" }

        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            icon = { Icon(Icons.Default.Info, contentDescription = null) },
            title = { Text(stringResource(R.string.video_info)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoRow(stringResource(R.string.info_name), displayTitle)
                    InfoRow(stringResource(R.string.info_resolution), resString)
                    InfoRow(stringResource(R.string.info_codec), codecsString)
                    InfoRow(stringResource(R.string.info_duration), FormatUtils.formatDuration(duration))
                    matchedVideo?.let {
                        InfoRow(stringResource(R.string.info_size), FormatUtils.formatFileSize(it.size))
                        InfoRow(stringResource(R.string.info_path), it.path)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}

@Composable
private fun PlayerQuickChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
        else Color.White.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
private fun TracksSelectionSheet(
    tracks: Tracks,
    onSelectTrack: (Tracks.Group, Int) -> Unit,
    onDisableSubtitles: () -> Unit,
    onLoadExternalSubtitle: () -> Unit,
    onDismiss: () -> Unit
) {
    val audioGroups = remember(tracks) { tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO } }
    val textGroups = remember(tracks) { tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT } }
    val anyTextSelected = remember(textGroups) { textGroups.any { it.isSelected } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.tracks_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )

            // Audio Tracks Section
            Text(
                text = stringResource(R.string.audio_tracks),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
            if (audioGroups.isEmpty()) {
                Text(
                    text = "Default audio track",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
            } else {
                audioGroups.forEachIndexed { gIdx, group ->
                    for (tIdx in 0 until group.length) {
                        val format = group.getTrackFormat(tIdx)
                        val selected = group.isTrackSelected(tIdx)
                        val label = buildString {
                            append(format.label ?: format.language?.uppercase() ?: "Track ${gIdx + 1}")
                            if (format.channelCount > 0) append("  •  ${format.channelCount}ch")
                        }
                        ListItem(
                            leadingContent = { Icon(Icons.Default.Audiotrack, contentDescription = null) },
                            headlineContent = {
                                Text(
                                    text = label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            trailingContent = {
                                if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable {
                                onSelectTrack(group, tIdx)
                                onDismiss()
                            }
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // Subtitles Section
            Text(
                text = stringResource(R.string.subtitles_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )

            ListItem(
                leadingContent = { Icon(Icons.Default.ClosedCaption, contentDescription = null) },
                headlineContent = {
                    Text(
                        text = stringResource(R.string.subtitles_off),
                        fontWeight = if (!anyTextSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (!anyTextSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                },
                trailingContent = {
                    if (!anyTextSelected) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable {
                    onDisableSubtitles()
                    onDismiss()
                }
            )

            textGroups.forEachIndexed { gIdx, group ->
                for (tIdx in 0 until group.length) {
                    val format = group.getTrackFormat(tIdx)
                    val selected = group.isTrackSelected(tIdx)
                    val label = format.label ?: format.language?.uppercase() ?: "Subtitle ${gIdx + 1}"
                    ListItem(
                        leadingContent = { Icon(Icons.Default.Subtitles, contentDescription = null) },
                        headlineContent = {
                            Text(
                                text = label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        },
                        trailingContent = {
                            if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable {
                            onSelectTrack(group, tIdx)
                            onDismiss()
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onLoadExternalSubtitle,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.load_external_subtitle))
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaybackToolsSheet(
    currentSpeed: Float,
    currentAspect: AspectRatioOption,
    repeatMode: Int,
    preferSwDecoder: Boolean,
    loopStartMs: Long,
    loopEndMs: Long,
    currentPositionMs: Long,
    onSpeedChange: (Float) -> Unit,
    onAspectChange: (AspectRatioOption) -> Unit,
    onRepeatModeCycle: () -> Unit,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onClearLoop: () -> Unit,
    onDecoderToggle: (Boolean) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    val speeds = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.playback_tools),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Playback Speed",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                speeds.forEach { sp ->
                    FilterChip(
                        selected = abs(currentSpeed - sp) < 0.01f,
                        onClick = { onSpeedChange(sp) },
                        label = { Text("${sp}x") }
                    )
                }
            }

            Text(
                text = "Aspect Ratio",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AspectRatioOption.entries.forEach { opt ->
                    FilterChip(
                        selected = currentAspect == opt,
                        onClick = { onAspectChange(opt) },
                        label = { Text(opt.label) }
                    )
                }
            }

            // A-B Loop
            Text(
                text = stringResource(R.string.ab_loop),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = loopStartMs >= 0L,
                    onClick = onSetLoopA,
                    label = {
                        Text(
                            if (loopStartMs >= 0L) "A: ${FormatUtils.formatDuration(loopStartMs)}"
                            else "Set A (${FormatUtils.formatDuration(currentPositionMs)})"
                        )
                    }
                )
                FilterChip(
                    selected = loopEndMs > loopStartMs && loopStartMs >= 0L,
                    enabled = loopStartMs >= 0L,
                    onClick = onSetLoopB,
                    label = {
                        Text(
                            if (loopEndMs > loopStartMs) "B: ${FormatUtils.formatDuration(loopEndMs)}"
                            else "Set B"
                        )
                    }
                )
                if (loopStartMs >= 0L) {
                    TextButton(onClick = onClearLoop) { Text("Clear") }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Memory, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Software Decoder (SW)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (preferSwDecoder) "Using software codecs" else "Using hardware acceleration (HW)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(checked = preferSwDecoder, onCheckedChange = onDecoderToggle)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRepeatModeCycle,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when (repeatMode) {
                            Player.REPEAT_MODE_ONE -> "Repeat 1"
                            Player.REPEAT_MODE_ALL -> "Repeat All"
                            else -> "Repeat Off"
                        }
                    )
                }
                OutlinedButton(
                    onClick = onOpenSleepTimer,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sleep")
                }
                OutlinedButton(
                    onClick = onOpenInfo,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Info")
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
