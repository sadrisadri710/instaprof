package com.profins.feature.home

import com.profins.core.domain.model.AuthRedirect
import com.profins.core.domain.model.AuthResult
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.FavoriteAccount
import com.profins.core.domain.model.LoginProgress
import com.profins.core.domain.model.LoginRequest
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.repository.AuthRepository
import com.profins.core.domain.repository.FavoritesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
        override suspend fun createLoginRequest(): AuthResult<LoginRequest> = error("unused")
        override suspend fun completeLogin(redirect: AuthRedirect): AuthResult<ConnectedAccount> = error("unused")
        override suspend fun refreshTokenIfNeeded() = Unit
        override fun clearLoginError() = Unit
        override suspend fun signOut() = Unit
    }
    private val favoritesRepo = object : FavoritesRepository {
        override val favorites = this@HomeViewModelTest.favorites
        override suspend fun remove(username: String) = Unit
        override suspend fun clear() = Unit
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `state follows session and favorites`() = runTest {
        val vm = HomeViewModel(auth, favoritesRepo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        assertEquals(true, vm.uiState.value.loading)

        session.value = SessionState.SignedOut
        assertEquals(HomeUiState(loading = false), vm.uiState.value)

        val account = ConnectedAccount("1", "profins", null, null, null)
        val fav = FavoriteAccount("nasa", "NASA", null, true, false, 0)
        session.value = SessionState.SignedIn(account)
        favorites.value = listOf(fav)
        assertEquals(HomeUiState(false, account, listOf(fav)), vm.uiState.value)
    }
}
