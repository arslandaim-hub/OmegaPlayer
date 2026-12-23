/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.data

import android.net.Uri
import androidx.compose.runtime.Immutable

@Immutable
data class VideoModel(
    val id: Long,
    val uri: Uri,
    val name: String,
    val duration: Long,
    val size: Long,
    val path: String,
    val dateAdded: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String = "video/*",
    val bucketId: String = "",
    val folderName: String = "Internal"
)

@Immutable
data class MediaFolder(
    val id: String,
    val name: String,
    val itemCount: Int,
    val totalSizeBytes: Long,
    val totalDurationMs: Long = 0L,
    val latestDateAdded: Long = 0L,
    val previewUri: Uri? = null,
    val previewId: Long = 0L
)
