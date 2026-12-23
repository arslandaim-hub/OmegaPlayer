/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.ui.feature.locker

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.webkit.MimeTypeMap
import com.arslandaim.omegaplayer.data.AudioModel
import com.arslandaim.omegaplayer.data.LockedVideo
import com.arslandaim.omegaplayer.data.LockerDao
import com.arslandaim.omegaplayer.data.VideoModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

data class StagedVaultEntry(
    val sourceUri: Uri,
    val originalPath: String,
    val lockerPath: String,
    val name: String,
    val duration: Long,
    val originFolderName: String?,
    val isAudio: Boolean,
    val mimeType: String
)

sealed class MoveToLockerResult {
    data class Success(val entries: List<StagedVaultEntry>) : MoveToLockerResult()
    data class RequiresUserConsent(
        val intentSender: IntentSender,
        val pendingEntries: List<StagedVaultEntry>,
        val alreadyMovedEntries: List<StagedVaultEntry> = emptyList()
    ) : MoveToLockerResult()
    data object Error : MoveToLockerResult()
}

private fun createUniqueVaultFile(lockerDir: File, originalName: String): File {
    val ext = originalName.substringAfterLast('.', "").lowercase()
    val safeExt = if (ext.isNotBlank() && ext.length <= 6 && ext.all { it.isLetterOrDigit() }) ".$ext" else ""
    return File(lockerDir, "${UUID.randomUUID()}$safeExt")
}

fun cleanupStagedVaultFiles(entries: List<StagedVaultEntry>) {
    entries.forEach { entry ->
        try {
            val file = File(entry.lockerPath)
            if (file.exists()) file.delete()
        } catch (e: Exception) {
            Log.w("OmegaPlayer", "Failed to clean up staged vault file: ${entry.lockerPath}", e)
        }
    }
}

suspend fun prepareMoveToLocker(
    context: Context,
    video: VideoModel
): MoveToLockerResult = prepareSingleMoveInternal(
    context = context,
    uri = video.uri,
    originalPath = video.path,
    name = video.name,
    duration = video.duration,
    originFolderName = video.folderName,
    isAudio = false,
    mimeType = video.mimeType
)

suspend fun prepareAudioMoveToLocker(
    context: Context,
    audio: AudioModel
): MoveToLockerResult = prepareSingleMoveInternal(
    context = context,
    uri = audio.uri,
    originalPath = audio.path,
    name = audio.name,
    duration = audio.duration,
    originFolderName = audio.folderName,
    isAudio = true,
    mimeType = audio.mimeType
)

private suspend fun prepareSingleMoveInternal(
    context: Context,
    uri: Uri,
    originalPath: String,
    name: String,
    duration: Long,
    originFolderName: String?,
    isAudio: Boolean,
    mimeType: String
): MoveToLockerResult = withContext(Dispatchers.IO) {
    val lockerDir = File(context.filesDir, "locker")
    if (!lockerDir.exists() && !lockerDir.mkdirs()) {
        Log.e("OmegaPlayer", "Failed to create locker directory")
        return@withContext MoveToLockerResult.Error
    }

    val destFile = createUniqueVaultFile(lockerDir, name)

    try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        } ?: return@withContext MoveToLockerResult.Error

        if (!destFile.exists() || destFile.length() == 0L) {
            if (destFile.exists()) destFile.delete()
            return@withContext MoveToLockerResult.Error
        }

        val entry = StagedVaultEntry(
            sourceUri = uri,
            originalPath = originalPath,
            lockerPath = destFile.absolutePath,
            name = name,
            duration = duration,
            originFolderName = originFolderName,
            isAudio = isAudio,
            mimeType = mimeType
        )

        try {
            val deleted = context.contentResolver.delete(uri, null, null)
            if (deleted > 0) {
                return@withContext MoveToLockerResult.Success(listOf(entry))
            }
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val intentSender = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    listOf(uri)
                ).intentSender
                return@withContext MoveToLockerResult.RequiresUserConsent(
                    intentSender = intentSender,
                    pendingEntries = listOf(entry)
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                return@withContext MoveToLockerResult.RequiresUserConsent(
                    intentSender = e.userAction.actionIntent.intentSender,
                    pendingEntries = listOf(entry)
                )
            }
            Log.e("OmegaPlayer", "Failed to delete source media", e)
            destFile.delete()
            return@withContext MoveToLockerResult.Error
        }

        // Delete returned 0 without throwing on Android 11+ -> request user consent
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intentSender = MediaStore.createDeleteRequest(
                context.contentResolver,
                listOf(uri)
            ).intentSender
            return@withContext MoveToLockerResult.RequiresUserConsent(
                intentSender = intentSender,
                pendingEntries = listOf(entry)
            )
        }

        destFile.delete()
        MoveToLockerResult.Error
    } catch (e: Exception) {
        Log.e("OmegaPlayer", "Error preparing move to locker", e)
        if (destFile.exists()) destFile.delete()
        MoveToLockerResult.Error
    }
}

