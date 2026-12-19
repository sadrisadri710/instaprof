package com.profins.core.domain

import com.profins.core.domain.model.AuthToken
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthTokenTest {
    private val day = 24L * 60 * 60

    @Test
    fun `token without expiry never expires`() {
        val token = AuthToken("t", null)
        assertFalse(token.isExpired(Long.MAX_VALUE))
        assertFalse(token.needsRefresh(Long.MAX_VALUE))
    }

    @Test
    fun `refresh window is the last seven days`() {
        val token = AuthToken("t", 100 * day)
        assertFalse(token.needsRefresh(90 * day))
        assertTrue(token.needsRefresh(94 * day))
        assertFalse(token.isExpired(99 * day))
        assertTrue(token.isExpired(100 * day))
    }

    @Test
    fun `toString hides the secret`() {
        assertFalse(AuthToken("secret-value", 1).toString().contains("secret-value"))
    }
}
