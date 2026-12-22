package com.profins.app

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.profins.core.domain.model.AuthResult
import com.profins.core.domain.model.LoginProgress
import com.profins.core.domain.model.LoginProvider
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.model.UserPreferences
import com.profins.core.domain.model.ImportResult
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.DownloadRepository
import com.profins.core.domain.repository.UserPreferencesRepository
import com.profins.core.domain.usecase.CompleteLoginUseCase
import com.profins.core.domain.usecase.StartLoginUseCase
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

sealed interface MainUiState {
    data object Loading : MainUiState

    data class Ready(val preferences: UserPreferences, val session: SessionState) : MainUiState {
        /** İlk açılışta, hesap bağlanmamışsa ve kullanıcı atlamadıysa giriş akışı gösterilir. */
        val showOnboarding: Boolean
            get() = !preferences.onboardingCompleted && session !is SessionState.SignedIn
    }
}

@HiltViewModel
class MainViewModel @Inject constructor(
    preferences: UserPreferencesRepository,
    private val auth: AuthRepository,
    private val startLogin: StartLoginUseCase,
    private val completeLogin: CompleteLoginUseCase,
    private val downloads: DownloadRepository,
) : ViewModel() {

    val uiState: StateFlow<MainUiState> = combine(preferences.preferences, auth.session) { prefs, session ->
        if (session is SessionState.Loading) MainUiState.Loading else MainUiState.Ready(prefs, session)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState.Loading)

    val loginProgress: StateFlow<LoginProgress> = auth.loginProgress

    private val loginUrls = Channel<String>(Channel.BUFFERED)
    val openLoginEvents: Flow<String> = loginUrls.receiveAsFlow()

    init {
        viewModelScope.launch { auth.refreshTokenIfNeeded() }
    }

    /** Instagram girişi yapılandırılmadıysa "Bağlan" seçim penceresi açmadan Facebook'u başlatır. */
    val instagramAvailable: Boolean = auth.isProviderAvailable(LoginProvider.INSTAGRAM)

    /** Ana sayfa veya ayarlardan "Bağlan". */
    fun connect(provider: LoginProvider = LoginProvider.FACEBOOK) {
        viewModelScope.launch {
            val result = startLogin(provider)
            if (result is AuthResult.Success) loginUrls.send(result.value.url)
        }
    }

    fun handleIntentData(uri: Uri?) {
        val redirect = AuthRedirectParser.parse(uri) ?: return
        viewModelScope.launch { completeLogin(redirect) }
    }

    private val profileRequests = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    /** Story Magnet bildirimine dokunulunca açılacak profil. */
    val pendingProfile: StateFlow<String?> = profileRequests

    fun openProfileFromNotification(username: String?) {
        // Dışarıdan gelen bir intent de bu alanı doldurabilir: yalnızca geçerli kullanıcı adları kabul edilir.
        val clean = username?.trim()?.lowercase() ?: return
        if (USERNAME.matches(clean)) profileRequests.value = clean
    }

    fun consumePendingProfile() {
        profileRequests.value = null
    }

    fun dismissLoginError() = auth.clearLoginError()

    private val importResults = Channel<ImportResult?>(Channel.BUFFERED)

    /** null: kayıt başarısız oldu. */
    val importEvents: Flow<ImportResult?> = importResults.receiveAsFlow()

    fun importShared(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val result = runCatching { downloads.importShared(uris.map(Uri::toString)) }.getOrNull()
            importResults.send(result)
        }
    }

    private companion object {
        val USERNAME = Regex("^[a-z0-9._]{1,30}$")
    }
}
