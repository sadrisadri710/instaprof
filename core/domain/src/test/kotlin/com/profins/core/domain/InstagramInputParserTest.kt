package com.profins.core.domain

import com.profins.core.domain.link.InstagramInput
import com.profins.core.domain.link.InstagramInputParser
import com.profins.core.domain.link.PostKind
import org.junit.Assert.assertEquals
import org.junit.Test

class InstagramInputParserTest {
    private fun parse(text: String) = InstagramInputParser.parse(text)

    @Test
    fun `plain and at-prefixed usernames`() {
        assertEquals(InstagramInput.Username("nasa"), parse("nasa"))
        assertEquals(InstagramInput.Username("nat.geo_1"), parse("  @Nat.Geo_1 "))
    }

    @Test
    fun `invalid usernames are rejected`() {
        assertEquals(InstagramInput.Invalid, parse(""))
        assertEquals(InstagramInput.Invalid, parse("bad name"))
        assertEquals(InstagramInput.Invalid, parse(".dot"))
        assertEquals(InstagramInput.Invalid, parse("a..b"))
        assertEquals(InstagramInput.Invalid, parse("a".repeat(31)))
    }

    @Test
    fun `profile links`() {
        assertEquals(InstagramInput.Username("nasa"), parse("https://www.instagram.com/nasa/"))
        assertEquals(InstagramInput.Username("nasa"), parse("instagram.com/NASA?igsh=abc"))
        assertEquals(InstagramInput.Username("nasa"), parse("Şuna bak: https://instagram.com/nasa"))
    }

    @Test
    fun `post reel and tv links`() {
        assertEquals(InstagramInput.Post("C1aBc-d_2", PostKind.POST, null), parse("https://www.instagram.com/p/C1aBc-d_2/?img_index=1"))
        assertEquals(InstagramInput.Post("DAbcdef", PostKind.REEL, null), parse("https://instagram.com/reel/DAbcdef"))
        assertEquals(InstagramInput.Post("DAbcdef", PostKind.REEL, null), parse("https://instagram.com/reels/DAbcdef/"))
        assertEquals(InstagramInput.Post("Babcdef", PostKind.TV, null), parse("https://instagram.com/tv/Babcdef"))
        assertEquals(InstagramInput.Post("DAbcdef", PostKind.REEL, "nasa"), parse("https://instagram.com/nasa/reel/DAbcdef/"))
    }

    @Test
    fun `story links resolve to the account only`() {
        assertEquals(InstagramInput.Story("nasa"), parse("https://www.instagram.com/stories/nasa/3311223344/"))
        assertEquals(InstagramInput.Invalid, parse("https://www.instagram.com/stories/highlights/1789/"))
    }

    @Test
    fun `foreign and reserved links are invalid`() {
        assertEquals(InstagramInput.Invalid, parse("https://example.com/nasa"))
        assertEquals(InstagramInput.Invalid, parse("https://instagram.com/explore/"))
        assertEquals(InstagramInput.Invalid, parse("https://instagram.com/p/"))
        assertEquals(InstagramInput.Invalid, parse("https://instagram.com/"))
    }
}
