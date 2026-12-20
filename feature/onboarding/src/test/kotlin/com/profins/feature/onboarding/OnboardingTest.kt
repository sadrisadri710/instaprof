package com.profins.feature.onboarding

import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.cash.turbine.test
import com.profins.core.designsystem.theme.ProfinsTheme
import com.profins.core.domain.model.AuthError
import com.profins.core.domain.model.AuthRedirect
import com.profins.core.domain.model.AuthResult
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.LoginProgress
import com.profins.core.domain.model.LoginRequest
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.model.ThemeMode
import com.profins.core.domain.model.UserPreferences
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.UserPreferencesRepository
import com.profins.core.domain.usecase.StartLoginUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeAuth : AuthRepository {
    var request: AuthResult<LoginRequest> = AuthResult.Success(LoginRequest("https://www.facebook.com/dialog", "s"))
    override val session: Flow<SessionState> = MutableStateFlow(SessionState.SignedOut)
    override val loginProgress = MutableStateFlow<LoginProgress>(LoginProgress.Idle)
    override suspend fun createLoginRequest(provider: com.profins.core.domain.model.LoginProvider): AuthResult<LoginRequest> {
        (request as? AuthResult.Failure)?.let { loginProgress.value = LoginProgress.Failed(it.error) }
        return request
    }
    override suspend fun completeLogin(redirect: AuthRedirect): AuthResult<ConnectedAccount> = error("unused")
    override suspend fun refreshTokenIfNeeded() = Unit
    override fun clearLoginError() { loginProgress.value = LoginProgress.Idle }
    override suspend fun signOut() = Unit
}

private class FakePrefs : UserPreferencesRepository {
    val state = MutableStateFlow(UserPreferences())
    override val preferences: Flow<UserPreferences> = state
    override suspend fun setThemeMode(mode: ThemeMode) = state.update { it.copy(themeMode = mode) }
    override suspend fun setDynamicColor(enabled: Boolean) = state.update { it.copy(dynamicColor = enabled) }
    override suspend fun setOnboardingCompleted(completed: Boolean) = state.update { it.copy(onboardingCompleted = completed) }
    override suspend fun setDownloadOnWifiOnly(enabled: Boolean) = state.update { it.copy(downloadOnWifiOnly = enabled) }
    override suspend fun setMagnetInterval(interval: com.profins.core.domain.model.MagnetInterval) = state.update { it.copy(magnetInterval = interval) }
    override suspend fun setStoryArchiveEnabled(enabled: Boolean) = state.update { it.copy(storyArchiveEnabled = enabled) }
    override suspend fun clear() = Unit
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OnboardingTest {
    @get:Rule val compose = createComposeRule()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `connect emits the official login url`() = runTest {
        val auth = FakeAuth()
        val vm = OnboardingViewModel(StartLoginUseCase(auth), auth, FakePrefs())
        vm.eventFlow.test {
            vm.onConnectClick()
            assertEquals(OnboardingEvent.OpenLogin("https://www.facebook.com/dialog"), awaitItem())
        }
    }

    @Test
    fun `not configured shows error and skip completes onboarding`() = runTest {
        val auth = FakeAuth().apply { request = AuthResult.Failure(AuthError.NotConfigured) }
        val prefs = FakePrefs()
        val vm = OnboardingViewModel(StartLoginUseCase(auth), auth, prefs)
        vm.onConnectClick()
        assertEquals(LoginProgress.Failed(AuthError.NotConfigured), vm.loginProgress.value)
        vm.onErrorDismissed()
        assertEquals(LoginProgress.Idle, vm.loginProgress.value)
        vm.onSkipClick()
        assertTrue(prefs.state.value.onboardingCompleted)
    }

    @Test
    fun `pager reaches connect button and error dialog explains no pro account`() {
        val progress = MutableStateFlow<LoginProgress>(LoginProgress.Idle)
        val providers = mutableListOf<com.profins.core.domain.model.LoginProvider>()
        compose.setContent {
            ProfinsTheme(dynamicColor = false) {
                val p = progress.collectAsState().value
                OnboardingScreen(p, onConnect = { providers += it }, onSkip = {}, onDismissError = { progress.value = LoginProgress.Idle })
            }
        }
        compose.onNodeWithText("Your Instagram archive").assertIsDisplayed()
        compose.onNodeWithTag("next").performClick()
        compose.onNodeWithTag("next").performClick()
        compose.onNodeWithTag("connect").performClick()
        compose.onNodeWithTag("connect_instagram").performClick()
        assertEquals(
            listOf(com.profins.core.domain.model.LoginProvider.FACEBOOK, com.profins.core.domain.model.LoginProvider.INSTAGRAM),
            providers,
        )

        progress.value = LoginProgress.Failed(AuthError.NoProfessionalAccount)
        compose.onNodeWithText("No professional Instagram account found").assertIsDisplayed()
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithTag("authError").assertDoesNotExist()
    }
}
