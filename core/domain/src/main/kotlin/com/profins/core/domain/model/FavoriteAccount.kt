package com.profins.core.domain.model

data class FavoriteAccount(
    val username: String,
    val displayName: String?,
    val profilePictureUrl: String?,
    val notificationsEnabled: Boolean,
    val autoSaveEnabled: Boolean,
    val sortOrder: Int,
)
