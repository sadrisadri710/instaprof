package com.profins.core.domain

import com.profins.core.domain.download.MediaDownloadPlanner
import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.DownloadRequest
import com.profins.core.domain.model.EnqueueResult
import com.profins.core.domain.model.ImportResult
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.model.InstagramMediaChild
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaKind
import com.profins.core.domain.model.MediaProductType
import com.profins.core.domain.model.MediaType
import com.profins.core.domain.repository.DownloadRepository
import com.profins.core.domain.usecase.DownloadMediaUseCase
import com.profins.core.domain.usecase.DownloadSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class MediaDownloadPlannerTest {
    private fun media(
        kind: MediaKind,
        product: MediaProductType,
        url: String? = "https://cdn/x",
        children: List<InstagramMediaChild> = emptyList(),
    ) = InstagramMedia("m1", kind, product, url, null, null, null, null, "nasa", children)

    @Test
    fun `single items map to categories`() {
        fun category(kind: MediaKind, product: MediaProductType) = MediaDownloadPlanner.plan(media(kind, product)).requests.single().category
        assertEquals(MediaCategory.REELS, category(MediaKind.VIDEO, MediaProductType.REELS))
        assertEquals(MediaCategory.STORIES, category(MediaKind.IMAGE, MediaProductType.STORY))
        assertEquals(MediaCategory.VIDEOS, category(MediaKind.VIDEO, MediaProductType.FEED))
        assertEquals(MediaCategory.PHOTOS, category(MediaKind.IMAGE, MediaProductType.FEED))
        assertEquals(
            MediaCategory.HIGHLIGHTS,
            MediaDownloadPlanner.plan(media(MediaKind.IMAGE, MediaProductType.STORY), highlightsAlbum = true).requests.single().category,
        )
    }

    @Test
    fun `missing media url is reported as unavailable`() {
        val plan = MediaDownloadPlanner.plan(media(MediaKind.VIDEO, MediaProductType.REELS, url = null))
        assertEquals(0, plan.requests.size)
        assertEquals(1, plan.unavailable)
    }

    @Test
    fun `carousel items become separate variants`() {
        val plan = MediaDownloadPlanner.plan(
            media(
                MediaKind.CAROUSEL, MediaProductType.FEED,
                children = listOf(
                    InstagramMediaChild("c1", MediaType.IMAGE, "https://cdn/1.jpg", null),
                    InstagramMediaChild("c2", MediaType.VIDEO, null, "https://cdn/2.jpg"),
                    InstagramMediaChild("c3", MediaType.VIDEO, "https://cdn/3.mp4", null),
                ),
            ),
        )
        assertEquals(listOf("item-1", "item-3"), plan.requests.map { it.variant })
        assertEquals(listOf(MediaCategory.PHOTOS, MediaCategory.VIDEOS), plan.requests.map { it.category })
        assertEquals(1, plan.unavailable)
    }

    @Test
    fun `profile picture variant changes with the picture`() {
        val a = MediaDownloadPlanner.profilePicture("nasa", "https://cdn/a.jpg?x=1")
        val b = MediaDownloadPlanner.profilePicture("nasa", "https://cdn/a.jpg?x=2")
        val c = MediaDownloadPlanner.profilePicture("nasa", "https://cdn/b.jpg")
        assertEquals(a.variant, b.variant)
        assertNotEquals(a.variant, c.variant)
    }

    @Test
    fun `download use case summarises results`() = runTest {
        val results = ArrayDeque(
            listOf<EnqueueResult>(
                EnqueueResult.Enqueued(1),
                EnqueueResult.AlreadyDownloaded(dummyItem()),
            ),
        )
        val repo = object : DownloadRepository {
            override val downloads: Flow<List<DownloadItem>> = flowOf(emptyList())
            override fun observe(id: Long): Flow<DownloadItem?> = flowOf(null)
            override suspend fun enqueue(request: DownloadRequest) = results.removeFirst()
            override suspend fun cancel(id: Long) = Unit
            override suspend fun retry(id: Long) = Unit
            override suspend fun delete(id: Long, deleteFile: Boolean) = Unit
            override suspend fun importShared(uris: List<String>) = ImportResult(0, 0)
            override suspend fun clearHistory(deleteFiles: Boolean) = Unit
        }
        val summary = DownloadMediaUseCase(repo)(
            listOf(
                media(MediaKind.IMAGE, MediaProductType.FEED),
                media(MediaKind.VIDEO, MediaProductType.REELS),
                media(MediaKind.VIDEO, MediaProductType.REELS, url = null),
            ),
        )
        assertEquals(DownloadSummary(started = 1, alreadySaved = 1, unavailable = 1), summary)
    }

    private fun dummyItem() = DownloadItem(
        1, "m", "original", MediaType.IMAGE, MediaCategory.PHOTOS,
        com.profins.core.domain.model.DownloadStatus.COMPLETED, "a", null, 0, null, "content://1", null, 0, null,
    )

    @Test
    fun `only https sources are planned`() {
        assertTrue(MediaDownloadPlanner.isSafeUrl("https://scontent.cdninstagram.com/a.jpg"))
        assertFalse(MediaDownloadPlanner.isSafeUrl("http://scontent.cdninstagram.com/a.jpg"))
        assertFalse(MediaDownloadPlanner.isSafeUrl("file:///data/data/com.profins.app/x"))
        assertFalse(MediaDownloadPlanner.isSafeUrl("content://com.profins.app/x"))
    }
}
