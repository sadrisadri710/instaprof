package com.profins.core.domain

import com.profins.core.domain.model.AuthError
import com.profins.core.domain.model.AuthRedirect
import com.profins.core.domain.model.AuthResult
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.DownloadRequest
import com.profins.core.domain.model.EnqueueResult
import com.profins.core.domain.model.ImportResult
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.model.LoginProgress
import com.profins.core.domain.model.LoginRequest
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.model.ThemeMode
import com.profins.core.domain.model.UserPreferences
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.DownloadRepository
import com.profins.core.domain.repository.FavoritesRepository
import com.profins.core.domain.repository.RecentProfilesRepository
import com.profins.core.domain.model.RecentProfile
import com.profins.core.domain.repository.UserPreferencesRepository
import com.profins.core.domain.usecase.ClearAllDataUseCase
import com.profins.core.domain.usecase.CompleteLoginUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthUseCasesTest {
    private val account = ConnectedAccount("1", "profins", null, null, null)

    private class FakeAuth(var result: AuthResult<ConnectedAccount>) : AuthRepository {
        var signedOut = false
        override val session: Flow<SessionState> = MutableStateFlow(SessionState.SignedOut)
        override val loginProgress: StateFlow<LoginProgress> = MutableStateFlow(LoginProgress.Idle)
        override suspend fun createLoginRequest(provider: com.profins.core.domain.model.LoginProvider): AuthResult<LoginRequest> = AuthResult.Success(LoginRequest("u", "s"))
        override suspend fun completeLogin(redirect: AuthRedirect) = result
        override suspend fun refreshTokenIfNeeded() = Unit
        override fun clearLoginError() = Unit
        override suspend fun signOut() { signedOut = true }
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
        override suspend fun clear() { state.value = UserPreferences() }
    }

    private class FakeFavorites : FavoritesRepository {
        var cleared = false
        override val favorites: Flow<List<FavoriteAccount>> = MutableStateFlow(emptyList())
        override fun isFavorite(username: String): Flow<Boolean> = MutableStateFlow(false)
        override suspend fun add(username: String, displayName: String?, profilePictureUrl: String?) = Unit
        override suspend fun setNotificationsEnabled(username: String, enabled: Boolean) = Unit
        override suspend fun setAutoSaveEnabled(username: String, enabled: Boolean) = Unit
        override suspend fun move(username: String, offset: Int) = Unit
        override suspend fun markChecked(username: String, lastSeenMediaId: String?, checkedAtEpochMillis: Long) = Unit
        override suspend fun remove(username: String) = Unit
        override suspend fun clear() { cleared = true }
    }

    @Test
    fun `successful login completes onboarding`() = runTest {
        val prefs = FakePrefs()
        val result = CompleteLoginUseCase(FakeAuth(AuthResult.Success(account)), prefs)(AuthRedirect("c", "s", null))
        assertEquals(AuthResult.Success(account), result)
        assertTrue(prefs.state.value.onboardingCompleted)
    }

    @Test
    fun `failed login leaves onboarding open`() = runTest {
        val prefs = FakePrefs()
        CompleteLoginUseCase(FakeAuth(AuthResult.Failure(AuthError.Cancelled)), prefs)(AuthRedirect(null, "s", "user_denied"))
        assertFalse(prefs.state.value.onboardingCompleted)
    }

    private class FakeDownloads : DownloadRepository {
        var cleared = false
        var deleteFiles = false
        override val downloads: Flow<List<DownloadItem>> = MutableStateFlow(emptyList())
        override fun observe(id: Long): Flow<DownloadItem?> = MutableStateFlow(null)
        override suspend fun enqueue(request: DownloadRequest): EnqueueResult = error("unused")
        override suspend fun cancel(id: Long) = Unit
        override suspend fun retry(id: Long) = Unit
        override suspend fun delete(id: Long, deleteFile: Boolean) = Unit
        override suspend fun importShared(uris: List<String>) = ImportResult(0, 0)
        override suspend fun clearHistory(deleteFiles: Boolean) { cleared = true; this.deleteFiles = deleteFiles }
    }

    @Test
    fun `clear all data wipes every store`() = runTest {
        val auth = FakeAuth(AuthResult.Success(account))
        val prefs = FakePrefs().apply { setThemeMode(ThemeMode.DARK) }
        val favorites = FakeFavorites()
        val downloads = FakeDownloads()
        var recentCleared = false
        val recent = object : RecentProfilesRepository {
            override val recent: Flow<List<RecentProfile>> = MutableStateFlow(emptyList())
            override suspend fun record(username: String, name: String?, profilePictureUrl: String?) = Unit
            override suspend fun clear() { recentCleared = true }
        }
        var cacheCleared = false
        val instagram = object : com.profins.core.domain.repository.InstagramRepository {
            override suspend fun ownProfile() = error("unused")
            override suspend fun ownMedia(after: String?) = error("unused")
            override suspend fun ownStories() = error("unused")
            override suspend fun discover(username: String, after: String?) = error("unused")
            override suspend fun cachedProfile(username: String) = null
            override suspend fun clearCache() { cacheCleared = true }
        }
        ClearAllDataUseCase(auth, prefs, favorites, downloads, recent, instagram)(deleteDownloadedFiles = true)
        assertTrue(recentCleared)
        assertTrue(auth.signedOut)
        assertTrue(favorites.cleared)
        assertTrue(downloads.cleared)
        assertTrue(downloads.deleteFiles)
        assertTrue(cacheCleared)
        assertEquals(UserPreferences(), prefs.state.value)
    }
}
