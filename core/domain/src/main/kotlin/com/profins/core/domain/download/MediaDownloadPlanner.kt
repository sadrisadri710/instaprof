package com.profins.core.domain.download

import com.profins.core.domain.model.DownloadRequest
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaKind
import com.profins.core.domain.model.MediaProductType
import com.profins.core.domain.model.MediaType

data class DownloadPlan(
    val requests: List<DownloadRequest>,
    /** API'nin dosya adresi vermediği öğeler (telifli ses, telif ihlali veya sahibi indirmeyi kapattı). */
    val unavailable: Int,
)

/** Instagram medyasını indirme isteklerine çevirir; carousel'in her öğesi ayrı bir dosyadır. */
object MediaDownloadPlanner {
    fun plan(media: InstagramMedia, highlightsAlbum: Boolean = false): DownloadPlan {
        val owner = media.ownerUsername
        if (media.kind == MediaKind.CAROUSEL && media.children.isNotEmpty()) {
            var unavailable = 0
            val requests = media.children.mapIndexedNotNull { index, child ->
                val url = child.mediaUrl?.takeIf(::isSafeUrl)
                if (url == null) {
                    unavailable++
                    null
                } else {
                    DownloadRequest(
                        mediaId = media.id,
                        sourceUrl = url,
                        type = child.type,
                        category = category(media.productType, child.type, highlightsAlbum),
                        variant = "item-${index + 1}",
                        ownerUsername = owner,
                    )
                }
            }
            return DownloadPlan(requests, unavailable)
        }
        val url = media.mediaUrl?.takeIf(::isSafeUrl) ?: return DownloadPlan(emptyList(), 1)
        val type = if (media.kind == MediaKind.VIDEO) MediaType.VIDEO else MediaType.IMAGE
        return DownloadPlan(
            listOf(DownloadRequest(media.id, url, type, category(media.productType, type, highlightsAlbum), ownerUsername = owner)),
            0,
        )
    }

    /** Yalnızca HTTPS adresleri indirilir (Graph API CDN adresleri her zaman HTTPS'tir). */
    fun isSafeUrl(url: String): Boolean = url.startsWith("https://", ignoreCase = true) && url.length > "https://".length

    fun category(product: MediaProductType, type: MediaType, highlightsAlbum: Boolean = false): MediaCategory = when {
        highlightsAlbum -> MediaCategory.HIGHLIGHTS
        product == MediaProductType.STORY -> MediaCategory.STORIES
        product == MediaProductType.REELS -> MediaCategory.REELS
        type == MediaType.VIDEO -> MediaCategory.VIDEOS
        else -> MediaCategory.PHOTOS
    }

    /** Profil fotoğrafı: API'nin verdiği en yüksek çözünürlük. Fotoğraf değişirse yeni dosya olarak kaydedilir. */
    fun profilePicture(username: String, url: String) = DownloadRequest(
        mediaId = "profile-picture-$username",
        sourceUrl = url,
        type = MediaType.IMAGE,
        category = MediaCategory.PHOTOS,
        variant = url.substringBefore('?').hashCode().toUInt().toString(16),
        ownerUsername = username,
    )
}
