package com.profins.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.profins.core.domain.model.MagnetInterval
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.model.ThemeMode
import com.profins.core.domain.model.UserPreferences
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.UserPreferencesRepository
import com.profins.core.domain.usecase.ClearAllDataUseCase
import com.profins.core.domain.usecase.SignOutUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val session: SessionState = SessionState.Loading,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    auth: AuthRepository,
    private val signOutUseCase: SignOutUseCase,
    private val clearAllData: ClearAllDataUseCase,
) : ViewModel() {
    val uiState: StateFlow<SettingsUiState> =
        combine(preferencesRepository.preferences, auth.session, ::SettingsUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private val clearedEvents = Channel<Unit>(Channel.BUFFERED)
    val dataCleared: Flow<Unit> = clearedEvents.receiveAsFlow()

    fun setTheme(mode: ThemeMode) = launch { preferencesRepository.setThemeMode(mode) }

    fun setDynamicColor(enabled: Boolean) = launch { preferencesRepository.setDynamicColor(enabled) }

    fun setWifiOnly(enabled: Boolean) = launch { preferencesRepository.setDownloadOnWifiOnly(enabled) }

    fun setMagnetInterval(interval: MagnetInterval) = launch { preferencesRepository.setMagnetInterval(interval) }

    fun setStoryArchive(enabled: Boolean) = launch { preferencesRepository.setStoryArchiveEnabled(enabled) }

    fun signOut() = launch { signOutUseCase() }

    fun deleteAllData(deleteFiles: Boolean) = launch {
        clearAllData(deleteDownloadedFiles = deleteFiles)
        clearedEvents.send(Unit)
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
