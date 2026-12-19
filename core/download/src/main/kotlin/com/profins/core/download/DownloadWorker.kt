package com.profins.core.download

import android.content.Context
import android.database.sqlite.SQLiteFullException
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import com.profins.core.database.DownloadDao
import com.profins.core.database.DownloadEntity
import com.profins.core.domain.model.DownloadError
import com.profins.core.domain.model.DownloadStatus
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaType
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.TimeUnit

/**
 * Tek bir medyayı indirir: OkHttp yanıtı parça parça doğrudan galerinin çıkış akışına yazılır,
 * dosya hiçbir zaman RAM'e tamamen alınmaz. İlerleme Room'a yazılır (arayüz oradan okur).
 */
@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val dao: DownloadDao,
    baseClient: OkHttpClient,
    private val saver: MediaSaver,
    private val notifier: DownloadNotifier,
) : CoroutineWorker(context, params) {

    private val client = baseClient.newBuilder().readTimeout(60, TimeUnit.SECONDS).build()

    override suspend fun doWork(): Result {
        val id = inputData.getLong(KEY_DOWNLOAD_ID, -1)
        val entity = dao.get(id) ?: return Result.failure()
        if (entity.status == DownloadStatus.COMPLETED.name || entity.status == DownloadStatus.CANCELLED.name) {
            return Result.success()
        }
        dao.updateStatus(id, DownloadStatus.RUNNING.name, null)

        return try {
            download(entity)
        } catch (e: CancellationException) {
            throw e // İptal: depo durumu CANCELLED yapar, MediaSaver yarım dosyayı siler.
        } catch (_: StoragePermissionException) {
            fail(id, DownloadError.PERMISSION)
        } catch (e: IOException) {
            if (e.isStorageFull()) fail(id, DownloadError.STORAGE) else retryOrFail(id, DownloadError.NETWORK)
        } catch (_: SQLiteFullException) {
            fail(id, DownloadError.STORAGE)
        } catch (_: SecurityException) {
            fail(id, DownloadError.PERMISSION)
        } catch (_: IllegalArgumentException) {
            fail(id, DownloadError.SOURCE_UNAVAILABLE) // geçersiz adres
        }
    }

    private suspend fun download(entity: DownloadEntity): Result {
        val type = MediaType.valueOf(entity.mediaType)
        val request = Request.Builder().url(entity.sourceUrl).build()
        val response = withContext(Dispatchers.IO) { runInterruptible { client.newCall(request).execute() } }
        response.use {
            when {
                it.code == 404 || it.code == 410 || it.code == 403 -> return fail(entity.id, DownloadError.SOURCE_UNAVAILABLE)
                it.code in 400..499 && it.code != 408 && it.code != 429 -> return fail(entity.id, DownloadError.SOURCE_UNAVAILABLE)
                !it.isSuccessful -> return retryOrFail(entity.id, DownloadError.NETWORK)
            }
            val body = it.body
            val total = body.contentLength().takeIf { length -> length > 0 }
            val mime = MediaNaming.mimeType(body.contentType()?.toString(), type)
            val name = MediaNaming.displayName(entity.ownerUsername, entity.mediaId, entity.variant, mime)
            if (total != null && total >= FOREGROUND_THRESHOLD_BYTES) {
                runCatching { setForeground(notifier.foregroundInfo(entity.id, name, 0)) }
            }
            dao.updateProgress(entity.id, 0, total)

            val saved = saver.save(SaveTarget(name, mime, type, MediaCategory.valueOf(entity.category))) { out ->
                body.byteStream().use { input -> copyWithProgress(input, out, entity.id, total) }
            }
            dao.markCompleted(entity.id, saved.uri, saved.displayName, saved.bytes, System.currentTimeMillis())
            return Result.success(Data.Builder().putString(KEY_URI, saved.uri).build())
        }
    }

    private suspend fun copyWithProgress(input: java.io.InputStream, out: OutputStream, id: Long, total: Long?): Long {
        val buffer = ByteArray(BUFFER_SIZE)
        var written = 0L
        var lastReport = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = withContext(Dispatchers.IO) { input.read(buffer) }
            if (read == -1) break
            withContext(Dispatchers.IO) { out.write(buffer, 0, read) }
            written += read
            val now = System.currentTimeMillis()
            if (now - lastReport >= PROGRESS_INTERVAL_MS) {
                lastReport = now
                dao.updateProgress(id, written, total)
                setProgress(Data.Builder().putLong(KEY_BYTES, written).build())
            }
        }
        return written
    }

    private suspend fun retryOrFail(id: Long, error: DownloadError): Result =
        if (runAttemptCount + 1 < MAX_ATTEMPTS) {
            dao.updateStatus(id, DownloadStatus.QUEUED.name, error.name)
            Result.retry()
        } else {
            fail(id, error)
        }

    private suspend fun fail(id: Long, error: DownloadError): Result {
        dao.updateStatus(id, DownloadStatus.FAILED.name, error.name)
        return Result.failure(Data.Builder().putString(KEY_ERROR, error.name).build())
    }

    private fun IOException.isStorageFull() = message?.contains("ENOSPC") == true || message?.contains("No space left") == true

    companion object {
        const val KEY_DOWNLOAD_ID = "download_id"
        const val KEY_URI = "uri"
        const val KEY_ERROR = "error"
        const val KEY_BYTES = "bytes"
        const val TAG = "profins-download"
        const val MAX_ATTEMPTS = 4
        const val FOREGROUND_THRESHOLD_BYTES = 20L * 1024 * 1024
        private const val BUFFER_SIZE = 64 * 1024
        private const val PROGRESS_INTERVAL_MS = 300L
    }
}
