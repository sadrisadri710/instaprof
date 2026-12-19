package com.profins.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_accounts")
data class FavoriteAccountEntity(
    @PrimaryKey val username: String,
    @ColumnInfo(name = "display_name") val displayName: String?,
    @ColumnInfo(name = "profile_picture_url") val profilePictureUrl: String?,
    @ColumnInfo(name = "notifications_enabled") val notificationsEnabled: Boolean = true,
    @ColumnInfo(name = "auto_save_enabled") val autoSaveEnabled: Boolean = false,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "added_at") val addedAtEpochMillis: Long,
    @ColumnInfo(name = "last_seen_media_id") val lastSeenMediaId: String? = null,
    @ColumnInfo(name = "last_checked_at") val lastCheckedAtEpochMillis: Long? = null,
)
