package com.profins.core.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FavoriteAccountDaoTest {
    private lateinit var db: ProfinsDatabase
    private lateinit var dao: FavoriteAccountDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ProfinsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.favoriteAccountDao()
    }

    @After fun tearDown() = db.close()

    private fun entity(name: String, order: Int, added: Long) =
        FavoriteAccountEntity(name, null, null, sortOrder = order, addedAtEpochMillis = added)

    @Test
    fun `favorites are ordered and upsert replaces`() = runTest {
        dao.upsert(entity("b", 1, 1))
        dao.upsert(entity("a", 0, 2))
        dao.upsert(entity("b", 1, 1).copy(autoSaveEnabled = true))
        val all = dao.observeAll().first()
        assertEquals(listOf("a", "b"), all.map { it.username })
        assertEquals(true, all[1].autoSaveEnabled)
    }

    @Test
    fun `delete and delete all`() = runTest {
        dao.upsert(entity("a", 0, 1))
        dao.upsert(entity("b", 1, 2))
        dao.delete("a")
        assertEquals(listOf("b"), dao.observeAll().first().map { it.username })
        dao.deleteAll()
        assertEquals(emptyList<FavoriteAccountEntity>(), dao.observeAll().first())
    }
}
