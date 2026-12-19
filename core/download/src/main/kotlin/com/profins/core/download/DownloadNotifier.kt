package com.profins.core.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Büyük indirmeler için ön plan bildirimi (Android'in uzun arka plan işlerini durdurmasını önler). */
class DownloadNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    fun foregroundInfo(downloadId: Long, displayName: String, progressPercent: Int?): ForegroundInfo {
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(context.getString(R.string.download_notification_title, displayName))
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setProgress(100, progressPercent ?: 0, progressPercent == null)
            .build()
        val id = NOTIFICATION_BASE + downloadId.toInt()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id, notification)
        }
    }

    private fun ensureChannel() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.download_channel_name), NotificationManager.IMPORTANCE_LOW)
                .apply { description = context.getString(R.string.download_channel_desc) },
        )
    }

    companion object {
        const val CHANNEL_ID = "downloads"
        private const val NOTIFICATION_BASE = 10_000
    }
}
