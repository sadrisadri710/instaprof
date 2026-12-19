package com.profins.core.download

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.model.MediaKind
import com.profins.core.domain.model.MediaProductType
import com.profins.core.domain.usecase.DownloadSummary
import com.profins.core.domain.usecase.NewContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MagnetNotifierTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager = app.getSystemService(NotificationManager::class.java)

    private val update = NewContent(
        FavoriteAccount("nasa", null, null, true, true, 0),
        listOf(InstagramMedia("m1", MediaKind.IMAGE, MediaProductType.FEED, "https://cdn/m1", null, null, null, null, "nasa")),
        DownloadSummary(started = 1),
    )

    @Test
    fun `denied notification permission posts nothing`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        MagnetNotifier(app).notify(update)
        assertTrue(shadowOf(manager).allNotifications.isEmpty())
    }

    @Test
    fun `granted permission posts on the new content channel and opens the profile`() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(app.packageManager).addActivityIfNotPresent(android.content.ComponentName(app, "com.profins.Launcher"))
        shadowOf(app.packageManager).addIntentFilterForActivity(
            android.content.ComponentName(app, "com.profins.Launcher"),
            android.content.IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) },
        )
        MagnetNotifier(app).notify(update)
        val posted = shadowOf(manager).allNotifications.single()
        assertEquals(MagnetNotifier.CHANNEL_ID, posted.channelId)
        val intent = shadowOf(posted.contentIntent).savedIntent
        assertEquals("nasa", intent.getStringExtra(MagnetNotifier.EXTRA_OPEN_PROFILE))
    }
}
