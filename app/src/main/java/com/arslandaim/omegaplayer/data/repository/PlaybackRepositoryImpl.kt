/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.data.repository

import com.arslandaim.omegaplayer.data.LockerDao
import com.arslandaim.omegaplayer.data.Playlist
import com.arslandaim.omegaplayer.data.PlaylistItem
import com.arslandaim.omegaplayer.data.RecentPlayback
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackRepositoryImpl @Inject constructor(
    private val lockerDao: LockerDao
) : PlaybackRepository {

    override fun getPlaylists(): Flow<List<Playlist>> = lockerDao.getAllPlaylistsFlow()

    override suspend fun createPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) {
            lockerDao.insertPlaylist(Playlist(name = trimmed))
        }
    }

    override suspend fun deletePlaylist(playlist: Playlist) {
        lockerDao.deletePlaylist(playlist)
    }

    override fun getPlaylistItems(playlistId: Int): Flow<List<PlaylistItem>> =
        lockerDao.getPlaylistItemsFlow(playlistId)

    override fun getPlaylistItemCount(playlistId: Int): Flow<Int> =
        lockerDao.getPlaylistItemCountFlow(playlistId)

    override suspend fun addToPlaylist(playlistId: Int, uri: String, type: String) {
        lockerDao.insertPlaylistItem(PlaylistItem(playlistId = playlistId, mediaUri = uri, mediaType = type))
    }

    override suspend fun removeFromPlaylist(playlistId: Int, uri: String) {
        lockerDao.removePlaylistItem(playlistId, uri)
    }

    override fun getRecentPlayback(): Flow<List<RecentPlayback>> = lockerDao.getRecentPlaybackFlow()

    override fun getAllRecentPlayback(): Flow<List<RecentPlayback>> = lockerDao.getAllRecentPlaybackFlow()

    override suspend fun getRecentPlayback(uri: String): RecentPlayback? =
        lockerDao.getRecentPlayback(uri)

    override suspend fun saveRecentPlayback(recent: RecentPlayback) {
        lockerDao.insertRecentPlayback(recent)
    }

    override suspend fun deleteRecentPlayback(uri: String) {
        lockerDao.deleteRecentPlayback(uri)
    }

    override suspend fun clearAllRecentPlayback() {
        lockerDao.clearAllRecentPlayback()
    }
}
