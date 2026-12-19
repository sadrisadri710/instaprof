package com.profins.core.database

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DownloadDaoTest {
    private lateinit var db: ProfinsDatabase
    private lateinit var dao: DownloadDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ProfinsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.downloadDao()
    }

    @After fun tearDown() = db.close()

    private fun entity(media: String, variant: String = "original", created: Long = 1) = DownloadEntity(
        mediaId = media, variant = variant, sourceUrl = "https://x/$media", mediaType = "IMAGE",
        category = "PHOTOS", status = "QUEUED", displayName = "$media.jpg", ownerUsername = null,
        createdAtEpochMillis = created,
    )

    @Test(expected = SQLiteConstraintException::class)
    fun `same media and variant cannot be inserted twice`() = runTest {
        dao.insert(entity("m1"))
        dao.insert(entity("m1"))
    }

    @Test
    fun `progress, completion and ordering`() = runTest {
        val a = dao.insert(entity("m1", created = 1))
        dao.insert(entity("m1", variant = "item-2", created = 2))
        dao.updateProgress(a, 10, 100)
        assertEquals("RUNNING", dao.get(a)?.status)
        dao.markCompleted(a, "content://media/1", "m1.jpg", 100, 5)
        val done = dao.find("m1", "original")!!
        assertEquals("COMPLETED", done.status)
        assertEquals(100L, done.totalBytes)
        assertEquals(listOf("item-2", "original"), dao.observeAll().first().map { it.variant })
        dao.delete(a)
        assertNull(dao.get(a))
    }
}
