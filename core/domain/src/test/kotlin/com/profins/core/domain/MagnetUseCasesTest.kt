package com.profins.core.domain

import com.profins.core.domain.model.ApiResult
import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.DownloadRequest
import com.profins.core.domain.model.DownloadStatus
import com.profins.core.domain.model.MediaType
import com.profins.core.domain.model.EnqueueResult
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.model.ImportResult
import com.profins.core.domain.model.InstagramError
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.model.InstagramProfile
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaKind
import com.profins.core.domain.model.MediaPage
import com.profins.core.domain.model.MediaProductType
import com.profins.core.domain.model.ProfileContent
import com.profins.core.domain.repository.DownloadRepository
import com.profins.core.domain.repository.FavoritesRepository
import com.profins.core.domain.repository.InstagramRepository
import com.profins.core.domain.usecase.ArchiveOwnStoriesUseCase
import com.profins.core.domain.usecase.CheckFavoritesUseCase
import com.profins.core.domain.usecase.DownloadMediaUseCase
import com.profins.core.domain.usecase.DownloadSummary
import com.profins.core.domain.usecase.StoryArchiveResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MagnetUseCasesTest {
    private fun media(id: String, type: MediaProductType = MediaProductType.FEED) =
        InstagramMedia(id, MediaKind.IMAGE, type, "https://cdn/$id.jpg", null, null, null, null, "x")

    private fun fav(name: String, lastSeen: String? = null, notify: Boolean = true, autoSave: Boolean = false, checked: Long? = null) =
        FavoriteAccount(name, null, null, notify, autoSave, 0, lastSeen, checked)

    private val state = MutableStateFlow<List<FavoriteAccount>>(emptyList())
    private val favorites = object : FavoritesRepository {
        override val favorites = state
        override fun isFavorite(username: String) = state.map { l -> l.any { it.username == username } }
        override suspend fun add(username: String, displayName: String?, profilePictureUrl: String?) = Unit
        override suspend fun setNotificationsEnabled(username: String, enabled: Boolean) = Unit
        override suspend fun setAutoSaveEnabled(username: String, enabled: Boolean) = Unit
        override suspend fun move(username: String, offset: Int) = Unit
        override suspend fun markChecked(username: String, lastSeenMediaId: String?, checkedAtEpochMillis: Long) {
            state.value = state.value.map {
                if (it.username == username) it.copy(lastSeenMediaId = lastSeenMediaId, lastCheckedAtEpochMillis = checkedAtEpochMillis) else it
            }
        }
        override suspend fun remove(username: String) = Unit
        override suspend fun clear() = Unit
    }

    private val pages = mutableMapOf<String, ApiResult<ProfileContent>>()
    private var stories: ApiResult<List<InstagramMedia>> = ApiResult.Success(emptyList())
    private val calls = mutableListOf<String>()
    private val instagram = object : InstagramRepository {
        override suspend fun ownProfile() = error("unused")
        override suspend fun ownMedia(after: String?) = error("unused")
        override suspend fun ownStories() = stories
        var cached: com.profins.core.domain.model.CachedProfile? = null
        override suspend fun cachedProfile(username: String) = cached
        override suspend fun clearCache() { cached = null }
        override suspend fun discover(username: String, after: String?): ApiResult<ProfileContent> {
            calls += username
            return pages.getValue(username)
        }
    }

    private val enqueued = mutableListOf<DownloadRequest>()
    private val downloads = object : DownloadRepository {
        override val downloads: Flow<List<DownloadItem>> = flowOf(emptyList())
        override fun observe(id: Long): Flow<DownloadItem?> = flowOf(null)
        override suspend fun enqueue(request: DownloadRequest): EnqueueResult {
            if (enqueued.any { it.mediaId == request.mediaId }) return EnqueueResult.AlreadyDownloaded(
                DownloadItem(1, request.mediaId, "original", MediaType.IMAGE, request.category, DownloadStatus.COMPLETED, "f.jpg", null, 0, null, "content://1", null, 0, 1),
            )
            enqueued += request
            return EnqueueResult.Enqueued(enqueued.size.toLong())
        }
        override suspend fun cancel(id: Long) = Unit
        override suspend fun retry(id: Long) = Unit
        override suspend fun delete(id: Long, deleteFile: Boolean) = Unit
        override suspend fun importShared(uris: List<String>) = ImportResult(0, 0)
        override suspend fun clearHistory(deleteFiles: Boolean) = Unit
    }

    private fun page(vararg ids: String) = ApiResult.Success(
        ProfileContent(InstagramProfile("1", "x", null, null, null, null, null, null, null, false), MediaPage(ids.map { media(it) }, null)),
    )

    private val useCase = CheckFavoritesUseCase(favorites, instagram, DownloadMediaUseCase(downloads))

    @Test
    fun `new items are those above the last seen post`() {
        val items = listOf(media("c"), media("b"), media("a"))
        assertEquals(listOf("c", "b"), CheckFavoritesUseCase.newItems(items, "a").map { it.id })
        assertTrue(CheckFavoritesUseCase.newItems(items, null).isEmpty()) // ilk kontrol: başlangıç noktası
        assertTrue(CheckFavoritesUseCase.newItems(items, "gone").isEmpty())
        assertTrue(CheckFavoritesUseCase.newItems(items, "c").isEmpty())
    }

    @Test
    fun `first run sets baseline, next run reports and auto saves`() = runTest {
        state.value = listOf(fav("nasa", autoSave = true), fav("esa", lastSeen = "e1"), fav("off", notify = false))
        pages["nasa"] = page("n1")
        pages["esa"] = page("e2", "e1")

        val first = useCase(nowEpochMillis = 100)
        assertEquals(listOf("nasa", "esa"), calls) // kapalı hesap kontrol edilmez
        assertEquals(listOf("esa"), first.updates.map { it.account.username })
        assertNull(first.updates.single().autoSaved)
        assertEquals("n1", state.value.first { it.username == "nasa" }.lastSeenMediaId)

        pages["nasa"] = page("n3", "n2", "n1")
        val second = useCase(nowEpochMillis = 200)
        val nasa = second.updates.single { it.account.username == "nasa" }
        assertEquals(listOf("n3", "n2"), nasa.newItems.map { it.id })
        assertEquals(DownloadSummary(started = 2), nasa.autoSaved)
        assertEquals(listOf("n3", "n2"), enqueued.map { it.mediaId })
        assertEquals(200L, state.value.first { it.username == "nasa" }.lastCheckedAtEpochMillis)
    }

    @Test
    fun `rate limit stops the run, missing accounts are skipped`() = runTest {
        state.value = listOf(fav("gone", checked = 1), fav("busy", checked = 2), fav("later", checked = 3))
        pages["gone"] = ApiResult.Failure(InstagramError.NotFoundOrNotProfessional)
        pages["busy"] = ApiResult.Failure(InstagramError.RateLimited)
        pages["later"] = page("l1")

        val run = useCase(nowEpochMillis = 50)
        assertEquals(InstagramError.RateLimited, run.stoppedBy)
        assertEquals(1, run.checked)
        assertEquals(listOf("gone", "busy"), calls)
    }

    @Test
    fun `oldest checked accounts go first and run is capped`() = runTest {
        state.value = listOf(fav("b", checked = 20), fav("a", checked = 10), fav("new"))
        listOf("a", "b", "new").forEach { pages[it] = page("x") }
        useCase(nowEpochMillis = 1, maxAccounts = 2)
        assertEquals(listOf("new", "a"), calls)
    }

    @Test
    fun `own stories are archived into the stories category`() = runTest {
        stories = ApiResult.Success(listOf(media("s1", MediaProductType.STORY), media("s2", MediaProductType.STORY)))
        val archive = ArchiveOwnStoriesUseCase(instagram, DownloadMediaUseCase(downloads))
        assertEquals(StoryArchiveResult.Archived(2, DownloadSummary(started = 2)), archive())
        assertTrue(enqueued.all { it.category == MediaCategory.STORIES })
        assertEquals(StoryArchiveResult.Archived(2, DownloadSummary(alreadySaved = 2)), archive())

        stories = ApiResult.Failure(InstagramError.SessionExpired)
        assertEquals(StoryArchiveResult.Failed(InstagramError.SessionExpired), archive())
    }
}
