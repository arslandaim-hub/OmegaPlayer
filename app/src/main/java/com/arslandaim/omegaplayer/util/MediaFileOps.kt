/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.util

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
import com.arslandaim.omegaplayer.data.VideoModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class StagedFolderMove(
    val sourceUri: Uri,
    val destUri: Uri?,
    val destFilePath: String?
)

sealed class MoveToFolderResult {
    data class Success(val movedCount: Int) : MoveToFolderResult()
    data class RequiresDeleteConsent(
        val intentSender: IntentSender,
        val pendingMoves: List<StagedFolderMove>,
        val alreadyMovedCount: Int
    ) : MoveToFolderResult()
    data class NothingToMove(val reason: String) : MoveToFolderResult()
    data object Error : MoveToFolderResult()
}

private data class MoveSourceItem(
    val uri: Uri,
    val name: String,
    val path: String,
    val mimeType: String,
    val isAudio: Boolean
)

object MediaFileOps {
    private const val TAG = "MediaFileOps"

    fun sanitizeFolderName(raw: String): String {
        return raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim('.', ' ')
    }

    fun resolveTargetRelativePath(
        context: Context,
        sampleUriInFolder: Uri?,
        folderName: String,
        isAudio: Boolean
    ): String {
        val safeName = sanitizeFolderName(folderName).ifBlank { "OmegaPlayer" }
        val baseDir = if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sampleUriInFolder != null) {
            try {
                context.contentResolver.query(
                    sampleUriInFolder,
                    arrayOf(MediaStore.MediaColumns.RELATIVE_PATH),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val rel = cursor.getString(0)
                        if (!rel.isNullOrBlank()) {
                            return if (rel.endsWith("/")) rel else "$rel/"
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not query RELATIVE_PATH for $sampleUriInFolder", e)
            }
        }
        return "$baseDir/$safeName/"
    }

    suspend fun moveVideosToFolder(
        context: Context,
        videos: List<VideoModel>,
        targetRelativePath: String
    ): MoveToFolderResult = moveItemsInternal(
        context = context,
        items = videos.map { v ->
            MoveSourceItem(
                uri = v.uri,
                name = v.name,
                path = v.path,
                mimeType = resolveMime(v.name, v.mimeType, isAudio = false),
                isAudio = false
            )
        },
        targetRelativePath = targetRelativePath
    )

    suspend fun moveAudiosToFolder(
        context: Context,
        audios: List<AudioModel>,
        targetRelativePath: String
    ): MoveToFolderResult = moveItemsInternal(
        context = context,
        items = audios.map { a ->
            MoveSourceItem(
                uri = a.uri,
                name = a.name,
                path = a.path,
                mimeType = resolveMime(a.name, a.mimeType, isAudio = true),
                isAudio = true
            )
        },
        targetRelativePath = targetRelativePath
    )

    suspend fun rollbackStagedMoves(context: Context, moves: List<StagedFolderMove>) {
        withContext(Dispatchers.IO) {
            moves.forEach { move ->
                try {
                    if (move.destUri != null) {
                        context.contentResolver.delete(move.destUri, null, null)
                    } else if (!move.destFilePath.isNullOrBlank()) {
                        val file = File(move.destFilePath)
                        if (file.exists()) file.delete()
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed rolling back staged destination copy", e)
                }
            }
        }
    }

    suspend fun finalizeDeleteConsent(context: Context, moves: List<StagedFolderMove>) {
        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
            withContext(Dispatchers.IO) {
                moves.forEach { move ->
                    try {
                        context.contentResolver.delete(move.sourceUri, null, null)
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed deleting source after API 29 consent", e)
                    }
                }
            }
        }
    }

    private suspend fun moveItemsInternal(
        context: Context,
        items: List<MoveSourceItem>,
        targetRelativePath: String
    ): MoveToFolderResult = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext MoveToFolderResult.Error
        val normalizedRelPath = if (targetRelativePath.endsWith("/")) targetRelativePath else "$targetRelativePath/"
        val resolver = context.contentResolver

        var alreadyMovedCount = 0
        val pendingDeleteMoves = mutableListOf<StagedFolderMove>()
        var api29IntentSender: IntentSender? = null
        var skippedSameFolder = 0

        for (item in items) {
            // Skip files already in the destination folder
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val currentRel = queryRelativePath(context, item.uri)
                if (currentRel != null && currentRel.equals(normalizedRelPath, ignoreCase = true)) {
                    skippedSameFolder++
                    continue
                }
            } else {
                val currentParent = File(item.path).parentFile?.absolutePath
                @Suppress("DEPRECATION")
                val targetDir = File(Environment.getExternalStorageDirectory(), normalizedRelPath.trimEnd('/'))
                if (currentParent != null && currentParent.equals(targetDir.absolutePath, ignoreCase = true)) {
                    skippedSameFolder++
                    continue
                }
            }

            val staged = copyItemToDestination(context, item, normalizedRelPath) ?: continue

            try {
                val deleted = resolver.delete(item.uri, null, null)
                if (deleted > 0) {
                    alreadyMovedCount++
                } else {
                    pendingDeleteMoves.add(staged)
                }
            } catch (e: Exception) {
                if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
                    if (api29IntentSender == null) {
                        api29IntentSender = e.userAction.actionIntent.intentSender
                        pendingDeleteMoves.add(staged)
                    } else {
                        rollbackStagedMoves(context, listOf(staged))
                    }
                } else {
                    pendingDeleteMoves.add(staged)
                }
            }
        }

        if (pendingDeleteMoves.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val intentSender = MediaStore.createDeleteRequest(
                    resolver,
                    pendingDeleteMoves.map { it.sourceUri }
                ).intentSender
                return@withContext MoveToFolderResult.RequiresDeleteConsent(
                    intentSender = intentSender,
                    pendingMoves = pendingDeleteMoves,
                    alreadyMovedCount = alreadyMovedCount
                )
            } else if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && api29IntentSender != null) {
                return@withContext MoveToFolderResult.RequiresDeleteConsent(
                    intentSender = api29IntentSender,
                    pendingMoves = pendingDeleteMoves,
                    alreadyMovedCount = alreadyMovedCount
                )
            } else {
                rollbackStagedMoves(context, pendingDeleteMoves)
            }
        }

        when {
            alreadyMovedCount > 0 -> MoveToFolderResult.Success(alreadyMovedCount)
            skippedSameFolder == items.size -> MoveToFolderResult.NothingToMove("Already in selected folder")
            else -> MoveToFolderResult.Error
        }
    }

    private fun copyItemToDestination(
        context: Context,
        item: MoveSourceItem,
        normalizedRelPath: String
    ): StagedFolderMove? {
        val resolver = context.contentResolver
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val collection = if (item.isAudio) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, item.name)
                    put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, normalizedRelPath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val destUri = resolver.insert(collection, values) ?: return null
                try {
                    resolver.openInputStream(item.uri)?.use { input ->
                        resolver.openOutputStream(destUri)?.use { output ->
                            input.copyTo(output)
                        } ?: throw IllegalStateException("Unable to open destination output stream")
                    } ?: throw IllegalStateException("Unable to open source input stream")

                    val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    resolver.update(destUri, done, null, null)
                    StagedFolderMove(sourceUri = item.uri, destUri = destUri, destFilePath = null)
                } catch (e: Exception) {
                    resolver.delete(destUri, null, null)
                    throw e
                }
            } else {
                @Suppress("DEPRECATION")
                val targetDir = File(Environment.getExternalStorageDirectory(), normalizedRelPath.trimEnd('/'))
                if (!targetDir.exists()) targetDir.mkdirs()
                var destFile = File(targetDir, item.name)
                if (destFile.exists()) {
                    val base = item.name.substringBeforeLast('.')
                    val ext = item.name.substringAfterLast('.', "")
                    val suffix = if (ext.isNotEmpty()) ".$ext" else ""
                    destFile = File(targetDir, "${base}_${System.currentTimeMillis()}$suffix")
                }
                resolver.openInputStream(item.uri)?.use { input ->
                    FileOutputStream(destFile).use { output -> input.copyTo(output) }
                } ?: return null
                MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf(item.mimeType), null)
                StagedFolderMove(sourceUri = item.uri, destUri = null, destFilePath = destFile.absolutePath)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to copy ${item.name} to $normalizedRelPath", e)
            null
        }
    }

    private fun queryRelativePath(context: Context, uri: Uri): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.RELATIVE_PATH),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveMime(name: String, existingMime: String, isAudio: Boolean): String {
        if (existingMime.contains("/") && !existingMime.endsWith("/*")) return existingMime
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext.isNotBlank()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
        }
        return if (isAudio) "audio/mpeg" else "video/mp4"
    }
}
