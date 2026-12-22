package com.profins.core.network.di

import com.profins.core.network.AppConfig
import com.profins.core.network.BuildConfig
import com.profins.core.network.GraphApi
import com.profins.core.network.ProfinsBackendApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideAppConfig(): AppConfig = AppConfig.fromBuildConfig()

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideOkHttp(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                        redactHeader("Authorization")
                    },
                )
            }
        }
        .build()

    @Provides
    @Singleton
    fun provideBackendApi(config: AppConfig, client: OkHttpClient, json: Json): ProfinsBackendApi =
        retrofit(config.backendBaseUrl, client, json).create(ProfinsBackendApi::class.java)

    @Provides
    @Singleton
    fun provideGraphApi(config: AppConfig, client: OkHttpClient, json: Json): GraphApi =
        retrofit(config.graphVersionedBaseUrl, client, json).create(GraphApi::class.java)

    /** graph.instagram.com: Instagram girişiyle alınan token'lar yalnızca bu sunucuda geçerli. */
    @Provides
    @Singleton
    @InstagramGraph
    fun provideInstagramGraphApi(config: AppConfig, client: OkHttpClient, json: Json): GraphApi =
        retrofit(config.instagramGraphVersionedBaseUrl, client, json).create(GraphApi::class.java)

    fun retrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
