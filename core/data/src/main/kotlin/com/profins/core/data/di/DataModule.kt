package com.profins.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.profins.core.data.SystemTimeSource
import com.profins.core.data.TimeSource
import com.profins.core.data.auth.AuthRepositoryImpl
import com.profins.core.data.auth.EncryptedSessionStore
import com.profins.core.data.auth.SessionStore
import com.profins.core.data.favorites.FavoritesRepositoryImpl
import com.profins.core.data.instagram.InstagramRepositoryImpl
import com.profins.core.data.recent.RecentProfilesRepositoryImpl
import com.profins.core.data.preferences.UserPreferencesRepositoryImpl
import com.profins.core.data.security.SecretCipher
import com.profins.core.data.security.TinkSecretCipher
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.FavoritesRepository
import com.profins.core.domain.repository.InstagramRepository
import com.profins.core.domain.repository.RecentProfilesRepository
import com.profins.core.domain.repository.UserPreferencesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SessionDataStore

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class PreferencesDataStore

@Module
@InstallIn(SingletonComponent::class)
abstract class DataBindings {
    @Binds abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds abstract fun bindFavoritesRepository(impl: FavoritesRepositoryImpl): FavoritesRepository

    @Binds abstract fun bindInstagramRepository(impl: InstagramRepositoryImpl): InstagramRepository

    @Binds abstract fun bindRecentProfilesRepository(impl: RecentProfilesRepositoryImpl): RecentProfilesRepository

    @Binds abstract fun bindSecretCipher(impl: TinkSecretCipher): SecretCipher

    @Binds abstract fun bindTimeSource(impl: SystemTimeSource): TimeSource
}

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    @SessionDataStore
    fun provideSessionDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile(SESSION_FILE) }

    @Provides
    @Singleton
    @PreferencesDataStore
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile(PREFERENCES_FILE) }

    @Provides
    @Singleton
    fun provideSessionStore(
        @SessionDataStore dataStore: DataStore<Preferences>,
        cipher: SecretCipher,
    ): SessionStore = EncryptedSessionStore(dataStore, cipher)

    @Provides
    @Singleton
    fun provideUserPreferencesRepository(
        @PreferencesDataStore dataStore: DataStore<Preferences>,
    ): UserPreferencesRepository = UserPreferencesRepositoryImpl(dataStore)

    /** Yedekleme kurallarında hariç tutulan dosya adları (app/src/main/res/xml/data_extraction_rules.xml). */
    const val SESSION_FILE = "session"
    const val PREFERENCES_FILE = "user_prefs"
}
