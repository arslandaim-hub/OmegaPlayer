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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.arslandaim.omegaplayer.data.AudioModel
import com.arslandaim.omegaplayer.data.MediaFolder
import com.arslandaim.omegaplayer.data.Playlist
import com.arslandaim.omegaplayer.ui.common.AddToPlaylistSheet
import com.arslandaim.omegaplayer.ui.common.CreatePlaylistDialog
import com.arslandaim.omegaplayer.ui.common.EmptyMediaState
import com.arslandaim.omegaplayer.ui.common.MoveToFolderSheet
import com.arslandaim.omegaplayer.ui.common.SelectionActionHeader
import com.arslandaim.omegaplayer.ui.common.SortBottomSheet
import com.arslandaim.omegaplayer.ui.common.VideoListShimmer
import com.arslandaim.omegaplayer.ui.feature.library.components.AudioFolderRow
import com.arslandaim.omegaplayer.ui.feature.library.components.AudioItemGridCard
import com.arslandaim.omegaplayer.ui.feature.library.components.AudioItemRow
import com.arslandaim.omegaplayer.ui.feature.library.components.PlaylistRowCard
import com.arslandaim.omegaplayer.ui.feature.locker.MoveToLockerResult
import com.arslandaim.omegaplayer.ui.feature.locker.bulkPrepareAudioMoveToLocker
import com.arslandaim.omegaplayer.ui.feature.locker.cleanupStagedVaultFiles
import com.arslandaim.omegaplayer.ui.feature.locker.prepareAudioMoveToLocker
import com.arslandaim.omegaplayer.util.MediaFileOps
import com.arslandaim.omegaplayer.util.MoveToFolderResult
import com.arslandaim.omegaplayer.viewmodel.AudioViewModel
import com.arslandaim.omegaplayer.viewmodel.LockerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AudioSubTab(val labelRes: Int) {
    ALL(R.string.section_all_audio),
    FOLDERS(R.string.section_folders),
    PLAYLISTS(R.string.tab_playlists)
}

private fun hasAudioPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_MEDIA_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }
}

