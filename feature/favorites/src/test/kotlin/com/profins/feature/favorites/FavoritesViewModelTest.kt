package com.profins.feature.favorites

import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.repository.FavoritesRepository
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
import org.junit.Assert.assertNull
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
        override fun isFavorite(username: String) = kotlinx.coroutines.flow.flowOf(false)
        override suspend fun add(username: String, displayName: String?, profilePictureUrl: String?) = Unit
        override suspend fun remove(username: String) = state.update { list -> list.filterNot { it.username == username } }
        override suspend fun clear() { state.value = emptyList() }
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `list loads and remove deletes one account`() = runTest {
        val vm = FavoritesViewModel(repo)
        assertNull(vm.favorites.value)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.favorites.collect {} }
        assertEquals(listOf("nasa", "esa"), vm.favorites.value?.map { it.username })
        vm.remove("nasa")
        assertEquals(listOf("esa"), vm.favorites.value?.map { it.username })
    }
}
