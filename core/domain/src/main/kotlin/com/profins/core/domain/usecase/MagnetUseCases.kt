package com.profins.core.domain.usecase

import com.profins.core.domain.model.ApiResult
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.model.InstagramError
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.repository.FavoritesRepository
import com.profins.core.domain.repository.InstagramRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Bir favori hesapta son kontrolden beri paylaşılan gönderiler. */
data class NewContent(
    val account: FavoriteAccount,
    val newItems: List<InstagramMedia>,
    /** Otomatik kaydetme açıksa indirme özeti, kapalıysa null. */
    val autoSaved: DownloadSummary?,
)

data class MagnetRun(
    val updates: List<NewContent>,
    val checked: Int,
    /** Çalışma bir hata yüzünden yarıda kaldıysa nedeni. */
    val stoppedBy: InstagramError? = null,
)

/**
 * Story Magnet: bildirim veya otomatik kaydetme açık favorileri Business Discovery ile kontrol eder.
 * Yalnızca herkese açık profesyonel hesapların gönderileri; başkalarının hikâyeleri resmi API'de yok.
 */
class CheckFavoritesUseCase @Inject constructor(
    private val favorites: FavoritesRepository,
    private val instagram: InstagramRepository,
    private val downloadMedia: DownloadMediaUseCase,
) {
    suspend operator fun invoke(nowEpochMillis: Long, maxAccounts: Int = MAX_ACCOUNTS_PER_RUN): MagnetRun {
        val due = favorites.favorites.first()
            .filter { it.notificationsEnabled || it.autoSaveEnabled }
            // En uzun süredir bakılmayanlar önce: hız sınırı yüzünden yarıda kalınca sıradakiler bir sonraki çalışmada gelir.
            .sortedBy { it.lastCheckedAtEpochMillis ?: Long.MIN_VALUE }
            .take(maxAccounts)
        val updates = mutableListOf<NewContent>()
        var checked = 0
        for (account in due) {
            when (val result = instagram.discover(account.username)) {
                is ApiResult.Success -> {
                    checked++
                    val items = result.value.media.items
                    val fresh = newItems(items, account.lastSeenMediaId)
                    val saved = if (account.autoSaveEnabled && fresh.isNotEmpty()) downloadMedia(fresh) else null
                    favorites.markChecked(account.username, items.firstOrNull()?.id ?: account.lastSeenMediaId, nowEpochMillis)
                    if (fresh.isNotEmpty()) updates += NewContent(account, fresh, saved)
                }
                is ApiResult.Failure -> when (result.error) {
                    // Hesap kişisele dönmüş veya silinmiş olabilir: atla, diğerlerine devam et.
                    InstagramError.NotFoundOrNotProfessional, is InstagramError.Unknown -> {
                        checked++
                        favorites.markChecked(account.username, account.lastSeenMediaId, nowEpochMillis)
                    }
                    else -> return MagnetRun(updates, checked, stoppedBy = result.error)
                }
            }
        }
        return MagnetRun(updates, checked)
    }

    companion object {
        /** Business Discovery her çağrıda kullanıcının saatlik sınırından düşer. */
        const val MAX_ACCOUNTS_PER_RUN = 25

        /**
         * Sayfa en yeniden eskiye sıralı gelir. İlk kontrolde (lastSeen yok) yalnızca başlangıç noktası kaydedilir.
         * Son görülen gönderi sayfada yoksa (silinmiş olabilir) sel gibi bildirim atmamak için yeni sayılmaz.
         */
        fun newItems(items: List<InstagramMedia>, lastSeenId: String?): List<InstagramMedia> {
            if (lastSeenId == null) return emptyList()
            val index = items.indexOfFirst { it.id == lastSeenId }
            return if (index < 0) emptyList() else items.subList(0, index)
        }
    }
}

sealed interface StoryArchiveResult {
    data class Archived(val stories: Int, val summary: DownloadSummary) : StoryArchiveResult

    data class Failed(val error: InstagramError) : StoryArchiveResult
}

/** Kendi hesabının aktif hikâyelerini kaydeder. Aynı hikâye ikinci kez indirilmez (depo tekrarı önler). */
class ArchiveOwnStoriesUseCase @Inject constructor(
    private val instagram: InstagramRepository,
    private val downloadMedia: DownloadMediaUseCase,
) {
    suspend operator fun invoke(): StoryArchiveResult = when (val result = instagram.ownStories()) {
        is ApiResult.Success -> StoryArchiveResult.Archived(result.value.size, downloadMedia(result.value))
        is ApiResult.Failure -> StoryArchiveResult.Failed(result.error)
    }
}
