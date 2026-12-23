package com.profins.core.data

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import app.cash.turbine.test
import com.profins.core.data.auth.AuthRepositoryImpl
import com.profins.core.data.auth.FacebookLoginUrlBuilder
import com.profins.core.data.auth.InstagramLoginUrlBuilder
import com.profins.core.domain.model.LoginProvider
import com.profins.core.data.auth.StoredSession
import com.profins.core.domain.model.AuthError
import com.profins.core.domain.model.AuthRedirect
import com.profins.core.domain.model.AuthResult
import com.profins.core.domain.model.AuthToken
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.LoginProgress
import com.profins.core.domain.model.SessionState
import com.profins.core.network.AppConfig
import com.profins.core.network.dto.InstagramAccountDto
import com.profins.core.network.dto.PageDto
import com.profins.core.network.dto.PagesResponse
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class AuthRepositoryImplTest {
    private val config = AppConfig("123", "https://api.profins.test/", "v27.0")
    private val time = FakeTime()
    private val store = FakeSessionStore()
    private val backend = FakeBackend()
    private val graph = FakeGraph(
        PagesResponse(
            listOf(
                PageDto("p0", "Bos sayfa"),
                PageDto("p1", "Profins Sayfa", InstagramAccountDto("1784", "profins", "Profins", "https://img")),
            ),
        ),
    )

    private val igGraph = FakeGraph()

    private fun repo(cfg: AppConfig = config) =
        AuthRepositoryImpl(cfg, backend, graph, store, FacebookLoginUrlBuilder(cfg), time, igGraph, InstagramLoginUrlBuilder(cfg))

    @Test
    fun `instagram login is refused without instagram app id`() = runTest {
        val result = repo().createLoginRequest(LoginProvider.INSTAGRAM)
        assertEquals(AuthResult.Failure(AuthError.NotConfigured), result)
        assertEquals(false, repo().isProviderAvailable(LoginProvider.INSTAGRAM))
        assertEquals(true, repo(config.copy(instagramAppId = "999")).isProviderAvailable(LoginProvider.INSTAGRAM))
    }

    @Test
    fun `instagram login builds instagram url and stores instagram session`() = runTest {
        val cfg = config.copy(instagramAppId = "999")
        val repo = repo(cfg)
        val request = (repo.createLoginRequest(LoginProvider.INSTAGRAM) as AuthResult.Success).value
        assertTrue(request.url.startsWith("https://www.instagram.com/oauth/authorize?client_id=999"))
        assertTrue(request.url.contains("redirect_uri=https%3A%2F%2Fapi.profins.test%2Fauth%2Finstagram%2Fcallback"))
        assertTrue(request.url.contains("scope=instagram_business_basic"))

        val result = repo.completeLogin(AuthRedirect("abc#_", request.state, null))

        val account = ConnectedAccount("1784ig", "atolye", "Atölye", null, null, LoginProvider.INSTAGRAM)
        assertEquals(AuthResult.Success(account), result)
        assertEquals(listOf("abc"), backend.instagramExchanges)
        assertEquals(0, backend.exchangeCalls)
        assertEquals("Bearer ig-long-abc", igGraph.lastAuthorization)
        assertNull(graph.lastAuthorization) // Facebook Graph'a hiç gidilmedi
        assertEquals("ig-long-abc", store.state.value?.token?.accessToken)
    }

    @Test
    fun `instagram session refreshes through instagram endpoint`() = runTest {
        val account = ConnectedAccount("1784ig", "atolye", null, null, null, LoginProvider.INSTAGRAM)
        store.save(StoredSession(AuthToken("old", time.now + 3L * 86_400), account))
        repo().refreshTokenIfNeeded()
        assertEquals(1, backend.instagramRefreshes)
        assertEquals("ig-fresh-old", store.state.value?.token?.accessToken)
    }

    private suspend fun AuthRepositoryImpl.startState(): String =
        (createLoginRequest() as AuthResult.Success).value.state

    @Test
    fun `login request is refused when not configured`() = runTest {
        val result = repo(config.copy(metaAppId = "")).createLoginRequest()
        assertEquals(AuthResult.Failure(AuthError.NotConfigured), result)
    }

    @Test
    fun `happy path stores encrypted session and signs in`() = runTest {
        val repo = repo()
        val state = repo.startState()
        val result = repo.completeLogin(AuthRedirect("code1", state, null))

        val account = ConnectedAccount("1784", "profins", "Profins", "https://img", "Profins Sayfa")
        assertEquals(AuthResult.Success(account), result)
        assertEquals("long-code1", store.state.value?.token?.accessToken)
        assertEquals(time.now + 5_184_000, store.state.value?.token?.expiresAtEpochSeconds)
        assertEquals("Bearer long-code1", graph.lastAuthorization)
        assertEquals(LoginProgress.Idle, repo.loginProgress.value)
        repo.session.test {
            assertEquals(SessionState.Loading, awaitItem())
            assertEquals(SessionState.SignedIn(account), awaitItem())
        }
    }

    @Test
    fun `state mismatch is rejected before any network call`() = runTest {
        val repo = repo()
        repo.startState()
        val result = repo.completeLogin(AuthRedirect("code", "forged", null))
        assertEquals(AuthResult.Failure(AuthError.StateMismatch), result)
        assertEquals(0, backend.exchangeCalls)
        assertEquals(LoginProgress.Failed(AuthError.StateMismatch), repo.loginProgress.value)
    }

    @Test
    fun `state can only be used once and expires`() = runTest {
        val repo = repo()
        val state = repo.startState()
        repo.completeLogin(AuthRedirect("code", state, null))
        assertEquals(AuthResult.Failure(AuthError.StateMismatch), repo.completeLogin(AuthRedirect("code", state, null)))

        val late = repo.startState()
        time.now += AuthRepositoryImpl.STATE_TTL_SECONDS + 1
        assertEquals(AuthResult.Failure(AuthError.StateMismatch), repo.completeLogin(AuthRedirect("code", late, null)))
    }

    @Test
    fun `user cancel maps to Cancelled`() = runTest {
        val repo = repo()
        val state = repo.startState()
        assertEquals(AuthResult.Failure(AuthError.Cancelled), repo.completeLogin(AuthRedirect(null, state, "user_denied")))
    }

    @Test
    fun `account without professional instagram is not stored`() = runTest {
        graph.response = PagesResponse(listOf(PageDto("p0", "Sayfa")))
        val repo = repo()
        val result = repo.completeLogin(AuthRedirect("c", repo.startState(), null))
        assertEquals(AuthResult.Failure(AuthError.NoProfessionalAccount), result)
        assertNull(store.state.value)
    }

    @Test
    fun `network and backend errors are mapped`() = runTest {
        val repo = repo()
        backend.exchange = { throw IOException("offline") }
        assertEquals(AuthResult.Failure(AuthError.Network), repo.completeLogin(AuthRedirect("c", repo.startState(), null)))

        backend.exchange = { throw HttpException(Response.error<Any>(401, "".toResponseBody())) }
        assertEquals(AuthResult.Failure(AuthError.InvalidCode), repo.completeLogin(AuthRedirect("c", repo.startState(), null)))

        backend.exchange = { throw HttpException(Response.error<Any>(503, "".toResponseBody())) }
        assertEquals(AuthResult.Failure(AuthError.NotConfigured), repo.completeLogin(AuthRedirect("c", repo.startState(), null)))
    }

    @Test
    fun `graph errors after token exchange carry stage and meta detail`() = runTest {
        val repo = repo()
        graph.failure = HttpException(Response.error<Any>(400, """{"error":{"message":"Missing permission"}}""".toResponseBody()))
        val result = repo.completeLogin(AuthRedirect("c", repo.startState(), null))
        val error = (result as AuthResult.Failure).error as AuthError.Unknown
        assertTrue(error.message!!.startsWith("hesap: HTTP 400"))
        assertTrue(error.message!!.contains("Missing permission"))
    }

    private fun session(expiresAt: Long?) = StoredSession(
        AuthToken("old", expiresAt),
        ConnectedAccount("1", "profins", null, null, null),
    )

    @Test
    fun `refresh happens only inside the refresh window`() = runTest {
        val repo = repo()
        store.state.value = session(time.now + 30L * 86_400)
        repo.refreshTokenIfNeeded()
        assertEquals("old", store.state.value?.token?.accessToken)

        store.state.value = session(time.now + 2L * 86_400)
        repo.refreshTokenIfNeeded()
        assertEquals("fresh-old", store.state.value?.token?.accessToken)
    }

    @Test
    fun `expired or revoked tokens sign the user out, offline keeps them`() = runTest {
        val repo = repo()
        store.state.value = session(time.now - 1)
        repo.refreshTokenIfNeeded()
        assertNull(store.state.value)

        store.state.value = session(time.now + 86_400)
        backend.refresh = { throw IOException() }
        repo.refreshTokenIfNeeded()
        assertEquals("old", store.state.value?.token?.accessToken)

        backend.refresh = { throw HttpException(Response.error<Any>(401, "".toResponseBody())) }
        repo.refreshTokenIfNeeded()
        assertNull(store.state.value)
    }

    @Test
    fun `expired stored token reads as signed out`() = runTest {
        store.state.value = session(time.now - 10)
        repo().session.test {
            assertEquals(SessionState.Loading, awaitItem())
            assertEquals(SessionState.SignedOut, awaitItem())
        }
    }

    @Test
    fun `login url contains official dialog and state`() {
        val url = FacebookLoginUrlBuilder(config).build("st4te")
        assertTrue(url.startsWith("https://www.facebook.com/v27.0/dialog/oauth?client_id=123"))
        assertTrue(url.contains("redirect_uri=https%3A%2F%2Fapi.profins.test%2Fauth%2Fcallback"))
        assertTrue(url.contains("state=st4te"))
        assertTrue(url.contains("scope=instagram_basic%2Cpages_show_list"))
        val a = FacebookLoginUrlBuilder.newState()
        val b = FacebookLoginUrlBuilder.newState()
        assertTrue(a != b && a.length >= 43)
    }
}
