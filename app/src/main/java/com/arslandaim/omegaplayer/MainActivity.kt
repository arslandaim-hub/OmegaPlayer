/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.arslandaim.omegaplayer.media.PlaybackConnection
import com.arslandaim.omegaplayer.ui.common.NowPlayingBar
import com.arslandaim.omegaplayer.ui.common.UpdateAvailableDialog
import com.arslandaim.omegaplayer.ui.feature.library.AudioScreen
import com.arslandaim.omegaplayer.ui.feature.library.HistoryScreen
import com.arslandaim.omegaplayer.ui.feature.library.VideosScreen
import com.arslandaim.omegaplayer.ui.feature.locker.LockerScreen
import com.arslandaim.omegaplayer.ui.feature.player.AudioPlayerScreen
import com.arslandaim.omegaplayer.ui.feature.player.PlayerScreen
import com.arslandaim.omegaplayer.ui.feature.settings.SettingsScreen
import com.arslandaim.omegaplayer.ui.navigation.Screen
import com.arslandaim.omegaplayer.ui.theme.OmegaPlayerTheme
import com.arslandaim.omegaplayer.util.UpdateChecker
import com.arslandaim.omegaplayer.viewmodel.AudioViewModel
import com.arslandaim.omegaplayer.viewmodel.LockerViewModel
import com.arslandaim.omegaplayer.viewmodel.StorageViewModel
import com.arslandaim.omegaplayer.viewmodel.ThemeViewModel
import com.arslandaim.omegaplayer.viewmodel.VideoViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

