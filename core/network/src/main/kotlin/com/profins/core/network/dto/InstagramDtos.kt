package com.profins.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class IgProfileDto(
    val id: String,
    val username: String? = null,
    val name: String? = null,
    val biography: String? = null,
    val website: String? = null,
    @SerialName("profile_picture_url") val profilePictureUrl: String? = null,
    @SerialName("followers_count") val followersCount: Long? = null,
    @SerialName("follows_count") val followsCount: Long? = null,
    @SerialName("media_count") val mediaCount: Long? = null,
    val media: IgMediaListDto? = null,
)

@Serializable
data class BusinessDiscoveryResponse(
    @SerialName("business_discovery") val businessDiscovery: IgProfileDto? = null,
    val id: String? = null,
)

@Serializable
data class IgMediaListDto(
    val data: List<IgMediaDto> = emptyList(),
    val paging: PagingDto? = null,
)

@Serializable
data class PagingDto(val cursors: CursorsDto? = null, val next: String? = null)

@Serializable
data class CursorsDto(val before: String? = null, val after: String? = null)

@Serializable
data class IgMediaDto(
    val id: String,
    val caption: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
    @SerialName("media_product_type") val mediaProductType: String? = null,
    @SerialName("media_url") val mediaUrl: String? = null,
    @SerialName("thumbnail_url") val thumbnailUrl: String? = null,
    val permalink: String? = null,
    val timestamp: String? = null,
    val username: String? = null,
    val children: ChildrenDto? = null,
)

@Serializable
data class ChildrenDto(val data: List<IgMediaDto> = emptyList())

@Serializable
data class GraphErrorEnvelope(val error: GraphErrorDto? = null)

@Serializable
data class GraphErrorDto(
    val message: String? = null,
    val type: String? = null,
    val code: Int? = null,
    @SerialName("error_subcode") val subcode: Int? = null,
)
