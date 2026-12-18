package com.profins.core.network

import com.profins.core.network.dto.PagesResponse
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

/** Meta Graph API (resmi). Token, Authorization başlığıyla gönderilir; URL'de görünmez. */
interface GraphApi {
    @GET("me/accounts")
    suspend fun pagesWithInstagramAccounts(
        @Header("Authorization") authorization: String,
        @Query("fields") fields: String = PAGE_FIELDS,
    ): PagesResponse

    companion object {
        const val PAGE_FIELDS = "id,name,instagram_business_account{id,username,name,profile_picture_url}"

        fun bearer(token: String) = "Bearer $token"
    }
}
