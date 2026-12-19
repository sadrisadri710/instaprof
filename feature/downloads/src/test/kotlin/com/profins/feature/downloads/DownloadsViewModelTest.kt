package com.profins.feature.downloads

import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.DownloadRequest
import com.profins.core.domain.model.DownloadStatus
import com.profins.core.domain.model.EnqueueResult
import com.profins.core.domain.model.ImportResult
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaType
import com.profins.core.domain.repository.DownloadRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsViewModelTest {
    private fun item(id: Long, category: MediaCategory, status: DownloadStatus) = DownloadItem(
        id, "m$id", "original", MediaType.IMAGE, category, status, "f$id.jpg", null, 0, null,
        if (status == DownloadStatus.COMPLETED) "content://x/$id" else null, null, id, null,
    )

    private val items = MutableStateFlow(
        listOf(
            item(1, MediaCategory.REELS, DownloadStatus.COMPLETED),
            item(2, MediaCategory.PHOTOS, DownloadStatus.COMPLETED),
            item(3, MediaCategory.PHOTOS, DownloadStatus.RUNNING),
            item(4, MediaCategory.PHOTOS, DownloadStatus.FAILED),
            item(5, MediaCategory.PHOTOS, DownloadStatus.CANCELLED),
        ),
    )
    private val calls = mutableListOf<String>()

    private val repo = object : DownloadRepository {
        override val downloads = items
        override fun observe(id: Long): Flow<DownloadItem?> = items.map { list -> list.find { it.id == id } }
        override suspend fun enqueue(request: DownloadRequest): EnqueueResult = error("unused")
        override suspend fun cancel(id: Long) { calls += "cancel$id" }
        override suspend fun retry(id: Long) { calls += "retry$id" }
        override suspend fun delete(id: Long, deleteFile: Boolean) { calls += "delete$id:$deleteFile" }
        override suspend fun importShared(uris: List<String>) = ImportResult(0, 0)
        override suspend fun clearHistory(deleteFiles: Boolean) = Unit
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `groups completed by category and keeps a queue`() = runTest {
        val vm = DownloadsViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        val state = vm.uiState.value
        assertEquals(MediaCategory.REELS, state.selected) // içerik olan ilk kategori
        assertEquals(listOf(3L, 4L), state.queue.map { it.id })
        assertEquals(1, state.count(MediaCategory.PHOTOS))
        vm.select(MediaCategory.PHOTOS)
        assertEquals(listOf(2L), vm.uiState.value.visible.map { it.id })
    }

    @Test
    fun `actions reach the repository and removing keeps the file`() = runTest {
        val vm = DownloadsViewModel(repo)
        vm.cancel(3)
        vm.retry(4)
        vm.remove(4)
        assertEquals(listOf("cancel3", "retry4", "delete4:false"), calls)
    }

    @Test
    fun `categories match the product spec order`() {
        assertEquals(listOf("STORIES", "REELS", "PHOTOS", "VIDEOS", "HIGHLIGHTS"), MediaCategory.entries.map { it.name })
    }
}
