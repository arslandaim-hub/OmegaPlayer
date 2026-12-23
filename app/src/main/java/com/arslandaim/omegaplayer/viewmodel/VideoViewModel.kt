/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import coil.imageLoader
import coil.memory.MemoryCache
import com.arslandaim.omegaplayer.data.MediaFolder
import com.arslandaim.omegaplayer.data.MediaSortOrder
import com.arslandaim.omegaplayer.data.PlaybackPreferences
import com.arslandaim.omegaplayer.data.RecentPlayback
import com.arslandaim.omegaplayer.data.ThemePreferences
import com.arslandaim.omegaplayer.data.VideoModel
import com.arslandaim.omegaplayer.data.repository.MediaRepository
import com.arslandaim.omegaplayer.data.repository.PlaybackRepository
import com.arslandaim.omegaplayer.domain.usecase.media.GetVideosUseCase
import com.arslandaim.omegaplayer.domain.usecase.playback.GetRecentPlaybackUseCase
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
class VideoViewModel @Inject constructor(
    application: Application,
    private val mediaRepository: MediaRepository,
    private val getVideosUseCase: GetVideosUseCase,
    private val getRecentPlaybackUseCase: GetRecentPlaybackUseCase,
    private val playbackRepository: PlaybackRepository,
    val playbackConnection: PlaybackConnection,
    val audioEffectsController: AudioEffectsController,
    private val themePreferences: ThemePreferences
) : AndroidViewModel(application) {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val activeVideoUri: StateFlow<String?> = playbackConnection.currentMediaItem
        .map { it?.localConfiguration?.uri?.toString() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val isPlaying: StateFlow<Boolean> = playbackConnection.isPlaying
    val mediaController: StateFlow<MediaController?> = playbackConnection.mediaController
    val playbackSpeed: StateFlow<Float> = playbackConnection.playbackSpeed
    val repeatMode: StateFlow<Int> = playbackConnection.repeatMode
    val currentTracks: StateFlow<Tracks> = playbackConnection.currentTracks

    private val _isBackgroundPlayEnabled = MutableStateFlow(false)
    val isBackgroundPlayEnabled: StateFlow<Boolean> = _isBackgroundPlayEnabled.asStateFlow()

    private val _selectedFolderId = MutableStateFlow<String?>(null)
    val selectedFolderId: StateFlow<String?> = _selectedFolderId.asStateFlow()

    private val _selectedFolderName = MutableStateFlow<String?>(null)
    val selectedFolderName: StateFlow<String?> = _selectedFolderName.asStateFlow()

    private val _videoError = MutableStateFlow<String?>(null)
    val videoError: StateFlow<String?> = _videoError.asStateFlow()

    val playbackPreferences: StateFlow<PlaybackPreferences> = themePreferences.playbackPreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlaybackPreferences())

    private val refreshTrigger = MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    val videos: StateFlow<List<VideoModel>> = refreshTrigger
        .flatMapLatest { getVideosUseCase() }
        .onEach { resource ->
            when (resource) {
                is Resource.Loading -> _isLoading.value = true
                is Resource.Success -> {
                    _isLoading.value = false
                    _videoError.value = null
                }
                is Resource.Error -> {
                    _isLoading.value = false
                    _videoError.value = resource.message
                }
            }
        }
        .map { resource -> if (resource is Resource.Success) resource.data else emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentPlayback: StateFlow<List<RecentPlayback>> = getRecentPlaybackUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fullHistory: StateFlow<List<RecentPlayback>> = playbackRepository.getAllRecentPlayback()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchProgressMap: StateFlow<Map<String, RecentPlayback>> = fullHistory
        .map { list -> list.associateBy { it.uri } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val isHistoryPaused: StateFlow<Boolean> = themePreferences.isHistoryPaused
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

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

    private fun sortVideos(list: List<VideoModel>, sort: MediaSortOrder): List<VideoModel> {
        return when (sort) {
            MediaSortOrder.DATE_DESC -> list.sortedByDescending { it.dateAdded }
            MediaSortOrder.DATE_ASC -> list.sortedBy { it.dateAdded }
            MediaSortOrder.NAME_ASC -> list.sortedBy { it.name.lowercase() }
            MediaSortOrder.NAME_DESC -> list.sortedByDescending { it.name.lowercase() }
            MediaSortOrder.SIZE_DESC -> list.sortedByDescending { it.size }
            MediaSortOrder.DURATION_DESC -> list.sortedByDescending { it.duration }
        }
    }

    val filteredVideos: StateFlow<List<VideoModel>> = combine(videos, searchQuery, sortOrder) { videoList, query, sort ->
        val filtered = if (query.isBlank()) {
            videoList
        } else {
            videoList.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.folderName.contains(query, ignoreCase = true)
            }
        }
        sortVideos(filtered, sort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<MediaFolder>> = videos
        .map { videoList ->
            videoList.groupBy { it.bucketId.ifEmpty { it.folderName } }
                .map { (bucketId, items) ->
                    val latest = items.maxByOrNull { it.dateAdded }
                    MediaFolder(
                        id = bucketId,
                        name = items.firstOrNull()?.folderName ?: "Internal",
                        itemCount = items.size,
                        totalSizeBytes = items.sumOf { it.size },
                        totalDurationMs = items.sumOf { it.duration },
                        latestDateAdded = latest?.dateAdded ?: 0L,
                        previewUri = latest?.uri,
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

    val videosInSelectedFolder: StateFlow<List<VideoModel>> = combine(
        videos,
        _selectedFolderId,
        searchQuery,
        sortOrder
    ) { videoList, folderId, query, sort ->
        if (folderId == null) emptyList()
        else {
            val inFolder = videoList.filter { (it.bucketId.ifEmpty { it.folderName }) == folderId }
            val filtered = if (query.isBlank()) inFolder else inFolder.filter {
                it.name.contains(query, ignoreCase = true)
            }
            sortVideos(filtered, sort)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectFolder(folder: MediaFolder?) {
        _selectedFolderId.value = folder?.id
        _selectedFolderName.value = folder?.name
    }

    fun clearSelectedFolder() {
        _selectedFolderId.value = null
        _selectedFolderName.value = null
    }

    fun getVideosInFolder(bucketId: String): List<VideoModel> {
        return videos.value.filter { (it.bucketId.ifEmpty { it.folderName }) == bucketId }
    }

    fun toggleHistoryPause(paused: Boolean) {
        viewModelScope.launch {
            themePreferences.saveHistoryPaused(paused)
        }
    }

    fun deleteHistoryItem(uri: String) {
        viewModelScope.launch(Dispatchers.IO) {
            playbackRepository.deleteRecentPlayback(uri)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            playbackRepository.clearAllRecentPlayback()
        }
    }

    private val _sleepTimerActive = MutableStateFlow(false)
    val sleepTimerActive: StateFlow<Boolean> = _sleepTimerActive.asStateFlow()

    private val _sleepTimerTimeLeft = MutableStateFlow(0L)
    val sleepTimerTimeLeft: StateFlow<Long> = _sleepTimerTimeLeft.asStateFlow()

    private var sleepTimerJob: Job? = null

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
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
            playbackConnection.mediaController.value?.pause()
            _sleepTimerActive.value = false
        }
    }

    fun toggleBackgroundPlay(enabled: Boolean) {
        _isBackgroundPlayEnabled.value = enabled
    }

    @OptIn(UnstableApi::class)
    fun setPreferSoftwareDecoder(preferSw: Boolean) {
        viewModelScope.launch {
            themePreferences.savePreferSoftwareDecoder(preferSw)
        }
        playbackConnection.setPreferSoftwareDecoder(preferSw)
    }

    fun getCurrentVideo(): VideoModel? {
        val uri = activeVideoUri.value ?: return null
        return videos.value.find { it.uri.toString() == uri }
    }

    suspend fun getResumePosition(uri: String): Long {
        if (!playbackPreferences.value.autoResume) return 0L
        if (isVaultUri(uri)) return 0L
        val record = playbackRepository.getRecentPlayback(uri) ?: return 0L
        if (record.duration <= 0L) return 0L
        val thresholdEnd = (record.duration * 0.95).toLong()
        return if (record.position in 3_000L until thresholdEnd) record.position else 0L
    }

    @OptIn(UnstableApi::class)
    fun buildVideoMediaItem(
        uri: Uri,
        title: String,
        mimeType: String? = null,
        folderName: String? = null
    ): MediaItem {
        val extras = Bundle().apply {
            putString(PlaybackService.EXTRA_MEDIA_TYPE, PlaybackService.MEDIA_TYPE_VIDEO)
        }
        val builder = MediaItem.Builder()
            .setUri(uri)
            .setMediaId(uri.toString())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(folderName)
                    .setExtras(extras)
                    .build()
            )
        if (!mimeType.isNullOrBlank()) {
            builder.setMimeType(mimeType)
        }
        return builder.build()
    }

    @OptIn(UnstableApi::class)
    fun playVideoQueue(
        targetUri: Uri,
        queueVideos: List<VideoModel> = emptyList(),
        startPositionMs: Long = 0L,
        titleOverride: String? = null,
        mimeTypeOverride: String? = null
    ) {
        playbackConnection.ensureConnected()
        val controller = playbackConnection.mediaController.value ?: return
        val normalizedTarget = FormatUtils.normalizeMediaUri(targetUri.toString())

        // Resolve the best queue: provided queue -> matching folder queue -> single external/vault item
        val effectiveQueue: List<VideoModel> = when {
            queueVideos.isNotEmpty() -> queueVideos
            else -> {
                val matched = videos.value.find { it.uri.toString() == normalizedTarget.toString() }
                if (matched != null) {
                    val folderItems = videos.value.filter {
                        (it.bucketId.ifEmpty { it.folderName }) == (matched.bucketId.ifEmpty { matched.folderName })
                    }
                    if (folderItems.isNotEmpty()) folderItems else listOf(matched)
                } else {
                    emptyList()
                }
            }
        }

        if (effectiveQueue.isNotEmpty()) {
            val targetIndex = effectiveQueue.indexOfFirst { it.uri.toString() == normalizedTarget.toString() }
                .coerceAtLeast(0)
            val mediaItems = effectiveQueue.map { video ->
                buildVideoMediaItem(
                    uri = video.uri,
                    title = video.name,
                    mimeType = video.mimeType.ifBlank { null },
                    folderName = video.folderName
                )
            }
            controller.setMediaItems(mediaItems, targetIndex, startPositionMs.coerceAtLeast(0L))
        } else {
            val resolvedTitle = titleOverride
                ?: FormatUtils.resolveDisplayName(getApplication(), normalizedTarget)
                ?: "Video"
            val singleItem = buildVideoMediaItem(
                uri = normalizedTarget,
                title = resolvedTitle,
                mimeType = mimeTypeOverride
            )
            controller.setMediaItem(singleItem, startPositionMs.coerceAtLeast(0L))
        }

        controller.prepare()
        controller.play()
    }

    @OptIn(UnstableApi::class)
    fun attachExternalSubtitle(subtitleUri: Uri): Boolean {
        val controller = playbackConnection.mediaController.value ?: return false
        val currentItem = controller.currentMediaItem ?: return false
        val currentIndex = controller.currentMediaItemIndex
        val currentPosition = controller.currentPosition.coerceAtLeast(0L)
        val wasPlaying = controller.isPlaying

        val displayName = FormatUtils.resolveDisplayName(getApplication(), subtitleUri) ?: "Subtitles"
        val lower = displayName.lowercase()
        val subtitleMime = when {
            lower.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            lower.endsWith(".ass") || lower.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            lower.endsWith(".ttml") || lower.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }

        val subtitleConfig = MediaItem.SubtitleConfiguration.Builder(subtitleUri)
            .setMimeType(subtitleMime)
            .setLanguage("und")
            .setLabel(displayName)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()

        val existingSubs = currentItem.localConfiguration?.subtitleConfigurations ?: emptyList()
        val updatedItem = currentItem.buildUpon()
            .setSubtitleConfigurations(existingSubs + subtitleConfig)
            .build()

        controller.replaceMediaItem(currentIndex, updatedItem)
        controller.seekTo(currentIndex, currentPosition)
        controller.prepare()
        if (wasPlaying) controller.play()
        return true
    }

    fun stopIfPlaying(uri: Uri) {
        playbackConnection.mediaController.value?.let { player ->
            val currentUri = player.currentMediaItem?.localConfiguration?.uri
            if (currentUri == uri) {
                playbackConnection.stopAndClear()
            }
        }
    }

    fun stopIfPlaying(uris: List<Uri>) {
        playbackConnection.mediaController.value?.let { player ->
            val currentUri = player.currentMediaItem?.localConfiguration?.uri
            if (currentUri != null && uris.contains(currentUri)) {
                playbackConnection.stopAndClear()
            }
        }
    }

    fun refreshVideos() {
        viewModelScope.launch {
            mediaRepository.refreshMedia()
            refreshTrigger.emit(Unit)
        }
    }

    fun fetchVideos(context: Context) {
        refreshVideos()
    }

    fun refreshVideos(context: Context) {
        refreshVideos()
    }

    @kotlin.OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun clearVideoCache(context: Context, videoId: Long) {
        val imageLoader = context.imageLoader
        val key = "thumb_$videoId"
        imageLoader.memoryCache?.remove(MemoryCache.Key(key))
        imageLoader.diskCache?.remove(key)
    }

    private fun isVaultUri(uriString: String): Boolean {
        return uriString.contains("/files/locker/") || uriString.contains("/locker/")
    }

    fun savePlaybackProgress() {
        val player = playbackConnection.mediaController.value ?: return
        val mediaItem = player.currentMediaItem ?: return
        if (!playbackConnection.isVideoItem(mediaItem)) return

        val currentUri = mediaItem.localConfiguration?.uri?.toString() ?: return
        if (isVaultUri(currentUri)) return

        val duration = player.duration
        val position = player.currentPosition
        if (duration <= 0L || position < 0L) return

        val video = videos.value.find { it.uri.toString() == currentUri }
        val name = video?.name
            ?: mediaItem.mediaMetadata.title?.toString()
            ?: FormatUtils.resolveDisplayName(getApplication(), Uri.parse(currentUri))
            ?: "Video"

        viewModelScope.launch(Dispatchers.IO) {
            if (themePreferences.isHistoryPaused.first()) return@launch
            playbackRepository.saveRecentPlayback(
                RecentPlayback(
                    uri = currentUri,
                    position = position,
                    duration = duration,
                    mediaType = "video",
                    name = name
                )
            )
        }
    }
}
