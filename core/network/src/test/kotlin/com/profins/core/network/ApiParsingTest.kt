package com.profins.core.network

import com.profins.core.network.di.NetworkModule
import com.profins.core.network.dto.ExchangeCodeBody
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ApiParsingTest {
    private val server = MockWebServer()
    private val json = NetworkModule.provideJson()

    @Before fun setUp() = server.start()

    @After fun tearDown() = server.shutdown()

    private inline fun <reified T> api(): T =
        NetworkModule.retrofit(server.url("/").toString(), OkHttpClient(), json).create(T::class.java)

    @Test
    fun `exchange posts the code and parses the token`() = runTest {
        server.enqueue(MockResponse().setBody("""{"access_token":"abc","token_type":"bearer","expires_in":5183944,"extra":1}"""))
        val token = api<ProfinsBackendApi>().exchangeCode(ExchangeCodeBody("the-code"))
        assertEquals("abc", token.accessToken)
        assertEquals(5183944L, token.expiresIn)
        val request = server.takeRequest()
        assertEquals("/auth/exchange", request.path)
        assertEquals("""{"code":"the-code"}""", request.body.readUtf8())
    }

    @Test
    fun `graph pages are parsed and token goes in the header`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"data":[{"id":"p1","name":"Sayfa"},{"id":"p2","name":"Marka","instagram_business_account":{"id":"17841","username":"marka","profile_picture_url":"https://x/y.jpg"}}],"paging":{}}""",
            ),
        )
        val pages = api<GraphApi>().pagesWithInstagramAccounts(GraphApi.bearer("tok")).data
        assertEquals(2, pages.size)
        assertNull(pages[0].instagramAccount)
        assertEquals("marka", pages[1].instagramAccount?.username)
        val request = server.takeRequest()
        assertEquals("Bearer tok", request.getHeader("Authorization"))
        assertFalse(request.path!!.contains("tok&") || request.path!!.contains("access_token"))
    }

    @Test
    fun `config requires app id and https backend`() {
        assertFalse(AppConfig("", "https://api.example.com/", "v24.0").isConfigured)
        assertFalse(AppConfig("1", "http://api.example.com/", "v24.0").isConfigured)
        assertFalse(AppConfig("1", "https://api.profins.invalid/", "v24.0").isConfigured)
        val config = AppConfig("1", "https://api.example.com/", "v24.0")
        assertTrue(config.isConfigured)
        assertEquals("https://api.example.com/auth/callback", config.oauthRedirectUri)
        assertEquals("https://graph.facebook.com/v24.0/", config.graphVersionedBaseUrl)
    }
}
