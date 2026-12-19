package com.profins.core.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert

/**
 * Son açılan profillerin ilk sayfası (Graph API yanıtı, JSON). Çevrimdışıyken ve açılışta anında göstermek için.
 * Yalnızca cihazda tutulur; "Tüm verileri sil" ile silinir.
 */
@Entity(tableName = "profile_cache")
data class ProfileCacheEntity(
    @PrimaryKey val username: String,
    val payload: String,
    @ColumnInfo(name = "is_own") val isOwn: Boolean,
    @ColumnInfo(name = "cached_at") val cachedAtEpochMillis: Long,
)

@Dao
interface ProfileCacheDao {
    @Query("SELECT * FROM profile_cache WHERE username = :username")
    suspend fun get(username: String): ProfileCacheEntity?

    @Upsert
    suspend fun upsert(entity: ProfileCacheEntity)

    @Query("DELETE FROM profile_cache WHERE username NOT IN (SELECT username FROM profile_cache ORDER BY cached_at DESC LIMIT :keep)")
    suspend fun trim(keep: Int)

    @Query("DELETE FROM profile_cache")
    suspend fun deleteAll()
}
