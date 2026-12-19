package com.profins.feature.downloads

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadCategoryTest {
    @Test
    fun `categories match the product spec order`() {
        assertEquals(
            listOf("STORIES", "REELS", "PHOTOS", "VIDEOS", "HIGHLIGHTS"),
            DownloadCategory.entries.map { it.name },
        )
    }
}
