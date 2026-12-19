package com.profins.core.download

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.profins.core.domain.model.InstagramError
import com.profins.core.domain.usecase.ArchiveOwnStoriesUseCase
import com.profins.core.domain.usecase.CheckFavoritesUseCase
import com.profins.core.domain.usecase.StoryArchiveResult
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Story Magnet: favori hesaplarda yeni gönderi kontrolü. Bildirim yalnızca bildirimi açık hesaplar için,
 * otomatik kaydetme yalnızca kullanıcının açtığı hesaplarda ve yalnızca API'nin dosya verdiği medyada.
 */
@HiltWorker
class MagnetWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val checkFavorites: CheckFavoritesUseCase,
    private val notifier: MagnetNotifier,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val run = checkFavorites(nowEpochMillis = System.currentTimeMillis())
        run.updates.filter { it.account.notificationsEnabled }.forEach(notifier::notify)
        // Ağ hatasında WorkManager geri çekilerek tekrar dener; hız sınırı veya oturum hatasında bir sonraki periyodu bekler.
        return if (run.stoppedBy == InstagramError.Network && runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "story-magnet"
        private const val MAX_RETRIES = 3
    }
}

/** Kendi hesabının aktif hikâyelerini 24 saat dolmadan "Hikâyeler" kategorisine kaydeder. */
@HiltWorker
class StoryArchiveWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val archive: ArchiveOwnStoriesUseCase,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (val result = archive()) {
        is StoryArchiveResult.Archived -> Result.success()
        is StoryArchiveResult.Failed ->
            if (result.error == InstagramError.Network && runAttemptCount < 3) Result.retry() else Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "story-archive"

        /** Hikâyeler 24 saat yaşar; 6 saatte bir kontrol hiçbirini kaçırmaz. */
        const val INTERVAL_HOURS = 6L
    }
}
