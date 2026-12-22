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
import com.profins.core.domain.model.LoginProvider
import com.profins.core.domain.model.LoginRequest
import com.profins.core.domain.model.MagnetInterval
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.model.ThemeMode
import com.profins.core.domain.model.UserPreferences
import com.profins.core.domain.model.ApiResult
import com.profins.core.domain.model.CachedProfile
import com.profins.core.domain.model.MediaPage
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.model.ProfileContent
import com.profins.core.domain.model.RecentProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val session: Flow<SessionState>
    val loginProgress: StateFlow<LoginProgress>

    /** Yeni bir giriş başlatır. Meta yapılandırılmamışsa [AuthResult.Failure] döner. */
    suspend fun createLoginRequest(provider: LoginProvider = LoginProvider.FACEBOOK): AuthResult<LoginRequest>

    /** Bu sürümde giriş yolu yapılandırılmış mı (ör. Instagram App ID verilmemişse Instagram girişi gizlenir). */
    fun isProviderAvailable(provider: LoginProvider): Boolean = provider == LoginProvider.FACEBOOK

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

    suspend fun setMagnetInterval(interval: MagnetInterval)

    suspend fun setStoryArchiveEnabled(enabled: Boolean)

    suspend fun clear()
}

interface FavoritesRepository {
    val favorites: Flow<List<FavoriteAccount>>

    fun isFavorite(username: String): Flow<Boolean>

    suspend fun add(username: String, displayName: String?, profilePictureUrl: String?)

    suspend fun setNotificationsEnabled(username: String, enabled: Boolean)

    suspend fun setAutoSaveEnabled(username: String, enabled: Boolean)

    /** Hesabı listede [offset] kadar yukarı (-) veya aşağı (+) taşır. */
    suspend fun move(username: String, offset: Int)

    suspend fun markChecked(username: String, lastSeenMediaId: String?, checkedAtEpochMillis: Long)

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

    /** İndirme geçmişini siler. [deleteFiles] true ise Profins'in galeriye kaydettiği dosyalar da silinir. */
    suspend fun clearHistory(deleteFiles: Boolean)
}

/** Yalnızca resmi Graph API: kendi profesyonel hesabın ve Business Discovery. */
interface InstagramRepository {
    suspend fun ownProfile(): ApiResult<ProfileContent>

    suspend fun ownMedia(after: String?): ApiResult<MediaPage>

    /** Kendi hesabının aktif hikâyeleri. */
    suspend fun ownStories(): ApiResult<List<InstagramMedia>>

    /** Başka bir profesyonel hesabın herkese açık profili ve gönderileri. */
    suspend fun discover(username: String, after: String? = null): ApiResult<ProfileContent>

    /** Son başarılı yüklemede kaydedilen ilk sayfa ve kaydedilme zamanı; yoksa null. */
    suspend fun cachedProfile(username: String): CachedProfile?

    suspend fun clearCache()
}

interface RecentProfilesRepository {
    val recent: Flow<List<RecentProfile>>

    suspend fun record(username: String, name: String?, profilePictureUrl: String?)

    suspend fun clear()
}

/** Arka plan işlerini (Story Magnet, hikâye arşivi) ayarlara göre kurar veya kaldırır. */
interface BackgroundSyncScheduler {
    fun apply(preferences: UserPreferences, signedIn: Boolean)

    fun cancelAll()
}
