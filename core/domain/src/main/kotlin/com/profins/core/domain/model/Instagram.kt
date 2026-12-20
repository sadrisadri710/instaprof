package com.profins.core.domain.model

data class InstagramProfile(
    val id: String,
    val username: String,
    val name: String?,
    val biography: String?,
    val website: String?,
    val profilePictureUrl: String?,
    val followersCount: Long?,
    val followsCount: Long?,
    val mediaCount: Long?,
    /** Bağlı (giriş yapılan) hesap mı? Hikâyeler yalnızca bunda görünür. */
    val isOwnAccount: Boolean,
)

enum class MediaKind { IMAGE, VIDEO, CAROUSEL }

enum class MediaProductType { FEED, REELS, STORY, AD, UNKNOWN }

data class InstagramMediaChild(
    val id: String,
    val type: MediaType,
    /** Telifli ses, telif ihlali veya sahibi indirmeyi kapattıysa API boş döndürür. */
    val mediaUrl: String?,
    val thumbnailUrl: String?,
)

data class InstagramMedia(
    val id: String,
    val kind: MediaKind,
    val productType: MediaProductType,
    val mediaUrl: String?,
    val thumbnailUrl: String?,
    val permalink: String?,
    val caption: String?,
    val timestamp: String?,
    val ownerUsername: String?,
    val children: List<InstagramMediaChild> = emptyList(),
) {
    /** Izgarada gösterilecek önizleme. */
    val previewUrl: String?
        get() = thumbnailUrl ?: mediaUrl ?: children.firstOrNull()?.let { it.thumbnailUrl ?: it.mediaUrl }

    val isVideo: Boolean get() = kind == MediaKind.VIDEO
}

data class MediaPage(val items: List<InstagramMedia>, val nextCursor: String?)

data class ProfileContent(val profile: InstagramProfile, val media: MediaPage)

data class CachedProfile(val content: ProfileContent, val cachedAtEpochMillis: Long)

sealed interface InstagramError {
    /** Hesap bağlı değil; arama ve profil için Facebook ile giriş gerekir. */
    data object NotSignedIn : InstagramError

    /** Hesap yok, kişisel hesap ya da yaş kısıtlı: Business Discovery yalnızca profesyonel hesapları döndürür. */
    data object NotFoundOrNotProfessional : InstagramError

    /** Instagram ile giriş yapıldı; başka hesapları görmek için Facebook ile bağlanmak gerekir. */
    data object RequiresFacebookLogin : InstagramError

    /** Meta'nın saatlik istek sınırı doldu. */
    data object RateLimited : InstagramError

    /** Token geçersiz (izin kaldırıldı veya şifre değişti): yeniden bağlanmak gerekir. */
    data object SessionExpired : InstagramError

    /** Uygulamanın bu izni yok (ör. App Review onayı bekleniyor). */
    data object PermissionMissing : InstagramError

    data object Network : InstagramError

    data class Unknown(val message: String?) : InstagramError
}

sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>

    data class Failure(val error: InstagramError) : ApiResult<Nothing>
}

data class RecentProfile(
    val username: String,
    val name: String?,
    val profilePictureUrl: String?,
    val viewedAtEpochMillis: Long,
)
