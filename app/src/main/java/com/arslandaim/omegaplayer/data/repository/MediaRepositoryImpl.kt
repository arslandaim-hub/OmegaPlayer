/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.data.repository

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import com.arslandaim.omegaplayer.data.AudioModel
import com.arslandaim.omegaplayer.data.VideoModel
import com.arslandaim.omegaplayer.util.Resource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : MediaRepository {

    private val manualRefreshSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    @OptIn(FlowPreview::class)
    override fun getAudios(): Flow<Resource<List<AudioModel>>> = callbackFlow {
        val observerTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                observerTrigger.tryEmit(Unit)
            }
        }
        context.contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            observer
        )

        // Immediate initial emission (no artificial 300ms delay)
        trySend(Resource.Loading)
        trySend(fetchAudios())

        val observerJob = launch {
            observerTrigger.debounce(300).collect {
                trySend(fetchAudios())
            }
        }
        val manualJob = launch {
            manualRefreshSignal.collect {
                trySend(fetchAudios())
            }
        }

        awaitClose {
            observerJob.cancel()
            manualJob.cancel()
            context.contentResolver.unregisterContentObserver(observer)
        }
    }.flowOn(Dispatchers.IO)

    @OptIn(FlowPreview::class)
    override fun getVideos(): Flow<Resource<List<VideoModel>>> = callbackFlow {
        val observerTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                observerTrigger.tryEmit(Unit)
            }
        }
        context.contentResolver.registerContentObserver(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            true,
            observer
        )

        trySend(Resource.Loading)
        trySend(fetchVideos())

        val observerJob = launch {
            observerTrigger.debounce(300).collect {
                trySend(fetchVideos())
            }
        }
        val manualJob = launch {
            manualRefreshSignal.collect {
                trySend(fetchVideos())
            }
        }

        awaitClose {
            observerJob.cancel()
            manualJob.cancel()
            context.contentResolver.unregisterContentObserver(observer)
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun refreshMedia() {
        manualRefreshSignal.emit(Unit)
    }

    private fun fetchAudios(): Resource<List<AudioModel>> {
        val list = mutableListOf<AudioModel>()
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATA)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.BUCKET_ID)
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            }
        }.toTypedArray()

        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.Audio.Media.SIZE} > 0 AND ${MediaStore.Audio.Media.DURATION} > 0 AND ${MediaStore.Audio.Media.IS_PENDING} = 0"
        } else {
            "${MediaStore.Audio.Media.SIZE} > 0 AND ${MediaStore.Audio.Media.DURATION} > 0"
        }

        try {
            val cursor = context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )

            cursor?.use {
                val idCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val albumIdCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val nameCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val artistCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dataCol = it.getColumnIndex(MediaStore.Audio.Media.DATA)
                val dateAddedCol = it.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val mimeCol = it.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val bucketIdCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    it.getColumnIndex(MediaStore.Audio.Media.BUCKET_ID)
                } else -1
                val bucketNameCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    it.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                } else -1

                while (it.moveToNext()) {
                    val id = it.getLong(idCol)
                    val albumId = it.getLong(albumIdCol)
                    val name = it.getString(nameCol) ?: "Unknown"
                    val rawArtist = it.getString(artistCol)
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist
                    val rawAlbum = it.getString(albumCol)
                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") "Unknown Album" else rawAlbum
                    val duration = it.getLong(durationCol)
                    val size = it.getLong(sizeCol)
                    val path = if (dataCol >= 0) it.getString(dataCol) ?: "" else ""
                    val dateAdded = if (dateAddedCol >= 0) it.getLong(dateAddedCol) else 0L
                    val mimeType = if (mimeCol >= 0) it.getString(mimeCol) ?: "audio/*" else "audio/*"
                    val parentFolder = File(path).parentFile
                    val folderName = (if (bucketNameCol >= 0) it.getString(bucketNameCol) else null)
                        ?.takeIf { s -> s.isNotBlank() }
                        ?: parentFolder?.name
                        ?: "Internal"
                    val bucketId = (if (bucketIdCol >= 0) it.getString(bucketIdCol) else null)
                        ?.takeIf { s -> s.isNotBlank() }
                        ?: parentFolder?.absolutePath
                        ?: folderName

                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

                    list.add(
                        AudioModel(
                            id = id,
                            albumId = albumId,
                            uri = contentUri,
                            name = name,
                            artist = artist,
                            album = album,
                            duration = duration,
                            size = size,
                            path = path,
                            dateAdded = dateAdded,
                            mimeType = mimeType,
                            bucketId = bucketId,
                            folderName = folderName
                        )
                    )
                }
            }
        } catch (e: SecurityException) {
            Log.w("MediaRepository", "Audio permission not granted yet", e)
            return Resource.Success(emptyList())
        } catch (e: Exception) {
            Log.e("MediaRepository", "Error fetching audios", e)
            return Resource.Error("Failed to fetch audios", e)
        }
        return Resource.Success(list)
    }

    private fun fetchVideos(): Resource<List<VideoModel>> {
        val list = mutableListOf<VideoModel>()
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATA)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.BUCKET_ID)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
        }.toTypedArray()

        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.Video.Media.SIZE} > 0 AND ${MediaStore.Video.Media.DURATION} > 0 AND ${MediaStore.Video.Media.IS_PENDING} = 0"
        } else {
            "${MediaStore.Video.Media.SIZE} > 0 AND ${MediaStore.Video.Media.DURATION} > 0"
        }

        try {
            val cursor = context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )

            cursor?.use {
                val idCol = it.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = it.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durationCol = it.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = it.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dataCol = it.getColumnIndex(MediaStore.Video.Media.DATA)
                val dateAddedCol = it.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val widthCol = it.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = it.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val mimeCol = it.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val bucketIdCol = it.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
                val bucketNameCol = it.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)

                while (it.moveToNext()) {
                    val id = it.getLong(idCol)
                    val name = it.getString(nameCol) ?: "Unknown"
                    val duration = it.getLong(durationCol)
                    val size = it.getLong(sizeCol)
                    val path = if (dataCol >= 0) it.getString(dataCol) ?: "" else ""
                    val dateAdded = if (dateAddedCol >= 0) it.getLong(dateAddedCol) else 0L
                    val width = if (widthCol >= 0) it.getInt(widthCol) else 0
                    val height = if (heightCol >= 0) it.getInt(heightCol) else 0
                    val mimeType = if (mimeCol >= 0) it.getString(mimeCol) ?: "video/*" else "video/*"
                    val parentFolder = File(path).parentFile
                    val folderName = (if (bucketNameCol >= 0) it.getString(bucketNameCol) else null)
                        ?.takeIf { s -> s.isNotBlank() }
                        ?: parentFolder?.name
                        ?: "Internal"
                    val bucketId = (if (bucketIdCol >= 0) it.getString(bucketIdCol) else null)
                        ?.takeIf { s -> s.isNotBlank() }
                        ?: parentFolder?.absolutePath
                        ?: folderName

                    val contentUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)

                    list.add(
                        VideoModel(
                            id = id,
                            uri = contentUri,
                            name = name,
                            duration = duration,
                            size = size,
                            path = path,
                            dateAdded = dateAdded,
                            width = width,
                            height = height,
                            mimeType = mimeType,
                            bucketId = bucketId,
                            folderName = folderName
                        )
                    )
                }
            }
        } catch (e: SecurityException) {
            Log.w("MediaRepository", "Video permission not granted yet", e)
            return Resource.Success(emptyList())
        } catch (e: Exception) {
            Log.e("MediaRepository", "Error fetching videos", e)
            return Resource.Error("Failed to fetch videos", e)
        }
        return Resource.Success(list)
    }
}
