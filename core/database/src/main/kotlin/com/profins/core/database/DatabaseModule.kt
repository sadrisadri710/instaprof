package com.profins.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ProfinsDatabase =
        Room.databaseBuilder(context, ProfinsDatabase::class.java, "profins.db").build()

    @Provides
    fun provideFavoriteAccountDao(db: ProfinsDatabase): FavoriteAccountDao = db.favoriteAccountDao()

    @Provides
    fun provideDownloadDao(db: ProfinsDatabase): DownloadDao = db.downloadDao()

    @Provides
    fun provideRecentProfileDao(db: ProfinsDatabase): RecentProfileDao = db.recentProfileDao()

    @Provides
    fun provideProfileCacheDao(db: ProfinsDatabase): ProfileCacheDao = db.profileCacheDao()
}
