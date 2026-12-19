package com.profins.core.data.instagram

import com.profins.core.domain.model.InstagramError
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.model.InstagramMediaChild
import com.profins.core.domain.model.InstagramProfile
import com.profins.core.domain.model.MediaKind
import com.profins.core.domain.model.MediaPage
import com.profins.core.domain.model.MediaProductType
import com.profins.core.domain.model.MediaType
import com.profins.core.network.dto.GraphErrorEnvelope
import com.profins.core.network.dto.IgMediaDto
import com.profins.core.network.dto.IgMediaListDto
import com.profins.core.network.dto.IgProfileDto
import kotlinx.serialization.json.Json

internal fun IgProfileDto.toDomain(isOwn: Boolean, fallbackUsername: String) = InstagramProfile(
    id = id,
    username = username ?: fallbackUsername,
    name = name,
    biography = biography,
    website = website,
    profilePictureUrl = profilePictureUrl,
    followersCount = followersCount,
    followsCount = followsCount,
    mediaCount = mediaCount,
    isOwnAccount = isOwn,
)

internal fun IgMediaListDto?.toPage(): MediaPage {
    if (this == null) return MediaPage(emptyList(), null)
    // Meta, son sayfada da "after" imleci döndürebilir; sonraki sayfa yalnızca "next" varsa vardır.
    val next = paging?.takeIf { it.next != null }?.cursors?.after
    return MediaPage(data.map { it.toDomain() }, next)
}

internal fun IgMediaDto.toDomain() = InstagramMedia(
    id = id,
    kind = when (mediaType?.uppercase()) {
        "VIDEO" -> MediaKind.VIDEO
        "CAROUSEL_ALBUM" -> MediaKind.CAROUSEL
        else -> MediaKind.IMAGE
    },
    productType = when (mediaProductType?.uppercase()) {
        "FEED" -> MediaProductType.FEED
        "REELS" -> MediaProductType.REELS
        "STORY" -> MediaProductType.STORY
        "AD" -> MediaProductType.AD
        else -> MediaProductType.UNKNOWN
    },
    mediaUrl = mediaUrl,
    thumbnailUrl = thumbnailUrl,
    permalink = permalink,
    caption = caption,
    timestamp = timestamp,
    ownerUsername = username,
    children = children?.data.orEmpty().map {
        InstagramMediaChild(
            id = it.id,
            type = if (it.mediaType.equals("VIDEO", ignoreCase = true)) MediaType.VIDEO else MediaType.IMAGE,
            mediaUrl = it.mediaUrl,
            thumbnailUrl = it.thumbnailUrl,
        )
    },
)

private val errorJson = Json { ignoreUnknownKeys = true }

/**
 * Graph API hata gövdesini alana özgü hataya çevirir.
 * https://developers.facebook.com/docs/graph-api/guides/error-handling
 */
internal fun mapGraphError(httpCode: Int, body: String?, isDiscovery: Boolean): InstagramError {
    val error = body?.let { runCatching { errorJson.decodeFromString(GraphErrorEnvelope.serializer(), it).error }.getOrNull() }
    val code = error?.code
    return when {
        code == 190 || code == 102 -> InstagramError.SessionExpired
        code in RATE_LIMIT_CODES || httpCode == 429 -> InstagramError.RateLimited
        code == 10 || (code != null && code in 200..299) -> InstagramError.PermissionMissing
        // Business Discovery, kişisel/olmayan/yaş kısıtlı hesaplarda 100 (subcode 2207013) veya 110 döndürür.
        isDiscovery && (code == 100 || code == 110 || httpCode == 404) -> InstagramError.NotFoundOrNotProfessional
        httpCode == 401 -> InstagramError.SessionExpired
        else -> InstagramError.Unknown(error?.message ?: "HTTP $httpCode")
    }
}

private val RATE_LIMIT_CODES = setOf(4, 17, 32, 613, 80002)
