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
        assertFalse(AppConfig("", "https://api.example.com/", "v27.0").isConfigured)
        assertFalse(AppConfig("1", "http://api.example.com/", "v27.0").isConfigured)
        assertFalse(AppConfig("1", "https://api.profins.invalid/", "v27.0").isConfigured)
        val config = AppConfig("1", "https://api.example.com/", "v27.0")
        assertTrue(config.isConfigured)
        assertEquals("https://api.example.com/auth/callback", config.oauthRedirectUri)
        assertEquals("https://graph.facebook.com/v27.0/", config.graphVersionedBaseUrl)
    }
}

class BusinessDiscoveryParsingTest {
    private val server = MockWebServer()
    private val json = NetworkModule.provideJson()

    @Before fun setUp() = server.start()

    @After fun tearDown() = server.shutdown()

    @Test
    fun `business discovery profile and media are parsed`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {"business_discovery":{"id":"1784","username":"nasa","name":"NASA","followers_count":97000000,
                 "media_count":4000,"profile_picture_url":"https://cdn/p.jpg",
                 "media":{"data":[
                   {"id":"m1","media_type":"VIDEO","media_product_type":"REELS","thumbnail_url":"https://cdn/t.jpg","permalink":"https://www.instagram.com/reel/x/"},
                   {"id":"m2","media_type":"CAROUSEL_ALBUM","media_product_type":"FEED","media_url":"https://cdn/c.jpg",
                    "children":{"data":[{"id":"c1","media_type":"IMAGE","media_url":"https://cdn/1.jpg"},{"id":"c2","media_type":"VIDEO","media_url":"https://cdn/2.mp4","thumbnail_url":"https://cdn/2.jpg"}]}}
                 ],"paging":{"cursors":{"after":"QVFI"}}}},"id":"999"}
                """.trimIndent(),
            ),
        )
        val api = NetworkModule.retrofit(server.url("/").toString(), OkHttpClient(), json).create(GraphApi::class.java)
        val profile = api.businessDiscovery("999", GraphApi.bearer("t"), GraphApi.businessDiscoveryFields("nasa")).businessDiscovery!!
        assertEquals("nasa", profile.username)
        assertEquals(97000000L, profile.followersCount)
        val media = profile.media!!
        assertNull(media.data[0].mediaUrl) // telifli ses veya indirme kapalı
        assertEquals(2, media.data[1].children?.data?.size)
        assertEquals("QVFI", media.paging?.cursors?.after)
        val request = server.takeRequest()
        assertTrue(request.path!!.startsWith("/999?fields=business_discovery.username%28nasa%29"))
    }

    @Test
    fun `fields string supports paging`() {
        val fields = GraphApi.businessDiscoveryFields("nasa", after = "ABC", limit = 12)
        assertTrue(fields.startsWith("business_discovery.username(nasa){"))
        assertTrue(fields.contains("media.limit(12).after(ABC){"))
    }
}
