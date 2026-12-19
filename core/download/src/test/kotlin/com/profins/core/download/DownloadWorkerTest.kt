package com.profins.core.download

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.profins.core.database.ProfinsDatabase
import com.profins.core.domain.model.DownloadError
import com.profins.core.domain.model.DownloadRequest
import com.profins.core.domain.model.DownloadStatus
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaType
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DownloadWorkerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: ProfinsDatabase
    private val server = MockWebServer()
    private val saver = FakeSaver()

    @Before
    fun setUp() {
        server.start()
        db = Room.inMemoryDatabaseBuilder(context, ProfinsDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        db.close()
        server.shutdown()
    }

    private suspend fun insert(path: String = "/media.jpg", type: MediaType = MediaType.IMAGE): Long {
        val request = DownloadRequest("m1", server.url(path).toString(), type, MediaCategory.PHOTOS, ownerUsername = "nasa")
        return db.downloadDao().insert(request.toEntity(1))
    }

    private fun worker(id: Long, attempt: Int = 0): DownloadWorker =
        TestListenableWorkerBuilder<DownloadWorker>(context)
            .setInputData(workDataOf(DownloadWorker.KEY_DOWNLOAD_ID to id))
            .setRunAttemptCount(attempt)
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker =
                        DownloadWorker(appContext, workerParameters, db.downloadDao(), OkHttpClient(), saver, DownloadNotifier(appContext))
                },
            )
            .build()

    @Test
    fun `streams the file into the gallery and marks it completed`() = runTest {
        val payload = ByteArray(300_000) { (it % 251).toByte() }
        server.enqueue(MockResponse().setHeader("Content-Type", "image/png").setBody(Buffer().write(payload)))
        val id = insert()

        val result = worker(id).doWork()

        assertTrue(result is ListenableWorker.Result.Success)
        val entity = db.downloadDao().get(id)!!
        assertEquals("COMPLETED", entity.status)
        assertEquals(payload.size.toLong(), entity.totalBytes)
        assertEquals("profins_nasa_m1.png", entity.displayName)
        assertArrayEquals(payload, saver.files[entity.localUri])
        assertEquals("image/png", saver.targets.single().mimeType)
    }

    @Test
    fun `expired source fails without retry`() = runTest {
        server.enqueue(MockResponse().setResponseCode(403))
        val id = insert()
        assertTrue(worker(id).doWork() is ListenableWorker.Result.Failure)
        val entity = db.downloadDao().get(id)!!
        assertEquals(DownloadStatus.FAILED.name, entity.status)
        assertEquals(DownloadError.SOURCE_UNAVAILABLE.name, entity.error)
        assertTrue(saver.files.isEmpty())
    }

    @Test
    fun `server errors retry until the last attempt`() = runTest {
        server.enqueue(MockResponse().setResponseCode(503))
        val id = insert()
        assertTrue(worker(id, attempt = 0).doWork() is ListenableWorker.Result.Retry)
        assertEquals(DownloadStatus.QUEUED.name, db.downloadDao().get(id)!!.status)

        server.enqueue(MockResponse().setResponseCode(503))
        assertTrue(worker(id, attempt = DownloadWorker.MAX_ATTEMPTS - 1).doWork() is ListenableWorker.Result.Failure)
        assertEquals(DownloadError.NETWORK.name, db.downloadDao().get(id)!!.error)
    }

    @Test
    fun `storage permission error is reported`() = runTest {
        server.enqueue(MockResponse().setBody("x"))
        saver.failWith = StoragePermissionException()
        val id = insert()
        assertTrue(worker(id).doWork() is ListenableWorker.Result.Failure)
        assertEquals(DownloadError.PERMISSION.name, db.downloadDao().get(id)!!.error)
    }
}
