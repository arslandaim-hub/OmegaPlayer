/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.arslandaim.omegaplayer.MainActivity
import com.arslandaim.omegaplayer.R
import com.arslandaim.omegaplayer.data.ThemePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

data class GitHubRelease(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String
)

object UpdateChecker {
    private const val TAG = "UpdateChecker"
    const val GITHUB_RELEASES_API = "https://api.github.com/repos/arslandaim-hub/OmegaPlayer/releases/latest"
    const val GITHUB_RELEASES_PAGE = "https://github.com/arslandaim-hub/OmegaPlayer/releases/latest"
    const val EXTRA_OPEN_UPDATE_DIALOG = "com.arslandaim.omegaplayer.EXTRA_OPEN_UPDATE_DIALOG"

    fun getInstalledVersionName(context: Context): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "2.0.0"
        } catch (_: Exception) {
            "2.0.0"
        }
    }

    fun parseVersionSegments(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .trim()
        if (cleaned.isEmpty()) return emptyList()
        val parts = cleaned.split('.')
        val numbers = parts.map { it.toIntOrNull() }
        if (numbers.any { it == null || it < 0 }) return emptyList()
        return numbers.filterNotNull()
    }

    fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
        val latest = parseVersionSegments(latestTag)
        val current = parseVersionSegments(currentVersion)
        if (latest.isEmpty() || current.isEmpty()) return false

        val maxLen = maxOf(latest.size, current.size)
        for (i in 0 until maxLen) {
            val l = latest.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (l != c) return l > c
        }
        return false
    }

    suspend fun checkForUpdate(context: Context): GitHubRelease? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(GITHUB_RELEASES_API)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "OmegaPlayer-Android")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext null
            }

            val bodyText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(bodyText)
            if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
                return@withContext null
            }

            val tagName = json.optString("tag_name", "").trim()
            if (tagName.isBlank()) return@withContext null

            val currentVersion = getInstalledVersionName(context)
            if (!isNewerVersion(tagName, currentVersion)) return@withContext null

            val title = json.optString("name", "").trim().ifBlank { tagName }
            val releaseNotes = json.optString("body", "").trim()
            val htmlUrl = json.optString("html_url", "").trim().ifBlank { GITHUB_RELEASES_PAGE }

            GitHubRelease(
                tagName = tagName,
                title = title,
                releaseNotes = releaseNotes,
                htmlUrl = htmlUrl
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to check GitHub releases", e)
            null
        } finally {
            connection?.disconnect()
        }
    }

    fun openReleaseInBrowser(context: Context, releaseUrl: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(releaseUrl.ifBlank { GITHUB_RELEASES_PAGE })).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No browser installed", Toast.LENGTH_SHORT).show()
        }
    }
}

object UpdateNotificationHelper {
    private const val CHANNEL_ID = "omega_app_updates"
    private const val NOTIFICATION_ID = 7001

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.update_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.update_channel_desc)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun showUpdateNotification(context: Context, release: GitHubRelease) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(UpdateChecker.EXTRA_OPEN_UPDATE_DIALOG, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_update_notification)
            .setContentTitle(context.getString(R.string.update_notification_title, release.tagName))
            .setContentText(context.getString(R.string.update_notification_body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w("UpdateNotification", "Missing notification permission", e)
        }
    }

    fun cancelNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }
}

object UpdateWorkScheduler {
    private const val UNIQUE_WORK_NAME = "omega_github_update_check"

    fun syncSchedule(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (enabled) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(12, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            workManager.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } else {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            UpdateNotificationHelper.cancelNotification(context)
        }
    }
}

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = ThemePreferences(applicationContext)
        if (!prefs.autoUpdateEnabled.first()) {
            return Result.success()
        }

        val release = UpdateChecker.checkForUpdate(applicationContext) ?: return Result.success()
        val lastNotified = prefs.lastNotifiedUpdateTag.first()
        if (lastNotified != release.tagName) {
            UpdateNotificationHelper.showUpdateNotification(applicationContext, release)
            prefs.saveLastNotifiedUpdateTag(release.tagName)
        }
        return Result.success()
    }
}
