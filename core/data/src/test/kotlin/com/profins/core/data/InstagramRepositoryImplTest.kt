package com.profins.core.data

import com.profins.core.data.auth.AuthRepositoryImpl
import com.profins.core.data.auth.FacebookLoginUrlBuilder
import com.profins.core.domain.model.LoginProvider
import com.profins.core.data.auth.InstagramLoginUrlBuilder
import com.profins.core.data.auth.StoredSession
import com.profins.core.data.instagram.InstagramRepositoryImpl
import com.profins.core.data.instagram.mapGraphError
import com.profins.core.domain.model.ApiResult
import com.profins.core.domain.model.AuthToken
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.InstagramError
import com.profins.core.domain.model.MediaKind
import com.profins.core.domain.model.MediaProductType
import com.profins.core.domain.model.ProfileContent
import com.profins.core.network.AppConfig
import com.profins.core.network.dto.BusinessDiscoveryResponse
import com.profins.core.network.dto.ChildrenDto
import com.profins.core.network.dto.CursorsDto
import com.profins.core.network.dto.IgMediaDto
import com.profins.core.network.dto.IgMediaListDto
import com.profins.core.network.dto.IgProfileDto
import com.profins.core.network.dto.PagingDto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.profins.core.database.ProfinsDatabase
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class InstagramRepositoryImplTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), ProfinsDatabase::class.java)
        .allowMainThreadQueries()
        .build()

    private val config = AppConfig("123", "https://api.profins.test/", "v27.0")
    private val time = FakeTime()
    private val store = FakeSessionStore()
    private val graph = FakeGraph()
    private val igGraph = FakeGraph()
    private val auth = AuthRepositoryImpl(
        config, FakeBackend(), graph, store, FacebookLoginUrlBuilder(config), time, igGraph, InstagramLoginUrlBuilder(config),
    )
    private val repo = InstagramRepositoryImpl(graph, store, auth, db.profileCacheDao(), time, igGraph)

    private suspend fun signInWithInstagram() = store.save(
        StoredSession(
            AuthToken("igtok", time.now + 30L * 86_400),
            ConnectedAccount("1784ig", "atolye", null, null, null, LoginProvider.INSTAGRAM),
        ),
    )

    @Test
    fun `instagram session reads own profile from instagram graph`() = runTest {
        signInWithInstagram()
        val result = repo.ownProfile()
        assertTrue(result is ApiResult.Success)
        assertEquals(listOf("me"), igGraph.profileIds)
        assertTrue(graph.profileIds.isEmpty())
        assertEquals("Bearer igtok", igGraph.lastAuthorization)
    }

    @Test
    fun `instagram session cannot discover other accounts`() = runTest {
        signInWithInstagram()
        assertEquals(ApiResult.Failure(InstagramError.RequiresFacebookLogin), repo.discover("nasa"))
        assertTrue(graph.discoveryFields.isEmpty())
        assertTrue(igGraph.discoveryFields.isEmpty())
    }

    @After fun tearDown() = db.close()

    private suspend fun signIn() = store.save(
        StoredSession(AuthToken("tok", time.now + 30L * 86_400), ConnectedAccount("17841", "profins", "Profins", null, null)),
    )

    private fun httpError(code: Int, body: String) = HttpException(Response.error<Any>(code, body.toResponseBody()))

    @Test
    fun `not signed in is reported without a network call`() = runTest {
        assertEquals(ApiResult.Failure(InstagramError.NotSignedIn), repo.discover("nasa"))
        assertTrue(graph.discoveryFields.isEmpty())
    }

    @Test
    fun `discover maps profile, media and next cursor`() = runTest {
        signIn()
        graph.discoveryResult = {
            BusinessDiscoveryResponse(
                IgProfileDto(
                    id = "99", username = "nasa", name = "NASA", followersCount = 1000,
                    media = IgMediaListDto(
                        listOf(
                            IgMediaDto("m1", mediaType = "CAROUSEL_ALBUM", mediaProductType = "FEED",
                                children = ChildrenDto(listOf(IgMediaDto("c1", mediaType = "VIDEO", mediaUrl = "https://v")))),
                            IgMediaDto("m2", mediaType = "VIDEO", mediaProductType = "REELS", mediaUrl = null),
                        ),
                        PagingDto(CursorsDto(after = "CUR"), next = "https://graph/next"),
                    ),
                ),
            )
        }
        val result = repo.discover("@NASA") as ApiResult.Success<ProfileContent>
        assertEquals("nasa", result.value.profile.username)
        assertEquals(false, result.value.profile.isOwnAccount)
        assertEquals(MediaKind.CAROUSEL, result.value.media.items[0].kind)
        assertEquals(1, result.value.media.items[0].children.size)
        assertEquals(MediaProductType.REELS, result.value.media.items[1].productType)
        assertEquals("CUR", result.value.media.nextCursor)
        assertTrue(graph.discoveryFields.single().startsWith("business_discovery.username(nasa)"))
    }

    @Test
    fun `last page has no cursor even if after is present`() = runTest {
        signIn()
        graph.discoveryResult = {
            BusinessDiscoveryResponse(IgProfileDto("9", "x", media = IgMediaListDto(emptyList(), PagingDto(CursorsDto(after = "Z")))))
        }
        assertNull((repo.discover("x") as ApiResult.Success).value.media.nextCursor)
    }

    @Test
    fun `invalid username never reaches the api`() = runTest {
        signIn()
        assertEquals(ApiResult.Failure(InstagramError.NotFoundOrNotProfessional), repo.discover("bad name!"))
        assertTrue(graph.discoveryFields.isEmpty())
    }

    @Test
    fun `own username uses own endpoints and is marked own`() = runTest {
        signIn()
        val result = repo.discover("Profins") as ApiResult.Success
        assertTrue(result.value.profile.isOwnAccount)
        assertTrue(graph.discoveryFields.isEmpty())
    }

    @Test
    fun `graph errors are mapped and invalid token signs out`() = runTest {
        signIn()
        graph.discoveryResult = { throw httpError(400, """{"error":{"code":110,"message":"Invalid user id"}}""") }
        assertEquals(ApiResult.Failure(InstagramError.NotFoundOrNotProfessional), repo.discover("ghost"))

        graph.discoveryResult = { throw IOException() }
        assertEquals(ApiResult.Failure(InstagramError.Network), repo.discover("ghost"))

        graph.discoveryResult = { throw httpError(400, """{"error":{"code":190,"message":"expired"}}""") }
        assertEquals(ApiResult.Failure(InstagramError.SessionExpired), repo.discover("ghost"))
        assertNull(store.session.first())
    }

    @Test
    fun `error codes map to domain errors`() {
        assertEquals(InstagramError.RateLimited, mapGraphError(400, """{"error":{"code":4}}""", false))
        assertEquals(InstagramError.RateLimited, mapGraphError(429, null, false))
        assertEquals(InstagramError.PermissionMissing, mapGraphError(403, """{"error":{"code":10}}""", false))
        assertEquals(InstagramError.PermissionMissing, mapGraphError(403, """{"error":{"code":200}}""", true))
        assertEquals(InstagramError.SessionExpired, mapGraphError(401, "not json", false))
        assertEquals(InstagramError.NotFoundOrNotProfessional, mapGraphError(400, """{"error":{"code":100}}""", true))
        assertTrue(mapGraphError(400, """{"error":{"code":100,"message":"bad"}}""", false) is InstagramError.Unknown)
    }

    @Test
    fun `first page is cached for offline use and cleared on demand`() = runTest {
        signIn()
        graph.discoveryResult = {
            BusinessDiscoveryResponse(
                IgProfileDto("9", "nasa", "NASA", media = IgMediaListDto(listOf(IgMediaDto("m1", mediaType = "IMAGE", mediaUrl = "https://v")))),
            )
        }
        assertNull(repo.cachedProfile("nasa"))
        repo.discover("nasa")
        graph.discoveryResult = { throw IOException() }
        assertEquals(ApiResult.Failure(InstagramError.Network), repo.discover("nasa"))

        val cached = repo.cachedProfile("@NASA")!!
        assertEquals("NASA", cached.content.profile.name)
        assertEquals(listOf("m1"), cached.content.media.items.map { it.id })
        assertEquals(time.now * 1000, cached.cachedAtEpochMillis)

        repo.clearCache()
        assertNull(repo.cachedProfile("nasa"))
    }
}
