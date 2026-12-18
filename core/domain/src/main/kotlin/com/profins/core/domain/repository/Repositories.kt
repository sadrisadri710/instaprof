package com.profins.core.domain.repository

import com.profins.core.domain.model.AuthRedirect
import com.profins.core.domain.model.AuthResult
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.model.LoginProgress
import com.profins.core.domain.model.LoginRequest
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.model.ThemeMode
import com.profins.core.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val session: Flow<SessionState>
    val loginProgress: StateFlow<LoginProgress>

    /** Yeni bir giriş başlatır. Meta yapılandırılmamışsa [AuthResult.Failure] döner. */
    suspend fun createLoginRequest(): AuthResult<LoginRequest>

    suspend fun completeLogin(redirect: AuthRedirect): AuthResult<ConnectedAccount>

    /** Token'ın süresi yaklaşıyorsa yeniler; süresi dolmuşsa oturumu kapatır. */
    suspend fun refreshTokenIfNeeded()

    fun clearLoginError()

    suspend fun signOut()
}

interface UserPreferencesRepository {
    val preferences: Flow<UserPreferences>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setDynamicColor(enabled: Boolean)

    suspend fun setOnboardingCompleted(completed: Boolean)

    suspend fun clear()
}

interface FavoritesRepository {
    val favorites: Flow<List<FavoriteAccount>>

    suspend fun remove(username: String)

    suspend fun clear()
}