private enum class MainTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    VIDEOS(R.string.nav_videos, Icons.Filled.Movie, Icons.Outlined.Movie),
    AUDIO(R.string.nav_audio, Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
    VAULT(R.string.nav_locker, Icons.Filled.Lock, Icons.Outlined.Lock),
    SETTINGS(R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    companion object {
        private const val ACTION_PIP_CONTROL = "com.arslandaim.omegaplayer.PIP_CONTROL"
        private const val EXTRA_CONTROL_TYPE = "control_type"
        private const val CONTROL_PLAY_PAUSE = 1
        private const val CONTROL_REWIND = 2
        private const val CONTROL_FORWARD = 3
    }

    @Inject
    lateinit var playbackConnection: PlaybackConnection

    private var isVideoPlayerActive = false
    private var autoPipEnabled = true
    private var isInPipModeState = mutableStateOf(false)
    private var pendingExternalIntent = mutableStateOf<Intent?>(null)

    private val pipReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_PIP_CONTROL) return
            val ctrl = playbackConnection.mediaController.value ?: return
            when (intent.getIntExtra(EXTRA_CONTROL_TYPE, 0)) {
                CONTROL_PLAY_PAUSE -> {
                    if (ctrl.isPlaying) ctrl.pause() else ctrl.play()
                    updatePipParams()
                }
                CONTROL_REWIND -> {
                    ctrl.seekTo((ctrl.currentPosition - 10_000L).coerceAtLeast(0L))
                }
                CONTROL_FORWARD -> {
                    val dur = ctrl.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                    ctrl.seekTo((ctrl.currentPosition + 10_000L).coerceAtMost(dur))
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingExternalIntent.value = intent

        ContextCompat.registerReceiver(
            this,
            pipReceiver,
            IntentFilter(ACTION_PIP_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        setContent {
            val videoViewModel: VideoViewModel = hiltViewModel()
            val audioViewModel: AudioViewModel = hiltViewModel()
            val storageViewModel: StorageViewModel = hiltViewModel()
            val themeViewModel: ThemeViewModel = hiltViewModel()
            val lockerViewModel: LockerViewModel = hiltViewModel()

            val appTheme by themeViewModel.theme.collectAsState()
            val dynamicColor by themeViewModel.dynamicColor.collectAsState()
            val playbackPrefs by themeViewModel.playbackPreferences.collectAsState()
            val availableUpdate by themeViewModel.availableUpdate.collectAsState()
            val isPlaying by playbackConnection.isPlaying.collectAsState()
            val isInPipMode by isInPipModeState

            LaunchedEffect(Unit) {
                themeViewModel.syncAndCheckUpdatesOnLaunch(this@MainActivity)
            }

            LaunchedEffect(playbackPrefs.autoPipEnabled) {
                autoPipEnabled = playbackPrefs.autoPipEnabled
            }

            LaunchedEffect(isPlaying, isInPipMode) {
                if (isInPipMode) {
                    updatePipParams()
                }
            }

            // Lock Private Vault whenever app leaves foreground (unless in PiP)
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP && !isInPipModeState.value) {
                        lockerViewModel.lock()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            OmegaPlayerTheme(appTheme = appTheme, dynamicColor = dynamicColor) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()

                    // Handle ACTION_VIEW, omegaplayer://nowplaying, and update notification taps
                    val externalIntent by pendingExternalIntent
                    LaunchedEffect(externalIntent) {
                        val incoming = externalIntent ?: return@LaunchedEffect
                        if (incoming.getBooleanExtra(UpdateChecker.EXTRA_OPEN_UPDATE_DIALOG, false)) {
                            incoming.removeExtra(UpdateChecker.EXTRA_OPEN_UPDATE_DIALOG)
                            themeViewModel.syncAndCheckUpdatesOnLaunch(this@MainActivity, forceCheck = true)
                        }
                        handleIncomingIntent(incoming, navController)
                        pendingExternalIntent.value = null
                    }

                    NavHost(
                        navController = navController,
                        startDestination = Screen.Main.route
                    ) {
                        composable(
                            route = Screen.Main.route,
                            arguments = listOf(
                                navArgument("tab") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            ),
                            deepLinks = listOf(
                                navDeepLink { uriPattern = "omegaplayer://main?tab={tab}" }
                            )
                        ) { backStackEntry ->
                            isVideoPlayerActive = false
                            val tabArg = backStackEntry.arguments?.getString("tab")
                            val initialTab = when (tabArg) {
                                "audios", "audio" -> MainTab.AUDIO
                                "vault", "locker" -> MainTab.VAULT
                                "settings" -> MainTab.SETTINGS
                                "videos" -> MainTab.VIDEOS
                                else -> null
                            }

                            MainShell(
                                videoViewModel = videoViewModel,
                                audioViewModel = audioViewModel,
                                storageViewModel = storageViewModel,
                                themeViewModel = themeViewModel,
                                lockerViewModel = lockerViewModel,
                                playbackConnection = playbackConnection,
                                navController = navController,
                                initialTab = initialTab
                            )
                        }

                        composable(
                            route = Screen.Player.route,
                            arguments = listOf(
                                navArgument("videoUri") { type = NavType.StringType },
                                navArgument("from") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            ),
                            enterTransition = { fadeIn(tween(200, easing = FastOutSlowInEasing)) },
                            exitTransition = { fadeOut(tween(180, easing = FastOutSlowInEasing)) }
                        ) { backStackEntry ->
                            // Navigation Compose already URL-decodes route arguments once.
                            val videoUri = backStackEntry.arguments?.getString("videoUri").orEmpty()
                            DisposableEffect(Unit) {
                                isVideoPlayerActive = true
                                onDispose { isVideoPlayerActive = false }
                            }
                            PlayerScreen(
                                videoUri = videoUri,
                                viewModel = videoViewModel,
                                isInPipMode = isInPipMode,
                                onEnterPip = { enterVideoPipMode() },
                                onBack = {
                                    if (!navController.popBackStack()) {
                                        navController.navigate(Screen.Main.createRoute("videos")) {
                                            popUpTo(Screen.Main.route) { inclusive = false }
                                        }
                                    }
                                }
                            )
                        }

                        composable(
                            route = Screen.AudioPlayer.route,
                            arguments = listOf(
                                navArgument("audioUri") { type = NavType.StringType }
                            ),
                            enterTransition = { fadeIn(tween(200, easing = FastOutSlowInEasing)) },
                            exitTransition = { fadeOut(tween(180, easing = FastOutSlowInEasing)) }
                        ) { backStackEntry ->
                            isVideoPlayerActive = false
                            val audioUri = backStackEntry.arguments?.getString("audioUri").orEmpty()
                            AudioPlayerScreen(
                                audioUri = audioUri,
                                viewModel = audioViewModel,
                                onBack = {
                                    if (!navController.popBackStack()) {
                                        navController.navigate(Screen.Main.createRoute("audio")) {
                                            popUpTo(Screen.Main.route) { inclusive = false }
                                        }
                                    }
                                }
                            )
                        }

                        composable(Screen.History.route) {
                            isVideoPlayerActive = false
                            HistoryScreen(
                                viewModel = videoViewModel,
                                onBack = { navController.popBackStack() },
                                onMediaClick = { uri, type ->
                                    if (type == "video") {
                                        navController.navigate(Screen.Player.createRoute(uri))
                                    } else {
                                        navController.navigate(Screen.AudioPlayer.createRoute(uri))
                                    }
                                }
                            )
                        }
                    }

                    availableUpdate?.let { release ->
                        UpdateAvailableDialog(
                            currentVersion = UpdateChecker.getInstalledVersionName(this@MainActivity),
                            latestTag = release.tagName,
                            releaseTitle = release.title,
                            releaseNotes = release.releaseNotes,
                            onDownload = {
                                themeViewModel.dismissUpdateDialog()
                                UpdateChecker.openReleaseInBrowser(this@MainActivity, release.htmlUrl)
                            },
                            onDismiss = { themeViewModel.dismissUpdateDialog() }
                        )
                    }
                }
            }
        }
    }

    private fun handleIncomingIntent(intent: Intent, navController: NavHostController) {
        val data = intent.data ?: return
        when {
            data.scheme == "omegaplayer" && data.host == "nowplaying" -> {
                val activeItem = playbackConnection.currentMediaItem.value
                val uriStr = activeItem?.localConfiguration?.uri?.toString()
                if (!uriStr.isNullOrEmpty()) {
                    if (playbackConnection.isVideoItem(activeItem)) {
                        navController.navigate(Screen.Player.createRoute(uriStr))
                    } else {
                        navController.navigate(Screen.AudioPlayer.createRoute(uriStr))
                    }
                }
            }
            intent.action == Intent.ACTION_VIEW -> {
                val mime = intent.type ?: contentResolver.getType(data) ?: ""
                val lower = data.toString().lowercase()
                val isAudio = mime.startsWith("audio/") ||
                    listOf(".mp3", ".m4a", ".wav", ".flac", ".ogg", ".aac", ".opus").any { lower.endsWith(it) }
                if (isAudio) {
                    navController.navigate(Screen.AudioPlayer.createRoute(data.toString()))
                } else {
                    navController.navigate(Screen.Player.createRoute(data.toString()))
                }
            }
            data.scheme == "omegaplayer" -> {
                navController.handleDeepLink(intent)
            }
        }
    }

    private fun buildPipParams(): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val isPlaying = playbackConnection.isPlaying.value
        val playPauseAction = RemoteAction(
            Icon.createWithResource(
                this,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            ),
            if (isPlaying) "Pause" else "Play",
            if (isPlaying) "Pause video" else "Play video",
            PendingIntent.getBroadcast(
                this,
                CONTROL_PLAY_PAUSE,
                Intent(ACTION_PIP_CONTROL).setPackage(packageName).putExtra(EXTRA_CONTROL_TYPE, CONTROL_PLAY_PAUSE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        val rewindAction = RemoteAction(
            Icon.createWithResource(this, android.R.drawable.ic_media_rew),
            "Rewind 10s",
            "Rewind 10 seconds",
            PendingIntent.getBroadcast(
                this,
                CONTROL_REWIND,
                Intent(ACTION_PIP_CONTROL).setPackage(packageName).putExtra(EXTRA_CONTROL_TYPE, CONTROL_REWIND),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        val forwardAction = RemoteAction(
            Icon.createWithResource(this, android.R.drawable.ic_media_ff),
            "Forward 10s",
            "Forward 10 seconds",
            PendingIntent.getBroadcast(
                this,
                CONTROL_FORWARD,
                Intent(ACTION_PIP_CONTROL).setPackage(packageName).putExtra(EXTRA_CONTROL_TYPE, CONTROL_FORWARD),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .setActions(listOf(rewindAction, playPauseAction, forwardAction))
        return builder.build()
    }

    private fun updatePipParams() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            buildPipParams()?.let {
                try {
                    setPictureInPictureParams(it)
                } catch (_: Exception) {
                }
            }
        }
    }

    fun enterVideoPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            buildPipParams()?.let { params ->
                try {
                    enterPictureInPictureMode(params)
                } catch (_: Exception) {
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (isVideoPlayerActive && autoPipEnabled && playbackConnection.isPlaying.value) {
            enterVideoPipMode()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState.value = isInPictureInPictureMode
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingExternalIntent.value = intent
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(pipReceiver)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }
}

@Composable
private fun MainShell(
    videoViewModel: VideoViewModel,
    audioViewModel: AudioViewModel,
    storageViewModel: StorageViewModel,
    themeViewModel: ThemeViewModel,
    lockerViewModel: LockerViewModel,
    playbackConnection: PlaybackConnection,
    navController: NavHostController,
    initialTab: MainTab?
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(initialTab) {
        if (initialTab != null) {
            selectedTabIndex = initialTab.ordinal
        }
    }

    // Lock vault whenever navigating away from Vault tab
    LaunchedEffect(selectedTabIndex) {
        if (selectedTabIndex != MainTab.VAULT.ordinal) {
            lockerViewModel.lock()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
            ) {
                NowPlayingBar(
                    playbackConnection = playbackConnection,
                    onAudioClick = { rawUri ->
                        navController.navigate(Screen.AudioPlayer.createRoute(rawUri))
                    },
                    onVideoClick = { rawUri ->
                        navController.navigate(Screen.Player.createRoute(rawUri))
                    }
                )
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    MainTab.entries.forEachIndexed { index, tab ->
                        val selected = selectedTabIndex == index
                        val label = stringResource(tab.titleRes)
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedTabIndex = index
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = label
                                )
                            },
                            label = {
                                Text(
                                    text = label,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val bottomPad = innerPadding.calculateBottomPadding()
        Box(modifier = Modifier.fillMaxSize()) {
            Crossfade(
                targetState = MainTab.entries[selectedTabIndex],
                animationSpec = tween(160),
                label = "mainTabCrossfade"
            ) { currentTab ->
                when (currentTab) {
                    MainTab.VIDEOS -> VideosScreen(
                        videoViewModel = videoViewModel,
                        audioViewModel = audioViewModel,
                        lockerViewModel = lockerViewModel,
                        onVideoClick = { rawUri ->
                            navController.navigate(Screen.Player.createRoute(rawUri))
                        },
                        onViewHistoryClick = {
                            navController.navigate(Screen.History.route)
                        },
                        bottomPadding = bottomPad
                    )
                    MainTab.AUDIO -> AudioScreen(
                        audioViewModel = audioViewModel,
                        lockerViewModel = lockerViewModel,
                        onAudioClick = { rawUri ->
                            navController.navigate(Screen.AudioPlayer.createRoute(rawUri))
                        },
                        onVideoClick = { rawUri ->
                            navController.navigate(Screen.Player.createRoute(rawUri))
                        },
                        bottomPadding = bottomPad
                    )
                    MainTab.VAULT -> LockerScreen(
                        viewModel = lockerViewModel,
                        onVideoClick = { rawUri ->
                            navController.navigate(Screen.Player.createRoute(rawUri, "locker"))
                        },
                        onAudioClick = { rawUri ->
                            navController.navigate(Screen.AudioPlayer.createRoute(rawUri))
                        },
                        bottomPadding = bottomPad,
                        isFocused = selectedTabIndex == MainTab.VAULT.ordinal
                    )
                    MainTab.SETTINGS -> SettingsScreen(
                        lockerViewModel = lockerViewModel,
                        themeViewModel = themeViewModel,
                        videoViewModel = videoViewModel,
                        storageViewModel = storageViewModel,
                        onOpenVault = { selectedTabIndex = MainTab.VAULT.ordinal },
                        onOpenHistory = { navController.navigate(Screen.History.route) },
                        bottomPadding = bottomPad
                    )
                }
            }
        }
    }
}
