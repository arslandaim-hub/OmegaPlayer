/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.ui.feature.library

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.arslandaim.omegaplayer.R
import com.arslandaim.omegaplayer.data.MediaFolder
import com.arslandaim.omegaplayer.data.Playlist
import com.arslandaim.omegaplayer.data.VideoModel
import com.arslandaim.omegaplayer.ui.common.AddToPlaylistSheet
import com.arslandaim.omegaplayer.ui.common.CreatePlaylistDialog
import com.arslandaim.omegaplayer.ui.common.EmptyMediaState
import com.arslandaim.omegaplayer.ui.common.MoveToFolderSheet
import com.arslandaim.omegaplayer.ui.common.SelectionActionHeader
import com.arslandaim.omegaplayer.ui.common.SortBottomSheet
import com.arslandaim.omegaplayer.ui.common.VideoListShimmer
import com.arslandaim.omegaplayer.ui.feature.library.components.ContinueWatchingCard
import com.arslandaim.omegaplayer.ui.feature.library.components.PlaylistRowCard
import com.arslandaim.omegaplayer.ui.feature.library.components.VideoFolderGridCard
import com.arslandaim.omegaplayer.ui.feature.library.components.VideoFolderRow
import com.arslandaim.omegaplayer.ui.feature.library.components.VideoItemGridCard
import com.arslandaim.omegaplayer.ui.feature.library.components.VideoItemRow
import com.arslandaim.omegaplayer.ui.feature.locker.MoveToLockerResult
import com.arslandaim.omegaplayer.ui.feature.locker.StagedVaultEntry
import com.arslandaim.omegaplayer.ui.feature.locker.bulkPrepareMoveToLocker
import com.arslandaim.omegaplayer.ui.feature.locker.cleanupStagedVaultFiles
import com.arslandaim.omegaplayer.ui.feature.locker.prepareMoveToLocker
import com.arslandaim.omegaplayer.util.MediaFileOps
import com.arslandaim.omegaplayer.util.MoveToFolderResult
import com.arslandaim.omegaplayer.util.StagedFolderMove
import com.arslandaim.omegaplayer.viewmodel.AudioViewModel
import com.arslandaim.omegaplayer.viewmodel.LockerViewModel
import com.arslandaim.omegaplayer.viewmodel.VideoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class VideoSubTab(val labelRes: Int) {
    FOLDERS(R.string.section_folders),
    ALL(R.string.section_all_videos),
    PLAYLISTS(R.string.tab_playlists)
}

internal sealed class PendingMediaOp {
    data class VaultConsent(
        val pendingEntries: List<StagedVaultEntry>,
        val alreadyMoved: List<StagedVaultEntry>
    ) : PendingMediaOp()

    data class DeleteConsent(val uris: List<Uri>) : PendingMediaOp()

    data class FolderMoveConsent(
        val pendingMoves: List<StagedFolderMove>,
        val alreadyMovedCount: Int
    ) : PendingMediaOp()
}

internal enum class MediaAccessStatus { FULL, PARTIAL, DENIED }

internal fun checkVideoAccessStatus(context: Context): MediaAccessStatus {
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            val full = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_VIDEO
            ) == PackageManager.PERMISSION_GRANTED
            val partial = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
            when {
                full -> MediaAccessStatus.FULL
                partial -> MediaAccessStatus.PARTIAL
                else -> MediaAccessStatus.DENIED
            }
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_MEDIA_VIDEO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) MediaAccessStatus.FULL else MediaAccessStatus.DENIED
        }
        else -> {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) MediaAccessStatus.FULL else MediaAccessStatus.DENIED
        }
    }
}

internal fun requiredMediaPermissions(): Array<String> {
    val perms = mutableListOf<String>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        perms.add(Manifest.permission.READ_MEDIA_VIDEO)
        perms.add(Manifest.permission.READ_MEDIA_AUDIO)
        perms.add(Manifest.permission.POST_NOTIFICATIONS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            perms.add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        }
    } else {
        perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            perms.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }
    return perms.toTypedArray()
}

