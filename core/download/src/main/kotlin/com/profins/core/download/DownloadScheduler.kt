package com.profins.core.download

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

interface DownloadScheduler {
    fun schedule(downloadId: Long, wifiOnly: Boolean)

    fun cancel(downloadId: Long)

    fun cancelAll()
}

class WorkManagerDownloadScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : DownloadScheduler {
    private val workManager get() = WorkManager.getInstance(context)

    override fun schedule(downloadId: Long, wifiOnly: Boolean) {
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.KEY_DOWNLOAD_ID to downloadId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                    .setRequiresStorageNotLow(true)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .addTag(DownloadWorker.TAG)
            .build()
        workManager.enqueueUniqueWork(uniqueName(downloadId), ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancel(downloadId: Long) {
        workManager.cancelUniqueWork(uniqueName(downloadId))
    }

    override fun cancelAll() {
        workManager.cancelAllWorkByTag(DownloadWorker.TAG)
    }

    private fun uniqueName(id: Long) = "download-$id"
}
