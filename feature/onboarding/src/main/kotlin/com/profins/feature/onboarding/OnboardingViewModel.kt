package com.profins.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.profins.core.domain.model.AuthResult
import com.profins.core.domain.model.LoginProgress
import com.profins.core.domain.model.LoginProvider
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.UserPreferencesRepository
import com.profins.core.domain.usecase.StartLoginUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface OnboardingEvent {
    /** Resmi Meta giriş sayfasını tarayıcıda (Custom Tabs) aç. */
    data class OpenLogin(val url: String) : OnboardingEvent
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val startLogin: StartLoginUseCase,
    private val auth: AuthRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {

    val loginProgress: StateFlow<LoginProgress> = auth.loginProgress

    val instagramAvailable: Boolean = auth.isProviderAvailable(LoginProvider.INSTAGRAM)

    private val events = Channel<OnboardingEvent>(Channel.BUFFERED)
    val eventFlow: Flow<OnboardingEvent> = events.receiveAsFlow()

    fun onConnectClick(provider: LoginProvider = LoginProvider.FACEBOOK) {
        viewModelScope.launch {
            val result = startLogin(provider)
            if (result is AuthResult.Success) events.send(OnboardingEvent.OpenLogin(result.value.url))
            // Hata durumunda depo LoginProgress.Failed yayar; ekran açıklamayı gösterir.
        }
    }

    fun onSkipClick() {
        viewModelScope.launch { preferences.setOnboardingCompleted(true) }
    }

    fun onErrorDismissed() = auth.clearLoginError()
}
