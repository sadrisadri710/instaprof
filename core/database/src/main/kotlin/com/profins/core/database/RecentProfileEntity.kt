package com.profins.core.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Son görüntülenen profiller. Yalnızca cihazda tutulur, "Tüm verileri sil" ile silinir. */
@Entity(tableName = "recent_profiles")
data class RecentProfileEntity(
    @PrimaryKey val username: String,
    val name: String?,
    @ColumnInfo(name = "profile_picture_url") val profilePictureUrl: String?,
    @ColumnInfo(name = "viewed_at") val viewedAtEpochMillis: Long,
)

@Dao
interface RecentProfileDao {
    @Query("SELECT * FROM recent_profiles ORDER BY viewed_at DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<RecentProfileEntity>>

    @Upsert
    suspend fun upsert(entity: RecentProfileEntity)

    /** En yeni [keep] kayıt dışındakileri siler. */
    @Query("DELETE FROM recent_profiles WHERE username NOT IN (SELECT username FROM recent_profiles ORDER BY viewed_at DESC LIMIT :keep)")
    suspend fun trim(keep: Int)

    @Query("DELETE FROM recent_profiles")
    suspend fun deleteAll()
}
