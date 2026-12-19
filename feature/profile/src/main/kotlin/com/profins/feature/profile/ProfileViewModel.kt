package com.profins.feature.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.profins.core.domain.model.ApiResult
import com.profins.core.domain.model.EnqueueResult
import com.profins.core.domain.model.InstagramError
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.model.InstagramProfile
import com.profins.core.domain.model.MediaProductType
import com.profins.core.domain.repository.FavoritesRepository
import com.profins.core.domain.repository.InstagramRepository
import com.profins.core.domain.repository.RecentProfilesRepository
import com.profins.core.domain.usecase.DownloadMediaUseCase
import com.profins.core.domain.usecase.DownloadSummary
import com.profins.core.domain.usecase.SaveProfilePictureUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ProfileTab { POSTS, REELS, STORIES }

sealed interface StoriesState {
    data object Idle : StoriesState
    data object Loading : StoriesState
    data class Loaded(val items: List<InstagramMedia>) : StoriesState
    data class Failed(val error: InstagramError) : StoriesState
}

data class ProfileUiState(
    val username: String,
    val loading: Boolean = true,
    val error: InstagramError? = null,
    val profile: InstagramProfile? = null,
    val media: List<InstagramMedia> = emptyList(),
    val nextCursor: String? = null,
    val loadingMore: Boolean = false,
    val loadMoreError: InstagramError? = null,
    val tab: ProfileTab = ProfileTab.POSTS,
    val stories: StoriesState = StoriesState.Idle,
    val selection: Set<String> = emptySet(),
    val busy: Boolean = false,
    /** Önbellekten gösteriliyorsa kaydedilme zamanı; canlı veri gelince null olur. */
    val cachedAtEpochMillis: Long? = null,
    /** Önbellek gösterilirken yenileme başarısız olduysa nedeni (ör. çevrimdışı). */
    val refreshError: InstagramError? = null,
) {
    val selecting: Boolean get() = selection.isNotEmpty()

    /** Seçili sekmede görünen öğeler. Reels, yüklenen gönderilerden süzülür (API ayrı bir uç sunmuyor). */
    val visibleMedia: List<InstagramMedia>
        get() = when (tab) {
            ProfileTab.POSTS -> media.filter { it.productType != MediaProductType.REELS }
            ProfileTab.REELS -> media.filter { it.productType == MediaProductType.REELS }
            ProfileTab.STORIES -> (stories as? StoriesState.Loaded)?.items.orEmpty()
        }
}

sealed interface ProfileEvent {
    data class Downloaded(val summary: DownloadSummary) : ProfileEvent
    data class ProfilePicture(val result: EnqueueResult) : ProfileEvent
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val instagram: InstagramRepository,
    private val favorites: FavoritesRepository,
    private val recent: RecentProfilesRepository,
    private val downloadMedia: DownloadMediaUseCase,
    private val saveProfilePicture: SaveProfilePictureUseCase,
) : ViewModel() {
    private val username = checkNotNull(savedStateHandle.get<String>(ProfileRoute::username.name)).trim().removePrefix("@").lowercase()

    private val state = MutableStateFlow(ProfileUiState(username))
    val uiState: StateFlow<ProfileUiState> = state.asStateFlow()

    val isFavorite: StateFlow<Boolean> =
        favorites.isFavorite(username).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val events = Channel<ProfileEvent>(Channel.BUFFERED)
    val eventFlow: Flow<ProfileEvent> = events.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        state.update { it.copy(loading = it.profile == null, error = null, refreshError = null) }
        viewModelScope.launch {
            if (state.value.profile == null) {
                // Önce önbellek: profil anında açılır, ağ yanıtı gelince güncellenir.
                instagram.cachedProfile(username)?.let { cached ->
                    state.update {
                        it.copy(
                            loading = false,
                            profile = cached.content.profile,
                            media = cached.content.media.items,
                            nextCursor = cached.content.media.nextCursor,
                            cachedAtEpochMillis = cached.cachedAtEpochMillis,
                        )
                    }
                }
            }
            when (val result = instagram.discover(username)) {
                is ApiResult.Success -> {
                    val content = result.value
                    state.update {
                        it.copy(
                            loading = false,
                            profile = content.profile,
                            media = content.media.items,
                            nextCursor = content.media.nextCursor,
                            cachedAtEpochMillis = null,
                        )
                    }
                    if (!content.profile.isOwnAccount) {
                        recent.record(content.profile.username, content.profile.name, content.profile.profilePictureUrl)
                    }
                }
                is ApiResult.Failure -> state.update {
                    if (it.cachedAtEpochMillis != null) it.copy(loading = false, refreshError = result.error)
                    else it.copy(loading = false, error = result.error)
                }
            }
        }
    }

    fun loadMore() {
        val current = state.value
        val cursor = current.nextCursor ?: return
        if (current.loadingMore) return
        state.update { it.copy(loadingMore = true, loadMoreError = null) }
        viewModelScope.launch {
            when (val result = instagram.discover(username, after = cursor)) {
                is ApiResult.Success -> state.update { s ->
                    val known = s.media.mapTo(HashSet()) { it.id }
                    s.copy(
                        loadingMore = false,
                        media = s.media + result.value.media.items.filterNot { it.id in known },
                        nextCursor = result.value.media.nextCursor,
                    )
                }
                is ApiResult.Failure -> state.update { it.copy(loadingMore = false, loadMoreError = result.error) }
            }
        }
    }

    fun selectTab(tab: ProfileTab) {
        val own = state.value.profile?.isOwnAccount == true
        if (tab == ProfileTab.STORIES && own && state.value.stories !is StoriesState.Loaded) loadStories()
        state.update { it.copy(tab = tab, selection = emptySet()) }
    }

    fun loadStories() {
        state.update { it.copy(stories = StoriesState.Loading) }
        viewModelScope.launch {
            val next = when (val result = instagram.ownStories()) {
                is ApiResult.Success -> StoriesState.Loaded(result.value)
                is ApiResult.Failure -> StoriesState.Failed(result.error)
            }
            state.update { it.copy(stories = next) }
        }
    }

    fun toggleSelection(mediaId: String) = state.update {
        it.copy(selection = if (mediaId in it.selection) it.selection - mediaId else it.selection + mediaId)
    }

    fun selectAllVisible() = state.update { s -> s.copy(selection = s.visibleMedia.mapTo(LinkedHashSet()) { it.id }) }

    fun clearSelection() = state.update { it.copy(selection = emptySet()) }

    fun toggleFavorite() {
        val profile = state.value.profile ?: return
        viewModelScope.launch {
            if (isFavorite.value) favorites.remove(profile.username)
            else favorites.add(profile.username, profile.name, profile.profilePictureUrl)
        }
    }

    fun download(media: InstagramMedia) = runDownload(listOf(media))

    fun downloadSelected() {
        val s = state.value
        val chosen = s.visibleMedia.filter { it.id in s.selection }
        state.update { it.copy(selection = emptySet()) }
        runDownload(chosen)
    }

    fun downloadAllVisible() = runDownload(state.value.visibleMedia)

    fun saveProfilePicture() {
        val profile = state.value.profile ?: return
        val url = profile.profilePictureUrl ?: return
        viewModelScope.launch { events.send(ProfileEvent.ProfilePicture(saveProfilePicture(profile.username, url))) }
    }

    private fun runDownload(media: List<InstagramMedia>) {
        if (media.isEmpty()) return
        state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val summary = try {
                downloadMedia(media)
            } finally {
                state.update { it.copy(busy = false) }
            }
            events.send(ProfileEvent.Downloaded(summary))
        }
    }
}
