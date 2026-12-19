package com.profins.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY created_at DESC, id DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads")
    suspend fun getAll(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE id = :id")
    fun observe(id: Long): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun get(id: Long): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE media_id = :mediaId AND variant = :variant")
    suspend fun find(mediaId: String, variant: String): DownloadEntity?

    @Insert
    suspend fun insert(entity: DownloadEntity): Long

    @Update
    suspend fun update(entity: DownloadEntity)

    @Query("UPDATE downloads SET bytes_downloaded = :done, total_bytes = :total, status = 'RUNNING' WHERE id = :id")
    suspend fun updateProgress(id: Long, done: Long, total: Long?)

    @Query("UPDATE downloads SET status = :status, error = :error WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, error: String?)

    @Query(
        "UPDATE downloads SET status = 'COMPLETED', error = NULL, local_uri = :uri, display_name = :name, " +
            "bytes_downloaded = :bytes, total_bytes = :bytes, completed_at = :completedAt WHERE id = :id",
    )
    suspend fun markCompleted(id: Long, uri: String, name: String, bytes: Long, completedAt: Long)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM downloads")
    suspend fun deleteAll()
}
