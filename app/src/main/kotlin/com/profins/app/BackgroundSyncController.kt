package com.profins.app

import com.profins.core.domain.model.SessionState
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.BackgroundSyncScheduler
import com.profins.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ayarlar veya oturum değişince arka plan işlerini yeniden kurar. Çıkış yapınca ya da
 * "Tüm verileri sil" sonrası (tercihler sıfırlanır) Story Magnet ve hikâye arşivi kaldırılır.
 */
@Singleton
class BackgroundSyncController @Inject constructor(
    private val preferences: UserPreferencesRepository,
    private val auth: AuthRepository,
    private val scheduler: BackgroundSyncScheduler,
) {
    fun start(scope: CoroutineScope) {
        scope.launch {
            combine(preferences.preferences, auth.session.filter { it !is SessionState.Loading }) { prefs, session ->
                Triple(prefs.magnetInterval, prefs.storyArchiveEnabled to prefs.downloadOnWifiOnly, session is SessionState.SignedIn) to prefs
            }
                .distinctUntilChanged { old, new -> old.first == new.first }
                .collect { (key, prefs) -> scheduler.apply(prefs, signedIn = key.third) }
        }
    }
}
