package com.profins.feature.search

import com.profins.core.domain.link.InstagramInput
import com.profins.core.domain.model.RecentProfile
import com.profins.core.domain.repository.RecentProfilesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
class SearchViewModelTest {
    private val recent = MutableStateFlow(listOf(RecentProfile("nasa", "NASA", null, 1L)))
    private val repo = object : RecentProfilesRepository {
        override val recent = this@SearchViewModelTest.recent
        override suspend fun record(username: String, name: String?, profilePictureUrl: String?) = Unit
        override suspend fun clear() { recent.value = emptyList() }
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `query is parsed as user types and resolves a profile to open`() {
        val vm = SearchViewModel(repo)
        vm.onQueryChange("@NASA")
        assertEquals(InstagramInput.Username("nasa"), vm.uiState.value.parsed)
        assertEquals("nasa", vm.uiState.value.targetUsername)
        vm.onQueryChange("https://www.instagram.com/stories/esa/123/")
        assertEquals("esa", vm.uiState.value.targetUsername)
        vm.onQueryChange("https://www.instagram.com/p/ABC123/")
        assertNull(vm.uiState.value.targetUsername)
        vm.onQueryChange("not a user!")
        assertEquals(InstagramInput.Invalid, vm.uiState.value.parsed)
        vm.onQueryChange("   ")
        assertNull(vm.uiState.value.parsed)
    }

    @Test
    fun `recent profiles are listed and can be cleared`() = runTest {
        val vm = SearchViewModel(repo)
        assertEquals(1, vm.uiState.value.recent.size)
        vm.clearRecent()
        assertEquals(0, vm.uiState.value.recent.size)
    }
}