suspend fun bulkPrepareMoveToLocker(
    context: Context,
    videos: List<VideoModel>
): MoveToLockerResult = bulkPrepareInternal(
    context = context,
    items = videos.map { v ->
        BulkSource(
            uri = v.uri,
            originalPath = v.path,
            name = v.name,
            duration = v.duration,
            originFolderName = v.folderName,
            isAudio = false,
            mimeType = v.mimeType
        )
    }
)

suspend fun bulkPrepareAudioMoveToLocker(
    context: Context,
    audios: List<AudioModel>
): MoveToLockerResult = bulkPrepareInternal(
    context = context,
    items = audios.map { a ->
        BulkSource(
            uri = a.uri,
            originalPath = a.path,
            name = a.name,
            duration = a.duration,
            originFolderName = a.folderName,
            isAudio = true,
            mimeType = a.mimeType
        )
    }
)

private data class BulkSource(
    val uri: Uri,
    val originalPath: String,
    val name: String,
    val duration: Long,
    val originFolderName: String?,
    val isAudio: Boolean,
    val mimeType: String
)

private suspend fun bulkPrepareInternal(
    context: Context,
    items: List<BulkSource>
): MoveToLockerResult = withContext(Dispatchers.IO) {
    if (items.isEmpty()) return@withContext MoveToLockerResult.Error
    val lockerDir = File(context.filesDir, "locker")
    if (!lockerDir.exists() && !lockerDir.mkdirs()) return@withContext MoveToLockerResult.Error

    val moved = mutableListOf<StagedVaultEntry>()
    val needsConsent = mutableListOf<StagedVaultEntry>()
    var api29IntentSender: IntentSender? = null

    for (item in items) {
        val destFile = createUniqueVaultFile(lockerDir, item.name)
        try {
            context.contentResolver.openInputStream(item.uri)?.use { input ->
                FileOutputStream(destFile).use { output -> input.copyTo(output) }
            } ?: continue

            if (!destFile.exists() || destFile.length() == 0L) {
                destFile.delete()
                continue
            }

            val entry = StagedVaultEntry(
                sourceUri = item.uri,
                originalPath = item.originalPath,
                lockerPath = destFile.absolutePath,
                name = item.name,
                duration = item.duration,
                originFolderName = item.originFolderName,
                isAudio = item.isAudio,
                mimeType = item.mimeType
            )

            try {
                val deleted = context.contentResolver.delete(item.uri, null, null)
                if (deleted > 0) {
                    moved.add(entry)
                } else {
                    needsConsent.add(entry)
                }
            } catch (e: Exception) {
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                    if (api29IntentSender == null) {
                        api29IntentSender = e.userAction.actionIntent.intentSender
                        needsConsent.add(entry)
                    } else {
                        // API 29 only consents one item per RecoverableSecurityException
                        destFile.delete()
                    }
                } else {
                    needsConsent.add(entry)
                }
            }
        } catch (e: Exception) {
            Log.e("OmegaPlayer", "Failed to copy ${item.name}", e)
            if (destFile.exists()) destFile.delete()
        }
    }

    if (needsConsent.isNotEmpty()) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intentSender = MediaStore.createDeleteRequest(
                context.contentResolver,
                needsConsent.map { it.sourceUri }
            ).intentSender
            return@withContext MoveToLockerResult.RequiresUserConsent(
                intentSender = intentSender,
                pendingEntries = needsConsent,
                alreadyMovedEntries = moved
            )
        } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && api29IntentSender != null) {
            return@withContext MoveToLockerResult.RequiresUserConsent(
                intentSender = api29IntentSender,
                pendingEntries = needsConsent,
                alreadyMovedEntries = moved
            )
        } else {
            // Cannot delete without consent -> clean up un-deleted staged copies
            cleanupStagedVaultFiles(needsConsent)
        }
    }

    if (moved.isNotEmpty()) MoveToLockerResult.Success(moved) else MoveToLockerResult.Error
}

