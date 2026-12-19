package com.profins.core.download

import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaNamingTest {
    @Test
    fun `mime falls back to the media type`() {
        assertEquals("image/webp", MediaNaming.mimeType("image/webp; charset=binary", MediaType.IMAGE))
        assertEquals("image/jpeg", MediaNaming.mimeType("application/octet-stream", MediaType.IMAGE))
        assertEquals("video/mp4", MediaNaming.mimeType(null, MediaType.VIDEO))
        assertEquals("video/mp4", MediaNaming.mimeType("image/jpeg", MediaType.VIDEO))
    }

    @Test
    fun `names are safe and include the variant`() {
        assertEquals("profins_nasa_123.jpg", MediaNaming.displayName("nasa", "123", "original", "image/jpeg"))
        assertEquals("profins_123_item-2.mp4", MediaNaming.displayName(null, "123", "item-2", "video/mp4"))
        assertEquals("profins_a_b_c_1.png", MediaNaming.displayName("a/b c", "1", "original", "image/png"))
    }

    @Test
    fun `gallery folders per category`() {
        assertEquals("Pictures/Profins/Highlights", MediaFolders.relativePath(MediaType.IMAGE, MediaCategory.HIGHLIGHTS))
        assertEquals("Movies/Profins/Reels", MediaFolders.relativePath(MediaType.VIDEO, MediaCategory.REELS))
    }
}
