package com.profins.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [FavoriteAccountEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class ProfinsDatabase : RoomDatabase() {
    abstract fun favoriteAccountDao(): FavoriteAccountDao
}