suspend fun unlockVideo(
    context: Context,
    video: LockedVideo,
    dao: LockerDao
): Boolean = withContext(Dispatchers.IO) {
    val lockerFile = File(video.lockerPath)
    if (!lockerFile.exists()) {
        Log.e("OmegaPlayer", "Locker file missing, pruning orphan DB row: ${video.lockerPath}")
        dao.deleteLockedVideo(video)
        return@withContext false
    }

    try {
        val resolver = context.contentResolver
        val mediaCollection = if (video.isAudio) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
        }

        val folderName = video.originFolderName?.takeIf { it.isNotBlank() } ?: "OmegaPlayer"
        val baseDir = if (video.isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
        val resolvedMime = resolveMimeType(video)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val mediaDetails = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, video.name)
                put(MediaStore.MediaColumns.MIME_TYPE, resolvedMime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$baseDir/$folderName")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val contentUri = resolver.insert(mediaCollection, mediaDetails) ?: return@withContext false
            try {
                resolver.openOutputStream(contentUri)?.use { outputStream ->
                    FileInputStream(lockerFile).use { inputStream ->
                        inputStream.copyTo(outputStream)
                    }
                } ?: run {
                    resolver.delete(contentUri, null, null)
                    return@withContext false
                }

                val finalizeValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(contentUri, finalizeValues, null, null)
            } catch (e: Exception) {
                resolver.delete(contentUri, null, null)
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val targetDir = File(Environment.getExternalStoragePublicDirectory(baseDir), folderName)
            if (!targetDir.exists()) targetDir.mkdirs()

            var targetFile = File(targetDir, video.name)
            if (targetFile.exists()) {
                val base = video.name.substringBeforeLast(".")
                val ext = video.name.substringAfterLast(".", "")
                val suffix = if (ext.isNotEmpty()) ".$ext" else ""
                targetFile = File(targetDir, "${base}_${System.currentTimeMillis()}$suffix")
            }

            FileInputStream(lockerFile).use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            }

            MediaScannerConnection.scanFile(
                context,
                arrayOf(targetFile.absolutePath),
                arrayOf(resolvedMime),
                null
            )
        }

        if (!lockerFile.delete()) {
            Log.w("OmegaPlayer", "Unlocked copy succeeded, but failed to delete vault file: ${lockerFile.absolutePath}")
        }
        dao.deleteLockedVideo(video)
        true
    } catch (e: Exception) {
        Log.e("OmegaPlayer", "Error unlocking media", e)
        false
    }
}

private fun resolveMimeType(video: LockedVideo): String {
    video.mimeType?.takeIf { it.contains("/") && !it.endsWith("/*") }?.let { return it }
    val ext = video.name.substringAfterLast('.', "").lowercase()
    if (ext.isNotBlank()) {
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
    }
    return if (video.isAudio) "audio/mpeg" else "video/mp4"
}
