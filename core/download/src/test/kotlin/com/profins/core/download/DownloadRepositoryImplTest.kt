package com.profins.core.download

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.profins.core.database.ProfinsDatabase
import com.profins.core.domain.model.DownloadRequest
import com.profins.core.domain.model.DownloadStatus
import com.profins.core.domain.model.EnqueueResult
import com.profins.core.domain.model.ImportResult
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DownloadRepositoryImplTest {
    private lateinit var db: ProfinsDatabase
    private val saver = FakeSaver()
    private val scheduler = FakeScheduler()
    private val prefs = FakePrefs()
    private val reader = FakeReader(
        mapOf(
            "content://share/1" to (SharedContent("image/png", "foto.png", 3L) to byteArrayOf(1, 2, 3)),
            "content://share/2" to (SharedContent("video/mp4", "klip.mp4", 2L) to byteArrayOf(9, 9)),
            "content://share/3" to (SharedContent("application/pdf", "belge.pdf", 1L) to byteArrayOf(0)),
        ),
    )
    private lateinit var repo: DownloadRepositoryImpl

    private val request = DownloadRequest("17900", "https://cdn.example/a.mp4", MediaType.VIDEO, MediaCategory.REELS, ownerUsername = "profins")

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ProfinsDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = DownloadRepositoryImpl(db.downloadDao(), scheduler, saver, reader, prefs)
    }

    @After fun tearDown() = db.close()

    @Test
    fun `new request is stored and scheduled with wifi preference`() = runTest {
        prefs.setDownloadOnWifiOnly(true)
        val result = repo.enqueue(request) as EnqueueResult.Enqueued
        assertEquals(listOf(result.id to true), scheduler.scheduled)
        val item = repo.downloads.first().single()
        assertEquals(DownloadStatus.QUEUED, item.status)
        assertEquals("profins_profins_17900.mp4", item.displayName)
    }

    @Test
    fun `duplicates are not downloaded twice`() = runTest {
        val id = (repo.enqueue(request) as EnqueueResult.Enqueued).id
        assertTrue(repo.enqueue(request) is EnqueueResult.AlreadyInProgress)

        db.downloadDao().markCompleted(id, "content://media/test/99", "a.mp4", 10, 1)
        saver.files["content://media/test/99"] = ByteArray(10)
        assertTrue(repo.enqueue(request) is EnqueueResult.AlreadyDownloaded)
        assertEquals(1, scheduler.scheduled.size)

        // Kullanıcı dosyayı galeriden sildiyse yeniden indirilir.
        saver.files.clear()
        assertEquals(EnqueueResult.Enqueued(id), repo.enqueue(request.copy(sourceUrl = "https://cdn.example/new.mp4")))
        assertEquals("https://cdn.example/new.mp4", db.downloadDao().get(id)?.sourceUrl)
        assertEquals(2, scheduler.scheduled.size)
    }

    @Test
    fun `different carousel item is a separate download`() = runTest {
        repo.enqueue(request)
        assertTrue(repo.enqueue(request.copy(variant = "item-2")) is EnqueueResult.Enqueued)
    }

    @Test
    fun `cancel, retry and delete`() = runTest {
        val id = (repo.enqueue(request) as EnqueueResult.Enqueued).id
        repo.cancel(id)
        assertEquals(listOf(id), scheduler.cancelled)
        assertEquals(DownloadStatus.CANCELLED, repo.observe(id).first()?.status)

        repo.retry(id)
        assertEquals(DownloadStatus.QUEUED, repo.observe(id).first()?.status)
        assertEquals(2, scheduler.scheduled.size)

        db.downloadDao().markCompleted(id, "content://media/test/7", "a.mp4", 1, 1)
        saver.files["content://media/test/7"] = ByteArray(1)
        repo.delete(id, deleteFile = true)
        assertFalse("content://media/test/7" in saver.files)
        assertEquals(null, repo.observe(id).first())
    }

    @Test
    fun `shared files are imported once into the right category`() = runTest {
        val first = repo.importShared(listOf("content://share/1", "content://share/2", "content://share/3"))
        assertEquals(ImportResult(imported = 2, skipped = 1), first)
        assertEquals(listOf(MediaCategory.PHOTOS, MediaCategory.VIDEOS), saver.targets.map { it.category })
        assertEquals("foto.png", saver.targets[0].displayName)
        assertTrue(repo.downloads.first().all { it.status == DownloadStatus.COMPLETED })

        assertEquals(ImportResult(imported = 0, skipped = 1), repo.importShared(listOf("content://share/1")))
    }

    @Test
    fun `clear history cancels work and keeps files`() = runTest {
        repo.importShared(listOf("content://share/1"))
        repo.enqueue(request)
        repo.clearHistory(deleteFiles = false)
        assertTrue(scheduler.cancelledAll)
        assertTrue(repo.downloads.first().isEmpty())
        assertEquals(1, saver.files.size)
    }

    @Test
    fun `clear history can also delete saved files`() = runTest {
        repo.importShared(listOf("content://share/1", "content://share/2"))
        assertEquals(2, saver.files.size)
        repo.clearHistory(deleteFiles = true)
        assertTrue(saver.files.isEmpty())
        assertTrue(repo.downloads.first().isEmpty())
    }
}
