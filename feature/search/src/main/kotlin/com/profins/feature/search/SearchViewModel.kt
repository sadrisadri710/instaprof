package com.profins.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.profins.core.domain.link.InstagramInput
import com.profins.core.domain.link.InstagramInputParser
import com.profins.core.domain.model.RecentProfile
import com.profins.core.domain.repository.RecentProfilesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    /** Boş sorguda null. */
    val parsed: InstagramInput? = null,
    val recent: List<RecentProfile> = emptyList(),
) {
    /** Girdiden açılabilecek profil. Sahibi belli olmayan gönderi bağlantısında null. */
    val targetUsername: String?
        get() = when (val p = parsed) {
            is InstagramInput.Username -> p.username
            is InstagramInput.Story -> p.username
            is InstagramInput.Post -> p.ownerUsername
            else -> null
        }
}

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val recentProfiles: RecentProfilesRepository,
) : ViewModel() {
    private val query = MutableStateFlow("")

    val uiState: StateFlow<SearchUiState> = combine(query, recentProfiles.recent) { q, recent ->
        SearchUiState(
            query = q,
            parsed = if (q.isBlank()) null else InstagramInputParser.parse(q),
            recent = recent,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SearchUiState())

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun clearRecent() {
        viewModelScope.launch { recentProfiles.clear() }
    }
}
