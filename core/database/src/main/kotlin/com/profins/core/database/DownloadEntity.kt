package com.profins.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Durum ve hata alanları domain enum adlarıyla (ör. "COMPLETED") saklanır. */
@Entity(
    tableName = "downloads",
    indices = [
        Index(value = ["media_id", "variant"], unique = true),
        Index(value = ["status"]),
    ],
)
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "media_id") val mediaId: String,
    val variant: String,
    @ColumnInfo(name = "source_url") val sourceUrl: String,
    @ColumnInfo(name = "media_type") val mediaType: String,
    val category: String,
    val status: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "owner_username") val ownerUsername: String?,
    @ColumnInfo(name = "bytes_downloaded") val bytesDownloaded: Long = 0,
    @ColumnInfo(name = "total_bytes") val totalBytes: Long? = null,
    @ColumnInfo(name = "local_uri") val localUri: String? = null,
    val error: String? = null,
    @ColumnInfo(name = "created_at") val createdAtEpochMillis: Long,
    @ColumnInfo(name = "completed_at") val completedAtEpochMillis: Long? = null,
)
