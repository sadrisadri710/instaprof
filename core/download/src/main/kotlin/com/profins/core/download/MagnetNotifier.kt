package com.profins.core.download

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.profins.core.domain.usecase.NewContent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Favori hesapların yeni gönderileri için bildirim. Dokununca uygulama o profili açar. */
class MagnetNotifier @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    fun notify(update: NewContent) {
        if (!canNotify()) return
        ensureChannel()
        val username = update.account.username
        val count = update.newItems.size
        val title = context.resources.getQuantityString(R.plurals.magnet_new_posts, count, username, count)
        val saved = update.autoSaved?.started ?: 0
        val body = if (saved > 0) {
            context.resources.getQuantityString(R.plurals.magnet_auto_saved, saved, saved)
        } else {
            context.getString(R.string.magnet_tap_to_open)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_more)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(openProfileIntent(username))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(TAG, username.hashCode(), notification)
        } catch (_: SecurityException) {
            // İzin bu arada geri alındıysa bildirim atlanır.
        }
    }

    private fun canNotify(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun openProfileIntent(username: String): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        launch.putExtra(EXTRA_OPEN_PROFILE, username)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context,
            username.hashCode(),
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ensureChannel() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.magnet_channel_name), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = context.getString(R.string.magnet_channel_desc) },
        )
    }

    companion object {
        const val CHANNEL_ID = "new_content"
        const val EXTRA_OPEN_PROFILE = "com.profins.extra.OPEN_PROFILE"
        private const val TAG = "magnet"
    }
}
