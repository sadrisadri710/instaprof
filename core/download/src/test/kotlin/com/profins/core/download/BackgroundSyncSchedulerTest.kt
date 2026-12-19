package com.profins.core.download

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.profins.core.domain.model.MagnetInterval
import com.profins.core.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class BackgroundSyncSchedulerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scheduler = WorkManagerBackgroundSyncScheduler(context)

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
    }

    private fun infos(name: String): List<WorkInfo> = WorkManager.getInstance(context).getWorkInfosForUniqueWork(name).get()

    private fun active(name: String) = infos(name).any { !it.state.isFinished }

    @Test
    fun `jobs follow preferences and session`() {
        val prefs = UserPreferences(magnetInterval = MagnetInterval.HOURS_12, storyArchiveEnabled = true, downloadOnWifiOnly = true)
        scheduler.apply(prefs, signedIn = true)
        assertTrue(active(MagnetWorker.UNIQUE_NAME))
        assertTrue(active(StoryArchiveWorker.UNIQUE_NAME))
        val magnet = infos(MagnetWorker.UNIQUE_NAME).single()
        assertEquals(TimeUnit.HOURS.toMillis(12), magnet.periodicityInfo?.repeatIntervalMillis)
        assertEquals(NetworkType.UNMETERED, magnet.constraints.requiredNetworkType)

        scheduler.apply(prefs.copy(magnetInterval = MagnetInterval.OFF), signedIn = true)
        assertTrue(!active(MagnetWorker.UNIQUE_NAME))
        assertTrue(active(StoryArchiveWorker.UNIQUE_NAME))

        scheduler.apply(prefs, signedIn = false)
        assertTrue(!active(MagnetWorker.UNIQUE_NAME))
        assertTrue(!active(StoryArchiveWorker.UNIQUE_NAME))
    }
}
