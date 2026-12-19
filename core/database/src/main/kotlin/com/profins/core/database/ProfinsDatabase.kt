package com.profins.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [FavoriteAccountEntity::class, DownloadEntity::class, RecentProfileEntity::class],
    version = 4,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)],
)
abstract class ProfinsDatabase : RoomDatabase() {
    abstract fun favoriteAccountDao(): FavoriteAccountDao

    abstract fun downloadDao(): DownloadDao

    abstract fun recentProfileDao(): RecentProfileDao
}
