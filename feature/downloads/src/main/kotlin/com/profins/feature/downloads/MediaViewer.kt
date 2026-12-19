package com.profins.feature.downloads

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.navigation.toRoute
import coil3.compose.AsyncImage
import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.MediaType
import com.profins.core.domain.repository.DownloadRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ViewerState {
    data object Loading : ViewerState

    data object Missing : ViewerState

    data class Ready(val item: DownloadItem) : ViewerState
}

@HiltViewModel
class MediaViewerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: DownloadRepository,
) : ViewModel() {
    private val id = savedStateHandle.toRoute<MediaViewerRoute>().downloadId

    val state: StateFlow<ViewerState> = repository.observe(id)
        .map { item -> if (item?.localUri == null) ViewerState.Missing else ViewerState.Ready(item) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ViewerState.Loading)

    private val closeEvents = Channel<Unit>(Channel.CONFLATED)
    val close = closeEvents.receiveAsFlow()

    fun delete() {
        viewModelScope.launch {
            repository.delete(id, deleteFile = true)
            closeEvents.send(Unit)
        }
    }
}

@Composable
fun MediaViewerEntry(onBack: () -> Unit, viewModel: MediaViewerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.close.collect { onBack() } }
    MediaViewerScreen(state, onBack, viewModel::delete)
}

@Composable
fun MediaViewerScreen(state: ViewerState, onBack: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when (state) {
            ViewerState.Loading -> Unit
            ViewerState.Missing -> Text(
                stringResource(R.string.viewer_missing),
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
            is ViewerState.Ready -> {
                val uri = state.item.localUri!!
                if (state.item.type == MediaType.VIDEO) {
                    VideoPlayer(uri, Modifier.fillMaxSize())
                } else {
                    AsyncImage(
                        model = uri,
                        contentDescription = state.item.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Row(Modifier.fillMaxWidth().safeDrawingPadding(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.viewer_back), tint = Color.White)
            }
            Box(Modifier.weight(1f))
            if (state is ViewerState.Ready) {
                IconButton(onClick = { shareMedia(context, state.item) }) {
                    Icon(Icons.Rounded.Share, stringResource(R.string.viewer_share), tint = Color.White)
                }
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.viewer_delete), tint = Color.White)
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.viewer_delete_title)) },
            text = { Text(stringResource(R.string.viewer_delete_body)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text(stringResource(R.string.viewer_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.viewer_cancel)) } },
        )
    }
}

/** Media3 ExoPlayer: dosyayı akış olarak oynatır, belleğe tamamen yüklemez. */
@Composable
private fun VideoPlayer(uri: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(
        factory = { PlayerView(it).apply { this.player = player } },
        update = { it.player = player },
        modifier = modifier,
    )
}

fun shareMedia(context: Context, item: DownloadItem) {
    val uri = item.localUri ?: return
    val mime = if (item.type == MediaType.VIDEO) "video/*" else "image/*"
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, Uri.parse(uri))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
