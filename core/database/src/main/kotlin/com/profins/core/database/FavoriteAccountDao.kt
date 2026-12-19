package com.profins.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteAccountDao {
    @Query("SELECT * FROM favorite_accounts ORDER BY sort_order ASC, added_at ASC")
    fun observeAll(): Flow<List<FavoriteAccountEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_accounts WHERE username = :username)")
    fun observeExists(username: String): Flow<Boolean>

    @Query("SELECT COALESCE(MAX(sort_order), -1) FROM favorite_accounts")
    suspend fun maxSortOrder(): Int

    @Query("SELECT * FROM favorite_accounts WHERE username = :username")
    suspend fun find(username: String): FavoriteAccountEntity?

    @Upsert
    suspend fun upsert(entity: FavoriteAccountEntity)

    @Query("DELETE FROM favorite_accounts WHERE username = :username")
    suspend fun delete(username: String)

    @Query("DELETE FROM favorite_accounts")
    suspend fun deleteAll()
}
