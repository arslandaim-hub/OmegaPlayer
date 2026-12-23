/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.util.Locale
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

object FormatUtils {

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSeconds = durationMs / 1000L
        val seconds = totalSeconds % 60L
        val minutes = (totalSeconds / 60L) % 60L
        val hours = totalSeconds / 3600L
        return if (hours > 0L) {
            String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
        }
    }

    fun formatRemainingTime(positionMs: Long, durationMs: Long): String {
        val remaining = (durationMs - positionMs).coerceAtLeast(0L)
        val minutes = remaining / 60_000L
        val hours = minutes / 60L
        val remMins = minutes % 60L
        return when {
            hours > 0L -> "${hours}h ${remMins}m left"
            minutes > 0L -> "${minutes}m left"
            else -> "<1m left"
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0))
            .toInt()
            .coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) {
            "${bytes} B"
        } else {
            String.format(Locale.getDefault(), "%.1f %s", value, units[digitGroups])
        }
    }

    fun formatResolutionBadge(width: Int, height: Int): String? {
        if (width <= 0 || height <= 0) return null
        val shortSide = min(width, height)
        val longSide = max(width, height)
        return when {
            longSide >= 3800 || shortSide >= 2100 -> "4K"
            longSide >= 2500 || shortSide >= 1400 -> "2K"
            longSide >= 1900 || shortSide >= 1050 -> "1080p"
            longSide >= 1260 || shortSide >= 700 -> "720p"
            shortSide >= 470 -> "480p"
            else -> "SD"
        }
    }

    fun formatResolutionFull(width: Int, height: Int): String {
        return if (width > 0 && height > 0) "${width} × ${height}" else "Unknown"
    }

    fun normalizeMediaUri(rawUriOrPath: String): Uri {
        val trimmed = rawUriOrPath.trim()
        if (trimmed.isEmpty()) return Uri.EMPTY
        val parsed = Uri.parse(trimmed)
        return if (parsed.scheme.isNullOrEmpty() && trimmed.startsWith("/")) {
            Uri.fromFile(File(trimmed))
        } else {
            parsed
        }
    }

    fun resolveDisplayName(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") {
            return uri.lastPathSegment
        }
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
