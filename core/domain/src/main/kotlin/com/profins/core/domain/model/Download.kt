package com.profins.core.domain.model

enum class MediaType { IMAGE, VIDEO }

/** Galerideki kategoriler (raporla aynı). */
enum class MediaCategory { STORIES, REELS, PHOTOS, VIDEOS, HIGHLIGHTS }

enum class DownloadStatus {
    QUEUED, RUNNING, COMPLETED, FAILED, CANCELLED;

    val isActive: Boolean get() = this == QUEUED || this == RUNNING
}

/**
 * İndirme isteği. [mediaId] + [variant] çifti tekrar indirmeyi önleyen anahtardır
 * (ör. carousel'in 2. öğesi için variant = "item-2").
 */
data class DownloadRequest(
    val mediaId: String,
    val sourceUrl: String,
    val type: MediaType,
    val category: MediaCategory,
    val variant: String = "original",
    val ownerUsername: String? = null,
)

data class DownloadItem(
    val id: Long,
    val mediaId: String,
    val variant: String,
    val type: MediaType,
    val category: MediaCategory,
    val status: DownloadStatus,
    val displayName: String,
    val ownerUsername: String?,
    val bytesDownloaded: Long,
    val totalBytes: Long?,
    /** Galerideki dosyanın content:// adresi; yalnızca tamamlananlarda dolu. */
    val localUri: String?,
    val error: DownloadError?,
    val createdAtEpochMillis: Long,
    val completedAtEpochMillis: Long?,
) {
    /** 0..1 arası; toplam boyut bilinmiyorsa null. */
    val progress: Float?
        get() = totalBytes?.takeIf { it > 0 }?.let { (bytesDownloaded.toFloat() / it).coerceIn(0f, 1f) }
}

enum class DownloadError {
    /** İnternet yok veya bağlantı koptu (otomatik yeniden denenir). */
    NETWORK,

    /** Bağlantının süresi dolmuş ya da içerik kaldırılmış (Instagram medya adresleri geçicidir). */
    SOURCE_UNAVAILABLE,

    /** Cihazda yer yok veya galeriye yazılamadı. */
    STORAGE,

    /** Android 8-9'da galeriye yazma izni verilmedi. */
    PERMISSION,

    UNKNOWN,
}

sealed interface EnqueueResult {
    data class Enqueued(val id: Long) : EnqueueResult

    data class AlreadyDownloaded(val item: DownloadItem) : EnqueueResult

    data class AlreadyInProgress(val item: DownloadItem) : EnqueueResult
}

data class ImportResult(val imported: Int, val skipped: Int)

object MediaCategories {
    /** Paylaşım menüsünden gelen dosyalar türüne göre Photos veya Videos'a girer. */
    fun forImport(type: MediaType): MediaCategory =
        if (type == MediaType.VIDEO) MediaCategory.VIDEOS else MediaCategory.PHOTOS
}