@Composable
fun VideosScreen(
    videoViewModel: VideoViewModel,
    audioViewModel: AudioViewModel,
    lockerViewModel: LockerViewModel,
    onVideoClick: (String) -> Unit,
    onViewHistoryClick: () -> Unit,
    bottomPadding: Dp
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isLoading by videoViewModel.isLoading.collectAsState()
    val allVideos by videoViewModel.videos.collectAsState()
    val allFolders by videoViewModel.folders.collectAsState()
    val filteredVideos by videoViewModel.filteredVideos.collectAsState()
    val filteredFolders by videoViewModel.filteredFolders.collectAsState()
    val selectedFolderId by videoViewModel.selectedFolderId.collectAsState()
    val selectedFolderName by videoViewModel.selectedFolderName.collectAsState()
    val folderVideos by videoViewModel.videosInSelectedFolder.collectAsState()
    val activeVideoUri by videoViewModel.activeVideoUri.collectAsState()
    val recentPlayback by videoViewModel.recentPlayback.collectAsState()
    val watchProgressMap by videoViewModel.watchProgressMap.collectAsState()
    val searchQuery by videoViewModel.searchQuery.collectAsState()
    val sortOrder by videoViewModel.sortOrder.collectAsState()
    val playlists by audioViewModel.playlists.collectAsState()

    var subTab by rememberSaveable { mutableStateOf(VideoSubTab.FOLDERS) }
    var isGridView by rememberSaveable { mutableStateOf(false) }
    var isSearchVisible by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var selectedPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var playlistTargetVideos by remember { mutableStateOf<List<VideoModel>>(emptyList()) }
    var moveTargetVideos by remember { mutableStateOf<List<VideoModel>>(emptyList()) }
    var showDeleteSelectedConfirm by remember { mutableStateOf(false) }
    var deleteConfirmFolder by remember { mutableStateOf<MediaFolder?>(null) }
    var deleteConfirmPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var pendingOp by remember { mutableStateOf<PendingMediaOp?>(null) }
    var accessStatus by remember { mutableStateOf(checkVideoAccessStatus(context)) }
    var selectedVideoIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val inSelectionMode = selectedVideoIds.isNotEmpty()

    val activePlaylistItems by remember(selectedPlaylist) {
        selectedPlaylist?.let { audioViewModel.getPlaylistItems(it.id) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    val playlistVideos = remember(activePlaylistItems, allVideos) {
        val videoByUri = allVideos.associateBy { it.uri.toString() }
        activePlaylistItems.filter { it.mediaType == "video" }.mapNotNull { videoByUri[it.mediaUri] }
    }

    val visibleVideos = remember(selectedPlaylist, playlistVideos, selectedFolderId, folderVideos, subTab, filteredVideos) {
        when {
            selectedPlaylist != null -> playlistVideos
            selectedFolderId != null -> folderVideos
            subTab == VideoSubTab.ALL -> filteredVideos
            else -> emptyList()
        }
    }

    val selectedVideos = remember(selectedVideoIds, visibleVideos, allVideos) {
        val source = if (visibleVideos.isNotEmpty()) visibleVideos else allVideos
        source.filter { it.id in selectedVideoIds }
    }

    fun toggleVideoSelection(id: Long) {
        selectedVideoIds = if (id in selectedVideoIds) selectedVideoIds - id else selectedVideoIds + id
    }

    fun clearSelection() {
        selectedVideoIds = emptySet()
    }

    LaunchedEffect(subTab, selectedFolderId, selectedPlaylist) {
        selectedVideoIds = emptySet()
    }

    LaunchedEffect(allVideos) {
        if (selectedVideoIds.isNotEmpty()) {
            val validIds = allVideos.map { it.id }.toSet()
            selectedVideoIds = selectedVideoIds.intersect(validIds)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        accessStatus = checkVideoAccessStatus(context)
        if (accessStatus != MediaAccessStatus.DENIED) {
            videoViewModel.refreshVideos()
            audioViewModel.refreshAudios()
        }
    }

    LaunchedEffect(Unit) {
        accessStatus = checkVideoAccessStatus(context)
        if (accessStatus == MediaAccessStatus.DENIED) {
            permissionLauncher.launch(requiredMediaPermissions())
        }
    }

    val intentSenderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val op = pendingOp
        pendingOp = null
        when (op) {
            is PendingMediaOp.VaultConsent -> {
                scope.launch {
                    if (result.resultCode == Activity.RESULT_OK) {
                        val allMoved = op.alreadyMoved + op.pendingEntries
                        lockerViewModel.recordLockedEntries(allMoved)
                        videoViewModel.refreshVideos()
                        Toast.makeText(
                            context,
                            "Moved ${allMoved.size} item(s) to Vault",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        withContext(Dispatchers.IO) {
                            cleanupStagedVaultFiles(op.pendingEntries)
                        }
                        if (op.alreadyMoved.isNotEmpty()) {
                            lockerViewModel.recordLockedEntries(op.alreadyMoved)
                        }
                        Toast.makeText(context, "Vault move cancelled", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            is PendingMediaOp.DeleteConsent -> {
                if (result.resultCode == Activity.RESULT_OK) {
                    videoViewModel.refreshVideos()
                    Toast.makeText(context, "Deleted successfully", Toast.LENGTH_SHORT).show()
                }
            }
            is PendingMediaOp.FolderMoveConsent -> {
                scope.launch {
                    if (result.resultCode == Activity.RESULT_OK) {
                        MediaFileOps.finalizeDeleteConsent(context, op.pendingMoves)
                        val totalMoved = op.alreadyMovedCount + op.pendingMoves.size
                        videoViewModel.refreshVideos()
                        Toast.makeText(context, "Moved $totalMoved video(s)", Toast.LENGTH_SHORT).show()
                    } else {
                        MediaFileOps.rollbackStagedMoves(context, op.pendingMoves)
                        if (op.alreadyMovedCount > 0) {
                            videoViewModel.refreshVideos()
                            Toast.makeText(
                                context,
                                "Moved ${op.alreadyMovedCount} video(s); remaining cancelled",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            Toast.makeText(context, "Move cancelled", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            null -> Unit
        }
    }

    fun requestDeleteVideos(targets: List<VideoModel>) {
        if (targets.isEmpty()) return
        val uris = targets.map { it.uri }
        videoViewModel.stopIfPlaying(uris)
        clearSelection()
        scope.launch {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                try {
                    val sender = MediaStore.createDeleteRequest(context.contentResolver, uris).intentSender
                    pendingOp = PendingMediaOp.DeleteConsent(uris)
                    intentSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
                } catch (_: Exception) {
                    Toast.makeText(context, "Could not request delete", Toast.LENGTH_SHORT).show()
                }
            } else {
                val deleted = withContext(Dispatchers.IO) {
                    var count = 0
                    uris.forEach { uri ->
                        try {
                            if (context.contentResolver.delete(uri, null, null) > 0) count++
                        } catch (_: Exception) {
                        }
                    }
                    count
                }
                if (deleted > 0) {
                    videoViewModel.refreshVideos()
                    Toast.makeText(context, "Deleted $deleted video(s)", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Unable to delete video", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun moveVideosToVault(targets: List<VideoModel>) {
        if (targets.isEmpty()) return
        scope.launch {
            val settings = lockerViewModel.getSettings()
            if (settings == null) {
                Toast.makeText(context, R.string.toast_setup_pin_first, Toast.LENGTH_SHORT).show()
                return@launch
            }
            videoViewModel.stopIfPlaying(targets.map { it.uri })
            clearSelection()
            val res = if (targets.size == 1) {
                prepareMoveToLocker(context, targets.first())
            } else {
                bulkPrepareMoveToLocker(context, targets)
            }
            when (res) {
                is MoveToLockerResult.Success -> {
                    lockerViewModel.recordLockedEntries(res.entries)
                    videoViewModel.refreshVideos()
                    Toast.makeText(
                        context,
                        "Moved ${res.entries.size} video(s) to Vault",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                is MoveToLockerResult.RequiresUserConsent -> {
                    pendingOp = PendingMediaOp.VaultConsent(res.pendingEntries, res.alreadyMovedEntries)
                    intentSenderLauncher.launch(IntentSenderRequest.Builder(res.intentSender).build())
                }
                MoveToLockerResult.Error -> {
                    Toast.makeText(context, "Failed to move to Vault", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun moveVideosToFolder(targets: List<VideoModel>, targetRelativePath: String) {
        if (targets.isEmpty()) return
        videoViewModel.stopIfPlaying(targets.map { it.uri })
        clearSelection()
        scope.launch {
            when (val res = MediaFileOps.moveVideosToFolder(context, targets, targetRelativePath)) {
                is MoveToFolderResult.Success -> {
                    videoViewModel.refreshVideos()
                    Toast.makeText(context, "Moved ${res.movedCount} video(s)", Toast.LENGTH_SHORT).show()
                }
                is MoveToFolderResult.RequiresDeleteConsent -> {
                    pendingOp = PendingMediaOp.FolderMoveConsent(res.pendingMoves, res.alreadyMovedCount)
                    intentSenderLauncher.launch(IntentSenderRequest.Builder(res.intentSender).build())
                }
                is MoveToFolderResult.NothingToMove -> {
                    Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                }
                MoveToFolderResult.Error -> {
                    Toast.makeText(context, "Failed to move video(s)", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun moveFolderToVault(folder: MediaFolder) {
        val items = videoViewModel.getVideosInFolder(folder.id)
        if (items.isNotEmpty()) moveVideosToVault(items)
    }

    // Handle Back cleanly for selection / search / playlist / folder
    BackHandler(enabled = inSelectionMode || selectedFolderId != null || selectedPlaylist != null || isSearchVisible) {
        when {
            inSelectionMode -> clearSelection()
            isSearchVisible -> {
                isSearchVisible = false
                videoViewModel.setSearchQuery("")
            }
            selectedPlaylist != null -> selectedPlaylist = null
            selectedFolderId != null -> videoViewModel.clearSelectedFolder()
        }
    }

    val continueVideos = remember(recentPlayback) {
        recentPlayback.filter { it.mediaType == "video" && it.duration > 0L }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        if (inSelectionMode) {
            val allVisibleSelected = visibleVideos.isNotEmpty() && visibleVideos.all { it.id in selectedVideoIds }
            SelectionActionHeader(
                selectedCount = selectedVideoIds.size,
                allSelected = allVisibleSelected,
                showRemoveFromPlaylist = selectedPlaylist != null,
                onClearSelection = ::clearSelection,
                onToggleSelectAll = {
                    selectedVideoIds = if (allVisibleSelected) {
                        emptySet()
                    } else {
                        visibleVideos.map { it.id }.toSet()
                    }
                },
                onMoveToFolder = {
                    if (selectedVideos.isNotEmpty()) {
                        moveTargetVideos = selectedVideos
                    }
                },
                onMoveToVault = { moveVideosToVault(selectedVideos) },
                onAddToPlaylist = {
                    if (selectedVideos.isNotEmpty()) {
                        playlistTargetVideos = selectedVideos
                    }
                },
                onDelete = {
                    if (selectedVideos.isNotEmpty()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            requestDeleteVideos(selectedVideos)
                        } else {
                            showDeleteSelectedConfirm = true
                        }
                    }
                },
                onRemoveFromPlaylist = selectedPlaylist?.let { pl ->
                    {
                        val targets = selectedVideos
                        targets.forEach { v -> audioViewModel.removeFromPlaylist(pl.id, v.uri.toString()) }
                        clearSelection()
                        Toast.makeText(
                            context,
                            "Removed ${targets.size} video(s) from ${pl.name}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )
        } else {
            // Top Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedFolderId != null || selectedPlaylist != null) {
                    IconButton(
                        onClick = {
                            if (selectedPlaylist != null) selectedPlaylist = null
                            else videoViewModel.clearSelectedFolder()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            selectedPlaylist != null -> selectedPlaylist!!.name
                            selectedFolderName != null -> selectedFolderName!!
                            else -> stringResource(R.string.app_name)
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (selectedFolderId == null && selectedPlaylist == null) {
                        Text(
                            text = "${allVideos.size} offline videos",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(onClick = {
                    isSearchVisible = !isSearchVisible
                    if (!isSearchVisible) videoViewModel.setSearchQuery("")
                }) {
                    Icon(
                        imageVector = if (isSearchVisible) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = "Search"
                    )
                }
                IconButton(onClick = { showSortSheet = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = stringResource(R.string.sort_by)
                    )
                }
                IconButton(onClick = { isGridView = !isGridView }) {
                    Icon(
                        imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                        contentDescription = "Toggle layout"
                    )
                }
                IconButton(onClick = { videoViewModel.refreshVideos() }) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh"
                    )
                }
            }
        }

        // Collapsible Search Bar
        AnimatedVisibility(visible = isSearchVisible) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { videoViewModel.setSearchQuery(it) },
                placeholder = { Text(stringResource(R.string.search_placeholder)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { videoViewModel.setSearchQuery("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // Partial media access banner (Android 14+)
        if (accessStatus == MediaAccessStatus.PARTIAL) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.partial_media_banner),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { permissionLauncher.launch(requiredMediaPermissions()) }) {
                        Text(stringResource(R.string.manage_access))
                    }
                }
            }
        }

        // Sub-Tab Selector (Folders | All Videos | Playlists)
        if (selectedFolderId == null && selectedPlaylist == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VideoSubTab.entries.forEach { tab ->
                    val selected = subTab == tab
                    FilterChip(
                        selected = selected,
                        onClick = { subTab = tab },
                        label = {
                            Text(
                                text = stringResource(tab.labelRes),
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (subTab == VideoSubTab.PLAYLISTS) {
                    FilledTonalButton(
                        onClick = { showCreatePlaylist = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Body
        Box(modifier = Modifier.weight(1f)) {
            when {
                accessStatus == MediaAccessStatus.DENIED -> {
                    EmptyMediaState(
                        icon = Icons.Default.VideoLibrary,
                        title = "Media Permission Required",
                        subtitle = "Allow access to your device storage so OmegaPlayer can find and play your offline videos.",
                        actionLabel = stringResource(R.string.grant_access),
                        onActionClick = { permissionLauncher.launch(requiredMediaPermissions()) },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                isLoading && allVideos.isEmpty() -> {
                    VideoListShimmer(isGrid = isGridView)
                }
                selectedPlaylist != null -> {
                    val playlist = selectedPlaylist!!
                    if (playlistVideos.isEmpty()) {
                        EmptyMediaState(
                            icon = Icons.Default.Movie,
                            title = "Playlist is Empty",
                            subtitle = "Use the overflow menu on any video to add it to \"${playlist.name}\".",
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        VideoCollectionContent(
                            videos = playlistVideos,
                            isGrid = isGridView,
                            activeVideoUri = activeVideoUri,
                            watchProgressMap = watchProgressMap,
                            selectedIds = selectedVideoIds,
                            inSelectionMode = inSelectionMode,
                            bottomPadding = bottomPadding,
                            onPlay = { v ->
                                videoViewModel.playVideoQueue(v.uri, playlistVideos)
                                onVideoClick(v.uri.toString())
                            },
                            onToggleSelect = { toggleVideoSelection(it.id) },
                            onAddToPlaylist = { playlistTargetVideos = listOf(it) },
                            onMoveToFolder = { moveTargetVideos = listOf(it) },
                            onMoveToVault = { moveVideosToVault(listOf(it)) },
                            onDelete = { requestDeleteVideos(listOf(it)) },
                            onRemoveFromPlaylist = { v ->
                                audioViewModel.removeFromPlaylist(playlist.id, v.uri.toString())
                            }
                        )
                    }
                }
                selectedFolderId != null -> {
                    if (folderVideos.isEmpty()) {
                        EmptyMediaState(
                            icon = Icons.Default.Movie,
                            title = stringResource(R.string.no_media_items),
                            subtitle = if (searchQuery.isNotBlank()) stringResource(R.string.try_different_search)
                            else "This folder has no playable videos.",
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        VideoCollectionContent(
                            videos = folderVideos,
                            isGrid = isGridView,
                            activeVideoUri = activeVideoUri,
                            watchProgressMap = watchProgressMap,
                            selectedIds = selectedVideoIds,
                            inSelectionMode = inSelectionMode,
                            bottomPadding = bottomPadding,
                            onPlay = { v ->
                                videoViewModel.playVideoQueue(v.uri, folderVideos)
                                onVideoClick(v.uri.toString())
                            },
                            onToggleSelect = { toggleVideoSelection(it.id) },
                            onAddToPlaylist = { playlistTargetVideos = listOf(it) },
                            onMoveToFolder = { moveTargetVideos = listOf(it) },
                            onMoveToVault = { moveVideosToVault(listOf(it)) },
                            onDelete = { requestDeleteVideos(listOf(it)) }
                        )
                    }
                }
                subTab == VideoSubTab.FOLDERS -> {
                    if (filteredFolders.isEmpty() && continueVideos.isEmpty()) {
                        EmptyMediaState(
                            icon = Icons.Default.FolderOpen,
                            title = stringResource(R.string.no_folders_found),
                            subtitle = if (searchQuery.isNotBlank()) stringResource(R.string.try_different_search)
                            else stringResource(R.string.library_empty),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else if (isGridView) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = bottomPadding + 16.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredFolders, key = { it.id }) { folder ->
                                VideoFolderGridCard(
                                    folder = folder,
                                    onClick = { videoViewModel.selectFolder(folder) },
                                    onMoveToVault = { moveFolderToVault(folder) },
                                    onDeleteFolder = { deleteConfirmFolder = folder }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                top = 6.dp,
                                bottom = bottomPadding + 16.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (continueVideos.isNotEmpty() && searchQuery.isBlank()) {
                                item(key = "continue_watching_section") {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = stringResource(R.string.continue_watching),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            TextButton(onClick = onViewHistoryClick) {
                                                Text(stringResource(R.string.view_all))
                                            }
                                        }
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            items(continueVideos.take(8), key = { it.uri }) { item ->
                                                ContinueWatchingCard(
                                                    recent = item,
                                                    onClick = { onVideoClick(item.uri) }
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }
                                }
                            }
                            items(filteredFolders, key = { it.id }) { folder ->
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    VideoFolderRow(
                                        folder = folder,
                                        onClick = { videoViewModel.selectFolder(folder) },
                                        onMoveToVault = { moveFolderToVault(folder) },
                                        onDeleteFolder = { deleteConfirmFolder = folder }
                                    )
                                }
                            }
                        }
                    }
                }
                subTab == VideoSubTab.ALL -> {
                    if (filteredVideos.isEmpty()) {
                        EmptyMediaState(
                            icon = Icons.Default.Movie,
                            title = stringResource(R.string.no_results_found),
                            subtitle = if (searchQuery.isNotBlank()) stringResource(R.string.try_different_search)
                            else stringResource(R.string.library_empty),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        VideoCollectionContent(
                            videos = filteredVideos,
                            isGrid = isGridView,
                            activeVideoUri = activeVideoUri,
                            watchProgressMap = watchProgressMap,
                            selectedIds = selectedVideoIds,
                            inSelectionMode = inSelectionMode,
                            bottomPadding = bottomPadding,
                            onPlay = { v ->
                                videoViewModel.playVideoQueue(v.uri, filteredVideos)
                                onVideoClick(v.uri.toString())
                            },
                            onToggleSelect = { toggleVideoSelection(it.id) },
                            onAddToPlaylist = { playlistTargetVideos = listOf(it) },
                            onMoveToFolder = { moveTargetVideos = listOf(it) },
                            onMoveToVault = { moveVideosToVault(listOf(it)) },
                            onDelete = { requestDeleteVideos(listOf(it)) }
                        )
                    }
                }
                subTab == VideoSubTab.PLAYLISTS -> {
                    if (playlists.isEmpty()) {
                        EmptyMediaState(
                            icon = Icons.Default.VideoLibrary,
                            title = stringResource(R.string.no_playlists_yet),
                            subtitle = "Organize your favorite movies, courses, and clips into offline playlists.",
                            actionLabel = stringResource(R.string.menu_new_playlist),
                            onActionClick = { showCreatePlaylist = true },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = bottomPadding + 16.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(playlists, key = { it.id }) { playlist ->
                                val count by audioViewModel.getPlaylistItemCount(playlist.id).collectAsState(initial = 0)
                                PlaylistRowCard(
                                    playlist = playlist,
                                    itemCount = count,
                                    onClick = { selectedPlaylist = playlist },
                                    onDelete = { deleteConfirmPlaylist = playlist }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        SortBottomSheet(
            currentSort = sortOrder,
            onSelectSort = { videoViewModel.setSortOrder(it) },
            onDismiss = { showSortSheet = false }
        )
    }

    if (showCreatePlaylist) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylist = false },
            onCreate = { audioViewModel.createPlaylist(it) }
        )
    }

    if (playlistTargetVideos.isNotEmpty()) {
        val targets = playlistTargetVideos
        AddToPlaylistSheet(
            playlists = playlists,
            onSelectPlaylist = { pl ->
                targets.forEach { v ->
                    audioViewModel.addToPlaylist(pl.id, v.uri.toString(), "video")
                }
                clearSelection()
                Toast.makeText(
                    context,
                    "Added ${targets.size} video(s) to ${pl.name}",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onCreatePlaylist = { name -> audioViewModel.createPlaylist(name) },
            onDismiss = { playlistTargetVideos = emptyList() }
        )
    }

    if (moveTargetVideos.isNotEmpty()) {
        val targets = moveTargetVideos
        MoveToFolderSheet(
            folders = allFolders,
            isAudio = false,
            selectedCount = targets.size,
            onSelectExistingFolder = { folder ->
                val sampleUri = videoViewModel.getVideosInFolder(folder.id).firstOrNull()?.uri ?: folder.previewUri
                val relPath = MediaFileOps.resolveTargetRelativePath(
                    context = context,
                    sampleUriInFolder = sampleUri,
                    folderName = folder.name,
                    isAudio = false
                )
                moveTargetVideos = emptyList()
                moveVideosToFolder(targets, relPath)
            },
            onCreateNewFolder = { folderName ->
                val relPath = "${Environment.DIRECTORY_MOVIES}/${MediaFileOps.sanitizeFolderName(folderName)}/"
                moveTargetVideos = emptyList()
                moveVideosToFolder(targets, relPath)
            },
            onDismiss = { moveTargetVideos = emptyList() }
        )
    }

    if (showDeleteSelectedConfirm) {
        val targets = selectedVideos
        AlertDialog(
            onDismissRequest = { showDeleteSelectedConfirm = false },
            title = { Text(stringResource(R.string.delete_selected_title)) },
            text = { Text(stringResource(R.string.delete_selected_confirm, targets.size)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteSelectedConfirm = false
                    requestDeleteVideos(targets)
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSelectedConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    deleteConfirmFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { deleteConfirmFolder = null },
            title = { Text(stringResource(R.string.menu_delete_folder)) },
            text = { Text(stringResource(R.string.delete_folder_confirm, folder.name)) },
            confirmButton = {
                TextButton(onClick = {
                    val items = videoViewModel.getVideosInFolder(folder.id)
                    deleteConfirmFolder = null
                    requestDeleteVideos(items)
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmFolder = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    deleteConfirmPlaylist?.let { pl ->
        AlertDialog(
            onDismissRequest = { deleteConfirmPlaylist = null },
            title = { Text(stringResource(R.string.delete_playlist_title)) },
            text = { Text(stringResource(R.string.delete_playlist_msg, pl.name)) },
            confirmButton = {
                TextButton(onClick = {
                    audioViewModel.deletePlaylist(pl)
                    deleteConfirmPlaylist = null
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmPlaylist = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun VideoCollectionContent(
    videos: List<VideoModel>,
    isGrid: Boolean,
    activeVideoUri: String?,
    watchProgressMap: Map<String, com.arslandaim.omegaplayer.data.RecentPlayback>,
    selectedIds: Set<Long>,
    inSelectionMode: Boolean,
    bottomPadding: Dp,
    onPlay: (VideoModel) -> Unit,
    onToggleSelect: (VideoModel) -> Unit,
    onAddToPlaylist: (VideoModel) -> Unit,
    onMoveToFolder: (VideoModel) -> Unit,
    onMoveToVault: (VideoModel) -> Unit,
    onDelete: (VideoModel) -> Unit,
    onRemoveFromPlaylist: ((VideoModel) -> Unit)? = null
) {
    if (isGrid) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomPadding + 16.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(videos, key = { it.id }) { video ->
                val rec = watchProgressMap[video.uri.toString()]
                val progress = if (rec != null && rec.duration > 0L) {
                    (rec.position.toFloat() / rec.duration.toFloat()).coerceIn(0f, 1f)
                } else null
                VideoItemGridCard(
                    video = video,
                    progressFraction = progress,
                    isActive = activeVideoUri == video.uri.toString(),
                    isSelected = video.id in selectedIds,
                    inSelectionMode = inSelectionMode,
                    onClick = {
                        if (inSelectionMode) onToggleSelect(video) else onPlay(video)
                    },
                    onLongClick = { onToggleSelect(video) },
                    onAddToPlaylist = { onAddToPlaylist(video) },
                    onMoveToFolder = { onMoveToFolder(video) },
                    onMoveToVault = { onMoveToVault(video) },
                    onDelete = { onDelete(video) },
                    onRemoveFromPlaylist = onRemoveFromPlaylist?.let { cb -> { cb(video) } }
                )
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomPadding + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(videos, key = { it.id }) { video ->
                val rec = watchProgressMap[video.uri.toString()]
                val progress = if (rec != null && rec.duration > 0L) {
                    (rec.position.toFloat() / rec.duration.toFloat()).coerceIn(0f, 1f)
                } else null
                VideoItemRow(
                    video = video,
                    progressFraction = progress,
                    isActive = activeVideoUri == video.uri.toString(),
                    isSelected = video.id in selectedIds,
                    inSelectionMode = inSelectionMode,
                    onClick = {
                        if (inSelectionMode) onToggleSelect(video) else onPlay(video)
                    },
                    onLongClick = { onToggleSelect(video) },
                    onAddToPlaylist = { onAddToPlaylist(video) },
                    onMoveToFolder = { onMoveToFolder(video) },
                    onMoveToVault = { onMoveToVault(video) },
                    onDelete = { onDelete(video) },
                    onRemoveFromPlaylist = onRemoveFromPlaylist?.let { cb -> { cb(video) } }
                )
            }
        }
    }
}
