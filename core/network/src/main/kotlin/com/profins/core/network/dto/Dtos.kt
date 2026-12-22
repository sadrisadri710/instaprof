package com.profins.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ExchangeCodeBody(val code: String)

@Serializable
data class RefreshTokenBody(@SerialName("access_token") val accessToken: String)

@Serializable
data class TokenDto(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String = "bearer",
    @SerialName("expires_in") val expiresIn: Long? = null,
)

@Serializable
data class PagesResponse(val data: List<PageDto> = emptyList())

@Serializable
data class PageDto(
    val id: String,
    val name: String? = null,
    @SerialName("instagram_business_account") val instagramAccount: InstagramAccountDto? = null,
)

@Serializable
data class InstagramAccountDto(
    val id: String,
    val username: String? = null,
    val name: String? = null,
    @SerialName("profile_picture_url") val profilePictureUrl: String? = null,
)

/** graph.instagram.com/me: user_id, profesyonel hesabın Instagram kimliğidir (id uygulamaya özeldir). */
@Serializable
data class InstagramMeDto(
    val id: String? = null,
    @SerialName("user_id") val userId: String? = null,
    val username: String? = null,
    val name: String? = null,
    @SerialName("profile_picture_url") val profilePictureUrl: String? = null,
)
