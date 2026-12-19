package com.profins.core.download

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.profins.core.domain.model.MagnetInterval
import com.profins.core.domain.model.UserPreferences
import com.profins.core.domain.repository.BackgroundSyncScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class WorkManagerBackgroundSyncScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : BackgroundSyncScheduler {
    private val workManager get() = WorkManager.getInstance(context)

    override fun apply(preferences: UserPreferences, signedIn: Boolean) {
        val constraints = constraints(preferences.downloadOnWifiOnly)
        if (signedIn && preferences.magnetInterval != MagnetInterval.OFF) {
            val request = PeriodicWorkRequestBuilder<MagnetWorker>(preferences.magnetInterval.hours.toLong(), TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
            workManager.enqueueUniquePeriodicWork(MagnetWorker.UNIQUE_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        } else {
            workManager.cancelUniqueWork(MagnetWorker.UNIQUE_NAME)
        }
        if (signedIn && preferences.storyArchiveEnabled) {
            val request = PeriodicWorkRequestBuilder<StoryArchiveWorker>(StoryArchiveWorker.INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
            workManager.enqueueUniquePeriodicWork(StoryArchiveWorker.UNIQUE_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        } else {
            workManager.cancelUniqueWork(StoryArchiveWorker.UNIQUE_NAME)
        }
    }

    override fun cancelAll() {
        workManager.cancelUniqueWork(MagnetWorker.UNIQUE_NAME)
        workManager.cancelUniqueWork(StoryArchiveWorker.UNIQUE_NAME)
    }

    private fun constraints(wifiOnly: Boolean) = Constraints.Builder()
        .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .setRequiresBatteryNotLow(true)
        .setRequiresStorageNotLow(true)
        .build()
}