@Composable
fun AudioScreen(
    audioViewModel: AudioViewModel,
    lockerViewModel: LockerViewModel,
    onAudioClick: (String) -> Unit,
    onVideoClick: (String) -> Unit,
    bottomPadding: Dp
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isLoading by audioViewModel.isLoading.collectAsState()
    val allAudios by audioViewModel.audios.collectAsState()
    val allFolders by audioViewModel.folders.collectAsState()
    val filteredAudios by audioViewModel.filteredAudios.collectAsState()
    val filteredFolders by audioViewModel.filteredFolders.collectAsState()
    val selectedFolderId by audioViewModel.selectedFolderId.collectAsState()
    val selectedFolderName by audioViewModel.selectedFolderName.collectAsState()
    val folderAudios by audioViewModel.audiosInSelectedFolder.collectAsState()
    val activeAudioUri by audioViewModel.activeAudioUri.collectAsState()
    val isPlaying by audioViewModel.isPlaying.collectAsState()
    val searchQuery by audioViewModel.searchQuery.collectAsState()
    val sortOrder by audioViewModel.sortOrder.collectAsState()
    val playlists by audioViewModel.playlists.collectAsState()

    var subTab by rememberSaveable { mutableStateOf(AudioSubTab.ALL) }
    var isGridView by rememberSaveable { mutableStateOf(false) }
    var isSearchVisible by rememberSaveable { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    var selectedPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var playlistTargetAudios by remember { mutableStateOf<List<AudioModel>>(emptyList()) }
    var moveTargetAudios by remember { mutableStateOf<List<AudioModel>>(emptyList()) }
    var showDeleteSelectedConfirm by remember { mutableStateOf(false) }
    var deleteConfirmFolder by remember { mutableStateOf<MediaFolder?>(null) }
    var deleteConfirmPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var pendingOp by remember { mutableStateOf<PendingMediaOp?>(null) }
    var permissionGranted by remember { mutableStateOf(hasAudioPermission(context)) }
    var selectedAudioIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val inSelectionMode = selectedAudioIds.isNotEmpty()

    val activePlaylistItems by remember(selectedPlaylist) {
        selectedPlaylist?.let { audioViewModel.getPlaylistItems(it.id) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    val playlistAudios = remember(activePlaylistItems, allAudios) {
        val map = allAudios.associateBy { it.uri.toString() }
        activePlaylistItems.filter { it.mediaType == "audio" }.mapNotNull { map[it.mediaUri] }
    }

    val playlistVideoUris = remember(activePlaylistItems) {
        activePlaylistItems.filter { it.mediaType == "video" }
    }

    val visibleAudios = remember(selectedPlaylist, playlistAudios, selectedFolderId, folderAudios, subTab, filteredAudios) {
        when {
            selectedPlaylist != null -> playlistAudios
            selectedFolderId != null -> folderAudios
            subTab == AudioSubTab.ALL -> filteredAudios
            else -> emptyList()
        }
    }

    val selectedAudios = remember(selectedAudioIds, visibleAudios, allAudios) {
        val source = if (visibleAudios.isNotEmpty()) visibleAudios else allAudios
        source.filter { it.id in selectedAudioIds }
    }

    fun toggleAudioSelection(id: Long) {
        selectedAudioIds = if (id in selectedAudioIds) selectedAudioIds - id else selectedAudioIds + id
    }

    fun clearSelection() {
        selectedAudioIds = emptySet()
    }

    LaunchedEffect(subTab, selectedFolderId, selectedPlaylist) {
        selectedAudioIds = emptySet()
    }

    LaunchedEffect(allAudios) {
        if (selectedAudioIds.isNotEmpty()) {
            val validIds = allAudios.map { it.id }.toSet()
            selectedAudioIds = selectedAudioIds.intersect(validIds)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionGranted = hasAudioPermission(context)
        if (permissionGranted) {
            audioViewModel.refreshAudios()
        }
    }

    LaunchedEffect(Unit) {
        permissionGranted = hasAudioPermission(context)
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
                        val moved = op.alreadyMoved + op.pendingEntries
                        lockerViewModel.recordLockedEntries(moved)
                        audioViewModel.refreshAudios()
                        Toast.makeText(context, "Moved ${moved.size} track(s) to Vault", Toast.LENGTH_SHORT).show()
                    } else {
                        withContext(Dispatchers.IO) { cleanupStagedVaultFiles(op.pendingEntries) }
                        if (op.alreadyMoved.isNotEmpty()) {
                            lockerViewModel.recordLockedEntries(op.alreadyMoved)
                        }
                        Toast.makeText(context, "Vault move cancelled", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            is PendingMediaOp.DeleteConsent -> {
                if (result.resultCode == Activity.RESULT_OK) {
                    audioViewModel.refreshAudios()
                    Toast.makeText(context, "Deleted successfully", Toast.LENGTH_SHORT).show()
                }
            }
            is PendingMediaOp.FolderMoveConsent -> {
                scope.launch {
                    if (result.resultCode == Activity.RESULT_OK) {
                        MediaFileOps.finalizeDeleteConsent(context, op.pendingMoves)
                        val totalMoved = op.alreadyMovedCount + op.pendingMoves.size
                        audioViewModel.refreshAudios()
                        Toast.makeText(context, "Moved $totalMoved track(s)", Toast.LENGTH_SHORT).show()
                    } else {
                        MediaFileOps.rollbackStagedMoves(context, op.pendingMoves)
                        if (op.alreadyMovedCount > 0) {
                            audioViewModel.refreshAudios()
                            Toast.makeText(
                                context,
                                "Moved ${op.alreadyMovedCount} track(s); remaining cancelled",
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

    fun requestDeleteAudios(targets: List<AudioModel>) {
        if (targets.isEmpty()) return
        val uris = targets.map { it.uri }
        audioViewModel.stopIfPlaying(uris)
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
                    audioViewModel.refreshAudios()
                    Toast.makeText(context, "Deleted $deleted track(s)", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Unable to delete track", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun moveAudiosToVault(targets: List<AudioModel>) {
        if (targets.isEmpty()) return
        scope.launch {
            val settings = lockerViewModel.getSettings()
            if (settings == null) {
                Toast.makeText(context, R.string.toast_setup_pin_first, Toast.LENGTH_SHORT).show()
                return@launch
            }
            audioViewModel.stopIfPlaying(targets.map { it.uri })
            clearSelection()
            val res = if (targets.size == 1) {
                prepareAudioMoveToLocker(context, targets.first())
            } else {
                bulkPrepareAudioMoveToLocker(context, targets)
            }
            when (res) {
                is MoveToLockerResult.Success -> {
                    lockerViewModel.recordLockedEntries(res.entries)
                    audioViewModel.refreshAudios()
                    Toast.makeText(context, "Moved ${res.entries.size} track(s) to Vault", Toast.LENGTH_SHORT).show()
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

    fun moveAudiosToFolder(targets: List<AudioModel>, targetRelativePath: String) {
        if (targets.isEmpty()) return
        audioViewModel.stopIfPlaying(targets.map { it.uri })
        clearSelection()
        scope.launch {
            when (val res = MediaFileOps.moveAudiosToFolder(context, targets, targetRelativePath)) {
                is MoveToFolderResult.Success -> {
                    audioViewModel.refreshAudios()
                    Toast.makeText(context, "Moved ${res.movedCount} track(s)", Toast.LENGTH_SHORT).show()
                }
                is MoveToFolderResult.RequiresDeleteConsent -> {
                    pendingOp = PendingMediaOp.FolderMoveConsent(res.pendingMoves, res.alreadyMovedCount)
                    intentSenderLauncher.launch(IntentSenderRequest.Builder(res.intentSender).build())
                }
                is MoveToFolderResult.NothingToMove -> {
                    Toast.makeText(context, res.reason, Toast.LENGTH_SHORT).show()
                }
                MoveToFolderResult.Error -> {
                    Toast.makeText(context, "Failed to move track(s)", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun moveFolderToVault(folder: MediaFolder) {
        val items = audioViewModel.getAudiosInFolder(folder.id)
        if (items.isNotEmpty()) moveAudiosToVault(items)
    }

    BackHandler(enabled = inSelectionMode || selectedFolderId != null || selectedPlaylist != null || isSearchVisible) {
        when {
            inSelectionMode -> clearSelection()
            isSearchVisible -> {
                isSearchVisible = false
                audioViewModel.setSearchQuery("")
            }
            selectedPlaylist != null -> selectedPlaylist = null
            selectedFolderId != null -> audioViewModel.clearSelectedFolder()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        if (inSelectionMode) {
            val allVisibleSelected = visibleAudios.isNotEmpty() && visibleAudios.all { it.id in selectedAudioIds }
            SelectionActionHeader(
                selectedCount = selectedAudioIds.size,
                allSelected = allVisibleSelected,
                showRemoveFromPlaylist = selectedPlaylist != null,
                onClearSelection = ::clearSelection,
                onToggleSelectAll = {
                    selectedAudioIds = if (allVisibleSelected) {
                        emptySet()
                    } else {
                        visibleAudios.map { it.id }.toSet()
                    }
                },
                onMoveToFolder = {
                    if (selectedAudios.isNotEmpty()) {
                        moveTargetAudios = selectedAudios
                    }
                },
                onMoveToVault = { moveAudiosToVault(selectedAudios) },
                onAddToPlaylist = {
                    if (selectedAudios.isNotEmpty()) {
                        playlistTargetAudios = selectedAudios
                    }
                },
                onDelete = {
                    if (selectedAudios.isNotEmpty()) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            requestDeleteAudios(selectedAudios)
                        } else {
                            showDeleteSelectedConfirm = true
                        }
                    }
                },
                onRemoveFromPlaylist = selectedPlaylist?.let { pl ->
                    {
                        val targets = selectedAudios
                        targets.forEach { a -> audioViewModel.removeFromPlaylist(pl.id, a.uri.toString()) }
                        clearSelection()
                        Toast.makeText(
                            context,
                            "Removed ${targets.size} track(s) from ${pl.name}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedFolderId != null || selectedPlaylist != null) {
                    IconButton(onClick = {
                        if (selectedPlaylist != null) selectedPlaylist = null
                        else audioViewModel.clearSelectedFolder()
                    }) {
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
                            else -> stringResource(R.string.nav_audio)
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (selectedFolderId == null && selectedPlaylist == null) {
                        Text(
                            text = "${allAudios.size} offline tracks",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(onClick = {
                    isSearchVisible = !isSearchVisible
                    if (!isSearchVisible) audioViewModel.setSearchQuery("")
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
                IconButton(onClick = { audioViewModel.refreshAudios() }) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh")
                }
            }
        }

        AnimatedVisibility(visible = isSearchVisible) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { audioViewModel.setSearchQuery(it) },
                placeholder = { Text(stringResource(R.string.search_placeholder)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { audioViewModel.setSearchQuery("") }) {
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

        if (selectedFolderId == null && selectedPlaylist == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AudioSubTab.entries.forEach { tab ->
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
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (subTab == AudioSubTab.PLAYLISTS) {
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

        Box(modifier = Modifier.weight(1f)) {
            when {
                !permissionGranted -> {
                    EmptyMediaState(
                        icon = Icons.Default.LibraryMusic,
                        title = "Audio Permission Required",
                        subtitle = "Grant audio library access so OmegaPlayer can browse and play your local music and podcasts.",
                        actionLabel = stringResource(R.string.grant_access),
                        onActionClick = { permissionLauncher.launch(requiredMediaPermissions()) },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                isLoading && allAudios.isEmpty() -> {
                    VideoListShimmer(isGrid = isGridView)
                }
                selectedPlaylist != null -> {
                    val playlist = selectedPlaylist!!
                    if (playlistAudios.isEmpty() && playlistVideoUris.isEmpty()) {
                        EmptyMediaState(
                            icon = Icons.Default.MusicNote,
                            title = "Playlist is Empty",
                            subtitle = "Add tracks to \"${playlist.name}\" from any audio list.",
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else if (playlistAudios.isNotEmpty()) {
                        AudioCollectionContent(
                            audios = playlistAudios,
                            isGrid = isGridView,
                            activeAudioUri = activeAudioUri,
                            isPlaying = isPlaying,
                            selectedIds = selectedAudioIds,
                            inSelectionMode = inSelectionMode,
                            bottomPadding = bottomPadding,
                            showQuickActions = true,
                            onPlay = { a, shuffle ->
                                audioViewModel.playAudio(a, playlistAudios, shuffle)
                                onAudioClick(a.uri.toString())
                            },
                            onToggleSelect = { toggleAudioSelection(it.id) },
                            onAddToPlaylist = { playlistTargetAudios = listOf(it) },
                            onMoveToFolder = { moveTargetAudios = listOf(it) },
                            onMoveToVault = { moveAudiosToVault(listOf(it)) },
                            onDelete = { requestDeleteAudios(listOf(it)) },
                            onRemoveFromPlaylist = { a ->
                                audioViewModel.removeFromPlaylist(playlist.id, a.uri.toString())
                            }
                        )
                    } else {
                        // Contains video items only; let user open them cleanly
                        EmptyMediaState(
                            icon = Icons.Default.MusicNote,
                            title = "Video Playlist",
                            subtitle = "This playlist currently contains ${playlistVideoUris.size} video(s). Open it from the Videos tab or tap below to play.",
                            actionLabel = "Play First Video",
                            onActionClick = { onVideoClick(playlistVideoUris.first().mediaUri) },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
                selectedFolderId != null -> {
                    if (folderAudios.isEmpty()) {
                        EmptyMediaState(
                            icon = Icons.Default.MusicNote,
                            title = stringResource(R.string.no_media_items),
                            subtitle = stringResource(R.string.try_different_search),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        AudioCollectionContent(
                            audios = folderAudios,
                            isGrid = isGridView,
                            activeAudioUri = activeAudioUri,
                            isPlaying = isPlaying,
                            selectedIds = selectedAudioIds,
                            inSelectionMode = inSelectionMode,
                            bottomPadding = bottomPadding,
                            showQuickActions = true,
                            onPlay = { a, shuffle ->
                                audioViewModel.playAudio(a, folderAudios, shuffle)
                                onAudioClick(a.uri.toString())
                            },
                            onToggleSelect = { toggleAudioSelection(it.id) },
                            onAddToPlaylist = { playlistTargetAudios = listOf(it) },
                            onMoveToFolder = { moveTargetAudios = listOf(it) },
                            onMoveToVault = { moveAudiosToVault(listOf(it)) },
                            onDelete = { requestDeleteAudios(listOf(it)) }
                        )
                    }
                }
                subTab == AudioSubTab.ALL -> {
                    if (filteredAudios.isEmpty()) {
                        EmptyMediaState(
                            icon = Icons.Default.LibraryMusic,
                            title = stringResource(R.string.no_results_found),
                            subtitle = if (searchQuery.isNotBlank()) stringResource(R.string.try_different_search)
                            else "No audio files found on your device.",
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        AudioCollectionContent(
                            audios = filteredAudios,
                            isGrid = isGridView,
                            activeAudioUri = activeAudioUri,
                            isPlaying = isPlaying,
                            selectedIds = selectedAudioIds,
                            inSelectionMode = inSelectionMode,
                            bottomPadding = bottomPadding,
                            showQuickActions = searchQuery.isBlank(),
                            onPlay = { a, shuffle ->
                                audioViewModel.playAudio(a, filteredAudios, shuffle)
                                onAudioClick(a.uri.toString())
                            },
                            onToggleSelect = { toggleAudioSelection(it.id) },
                            onAddToPlaylist = { playlistTargetAudios = listOf(it) },
                            onMoveToFolder = { moveTargetAudios = listOf(it) },
                            onMoveToVault = { moveAudiosToVault(listOf(it)) },
                            onDelete = { requestDeleteAudios(listOf(it)) }
                        )
                    }
                }
                subTab == AudioSubTab.FOLDERS -> {
                    if (filteredFolders.isEmpty()) {
                        EmptyMediaState(
                            icon = Icons.Default.FolderOpen,
                            title = stringResource(R.string.no_folders_found),
                            subtitle = if (searchQuery.isNotBlank()) stringResource(R.string.try_different_search)
                            else "No audio folders detected.",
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
                            items(filteredFolders, key = { it.id }) { folder ->
                                AudioFolderRow(
                                    folder = folder,
                                    onClick = { audioViewModel.selectFolder(folder) },
                                    onMoveToVault = { moveFolderToVault(folder) },
                                    onDeleteFolder = { deleteConfirmFolder = folder }
                                )
                            }
                        }
                    }
                }
                subTab == AudioSubTab.PLAYLISTS -> {
                    if (playlists.isEmpty()) {
                        EmptyMediaState(
                            icon = Icons.Default.LibraryMusic,
                            title = stringResource(R.string.no_playlists_yet),
                            subtitle = "Create custom playlists for workouts, focus sessions, and offline listening.",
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
            onSelectSort = { audioViewModel.setSortOrder(it) },
            onDismiss = { showSortSheet = false }
        )
    }

    if (showCreatePlaylist) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylist = false },
            onCreate = { audioViewModel.createPlaylist(it) }
        )
    }

    if (playlistTargetAudios.isNotEmpty()) {
        val targets = playlistTargetAudios
        AddToPlaylistSheet(
            playlists = playlists,
            onSelectPlaylist = { pl ->
                targets.forEach { a ->
                    audioViewModel.addToPlaylist(pl.id, a.uri.toString(), "audio")
                }
                clearSelection()
                Toast.makeText(
                    context,
                    "Added ${targets.size} track(s) to ${pl.name}",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onCreatePlaylist = { audioViewModel.createPlaylist(it) },
            onDismiss = { playlistTargetAudios = emptyList() }
        )
    }

    if (moveTargetAudios.isNotEmpty()) {
        val targets = moveTargetAudios
        MoveToFolderSheet(
            folders = allFolders,
            isAudio = true,
            selectedCount = targets.size,
            onSelectExistingFolder = { folder ->
                val sampleUri = audioViewModel.getAudiosInFolder(folder.id).firstOrNull()?.uri ?: folder.previewUri
                val relPath = MediaFileOps.resolveTargetRelativePath(
                    context = context,
                    sampleUriInFolder = sampleUri,
                    folderName = folder.name,
                    isAudio = true
                )
                moveTargetAudios = emptyList()
                moveAudiosToFolder(targets, relPath)
            },
            onCreateNewFolder = { folderName ->
                val relPath = "${Environment.DIRECTORY_MUSIC}/${MediaFileOps.sanitizeFolderName(folderName)}/"
                moveTargetAudios = emptyList()
                moveAudiosToFolder(targets, relPath)
            },
            onDismiss = { moveTargetAudios = emptyList() }
        )
    }

    if (showDeleteSelectedConfirm) {
        val targets = selectedAudios
        AlertDialog(
            onDismissRequest = { showDeleteSelectedConfirm = false },
            title = { Text(stringResource(R.string.delete_selected_title)) },
            text = { Text(stringResource(R.string.delete_selected_confirm, targets.size)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteSelectedConfirm = false
                    requestDeleteAudios(targets)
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
                    val items = audioViewModel.getAudiosInFolder(folder.id)
                    deleteConfirmFolder = null
                    requestDeleteAudios(items)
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
private fun AudioCollectionContent(
    audios: List<AudioModel>,
    isGrid: Boolean,
    activeAudioUri: String?,
    isPlaying: Boolean,
    selectedIds: Set<Long>,
    inSelectionMode: Boolean,
    bottomPadding: Dp,
    showQuickActions: Boolean,
    onPlay: (AudioModel, Boolean) -> Unit,
    onToggleSelect: (AudioModel) -> Unit,
    onAddToPlaylist: (AudioModel) -> Unit,
    onMoveToFolder: (AudioModel) -> Unit,
    onMoveToVault: (AudioModel) -> Unit,
    onDelete: (AudioModel) -> Unit,
    onRemoveFromPlaylist: ((AudioModel) -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (showQuickActions && !inSelectionMode && audios.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onPlay(audios.first(), false) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play All")
                }
                FilledTonalButton(
                    onClick = { onPlay(audios.random(), true) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Shuffle")
                }
            }
        }

        if (isGrid) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = bottomPadding + 16.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(audios, key = { it.id }) { audio ->
                    AudioItemGridCard(
                        audio = audio,
                        isActive = activeAudioUri == audio.uri.toString(),
                        isPlaying = isPlaying,
                        isSelected = audio.id in selectedIds,
                        inSelectionMode = inSelectionMode,
                        onClick = {
                            if (inSelectionMode) onToggleSelect(audio) else onPlay(audio, false)
                        },
                        onLongClick = { onToggleSelect(audio) },
                        onAddToPlaylist = { onAddToPlaylist(audio) },
                        onMoveToFolder = { onMoveToFolder(audio) },
                        onMoveToVault = { onMoveToVault(audio) },
                        onDelete = { onDelete(audio) },
                        onRemoveFromPlaylist = onRemoveFromPlaylist?.let { cb -> { cb(audio) } }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = bottomPadding + 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(audios, key = { it.id }) { audio ->
                    AudioItemRow(
                        audio = audio,
                        isActive = activeAudioUri == audio.uri.toString(),
                        isPlaying = isPlaying,
                        isSelected = audio.id in selectedIds,
                        inSelectionMode = inSelectionMode,
                        onClick = {
                            if (inSelectionMode) onToggleSelect(audio) else onPlay(audio, false)
                        },
                        onLongClick = { onToggleSelect(audio) },
                        onAddToPlaylist = { onAddToPlaylist(audio) },
                        onMoveToFolder = { onMoveToFolder(audio) },
                        onMoveToVault = { onMoveToVault(audio) },
                        onDelete = { onDelete(audio) },
                        onRemoveFromPlaylist = onRemoveFromPlaylist?.let { cb -> { cb(audio) } }
                    )
                }
            }
        }
    }
}
