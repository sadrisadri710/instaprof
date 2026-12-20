package com.profins.feature.home

import com.profins.core.domain.model.AuthRedirect
import com.profins.core.domain.model.AuthResult
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.DownloadRequest
import com.profins.core.domain.model.DownloadStatus
import com.profins.core.domain.model.EnqueueResult
import com.profins.core.domain.model.ImportResult
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaType
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.model.LoginProgress
import com.profins.core.domain.model.LoginRequest
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.DownloadRepository
import com.profins.core.domain.repository.FavoritesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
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
class HomeViewModelTest {
    private val session = MutableStateFlow<SessionState>(SessionState.Loading)
    private val favorites = MutableStateFlow<List<FavoriteAccount>>(emptyList())

    private val auth = object : AuthRepository {
        override val session = this@HomeViewModelTest.session
        override val loginProgress = MutableStateFlow<LoginProgress>(LoginProgress.Idle)
        override suspend fun createLoginRequest(provider: com.profins.core.domain.model.LoginProvider): AuthResult<LoginRequest> = error("unused")
        override suspend fun completeLogin(redirect: AuthRedirect): AuthResult<ConnectedAccount> = error("unused")
        override suspend fun refreshTokenIfNeeded() = Unit
        override fun clearLoginError() = Unit
        override suspend fun signOut() = Unit
    }
    private val favoritesRepo = object : FavoritesRepository {
        override val favorites = this@HomeViewModelTest.favorites
        override suspend fun setNotificationsEnabled(username: String, enabled: Boolean) = Unit
        override suspend fun setAutoSaveEnabled(username: String, enabled: Boolean) = Unit
        override suspend fun move(username: String, offset: Int) = Unit
        override suspend fun markChecked(username: String, lastSeenMediaId: String?, checkedAtEpochMillis: Long) = Unit
        override fun isFavorite(username: String) = kotlinx.coroutines.flow.flowOf(false)
        override suspend fun add(username: String, displayName: String?, profilePictureUrl: String?) = Unit
        override suspend fun remove(username: String) = Unit
        override suspend fun clear() = Unit
    }

    private val downloadItems = MutableStateFlow<List<DownloadItem>>(emptyList())
    private val downloadsRepo = object : DownloadRepository {
        override val downloads = downloadItems
        override fun observe(id: Long): Flow<DownloadItem?> = flowOf(null)
        override suspend fun enqueue(request: DownloadRequest): EnqueueResult = error("unused")
        override suspend fun cancel(id: Long) = Unit
        override suspend fun retry(id: Long) = Unit
        override suspend fun delete(id: Long, deleteFile: Boolean) = Unit
        override suspend fun importShared(uris: List<String>) = ImportResult(0, 0)
        override suspend fun clearHistory(deleteFiles: Boolean) = Unit
    }

    private val recentRepo = object : com.profins.core.domain.repository.RecentProfilesRepository {
        override val recent = MutableStateFlow(emptyList<com.profins.core.domain.model.RecentProfile>())
        override suspend fun record(username: String, name: String?, profilePictureUrl: String?) = Unit
        override suspend fun clear() = Unit
    }

    private fun download(id: Long, status: DownloadStatus, completedAt: Long?) = DownloadItem(
        id, "m$id", "original", MediaType.IMAGE, MediaCategory.PHOTOS, status, "f.jpg", null, 0, null,
        if (status == DownloadStatus.COMPLETED) "content://x/$id" else null, null, 0, completedAt,
    )

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `state follows session and favorites`() = runTest {
        val vm = HomeViewModel(auth, favoritesRepo, downloadsRepo, recentRepo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertEquals(true, vm.uiState.value.loading)

        session.value = SessionState.SignedOut
        assertEquals(HomeUiState(loading = false), vm.uiState.value)

        val account = ConnectedAccount("1", "profins", null, null, null)
        val fav = FavoriteAccount("nasa", "NASA", null, true, false, 0)
        session.value = SessionState.SignedIn(account)
        favorites.value = listOf(fav)
        assertEquals(HomeUiState(false, account, listOf(fav)), vm.uiState.value)

        downloadItems.value = listOf(
            download(1, DownloadStatus.COMPLETED, 10),
            download(2, DownloadStatus.RUNNING, null),
            download(3, DownloadStatus.COMPLETED, 20),
        )
        assertEquals(listOf(3L, 1L), vm.uiState.value.recentDownloads.map { it.id })
    }
}
