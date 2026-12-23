/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.viewmodel

import android.app.Application
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import com.arslandaim.omegaplayer.data.AudioModel
import com.arslandaim.omegaplayer.data.MediaFolder
import com.arslandaim.omegaplayer.data.MediaSortOrder
import com.arslandaim.omegaplayer.data.Playlist
import com.arslandaim.omegaplayer.data.PlaylistItem
import com.arslandaim.omegaplayer.data.RecentPlayback
import com.arslandaim.omegaplayer.data.ThemePreferences
import com.arslandaim.omegaplayer.data.repository.MediaRepository
import com.arslandaim.omegaplayer.data.repository.PlaybackRepository
import com.arslandaim.omegaplayer.domain.usecase.media.GetAudiosUseCase
import com.arslandaim.omegaplayer.domain.usecase.playback.GetRecentPlaybackUseCase
import com.arslandaim.omegaplayer.domain.usecase.playback.PlaylistUseCases
import com.arslandaim.omegaplayer.media.AudioEffectsController
import com.arslandaim.omegaplayer.media.PlaybackConnection
import com.arslandaim.omegaplayer.service.PlaybackService
import com.arslandaim.omegaplayer.util.FormatUtils
import com.arslandaim.omegaplayer.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AudioViewModel @Inject constructor(
    application: Application,
    private val mediaRepository: MediaRepository,
    private val getAudiosUseCase: GetAudiosUseCase,
    private val playlistUseCases: PlaylistUseCases,
    private val getRecentPlaybackUseCase: GetRecentPlaybackUseCase,
    val playbackConnection: PlaybackConnection,
    val audioEffectsController: AudioEffectsController,
    private val playbackRepository: PlaybackRepository,
    private val themePreferences: ThemePreferences
) : AndroidViewModel(application) {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _selectedFolderId = MutableStateFlow<String?>(null)
    val selectedFolderId: StateFlow<String?> = _selectedFolderId.asStateFlow()

    private val _selectedFolderName = MutableStateFlow<String?>(null)
    val selectedFolderName: StateFlow<String?> = _selectedFolderName.asStateFlow()

    val activeAudioUri: StateFlow<String?> = playbackConnection.currentMediaItem
        .map { it?.localConfiguration?.uri?.toString() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val isPlaying: StateFlow<Boolean> = playbackConnection.isPlaying
    val mediaController: StateFlow<MediaController?> = playbackConnection.mediaController
    val playbackSpeed: StateFlow<Float> = playbackConnection.playbackSpeed
    val repeatMode: StateFlow<Int> = playbackConnection.repeatMode
    val shuffleModeEnabled: StateFlow<Boolean> = playbackConnection.shuffleModeEnabled

    private val _audioError = MutableStateFlow<String?>(null)
    val audioError: StateFlow<String?> = _audioError.asStateFlow()

    private val refreshTrigger = MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    val audios: StateFlow<List<AudioModel>> = refreshTrigger
        .flatMapLatest { getAudiosUseCase() }
        .onEach { resource ->
            when (resource) {
                is Resource.Loading -> _isLoading.value = true
                is Resource.Success -> {
                    _isLoading.value = false
                    _audioError.value = null
                }
                is Resource.Error -> {
                    _isLoading.value = false
                    _audioError.value = resource.message
                }
            }
        }
        .map { resource -> if (resource is Resource.Success) resource.data else emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(MediaSortOrder.DATE_DESC)
    val sortOrder: StateFlow<MediaSortOrder> = _sortOrder.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortOrder(order: MediaSortOrder) {
        _sortOrder.value = order
    }

    private fun sortAudios(list: List<AudioModel>, sort: MediaSortOrder): List<AudioModel> {
        return when (sort) {
            MediaSortOrder.DATE_DESC -> list.sortedByDescending { it.dateAdded }
            MediaSortOrder.DATE_ASC -> list.sortedBy { it.dateAdded }
            MediaSortOrder.NAME_ASC -> list.sortedBy { it.name.lowercase() }
            MediaSortOrder.NAME_DESC -> list.sortedByDescending { it.name.lowercase() }
            MediaSortOrder.SIZE_DESC -> list.sortedByDescending { it.size }
            MediaSortOrder.DURATION_DESC -> list.sortedByDescending { it.duration }
        }
    }

    val filteredAudios: StateFlow<List<AudioModel>> = combine(audios, searchQuery, sortOrder) { audioList, query, sort ->
        val filtered = if (query.isBlank()) {
            audioList
        } else {
            audioList.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.artist.contains(query, ignoreCase = true) ||
                    it.album.contains(query, ignoreCase = true)
            }
        }
        sortAudios(filtered, sort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<MediaFolder>> = audios
        .map { audioList ->
            audioList.groupBy { it.bucketId.ifEmpty { it.folderName } }
                .map { (bucketId, items) ->
                    val latest = items.maxByOrNull { it.dateAdded }
                    val albumArtUri = latest?.let {
                        ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            it.albumId
                        )
                    }
                    MediaFolder(
                        id = bucketId,
                        name = items.firstOrNull()?.folderName ?: "Internal",
                        itemCount = items.size,
                        totalSizeBytes = items.sumOf { it.size },
                        totalDurationMs = items.sumOf { it.duration },
                        latestDateAdded = latest?.dateAdded ?: 0L,
                        previewUri = albumArtUri,
                        previewId = latest?.id ?: 0L
                    )
                }
                .sortedByDescending { it.latestDateAdded }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredFolders: StateFlow<List<MediaFolder>> = combine(folders, searchQuery, sortOrder) { folderList, query, sort ->
        val filtered = if (query.isBlank()) {
            folderList
        } else {
            folderList.filter { it.name.contains(query, ignoreCase = true) }
        }
        when (sort) {
            MediaSortOrder.DATE_DESC -> filtered.sortedByDescending { it.latestDateAdded }
            MediaSortOrder.DATE_ASC -> filtered.sortedBy { it.latestDateAdded }
            MediaSortOrder.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
            MediaSortOrder.NAME_DESC -> filtered.sortedByDescending { it.name.lowercase() }
            MediaSortOrder.SIZE_DESC -> filtered.sortedByDescending { it.totalSizeBytes }
            MediaSortOrder.DURATION_DESC -> filtered.sortedByDescending { it.totalDurationMs }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val audiosInSelectedFolder: StateFlow<List<AudioModel>> = combine(
        audios,
        _selectedFolderId,
        searchQuery,
        sortOrder
    ) { audioList, folderId, query, sort ->
        if (folderId == null) emptyList()
        else {
            val inFolder = audioList.filter { (it.bucketId.ifEmpty { it.folderName }) == folderId }
            val filtered = if (query.isBlank()) inFolder else inFolder.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.artist.contains(query, ignoreCase = true)
            }
            sortAudios(filtered, sort)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<Playlist>> = playlistUseCases.getPlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentPlayback: StateFlow<List<RecentPlayback>> = getRecentPlaybackUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isHistoryPaused: StateFlow<Boolean> = themePreferences.isHistoryPaused
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _sleepTimerActive = MutableStateFlow(false)
    val sleepTimerActive: StateFlow<Boolean> = _sleepTimerActive.asStateFlow()

    private val _sleepTimerTimeLeft = MutableStateFlow(0L)
    val sleepTimerTimeLeft: StateFlow<Long> = _sleepTimerTimeLeft.asStateFlow()

    private val _stopAfterCurrent = MutableStateFlow(false)
    val stopAfterCurrent: StateFlow<Boolean> = _stopAfterCurrent.asStateFlow()

    private var sleepTimerJob: Job? = null
    private var stopAfterCurrentListener: Player.Listener? = null

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        detachStopAfterCurrentListener()
        _stopAfterCurrent.value = false
        if (minutes <= 0) {
            _sleepTimerActive.value = false
            _sleepTimerTimeLeft.value = 0L
            return
        }

        _sleepTimerActive.value = true
        _sleepTimerTimeLeft.value = minutes * 60 * 1000L

        sleepTimerJob = viewModelScope.launch {
            while (_sleepTimerTimeLeft.value > 0L) {
                delay(1000L)
                _sleepTimerTimeLeft.value = (_sleepTimerTimeLeft.value - 1000L).coerceAtLeast(0L)
            }
            playbackConnection.pause()
            _sleepTimerActive.value = false
        }
    }

    private fun detachStopAfterCurrentListener() {
        val listener = stopAfterCurrentListener ?: return
        playbackConnection.mediaController.value?.removeListener(listener)
        stopAfterCurrentListener = null
    }

    fun setStopAfterCurrent(enabled: Boolean) {
        detachStopAfterCurrentListener()
        _stopAfterCurrent.value = enabled
        if (enabled) {
            sleepTimerJob?.cancel()
            _sleepTimerActive.value = true
            _sleepTimerTimeLeft.value = 0L

            val controller = playbackConnection.mediaController.value ?: return
            val listener = object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && _stopAfterCurrent.value) {
                        controller.pause()
                        _stopAfterCurrent.value = false
                        _sleepTimerActive.value = false
                        detachStopAfterCurrentListener()
                    }
                }
            }
            stopAfterCurrentListener = listener
            controller.addListener(listener)
        } else {
            _sleepTimerActive.value = false
        }
    }

    override fun onCleared() {
        detachStopAfterCurrentListener()
        sleepTimerJob?.cancel()
        super.onCleared()
    }

    fun selectFolder(folder: MediaFolder?) {
        _selectedFolderId.value = folder?.id
        _selectedFolderName.value = folder?.name
    }

    fun clearSelectedFolder() {
        _selectedFolderId.value = null
        _selectedFolderName.value = null
    }

    fun createPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            playlistUseCases.createPlaylist(trimmed)
        }
    }

    fun deletePlaylist(playlist: Playlist) {
        viewModelScope.launch {
            playlistUseCases.deletePlaylist(playlist)
        }
    }

    fun addToPlaylist(playlistId: Int, uri: String, type: String) {
        viewModelScope.launch {
            playlistUseCases.addToPlaylist(playlistId, uri, type)
        }
    }

    fun removeFromPlaylist(playlistId: Int, uri: String) {
        viewModelScope.launch {
            playlistUseCases.removeFromPlaylist(playlistId, uri)
        }
    }

    fun getPlaylistItems(playlistId: Int): Flow<List<PlaylistItem>> {
        return playlistUseCases.getPlaylistItems(playlistId)
    }

    fun getPlaylistItemCount(playlistId: Int): Flow<Int> {
        return playbackRepository.getPlaylistItemCount(playlistId)
    }

    @OptIn(UnstableApi::class)
    fun buildAudioMediaItem(audioItem: AudioModel): MediaItem {
        val albumArtUri = ContentUris.withAppendedId(
            Uri.parse("content://media/external/audio/albumart"),
            audioItem.albumId
        )
        val extras = Bundle().apply {
            putString(PlaybackService.EXTRA_MEDIA_TYPE, PlaybackService.MEDIA_TYPE_AUDIO)
        }
        val builder = MediaItem.Builder()
            .setUri(audioItem.uri)
            .setMediaId(audioItem.id.toString())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(audioItem.name)
                    .setArtist(audioItem.artist)
                    .setAlbumTitle(audioItem.album)
                    .setArtworkUri(albumArtUri)
                    .setExtras(extras)
                    .build()
            )
        if (audioItem.mimeType.isNotBlank()) {
            builder.setMimeType(audioItem.mimeType)
        }
        return builder.build()
    }

    @OptIn(UnstableApi::class)
    fun playAudio(audio: AudioModel, queue: List<AudioModel>? = null, shuffle: Boolean = false) {
        playbackConnection.ensureConnected()
        val controller = playbackConnection.mediaController.value ?: return
        val effectiveQueue = when {
            !queue.isNullOrEmpty() -> queue
            audiosInSelectedFolder.value.any { it.id == audio.id } -> audiosInSelectedFolder.value
            filteredAudios.value.any { it.id == audio.id } -> filteredAudios.value
            audios.value.any { it.id == audio.id } -> audios.value
            else -> listOf(audio)
        }
        val mediaItems = effectiveQueue.map { buildAudioMediaItem(it) }
        val index = effectiveQueue.indexOfFirst { it.id == audio.id }.coerceAtLeast(0)
        controller.shuffleModeEnabled = shuffle
        controller.setMediaItems(mediaItems, index, 0L)
        controller.prepare()
        controller.play()
    }

    fun togglePlayPause(audio: AudioModel, queue: List<AudioModel>? = null) {
        playbackConnection.ensureConnected()
        val controller = playbackConnection.mediaController.value ?: return
        val currentUri = controller.currentMediaItem?.localConfiguration?.uri?.toString()
        if (currentUri == audio.uri.toString()) {
            if (controller.isPlaying) controller.pause() else controller.play()
        } else {
            playAudio(audio, queue)
        }
    }

    @OptIn(UnstableApi::class)
    fun playExternalOrVaultAudio(uri: Uri, titleOverride: String? = null) {
        playbackConnection.ensureConnected()
        val controller = playbackConnection.mediaController.value ?: return
        val normalized = FormatUtils.normalizeMediaUri(uri.toString())
        val existingAudio = audios.value.find { it.uri.toString() == normalized.toString() }
        if (existingAudio != null) {
            playAudio(existingAudio)
            return
        }
        val extras = Bundle().apply {
            putString(PlaybackService.EXTRA_MEDIA_TYPE, PlaybackService.MEDIA_TYPE_AUDIO)
        }
        val title = titleOverride
            ?: FormatUtils.resolveDisplayName(getApplication(), normalized)
            ?: "Audio"
        val item = MediaItem.Builder()
            .setUri(normalized)
            .setMediaId(normalized.toString())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist("Local Audio")
                    .setExtras(extras)
                    .build()
            )
            .build()
        controller.setMediaItem(item, 0L)
        controller.prepare()
        controller.play()
    }

    fun stopIfPlaying(uri: Uri) {
        val controller = playbackConnection.mediaController.value ?: return
        val currentUri = controller.currentMediaItem?.localConfiguration?.uri
        if (currentUri == uri) {
            playbackConnection.stopAndClear()
        }
    }

    fun stopIfPlaying(uris: List<Uri>) {
        val controller = playbackConnection.mediaController.value ?: return
        val currentUri = controller.currentMediaItem?.localConfiguration?.uri
        if (currentUri != null && uris.contains(currentUri)) {
            playbackConnection.stopAndClear()
        }
    }

    fun getAudiosInFolder(bucketId: String): List<AudioModel> {
        return audios.value.filter { (it.bucketId.ifEmpty { it.folderName }) == bucketId }
    }

    fun refreshAudios() {
        viewModelScope.launch {
            mediaRepository.refreshMedia()
            refreshTrigger.emit(Unit)
        }
    }

    fun fetchAudios(context: Context) {
        refreshAudios()
    }

    fun refreshAudios(context: Context) {
        refreshAudios()
    }

    private fun isVaultUri(uriString: String): Boolean {
        return uriString.contains("/files/locker/") || uriString.contains("/locker/")
    }

    fun savePlaybackProgress() {
        val controller = playbackConnection.mediaController.value ?: return
        val mediaItem = controller.currentMediaItem ?: return
        if (playbackConnection.isVideoItem(mediaItem)) return

        val currentUri = mediaItem.localConfiguration?.uri?.toString() ?: return
        if (isVaultUri(currentUri)) return

        val position = controller.currentPosition
        val duration = controller.duration
        if (duration <= 0L || position < 0L) return

        val audio = audios.value.find { it.uri.toString() == currentUri }
        val name = audio?.name
            ?: mediaItem.mediaMetadata.title?.toString()
            ?: FormatUtils.resolveDisplayName(getApplication(), Uri.parse(currentUri))
            ?: "Audio"
        val artist = audio?.artist ?: mediaItem.mediaMetadata.artist?.toString() ?: "Unknown Artist"

        viewModelScope.launch(Dispatchers.IO) {
            if (themePreferences.isHistoryPaused.first()) return@launch
            playbackRepository.saveRecentPlayback(
                RecentPlayback(
                    uri = currentUri,
                    position = position,
                    duration = duration,
                    mediaType = "audio",
                    name = name,
                    artist = artist
                )
            )
        }
    }
}
