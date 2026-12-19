package com.profins.app

import android.net.Uri
import com.profins.core.domain.model.AuthRedirect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class AuthRedirectParserTest {
    @Test
    fun `parses code, state and error`() {
        assertEquals(
            AuthRedirect("c1", "s1", null),
            AuthRedirectParser.parse(Uri.parse("profins://auth/callback?code=c1&state=s1")),
        )
        assertEquals(
            AuthRedirect(null, "s1", "user_denied"),
            AuthRedirectParser.parse(Uri.parse("profins://auth/callback?error=user_denied&state=s1")),
        )
    }

    @Test
    fun `ignores other links`() {
        assertNull(AuthRedirectParser.parse(null))
        assertNull(AuthRedirectParser.parse(Uri.parse("https://auth/callback?code=c")))
        assertNull(AuthRedirectParser.parse(Uri.parse("profins://other/callback?code=c")))
        assertNull(AuthRedirectParser.parse(Uri.parse("profins://auth/elsewhere?code=c")))
    }
}
