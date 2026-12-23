/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.ui.feature.player

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.arslandaim.omegaplayer.R
import com.arslandaim.omegaplayer.ui.common.EqualizerBottomSheet
import com.arslandaim.omegaplayer.ui.common.MusicVisualizer
import com.arslandaim.omegaplayer.ui.common.SleepTimerDialog
import com.arslandaim.omegaplayer.util.FormatUtils
import com.arslandaim.omegaplayer.viewmodel.AudioViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioPlayerScreen(
    audioUri: String,
    viewModel: AudioViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val controller by viewModel.mediaController.collectAsState()
    val currentMediaItem by viewModel.playbackConnection.currentMediaItem.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()
    val shuffleEnabled by viewModel.shuffleModeEnabled.collectAsState()
    val playbackSpeed by viewModel.playbackSpeed.collectAsState()
    val sleepTimerActive by viewModel.sleepTimerActive.collectAsState()
    val sleepTimerLeft by viewModel.sleepTimerTimeLeft.collectAsState()
    val stopAfterCurrent by viewModel.stopAfterCurrent.collectAsState()
    val eqState by viewModel.audioEffectsController.eqState.collectAsState()

    var currentPosition by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableLongStateOf(0L) }

    var showEqualizer by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }

    // Ensure requested audio URI plays if not already the active item
    LaunchedEffect(audioUri, controller) {
        viewModel.playbackConnection.ensureConnected()
        val ctrl = controller ?: return@LaunchedEffect
        val targetUri = FormatUtils.normalizeMediaUri(audioUri)
        if (targetUri == Uri.EMPTY) return@LaunchedEffect
        val activeUri = ctrl.currentMediaItem?.localConfiguration?.uri
        if (activeUri?.toString() != targetUri.toString()) {
            viewModel.playExternalOrVaultAudio(targetUri)
        }
    }

    // Poll progress cleanly (even when paused, refreshes once immediately)
    LaunchedEffect(controller, currentMediaItem, isPlaying) {
        while (true) {
            val ctrl = controller
            if (ctrl != null) {
                if (!isScrubbing) currentPosition = ctrl.currentPosition.coerceAtLeast(0L)
                val dur = ctrl.duration
                if (dur > 0L) duration = dur
            }
            if (!isPlaying) break
            delay(350L)
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.savePlaybackProgress() }
    }

    // Off-main-thread dynamic artwork accent via Palette
    val artworkUri = currentMediaItem?.mediaMetadata?.artworkUri
    val fallbackAccent = MaterialTheme.colorScheme.primary
    var extractedColor by remember { mutableStateOf(fallbackAccent) }

    LaunchedEffect(artworkUri) {
        if (artworkUri == null) {
            extractedColor = fallbackAccent
            return@LaunchedEffect
        }
        val color = withContext(Dispatchers.IO) {
            try {
                val request = ImageRequest.Builder(context)
                    .data(artworkUri)
                    .allowHardware(false)
                    .size(256)
                    .build()
                val result = context.imageLoader.execute(request)
                val bitmap: Bitmap? = (result as? SuccessResult)?.drawable?.toBitmap()
                if (bitmap != null) {
                    withContext(Dispatchers.Default) {
                        val palette = Palette.from(bitmap).generate()
                        val rgb = palette.getVibrantColor(
                            palette.getMutedColor(
                                palette.getDominantColor(0)
                            )
                        )
                        if (rgb != 0) Color(rgb) else null
                    }
                } else null
            } catch (_: Exception) {
                null
            }
        }
        extractedColor = color ?: fallbackAccent
    }

    val animatedAccent by animateColorAsState(
        targetValue = extractedColor,
        animationSpec = tween(600),
        label = "audioAccent"
    )

    val artworkScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.92f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "artworkScale"
    )

    val title = currentMediaItem?.mediaMetadata?.title?.toString()
        ?: stringResource(R.string.unknown_track)
    val artist = currentMediaItem?.mediaMetadata?.artist?.toString()
        ?: stringResource(R.string.unknown_artist)
    val album = currentMediaItem?.mediaMetadata?.albumTitle?.toString()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        animatedAccent.copy(alpha = 0.34f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.action_back),
                        modifier = Modifier.size(30.dp)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.now_playing).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    if (!album.isNullOrBlank()) {
                        Text(
                            text = album,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 200.dp)
                        )
                    }
                }
                IconButton(onClick = { showQueueSheet = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = stringResource(R.string.queue)
                    )
                }
            }

            // Responsive Album Artwork Card
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .widthIn(max = 310.dp)
                    .aspectRatio(1f)
                    .scale(artworkScale)
                    .shadow(24.dp, RoundedCornerShape(28.dp), spotColor = animatedAccent.copy(alpha = 0.55f))
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = animatedAccent.copy(alpha = 0.7f),
                    modifier = Modifier.size(84.dp)
                )
                if (artworkUri != null) {
                    AsyncImage(
                        model = artworkUri,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Track Info & Scrubber
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    MusicVisualizer(
                        isPlaying = isPlaying,
                        barColor = MaterialTheme.colorScheme.primary,
                        maxHeight = 20.dp
                    )
                }

                val displayedPos = if (isScrubbing) scrubPosition else currentPosition
                val safeMax = duration.coerceAtLeast(1L).toFloat()

                Slider(
                    value = displayedPos.toFloat().coerceIn(0f, safeMax),
                    onValueChange = {
                        isScrubbing = true
                        scrubPosition = it.toLong()
                    },
                    onValueChangeFinished = {
                        controller?.seekTo(scrubPosition)
                        currentPosition = scrubPosition
                        isScrubbing = false
                    },
                    valueRange = 0f..safeMax,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = FormatUtils.formatDuration(displayedPos),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FormatUtils.formatDuration(duration),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Primary Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
                }) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = { controller?.seekToPrevious() },
                    modifier = Modifier.size(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous track",
                        modifier = Modifier.size(34.dp)
                    )
                }

                Surface(
                    onClick = {
                        controller?.let { if (it.isPlaying) it.pause() else it.play() }
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                IconButton(
                    onClick = { controller?.seekToNext() },
                    modifier = Modifier.size(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next track",
                        modifier = Modifier.size(34.dp)
                    )
                }

                IconButton(onClick = {
                    controller?.let { ctrl ->
                        ctrl.repeatMode = when (ctrl.repeatMode) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                            else -> Player.REPEAT_MODE_OFF
                        }
                    }
                }) {
                    Icon(
                        imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = if (repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Utility Bar (EQ, Speed, Sleep Timer, Queue)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AudioUtilityPill(
                    icon = Icons.Default.GraphicEq,
                    label = if (eqState.enabled) eqState.presetName else stringResource(R.string.equalizer),
                    highlighted = eqState.enabled,
                    onClick = { showEqualizer = true },
                    modifier = Modifier.weight(1f)
                )
                AudioUtilityPill(
                    icon = Icons.Default.Speed,
                    label = "${playbackSpeed}x",
                    highlighted = playbackSpeed != 1f,
                    onClick = { showSpeedSheet = true },
                    modifier = Modifier.weight(1f)
                )
                AudioUtilityPill(
                    icon = Icons.Default.Bedtime,
                    label = when {
                        stopAfterCurrent -> "Track End"
                        sleepTimerActive -> FormatUtils.formatDuration(sleepTimerLeft)
                        else -> "Sleep"
                    },
                    highlighted = sleepTimerActive,
                    onClick = { showSleepDialog = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showEqualizer) {
        EqualizerBottomSheet(
            audioEffectsController = viewModel.audioEffectsController,
            onDismiss = { showEqualizer = false }
        )
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            isActive = sleepTimerActive,
            timeLeftMs = sleepTimerLeft,
            stopAfterCurrent = stopAfterCurrent,
            showStopAfterTrack = true,
            onSetMinutes = { viewModel.setSleepTimer(it) },
            onStopAfterCurrent = { viewModel.setStopAfterCurrent(it) },
            onDismiss = { showSleepDialog = false }
        )
    }

    if (showSpeedSheet) {
        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        ModalBottomSheet(
            onDismissRequest = { showSpeedSheet = false },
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
                    text = stringResource(R.string.playback_speed_format, playbackSpeed),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    speeds.forEach { sp ->
                        FilterChip(
                            selected = abs(playbackSpeed - sp) < 0.01f,
                            onClick = {
                                controller?.setPlaybackSpeed(sp)
                                showSpeedSheet = false
                            },
                            label = { Text("${sp}x") }
                        )
                    }
                }
            }
        }
    }

    if (showQueueSheet && controller != null) {
        val ctrl = controller!!
        val count = ctrl.mediaItemCount
        val activeIdx = ctrl.currentMediaItemIndex
        val items = remember(count, activeIdx) {
            (0 until count).map { ctrl.getMediaItemAt(it) }
        }
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "${stringResource(R.string.up_next)} ($count)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                LazyColumn {
                    itemsIndexed(items) { index, item ->
                        val isCurrent = index == activeIdx
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = item.mediaMetadata.title?.toString() ?: "Track ${index + 1}",
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = item.mediaMetadata.artist?.toString() ?: "",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingContent = {
                                if (isCurrent) {
                                    MusicVisualizer(
                                        isPlaying = isPlaying,
                                        barColor = MaterialTheme.colorScheme.primary,
                                        maxHeight = 16.dp
                                    )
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
}

@Composable
private fun AudioUtilityPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = 0.5.dp,
            color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
