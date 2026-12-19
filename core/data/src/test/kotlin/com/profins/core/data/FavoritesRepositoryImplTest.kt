package com.profins.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.profins.core.data.favorites.FavoritesRepositoryImpl
import com.profins.core.database.ProfinsDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FavoritesRepositoryImplTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ProfinsDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val repo = FavoritesRepositoryImpl(db.favoriteAccountDao(), FakeTime())

    @After fun tearDown() = db.close()

    @Test
    fun `add keeps settings, toggles and marks checked`() = runTest {
        repo.add("NASA", "NASA", null)
        repo.add("esa", null, null)
        assertTrue(repo.isFavorite("nasa").first())
        repo.setNotificationsEnabled("nasa", false)
        repo.setAutoSaveEnabled("nasa", true)
        repo.add("nasa", "NASA 2", "https://p") // yeniden ekleme ayarları sıfırlamaz
        repo.markChecked("nasa", "m1", 500)

        val nasa = repo.favorites.first().first { it.username == "nasa" }
        assertFalse(nasa.notificationsEnabled)
        assertTrue(nasa.autoSaveEnabled)
        assertEquals("NASA 2", nasa.displayName)
        assertEquals("m1", nasa.lastSeenMediaId)
        assertEquals(500L, nasa.lastCheckedAtEpochMillis)
    }

    @Test
    fun `move reorders within bounds`() = runTest {
        listOf("a", "b", "c").forEach { repo.add(it, null, null) }
        repo.move("c", -1)
        assertEquals(listOf("a", "c", "b"), repo.favorites.first().map { it.username })
        repo.move("a", -5)
        assertEquals(listOf("a", "c", "b"), repo.favorites.first().map { it.username })
        repo.move("a", 10)
        assertEquals(listOf("c", "b", "a"), repo.favorites.first().map { it.username })
    }
}
