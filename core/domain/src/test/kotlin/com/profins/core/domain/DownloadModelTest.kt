package com.profins.core.domain

import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.DownloadStatus
import com.profins.core.domain.model.MediaCategories
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadModelTest {
    private fun item(done: Long, total: Long?) = DownloadItem(
        1, "m", "original", MediaType.IMAGE, MediaCategory.PHOTOS, DownloadStatus.RUNNING,
        "a.jpg", null, done, total, null, null, 0, null,
    )

    @Test
    fun `progress is clamped and unknown without total`() {
        assertEquals(0.5f, item(50, 100).progress)
        assertEquals(1f, item(150, 100).progress)
        assertNull(item(50, null).progress)
        assertNull(item(0, 0).progress)
    }

    @Test
    fun `active statuses and import categories`() {
        assertTrue(DownloadStatus.QUEUED.isActive)
        assertTrue(DownloadStatus.RUNNING.isActive)
        assertFalse(DownloadStatus.FAILED.isActive)
        assertEquals(MediaCategory.VIDEOS, MediaCategories.forImport(MediaType.VIDEO))
        assertEquals(MediaCategory.PHOTOS, MediaCategories.forImport(MediaType.IMAGE))
    }
}
