package com.profins.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.DownloadStatus
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.model.RecentProfile
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.DownloadRepository
import com.profins.core.domain.repository.FavoritesRepository
import com.profins.core.domain.repository.RecentProfilesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class HomeUiState(
    val loading: Boolean = true,
    val account: ConnectedAccount? = null,
    val favorites: List<FavoriteAccount> = emptyList(),
    val recentDownloads: List<DownloadItem> = emptyList(),
    val recentProfiles: List<RecentProfile> = emptyList(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    auth: AuthRepository,
    favorites: FavoritesRepository,
    downloads: DownloadRepository,
    recentProfiles: RecentProfilesRepository,
) : ViewModel() {
    val uiState: StateFlow<HomeUiState> = combine(auth.session, favorites.favorites, downloads.downloads, recentProfiles.recent) { session, favs, items, recent ->
        HomeUiState(
            loading = session is SessionState.Loading,
            account = (session as? SessionState.SignedIn)?.account,
            favorites = favs,
            recentDownloads = items
                .filter { it.status == DownloadStatus.COMPLETED && it.localUri != null }
                .sortedByDescending { it.completedAtEpochMillis ?: it.createdAtEpochMillis }
                .take(RECENT_LIMIT),
            recentProfiles = recent.take(RECENT_LIMIT),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}

private const val RECENT_LIMIT = 12
