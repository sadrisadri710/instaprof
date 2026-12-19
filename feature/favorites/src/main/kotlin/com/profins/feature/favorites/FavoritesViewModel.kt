package com.profins.feature.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.model.MagnetInterval
import com.profins.core.domain.repository.FavoritesRepository
import com.profins.core.domain.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val repository: FavoritesRepository,
    preferences: UserPreferencesRepository,
) : ViewModel() {
    val favorites: StateFlow<List<FavoriteAccount>?> = repository.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Bildirim/otomatik kaydetme anahtarları ancak Story Magnet açıkken işe yarar. */
    val magnetOff: StateFlow<Boolean> = preferences.preferences.map { it.magnetInterval == MagnetInterval.OFF }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun remove(username: String) = launch { repository.remove(username) }

    fun setNotifications(username: String, enabled: Boolean) = launch { repository.setNotificationsEnabled(username, enabled) }

    fun setAutoSave(username: String, enabled: Boolean) = launch { repository.setAutoSaveEnabled(username, enabled) }

    fun move(username: String, offset: Int) = launch { repository.move(username, offset) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
