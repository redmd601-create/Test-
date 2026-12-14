package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.concurrent.ConcurrentHashMap

class DownloadNotificationHelper(private val context: Context) {

    private val appContext = context.applicationContext
    private val lastNotifyTimeMs = ConcurrentHashMap<String, Long>()
    private val lastNotifyPercent = ConcurrentHashMap<String, Int>()
    private var channelCreated = false

    fun hasNotificationPermission(): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                NotificationManagerCompat.from(appContext).areNotificationsEnabled()
            }
        }.getOrDefault(false)
    }

    private fun canPostNotifications(): Boolean {
        return runCatching {
            hasNotificationPermission() &&
                NotificationManagerCompat.from(appContext).areNotificationsEnabled()
        }.getOrDefault(false)
    }

    private fun ensureChannel() {
        if (channelCreated) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Downloads & Episodes",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Shows offline episode download progress and completion status"
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
                channelCreated = true
            }
        } else {
            channelCreated = true
        }
    }

    fun showDownloading(
        episodeId: String,
        animeTitle: String,
        episodeTitle: String,
        percent: Int,
        forceImmediate: Boolean = false
    ) {
        if (!canPostNotifications()) return
        val now = SystemClock.elapsedRealtime()
        val prevTime = lastNotifyTimeMs[episodeId] ?: 0L
        val prevPct = lastNotifyPercent[episodeId] ?: -1
        if (!forceImmediate && (now - prevTime < 950L) && percent == prevPct) {
            return
        }
        if (!forceImmediate && (now - prevTime < 950L)) {
            return
        }
        lastNotifyTimeMs[episodeId] = now
        lastNotifyPercent[episodeId] = percent

        runCatching {
            ensureChannel()
            val title = "Downloading • $animeTitle $episodeTitle"
            val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentText(if (percent > 0) "$percent%" else "Starting download...")
                .setProgress(100, percent.coerceIn(0, 100), percent <= 0)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(createDownloadsPendingIntent(episodeId))
            NotificationManagerCompat.from(appContext)
                .notify(notificationIdFor(episodeId), builder.build())
        }
    }

    fun showCompleted(
        episodeId: String,
        animeTitle: String,
        episodeTitle: String
    ) {
        lastNotifyTimeMs.remove(episodeId)
        lastNotifyPercent.remove(episodeId)
        if (!canPostNotifications()) return

        runCatching {
            ensureChannel()
            val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_download_done_tick)
                .setContentTitle("Download complete ✔ • $animeTitle $episodeTitle")
                .setContentText("Tap to open Downloads")
                .setProgress(0, 0, false)
                .setOngoing(false)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(createDownloadsPendingIntent(episodeId))
            NotificationManagerCompat.from(appContext)
                .notify(notificationIdFor(episodeId), builder.build())
        }
    }

    fun showFailed(
        episodeId: String,
        animeTitle: String,
        episodeTitle: String
    ) {
        lastNotifyTimeMs.remove(episodeId)
        lastNotifyPercent.remove(episodeId)
        if (!canPostNotifications()) return

        runCatching {
            ensureChannel()
            val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_notify_error)
                .setContentTitle("Download failed • tap to retry")
                .setContentText("$animeTitle • $episodeTitle")
                .setProgress(0, 0, false)
                .setOngoing(false)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(createDownloadsPendingIntent(episodeId))
            NotificationManagerCompat.from(appContext)
                .notify(notificationIdFor(episodeId), builder.build())
        }
    }

    fun cancelNotification(episodeId: String) {
        lastNotifyTimeMs.remove(episodeId)
        lastNotifyPercent.remove(episodeId)
        runCatching {
            NotificationManagerCompat.from(appContext).cancel(notificationIdFor(episodeId))
        }
    }

    private fun createDownloadsPendingIntent(episodeId: String): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_DOWNLOADS, true)
        }
        val immutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        return PendingIntent.getActivity(
            appContext,
            notificationIdFor(episodeId),
            intent,
            immutableFlag
        )
    }

    companion object {
        const val CHANNEL_ID = "anime_galaxy_downloads"
        const val EXTRA_OPEN_DOWNLOADS = "extra_open_downloads"
        const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L

        fun notificationIdFor(episodeId: String): Int =
            1000 + (episodeId.hashCode() and 0x0FFFFFFF)

        fun shouldShowPermissionPrompt(
            sdkInt: Int,
            hasPermission: Boolean,
            decision: String,
            dismissedAtMs: Long,
            nowMs: Long = System.currentTimeMillis()
        ): Boolean {
            if (sdkInt < Build.VERSION_CODES.TIRAMISU) return false
            if (hasPermission) return false
            return when (decision) {
                "allowed" -> false
                "later" -> dismissedAtMs > 0L && (nowMs - dismissedAtMs) >= SEVEN_DAYS_MS
                else -> true
            }
        }
    }
}
