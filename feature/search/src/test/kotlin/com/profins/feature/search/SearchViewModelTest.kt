package com.profins.feature.search

import com.profins.core.domain.link.InstagramInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchViewModelTest {
    @Test
    fun `query is parsed as user types`() {
        val vm = SearchViewModel()
        vm.onQueryChange("@NASA")
        assertEquals(InstagramInput.Username("nasa"), vm.uiState.value.parsed)
        vm.onQueryChange("not a user!")
        assertEquals(InstagramInput.Invalid, vm.uiState.value.parsed)
        vm.onQueryChange("   ")
        assertNull(vm.uiState.value.parsed)
    }
}
