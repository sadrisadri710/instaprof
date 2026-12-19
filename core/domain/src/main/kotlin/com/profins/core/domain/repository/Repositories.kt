package com.profins.core.domain.repository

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

    suspend fun setDownloadOnWifiOnly(enabled: Boolean)

    suspend fun clear()
}

interface FavoritesRepository {
    val favorites: Flow<List<FavoriteAccount>>

    suspend fun remove(username: String)

    suspend fun clear()
}

interface DownloadRepository {
    val downloads: Flow<List<DownloadItem>>

    fun observe(id: Long): Flow<DownloadItem?>

    /** Aynı medya zaten indirildiyse veya kuyruktaysa yeniden indirmez. */
    suspend fun enqueue(request: DownloadRequest): EnqueueResult

    suspend fun cancel(id: Long)

    suspend fun retry(id: Long)

    /** Kaydı siler; [deleteFile] true ise galerideki dosyayı da siler. */
    suspend fun delete(id: Long, deleteFile: Boolean)

    /** Android paylaşım menüsünden gelen content:// adreslerini galeriye kopyalar. */
    suspend fun importShared(uris: List<String>): ImportResult

    /** Yalnızca indirme geçmişini siler; galerideki dosyalar kalır. */
    suspend fun clearHistory()
}
