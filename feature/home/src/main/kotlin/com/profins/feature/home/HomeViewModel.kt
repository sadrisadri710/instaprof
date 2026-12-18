package com.profins.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.FavoritesRepository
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
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    auth: AuthRepository,
    favorites: FavoritesRepository,
) : ViewModel() {
    val uiState: StateFlow<HomeUiState> = combine(auth.session, favorites.favorites) { session, favs ->
        HomeUiState(
            loading = session is SessionState.Loading,
            account = (session as? SessionState.SignedIn)?.account,
            favorites = favs,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}
