package com.profins.feature.search

import androidx.lifecycle.ViewModel
import com.profins.core.domain.link.InstagramInput
import com.profins.core.domain.link.InstagramInputParser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    /** Boş sorguda null. */
    val parsed: InstagramInput? = null,
)

@HiltViewModel
class SearchViewModel @Inject constructor() : ViewModel() {
    private val state = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = state.asStateFlow()

    fun onQueryChange(query: String) {
        state.value = SearchUiState(
            query = query,
            parsed = if (query.isBlank()) null else InstagramInputParser.parse(query),
        )
    }
}
