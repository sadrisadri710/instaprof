package com.profins.core.network

import com.profins.core.network.dto.BusinessDiscoveryResponse
import com.profins.core.network.dto.IgMediaListDto
import com.profins.core.network.dto.IgProfileDto
import com.profins.core.network.dto.InstagramMeDto
import com.profins.core.network.dto.PagesResponse
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

/** Meta Graph API (resmi). Token, Authorization başlığıyla gönderilir; URL'de görünmez. */
interface GraphApi {
    @GET("me/accounts")
    suspend fun pagesWithInstagramAccounts(
        @Header("Authorization") authorization: String,
        @Query("fields") fields: String = PAGE_FIELDS,
    ): PagesResponse

    /** Kullanıcının kendi profesyonel hesabı. */
    @GET("{igUserId}")
    suspend fun profile(
        @Path("igUserId") igUserId: String,
        @Header("Authorization") authorization: String,
        @Query("fields") fields: String = PROFILE_FIELDS,
    ): IgProfileDto

    @GET("{igUserId}/media")
    suspend fun media(
        @Path("igUserId") igUserId: String,
        @Header("Authorization") authorization: String,
        @Query("after") after: String? = null,
        @Query("limit") limit: Int = PAGE_SIZE,
        @Query("fields") fields: String = MEDIA_FIELDS,
    ): IgMediaListDto

    /** Kendi hesabın aktif (24 saatlik) hikâyeleri. Başkasının hikâyesi bu uçtan alınamaz. */
    @GET("{igUserId}/stories")
    suspend fun stories(
        @Path("igUserId") igUserId: String,
        @Header("Authorization") authorization: String,
        @Query("fields") fields: String = STORY_FIELDS,
    ): IgMediaListDto

    /** Business Discovery: başka bir profesyonel hesabın herkese açık profili ve gönderileri. */
    @GET("{igUserId}")
    suspend fun businessDiscovery(
        @Path("igUserId") igUserId: String,
        @Header("Authorization") authorization: String,
        @Query("fields") fields: String,
    ): BusinessDiscoveryResponse

    /** Instagram girişi: token'ın sahibi olan hesap (graph.instagram.com/me). */
    @GET("me")
    suspend fun instagramMe(
        @Header("Authorization") authorization: String,
        @Query("fields") fields: String = INSTAGRAM_ME_FIELDS,
    ): InstagramMeDto

    companion object {
        const val PAGE_SIZE = 24
        const val INSTAGRAM_ME_FIELDS = "user_id,username,name,profile_picture_url"
        const val PAGE_FIELDS = "id,name,instagram_business_account{id,username,name,profile_picture_url}"
        const val PROFILE_BASE_FIELDS =
            "id,username,name,biography,website,profile_picture_url,followers_count,follows_count,media_count"
        const val PROFILE_FIELDS = PROFILE_BASE_FIELDS
        const val CHILD_FIELDS = "id,media_type,media_url,thumbnail_url"
        const val MEDIA_FIELDS =
            "id,caption,media_type,media_product_type,media_url,thumbnail_url,permalink,timestamp,username,children{$CHILD_FIELDS}"
        const val STORY_FIELDS = "id,media_type,media_product_type,media_url,thumbnail_url,permalink,timestamp,username"

        fun bearer(token: String) = "Bearer $token"

        /** business_discovery.username(nasa){...,media.limit(24).after(X){...}} */
        fun businessDiscoveryFields(username: String, after: String? = null, limit: Int = PAGE_SIZE): String {
            val paging = buildString {
                append(".limit($limit)")
                if (after != null) append(".after($after)")
            }
            return "business_discovery.username($username){$PROFILE_BASE_FIELDS,media$paging{$MEDIA_FIELDS}}"
        }
    }
}
