package com.profins.core.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.profins.core.domain.model.MagnetInterval
import com.profins.core.domain.model.ThemeMode
import com.profins.core.domain.model.UserPreferences
import com.profins.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class UserPreferencesRepositoryImpl(
    private val dataStore: DataStore<Preferences>,
) : UserPreferencesRepository {
    override val preferences: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            dynamicColor = prefs[DYNAMIC_COLOR] ?: true,
            onboardingCompleted = prefs[ONBOARDING_DONE] ?: false,
            downloadOnWifiOnly = prefs[WIFI_ONLY] ?: false,
            magnetInterval = prefs[MAGNET_INTERVAL]?.let { runCatching { MagnetInterval.valueOf(it) }.getOrNull() } ?: MagnetInterval.OFF,
            storyArchiveEnabled = prefs[STORY_ARCHIVE] ?: false,
        )
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME] = mode.name }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[DYNAMIC_COLOR] = enabled }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[ONBOARDING_DONE] = completed }
    }

    override suspend fun setDownloadOnWifiOnly(enabled: Boolean) {
        dataStore.edit { it[WIFI_ONLY] = enabled }
    }

    override suspend fun setMagnetInterval(interval: MagnetInterval) {
        dataStore.edit { it[MAGNET_INTERVAL] = interval.name }
    }

    override suspend fun setStoryArchiveEnabled(enabled: Boolean) {
        dataStore.edit { it[STORY_ARCHIVE] = enabled }
    }

    override suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    private companion object {
        val THEME = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_completed")
        val WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
        val MAGNET_INTERVAL = stringPreferencesKey("magnet_interval")
        val STORY_ARCHIVE = booleanPreferencesKey("story_archive")
    }
}
