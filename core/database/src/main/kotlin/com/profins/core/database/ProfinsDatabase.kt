package com.profins.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [FavoriteAccountEntity::class, DownloadEntity::class, RecentProfileEntity::class, ProfileCacheEntity::class],
    version = 5,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5)],
)
abstract class ProfinsDatabase : RoomDatabase() {
    abstract fun favoriteAccountDao(): FavoriteAccountDao

    abstract fun downloadDao(): DownloadDao

    abstract fun recentProfileDao(): RecentProfileDao

    abstract fun profileCacheDao(): ProfileCacheDao
}
