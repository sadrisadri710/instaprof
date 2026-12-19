package com.profins.feature.favorites

import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.model.MagnetInterval
import com.profins.core.domain.model.ThemeMode
import com.profins.core.domain.model.UserPreferences
import com.profins.core.domain.repository.FavoritesRepository
import com.profins.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FavoritesViewModelTest {
    private val state = MutableStateFlow(
        listOf(
            FavoriteAccount("nasa", "NASA", null, true, false, 0),
            FavoriteAccount("esa", "ESA", null, false, false, 1),
        ),
    )
    private val repo = object : FavoritesRepository {
        override val favorites = state
        override suspend fun setNotificationsEnabled(username: String, enabled: Boolean) =
            state.update { l -> l.map { if (it.username == username) it.copy(notificationsEnabled = enabled) else it } }
        override suspend fun setAutoSaveEnabled(username: String, enabled: Boolean) =
            state.update { l -> l.map { if (it.username == username) it.copy(autoSaveEnabled = enabled) else it } }
        override suspend fun move(username: String, offset: Int) = state.update { it.reversed() }
        override suspend fun markChecked(username: String, lastSeenMediaId: String?, checkedAtEpochMillis: Long) = Unit
        override fun isFavorite(username: String) = kotlinx.coroutines.flow.flowOf(false)
        override suspend fun add(username: String, displayName: String?, profilePictureUrl: String?) = Unit
        override suspend fun remove(username: String) = state.update { list -> list.filterNot { it.username == username } }
        override suspend fun clear() { state.value = emptyList() }
    }

    private val prefs = object : UserPreferencesRepository {
        val state = MutableStateFlow(UserPreferences())
        override val preferences = state
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setDynamicColor(enabled: Boolean) = Unit
        override suspend fun setOnboardingCompleted(completed: Boolean) = Unit
        override suspend fun setDownloadOnWifiOnly(enabled: Boolean) = Unit
        override suspend fun setMagnetInterval(interval: MagnetInterval) { state.value = state.value.copy(magnetInterval = interval) }
        override suspend fun setStoryArchiveEnabled(enabled: Boolean) = Unit
        override suspend fun clear() = Unit
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `list loads and remove deletes one account`() = runTest {
        val vm = FavoritesViewModel(repo, prefs)
        assertNull(vm.favorites.value)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.favorites.collect {} }
        assertEquals(listOf("nasa", "esa"), vm.favorites.value?.map { it.username })
        vm.remove("nasa")
        assertEquals(listOf("esa"), vm.favorites.value?.map { it.username })
    }

    @Test
    fun `toggles, move and magnet state`() = runTest {
        val vm = FavoritesViewModel(repo, prefs)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.favorites.collect {} }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.magnetOff.collect {} }
        assertTrue(vm.magnetOff.value)
        prefs.setMagnetInterval(MagnetInterval.HOURS_6)
        assertFalse(vm.magnetOff.value)

        vm.setNotifications("esa", true)
        vm.setAutoSave("nasa", true)
        val list = vm.favorites.value!!
        assertTrue(list.first { it.username == "esa" }.notificationsEnabled)
        assertTrue(list.first { it.username == "nasa" }.autoSaveEnabled)
        vm.move("esa", -1)
        assertEquals(listOf("esa", "nasa"), vm.favorites.value?.map { it.username })
    }
}
