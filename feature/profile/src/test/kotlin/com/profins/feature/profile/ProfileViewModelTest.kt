package com.profins.feature.profile

import androidx.lifecycle.SavedStateHandle
import com.profins.core.domain.model.ApiResult
import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.DownloadRequest
import com.profins.core.domain.model.EnqueueResult
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.model.ImportResult
import com.profins.core.domain.model.InstagramError
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.model.InstagramProfile
import com.profins.core.domain.model.MediaKind
import com.profins.core.domain.model.MediaPage
import com.profins.core.domain.model.MediaProductType
import com.profins.core.domain.model.ProfileContent
import com.profins.core.domain.model.RecentProfile
import com.profins.core.domain.repository.DownloadRepository
import com.profins.core.domain.repository.FavoritesRepository
import com.profins.core.domain.repository.InstagramRepository
import com.profins.core.domain.repository.RecentProfilesRepository
import com.profins.core.domain.usecase.DownloadMediaUseCase
import com.profins.core.domain.usecase.DownloadSummary
import com.profins.core.domain.usecase.SaveProfilePictureUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    private fun media(id: String, type: MediaProductType = MediaProductType.FEED, url: String? = "https://cdn/$id.jpg") =
        InstagramMedia(id, MediaKind.IMAGE, type, url, null, "https://instagram.com/p/$id", null, null, "nasa")

    private fun profile(own: Boolean = false) =
        InstagramProfile("9", "nasa", "NASA", null, null, "https://pic", 10, 1, 3, own)

    private val pages = mutableMapOf<String?, ApiResult<ProfileContent>>()
    private var storiesResult: ApiResult<List<InstagramMedia>> = ApiResult.Success(listOf(media("s1", MediaProductType.STORY)))
    private val instagram = object : InstagramRepository {
        val calls = mutableListOf<Pair<String, String?>>()
        override suspend fun ownProfile() = error("unused")
        override suspend fun ownMedia(after: String?) = error("unused")
        override suspend fun ownStories() = storiesResult
        var cached: com.profins.core.domain.model.CachedProfile? = null
        override suspend fun cachedProfile(username: String) = cached
        override suspend fun clearCache() { cached = null }
        override suspend fun discover(username: String, after: String?): ApiResult<ProfileContent> {
            calls += username to after
            return pages.getValue(after)
        }
    }

    private val favoriteState = MutableStateFlow(emptyList<FavoriteAccount>())
    private val favorites = object : FavoritesRepository {
        override val favorites = favoriteState
        override suspend fun setNotificationsEnabled(username: String, enabled: Boolean) = Unit
        override suspend fun setAutoSaveEnabled(username: String, enabled: Boolean) = Unit
        override suspend fun move(username: String, offset: Int) = Unit
        override suspend fun markChecked(username: String, lastSeenMediaId: String?, checkedAtEpochMillis: Long) = Unit
        override fun isFavorite(username: String) = favoriteState.map { list -> list.any { it.username == username } }
        override suspend fun add(username: String, displayName: String?, profilePictureUrl: String?) {
            favoriteState.value += FavoriteAccount(username, displayName, profilePictureUrl, true, false, 0)
        }
        override suspend fun remove(username: String) { favoriteState.value = favoriteState.value.filterNot { it.username == username } }
        override suspend fun clear() = Unit
    }

    private val recorded = mutableListOf<String>()
    private val recent = object : RecentProfilesRepository {
        override val recent: Flow<List<RecentProfile>> = flowOf(emptyList())
        override suspend fun record(username: String, name: String?, profilePictureUrl: String?) { recorded += username }
        override suspend fun clear() = Unit
    }

    private val enqueued = mutableListOf<DownloadRequest>()
    private val downloads = object : DownloadRepository {
        override val downloads: Flow<List<DownloadItem>> = flowOf(emptyList())
        override fun observe(id: Long): Flow<DownloadItem?> = flowOf(null)
        override suspend fun enqueue(request: DownloadRequest): EnqueueResult {
            enqueued += request
            return EnqueueResult.Enqueued(enqueued.size.toLong())
        }
        override suspend fun cancel(id: Long) = Unit
        override suspend fun retry(id: Long) = Unit
        override suspend fun delete(id: Long, deleteFile: Boolean) = Unit
        override suspend fun importShared(uris: List<String>) = ImportResult(0, 0)
        override suspend fun clearHistory(deleteFiles: Boolean) = Unit
    }

    private fun vm(username: String = "@NASA") = ProfileViewModel(
        SavedStateHandle(mapOf("username" to username)),
        instagram, favorites, recent, DownloadMediaUseCase(downloads), SaveProfilePictureUseCase(downloads),
    )

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loads profile, records recent and pages without duplicates`() = runTest {
        pages[null] = ApiResult.Success(ProfileContent(profile(), MediaPage(listOf(media("a"), media("r", MediaProductType.REELS)), "C1")))
        pages["C1"] = ApiResult.Success(ProfileContent(profile(), MediaPage(listOf(media("a"), media("b")), null)))
        val vm = vm()
        assertEquals("nasa", instagram.calls.first().first)
        assertEquals(listOf("nasa"), recorded)
        assertEquals(listOf("a"), vm.uiState.value.visibleMedia.map { it.id })

        vm.loadMore()
        assertEquals(listOf("a", "r", "b"), vm.uiState.value.media.map { it.id })
        assertNull(vm.uiState.value.nextCursor)

        vm.selectTab(ProfileTab.REELS)
        assertEquals(listOf("r"), vm.uiState.value.visibleMedia.map { it.id })
    }

    @Test
    fun `errors are exposed and retry reloads`() = runTest {
        pages[null] = ApiResult.Failure(InstagramError.NotFoundOrNotProfessional)
        val vm = vm()
        assertEquals(InstagramError.NotFoundOrNotProfessional, vm.uiState.value.error)
        assertTrue(recorded.isEmpty())

        pages[null] = ApiResult.Success(ProfileContent(profile(), MediaPage(emptyList(), null)))
        vm.load()
        assertNull(vm.uiState.value.error)
        assertEquals("nasa", vm.uiState.value.profile?.username)
    }

    @Test
    fun `selection downloads only chosen items and reports unavailable`() = runTest {
        pages[null] = ApiResult.Success(
            ProfileContent(profile(), MediaPage(listOf(media("a"), media("b"), media("c", url = null)), null)),
        )
        val vm = vm()
        val events = mutableListOf<ProfileEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.eventFlow.collect { events += it } }

        vm.toggleSelection("a")
        vm.toggleSelection("c")
        assertTrue(vm.uiState.value.selecting)
        vm.downloadSelected()
        assertFalse(vm.uiState.value.selecting)
        assertEquals(listOf("a"), enqueued.map { it.mediaId })
        assertEquals(ProfileEvent.Downloaded(DownloadSummary(started = 1, unavailable = 1)), events.single())
    }

    @Test
    fun `favorite toggles and stories only load for own account`() = runTest {
        pages[null] = ApiResult.Success(ProfileContent(profile(), MediaPage(emptyList(), null)))
        val vm = vm()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.isFavorite.collect {} }
        vm.toggleFavorite()
        assertTrue(vm.isFavorite.value)
        assertEquals("nasa", favoriteState.value.single().username)
        vm.toggleFavorite()
        assertFalse(vm.isFavorite.value)

        vm.selectTab(ProfileTab.STORIES)
        assertEquals(StoriesState.Idle, vm.uiState.value.stories)

        pages[null] = ApiResult.Success(ProfileContent(profile(own = true), MediaPage(emptyList(), null)))
        val own = vm("nasa")
        own.selectTab(ProfileTab.STORIES)
        assertEquals(listOf("s1"), own.uiState.value.visibleMedia.map { it.id })
    }

    @Test
    fun `profile picture is saved through the download queue`() = runTest {
        pages[null] = ApiResult.Success(ProfileContent(profile(), MediaPage(emptyList(), null)))
        val vm = vm()
        vm.saveProfilePicture()
        assertEquals("https://pic", enqueued.single().sourceUrl)
        assertTrue(vm.eventFlow.first() is ProfileEvent.ProfilePicture)
    }

    @Test
    fun `cached profile shows first and survives an offline refresh`() = runTest {
        instagram.cached = com.profins.core.domain.model.CachedProfile(
            ProfileContent(profile(), MediaPage(listOf(media("old")), null)),
            cachedAtEpochMillis = 42,
        )
        pages[null] = ApiResult.Failure(InstagramError.Network)
        val vm = vm()
        assertNull(vm.uiState.value.error)
        assertEquals(42L, vm.uiState.value.cachedAtEpochMillis)
        assertEquals(InstagramError.Network, vm.uiState.value.refreshError)
        assertEquals(listOf("old"), vm.uiState.value.media.map { it.id })

        pages[null] = ApiResult.Success(ProfileContent(profile(), MediaPage(listOf(media("new")), null)))
        vm.load()
        assertNull(vm.uiState.value.cachedAtEpochMillis)
        assertEquals(listOf("new"), vm.uiState.value.media.map { it.id })
    }
}
