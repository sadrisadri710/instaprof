package com.profins.core.data.instagram

import com.profins.core.data.auth.SessionStore
import com.profins.core.data.auth.StoredSession
import com.profins.core.data.TimeSource
import com.profins.core.database.ProfileCacheDao
import com.profins.core.database.ProfileCacheEntity
import com.profins.core.domain.model.ApiResult
import com.profins.core.domain.model.CachedProfile
import com.profins.core.network.dto.IgProfileDto
import kotlinx.serialization.json.Json
import com.profins.core.domain.model.InstagramError
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.model.InstagramProfile
import com.profins.core.domain.model.MediaPage
import com.profins.core.domain.model.ProfileContent
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.InstagramRepository
import com.profins.core.network.GraphApi
import com.profins.core.network.di.InstagramGraph
import com.profins.core.domain.model.LoginProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InstagramRepositoryImpl @Inject constructor(
    private val graph: GraphApi,
    private val store: SessionStore,
    private val auth: AuthRepository,
    private val cache: ProfileCacheDao,
    private val time: TimeSource,
    @InstagramGraph private val instagramGraph: GraphApi,
) : InstagramRepository {
    private val json = Json { ignoreUnknownKeys = true }

    /** Facebook girişi graph.facebook.com/{ig-id}, Instagram girişi graph.instagram.com/me kullanır. */
    private fun StoredSession.api(): GraphApi =
        if (account.provider == LoginProvider.INSTAGRAM) instagramGraph else graph

    private fun StoredSession.ownId(): String =
        if (account.provider == LoginProvider.INSTAGRAM) "me" else account.instagramUserId

    override suspend fun ownProfile(): ApiResult<ProfileContent> = call { session, bearer ->
        val id = session.ownId()
        val api = session.api()
        val profile = api.profile(id, bearer)
        val media = api.media(id, bearer)
        saveCache(session.account.username, profile.copy(media = media), isOwn = true)
        ProfileContent(profile.toDomain(isOwn = true, fallbackUsername = session.account.username), media.toPage())
    }

    override suspend fun ownMedia(after: String?): ApiResult<MediaPage> = call { session, bearer ->
        session.api().media(session.ownId(), bearer, after = after).toPage()
    }

    override suspend fun ownStories(): ApiResult<List<InstagramMedia>> = call { session, bearer ->
        session.api().stories(session.ownId(), bearer).data.map { it.toDomain() }
    }

    override suspend fun discover(username: String, after: String?): ApiResult<ProfileContent> {
        val clean = username.trim().removePrefix("@").lowercase()
        if (!USERNAME.matches(clean)) return ApiResult.Failure(InstagramError.NotFoundOrNotProfessional)
        val own = store.session.first()?.account?.username?.lowercase()
        // Business Discovery kendi hesabını da döndürür, ama hikâyeler yalnızca kendi uçlarından gelir.
        if (clean == own) {
            return if (after == null) ownProfile() else call { session, bearer ->
                ProfileContent(ownProfileStub(session), session.api().media(session.ownId(), bearer, after = after).toPage())
            }
        }
        if (store.session.first()?.account?.canDiscover == false) {
            return ApiResult.Failure(InstagramError.RequiresFacebookLogin)
        }
        return call(isDiscovery = true) { session, bearer ->
            val response = graph.businessDiscovery(
                session.account.instagramUserId,
                bearer,
                GraphApi.businessDiscoveryFields(clean, after),
            )
            val dto = response.businessDiscovery ?: throw DiscoveryMissing()
            if (after == null) saveCache(clean, dto, isOwn = false)
            ProfileContent(dto.toDomain(isOwn = false, fallbackUsername = clean), dto.media.toPage())
        }
    }

    override suspend fun cachedProfile(username: String): CachedProfile? {
        val key = username.trim().removePrefix("@").lowercase()
        val entity = cache.get(key) ?: return null
        val dto = runCatching { json.decodeFromString(IgProfileDto.serializer(), entity.payload) }.getOrNull() ?: return null
        return CachedProfile(ProfileContent(dto.toDomain(entity.isOwn, key), dto.media.toPage()), entity.cachedAtEpochMillis)
    }

    override suspend fun clearCache() = cache.deleteAll()

    private suspend fun saveCache(username: String, dto: IgProfileDto, isOwn: Boolean) {
        val payload = json.encodeToString(IgProfileDto.serializer(), dto)
        cache.upsert(ProfileCacheEntity(username.lowercase(), payload, isOwn, time.nowEpochSeconds() * 1000))
        cache.trim(MAX_CACHED_PROFILES)
    }

    private fun ownProfileStub(session: StoredSession) = session.account.let {
        InstagramProfile(
            id = it.instagramUserId, username = it.username, name = it.name, biography = null, website = null,
            profilePictureUrl = it.profilePictureUrl, followersCount = null, followsCount = null, mediaCount = null,
            isOwnAccount = true,
        )
    }

    private suspend fun <T> call(
        isDiscovery: Boolean = false,
        block: suspend (StoredSession, String) -> T,
    ): ApiResult<T> {
        auth.refreshTokenIfNeeded()
        val session = store.session.first() ?: return ApiResult.Failure(InstagramError.NotSignedIn)
        return try {
            ApiResult.Success(block(session, GraphApi.bearer(session.token.accessToken)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
            val error = mapGraphError(e.code(), body, isDiscovery)
            if (error == InstagramError.SessionExpired) auth.signOut()
            ApiResult.Failure(error)
        } catch (_: DiscoveryMissing) {
            ApiResult.Failure(InstagramError.NotFoundOrNotProfessional)
        } catch (_: IOException) {
            ApiResult.Failure(InstagramError.Network)
        } catch (e: kotlinx.serialization.SerializationException) {
            ApiResult.Failure(InstagramError.Unknown(e.message))
        }
    }

    private class DiscoveryMissing : RuntimeException()

    companion object {
        private const val MAX_CACHED_PROFILES = 50
        private val USERNAME = Regex("^[a-z0-9._]{1,30}$")
    }
}
