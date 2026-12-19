package com.profins.core.data.instagram

import com.profins.core.data.auth.SessionStore
import com.profins.core.data.auth.StoredSession
import com.profins.core.domain.model.ApiResult
import com.profins.core.domain.model.InstagramError
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.model.InstagramProfile
import com.profins.core.domain.model.MediaPage
import com.profins.core.domain.model.ProfileContent
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.InstagramRepository
import com.profins.core.network.GraphApi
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
) : InstagramRepository {

    override suspend fun ownProfile(): ApiResult<ProfileContent> = call { session, bearer ->
        val id = session.account.instagramUserId
        val profile = graph.profile(id, bearer)
        val media = graph.media(id, bearer)
        ProfileContent(profile.toDomain(isOwn = true, fallbackUsername = session.account.username), media.toPage())
    }

    override suspend fun ownMedia(after: String?): ApiResult<MediaPage> = call { session, bearer ->
        graph.media(session.account.instagramUserId, bearer, after = after).toPage()
    }

    override suspend fun ownStories(): ApiResult<List<InstagramMedia>> = call { session, bearer ->
        graph.stories(session.account.instagramUserId, bearer).data.map { it.toDomain() }
    }

    override suspend fun discover(username: String, after: String?): ApiResult<ProfileContent> {
        val clean = username.trim().removePrefix("@").lowercase()
        if (!USERNAME.matches(clean)) return ApiResult.Failure(InstagramError.NotFoundOrNotProfessional)
        val own = store.session.first()?.account?.username?.lowercase()
        // Business Discovery kendi hesabını da döndürür, ama hikâyeler yalnızca kendi uçlarından gelir.
        if (clean == own) {
            return if (after == null) ownProfile() else call { session, bearer ->
                ProfileContent(ownProfileStub(session), graph.media(session.account.instagramUserId, bearer, after = after).toPage())
            }
        }
        return call(isDiscovery = true) { session, bearer ->
            val response = graph.businessDiscovery(
                session.account.instagramUserId,
                bearer,
                GraphApi.businessDiscoveryFields(clean, after),
            )
            val dto = response.businessDiscovery ?: throw DiscoveryMissing()
            ProfileContent(dto.toDomain(isOwn = false, fallbackUsername = clean), dto.media.toPage())
        }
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
        private val USERNAME = Regex("^[a-z0-9._]{1,30}$")
    }
}
