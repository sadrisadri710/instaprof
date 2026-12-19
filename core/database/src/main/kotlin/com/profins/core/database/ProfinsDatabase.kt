package com.profins.core.database

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [FavoriteAccountEntity::class, DownloadEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class ProfinsDatabase : RoomDatabase() {
    abstract fun favoriteAccountDao(): FavoriteAccountDao

    abstract fun downloadDao(): DownloadDao
}
