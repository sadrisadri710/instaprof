package com.profins.feature.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.DownloadStatus
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.repository.DownloadRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DownloadsUiState(
    val loading: Boolean = true,
    val selected: MediaCategory = MediaCategory.STORIES,
    /** Kuyrukta, iniyor veya başarısız olanlar. */
    val queue: List<DownloadItem> = emptyList(),
    val completed: Map<MediaCategory, List<DownloadItem>> = emptyMap(),
) {
    val visible: List<DownloadItem> get() = completed[selected].orEmpty()

    fun count(category: MediaCategory) = completed[category]?.size ?: 0
}

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val repository: DownloadRepository,
) : ViewModel() {
    private val selected = MutableStateFlow<MediaCategory?>(null)

    val uiState: StateFlow<DownloadsUiState> = combine(repository.downloads, selected) { items, chosen ->
        val completed = items.filter { it.status == DownloadStatus.COMPLETED && it.localUri != null }.groupBy { it.category }
        DownloadsUiState(
            loading = false,
            // Kullanıcı seçmediyse içerik olan ilk kategoriyi aç.
            selected = chosen ?: MediaCategory.entries.firstOrNull { !completed[it].isNullOrEmpty() } ?: MediaCategory.STORIES,
            queue = items.filter { it.status.isActive || it.status == DownloadStatus.FAILED },
            completed = completed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())

    fun select(category: MediaCategory) {
        selected.value = category
    }

    fun cancel(id: Long) = launch { repository.cancel(id) }

    fun retry(id: Long) = launch { repository.retry(id) }

    fun remove(id: Long) = launch { repository.delete(id, deleteFile = false) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
