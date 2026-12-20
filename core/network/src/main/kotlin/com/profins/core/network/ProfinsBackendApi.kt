package com.profins.core.network

import com.profins.core.network.dto.ExchangeCodeBody
import com.profins.core.network.dto.RefreshTokenBody
import com.profins.core.network.dto.TokenDto
import retrofit2.http.Body
import retrofit2.http.POST

/** Profins FastAPI token servisi. App Secret gerektiren işlemler yalnızca burada yapılır. */
interface ProfinsBackendApi {
    @POST("auth/exchange")
    suspend fun exchangeCode(@Body body: ExchangeCodeBody): TokenDto

    @POST("auth/refresh")
    suspend fun refreshToken(@Body body: RefreshTokenBody): TokenDto

    /** Instagram girişi: kod -> uzun ömürlü (60 gün) Instagram token'ı. */
    @POST("auth/instagram/exchange")
    suspend fun exchangeInstagramCode(@Body body: ExchangeCodeBody): TokenDto

    @POST("auth/instagram/refresh")
    suspend fun refreshInstagramToken(@Body body: RefreshTokenBody): TokenDto
}
