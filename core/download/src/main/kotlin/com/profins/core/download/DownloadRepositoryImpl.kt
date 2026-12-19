package com.profins.core.download

import android.database.sqlite.SQLiteConstraintException
import com.profins.core.database.DownloadDao
import com.profins.core.database.DownloadEntity
import com.profins.core.domain.model.DownloadError
import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.DownloadRequest
import com.profins.core.domain.model.DownloadStatus
import com.profins.core.domain.model.EnqueueResult
import com.profins.core.domain.model.ImportResult
import com.profins.core.domain.model.MediaCategories
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaType
import com.profins.core.domain.repository.DownloadRepository
import com.profins.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadRepositoryImpl @Inject constructor(
    private val dao: DownloadDao,
    private val scheduler: DownloadScheduler,
    private val saver: MediaSaver,
    private val reader: SharedContentReader,
    private val preferences: UserPreferencesRepository,
) : DownloadRepository {

    override val downloads: Flow<List<DownloadItem>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observe(id: Long): Flow<DownloadItem?> = dao.observe(id).map { it?.toDomain() }

    override suspend fun enqueue(request: DownloadRequest): EnqueueResult {
        val existing = dao.find(request.mediaId, request.variant)
        if (existing != null) {
            val status = DownloadStatus.valueOf(existing.status)
            when {
                status.isActive -> return EnqueueResult.AlreadyInProgress(existing.toDomain())
                status == DownloadStatus.COMPLETED && existing.localUri != null && saver.exists(existing.localUri!!) ->
                    return EnqueueResult.AlreadyDownloaded(existing.toDomain())
            }
            // Başarısız, iptal edilmiş veya dosyası galeriden silinmiş: yeni (güncel) adresle yeniden kuyruğa al.
            dao.update(
                existing.copy(
                    sourceUrl = request.sourceUrl,
                    status = DownloadStatus.QUEUED.name,
                    error = null,
                    bytesDownloaded = 0,
                    totalBytes = null,
                    localUri = null,
                    completedAtEpochMillis = null,
                ),
            )
            schedule(existing.id)
            return EnqueueResult.Enqueued(existing.id)
        }

        val id = try {
            dao.insert(request.toEntity(System.currentTimeMillis()))
        } catch (_: SQLiteConstraintException) {
            // Aynı anda gelen ikinci istek: ilki kazandı.
            return EnqueueResult.AlreadyInProgress(dao.find(request.mediaId, request.variant)!!.toDomain())
        }
        schedule(id)
        return EnqueueResult.Enqueued(id)
    }

    override suspend fun cancel(id: Long) {
        scheduler.cancel(id)
        val entity = dao.get(id) ?: return
        if (DownloadStatus.valueOf(entity.status).isActive) {
            dao.updateStatus(id, DownloadStatus.CANCELLED.name, null)
        }
    }

    override suspend fun retry(id: Long) {
        val entity = dao.get(id) ?: return
        val status = DownloadStatus.valueOf(entity.status)
        if (status != DownloadStatus.FAILED && status != DownloadStatus.CANCELLED) return
        dao.update(entity.copy(status = DownloadStatus.QUEUED.name, error = null, bytesDownloaded = 0, totalBytes = null))
        schedule(id)
    }

    override suspend fun delete(id: Long, deleteFile: Boolean) {
        val entity = dao.get(id) ?: return
        if (DownloadStatus.valueOf(entity.status).isActive) scheduler.cancel(id)
        if (deleteFile) entity.localUri?.let { saver.delete(it) }
        dao.delete(id)
    }

    override suspend fun importShared(uris: List<String>): ImportResult = withContext(Dispatchers.IO) {
        var imported = 0
        var skipped = 0
        for (uri in uris.distinct()) {
            val content = reader.describe(uri)
            val type = when {
                content?.mimeType?.startsWith("image/") == true -> MediaType.IMAGE
                content?.mimeType?.startsWith("video/") == true -> MediaType.VIDEO
                else -> null
            }
            if (content == null || type == null) {
                skipped++
                continue
            }
            val mediaId = "import-" + "${content.displayName}-${content.size}".hashCode().toUInt().toString(16)
            val existing = dao.find(mediaId, "original")
            if (existing?.localUri != null && saver.exists(existing.localUri!!)) {
                skipped++
                continue
            }
            existing?.let { dao.delete(it.id) }

            val category = MediaCategories.forImport(type)
            val mime = MediaNaming.mimeType(content.mimeType, type)
            val name = content.displayName?.takeIf { it.isNotBlank() } ?: MediaNaming.displayName(null, mediaId, "original", mime)
            val saved = runCatching {
                saver.save(SaveTarget(name, mime, type, category)) { out ->
                    (reader.open(uri) ?: throw java.io.IOException("Dosya okunamadı")).use { it.copyTo(out) }
                }
            }.getOrNull()
            if (saved == null) {
                skipped++
                continue
            }
            val now = System.currentTimeMillis()
            dao.insert(
                DownloadEntity(
                    mediaId = mediaId,
                    variant = "original",
                    sourceUrl = uri,
                    mediaType = type.name,
                    category = category.name,
                    status = DownloadStatus.COMPLETED.name,
                    displayName = saved.displayName,
                    ownerUsername = null,
                    bytesDownloaded = saved.bytes,
                    totalBytes = saved.bytes,
                    localUri = saved.uri,
                    createdAtEpochMillis = now,
                    completedAtEpochMillis = now,
                ),
            )
            imported++
        }
        ImportResult(imported, skipped)
    }

    override suspend fun clearHistory(deleteFiles: Boolean) {
        scheduler.cancelAll()
        if (deleteFiles) {
            // Yalnızca Profins'in kaydettiği dosyalar; kullanıcının diğer fotoğraflarına dokunulmaz.
            dao.getAll().mapNotNull { it.localUri }.distinct().forEach { saver.delete(it) }
        }
        dao.deleteAll()
    }

    private suspend fun schedule(id: Long) {
        scheduler.schedule(id, preferences.preferences.first().downloadOnWifiOnly)
    }
}

internal fun DownloadRequest.toEntity(now: Long) = DownloadEntity(
    mediaId = mediaId,
    variant = variant,
    sourceUrl = sourceUrl,
    mediaType = type.name,
    category = category.name,
    status = DownloadStatus.QUEUED.name,
    displayName = MediaNaming.displayName(ownerUsername, mediaId, variant, MediaNaming.mimeType(null, type)),
    ownerUsername = ownerUsername,
    createdAtEpochMillis = now,
)

internal fun DownloadEntity.toDomain() = DownloadItem(
    id = id,
    mediaId = mediaId,
    variant = variant,
    type = MediaType.valueOf(mediaType),
    category = MediaCategory.valueOf(category),
    status = DownloadStatus.valueOf(status),
    displayName = displayName,
    ownerUsername = ownerUsername,
    bytesDownloaded = bytesDownloaded,
    totalBytes = totalBytes,
    localUri = localUri,
    error = error?.let { runCatching { DownloadError.valueOf(it) }.getOrNull() },
    createdAtEpochMillis = createdAtEpochMillis,
    completedAtEpochMillis = completedAtEpochMillis,
)
