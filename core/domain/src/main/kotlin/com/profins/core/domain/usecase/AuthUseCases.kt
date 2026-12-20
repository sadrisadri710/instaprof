package com.profins.core.domain.usecase

import com.profins.core.domain.model.AuthRedirect
import com.profins.core.domain.model.AuthResult
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.LoginProvider
import com.profins.core.domain.model.LoginRequest
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.DownloadRepository
import com.profins.core.domain.repository.FavoritesRepository
import com.profins.core.domain.repository.InstagramRepository
import com.profins.core.domain.repository.RecentProfilesRepository
import com.profins.core.domain.repository.UserPreferencesRepository
import javax.inject.Inject

class StartLoginUseCase @Inject constructor(private val auth: AuthRepository) {
    suspend operator fun invoke(provider: LoginProvider = LoginProvider.FACEBOOK): AuthResult<LoginRequest> =
        auth.createLoginRequest(provider)
}

class CompleteLoginUseCase @Inject constructor(
    private val auth: AuthRepository,
    private val preferences: UserPreferencesRepository,
) {
    suspend operator fun invoke(redirect: AuthRedirect): AuthResult<ConnectedAccount> {
        val result = auth.completeLogin(redirect)
        if (result is AuthResult.Success) preferences.setOnboardingCompleted(true)
        return result
    }
}

class SignOutUseCase @Inject constructor(private val auth: AuthRepository) {
    suspend operator fun invoke() = auth.signOut()
}

/** Ayarlar > Tüm verileri sil: token, tercihler, favoriler, son görüntülenenler ve indirme geçmişi silinir; galerideki dosyalar kalır. */
class ClearAllDataUseCase @Inject constructor(
    private val auth: AuthRepository,
    private val preferences: UserPreferencesRepository,
    private val favorites: FavoritesRepository,
    private val downloads: DownloadRepository,
    private val recentProfiles: RecentProfilesRepository,
    private val instagram: InstagramRepository,
) {
    suspend operator fun invoke(deleteDownloadedFiles: Boolean = false) {
        auth.signOut()
        downloads.clearHistory(deleteDownloadedFiles)
        recentProfiles.clear()
        instagram.clearCache()
        favorites.clear()
        preferences.clear()
    }
}
