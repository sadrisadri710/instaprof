package com.profins.core.domain.model

/** Facebook Login ile bağlanan Instagram profesyonel hesabı. */
data class ConnectedAccount(
    val instagramUserId: String,
    val username: String,
    val name: String?,
    val profilePictureUrl: String?,
    val facebookPageName: String?,
)
