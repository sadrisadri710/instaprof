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

    @Upsert
    suspend fun upsertAll(entities: List<FavoriteAccountEntity>)

    @Query("SELECT * FROM favorite_accounts ORDER BY sort_order ASC, added_at ASC")
    suspend fun getAll(): List<FavoriteAccountEntity>

    @Query("UPDATE favorite_accounts SET notifications_enabled = :enabled WHERE username = :username")
    suspend fun setNotifications(username: String, enabled: Boolean)

    @Query("UPDATE favorite_accounts SET auto_save_enabled = :enabled WHERE username = :username")
    suspend fun setAutoSave(username: String, enabled: Boolean)

    @Query("UPDATE favorite_accounts SET last_seen_media_id = :lastSeen, last_checked_at = :checkedAt WHERE username = :username")
    suspend fun markChecked(username: String, lastSeen: String?, checkedAt: Long)

    @Query("DELETE FROM favorite_accounts WHERE username = :username")
    suspend fun delete(username: String)

    @Query("DELETE FROM favorite_accounts")
    suspend fun deleteAll()
}
