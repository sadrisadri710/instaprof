package com.profins.feature.downloads

import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.profins.core.designsystem.component.EmptyState
import com.profins.core.designsystem.component.ProfinsCard
import com.profins.core.designsystem.component.SectionHeader
import com.profins.core.designsystem.theme.Spacing
import com.profins.core.domain.model.DownloadError
import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.DownloadStatus
import com.profins.core.domain.model.MediaCategory
import com.profins.core.domain.model.MediaType

@get:StringRes
val MediaCategory.label: Int
    get() = when (this) {
        MediaCategory.STORIES -> R.string.downloads_tab_stories
        MediaCategory.REELS -> R.string.downloads_tab_reels
        MediaCategory.PHOTOS -> R.string.downloads_tab_photos
        MediaCategory.VIDEOS -> R.string.downloads_tab_videos
        MediaCategory.HIGHLIGHTS -> R.string.downloads_tab_highlights
    }

val MediaCategory.icon: ImageVector
    get() = when (this) {
        MediaCategory.STORIES -> Icons.Rounded.HistoryToggleOff
        MediaCategory.REELS -> Icons.Rounded.SlowMotionVideo
        MediaCategory.PHOTOS -> Icons.Rounded.Photo
        MediaCategory.VIDEOS -> Icons.Rounded.Movie
        MediaCategory.HIGHLIGHTS -> Icons.Rounded.AutoAwesome
    }

@Composable
fun DownloadsEntry(contentPadding: PaddingValues, onOpenMedia: (Long) -> Unit, viewModel: DownloadsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DownloadsScreen(
        state = state,
        contentPadding = contentPadding,
        onSelect = viewModel::select,
        onOpenMedia = onOpenMedia,
        onCancel = viewModel::cancel,
        onRetry = viewModel::retry,
        onRemove = viewModel::remove,
    )
}

@Composable
fun DownloadsScreen(
    state: DownloadsUiState,
    contentPadding: PaddingValues,
    onSelect: (MediaCategory) -> Unit,
    onOpenMedia: (Long) -> Unit,
    onCancel: (Long) -> Unit,
    onRetry: (Long) -> Unit,
    onRemove: (Long) -> Unit,
) {
    val full = { _: Any -> GridItemSpan(3) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(bottom = Spacing.xl),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item(span = { GridItemSpan(3) }) {
            Text(
                stringResource(R.string.downloads_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.lg),
            )
        }
        if (state.queue.isNotEmpty()) {
            item(span = { GridItemSpan(3) }) {
                SectionHeader(stringResource(R.string.downloads_queue), Modifier.padding(horizontal = Spacing.screenHorizontal))
            }
            items(state.queue, key = { "q${it.id}" }, span = { full(it) }) { item ->
                QueueRow(item, onCancel, onRetry, onRemove, Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.xs))
            }
        }
        item(span = { GridItemSpan(3) }) {
            PrimaryScrollableTabRow(
                selectedTabIndex = state.selected.ordinal,
                edgePadding = Spacing.screenHorizontal,
                modifier = Modifier.padding(top = Spacing.sm, bottom = Spacing.sm),
            ) {
                MediaCategory.entries.forEach { category ->
                    val count = state.count(category)
                    Tab(
                        selected = category == state.selected,
                        onClick = { onSelect(category) },
                        text = { Text(stringResource(category.label)) },
                        icon = {
                            BadgedBox(badge = { if (count > 0) Badge { Text("$count") } }) {
                                Icon(category.icon, contentDescription = null)
                            }
                        },
                        modifier = Modifier.testTag("tab_${category.name}"),
                    )
                }
            }
        }
        if (!state.loading && state.visible.isEmpty()) {
            item(span = { GridItemSpan(3) }) {
                EmptyState(
                    icon = state.selected.icon,
                    title = stringResource(R.string.downloads_empty_title, stringResource(state.selected.label)),
                    message = stringResource(R.string.downloads_empty_body),
                )
            }
        } else {
            items(state.visible, key = { it.id }, contentType = { "thumb" }) { item -> MediaThumbnail(item, onClick = { onOpenMedia(item.id) }) }
        }
    }
}

@Composable
fun MediaThumbnail(item: DownloadItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .testTag("thumb_${item.id}"),
    ) {
        AsyncImage(
            model = item.localUri,
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (item.type == MediaType.VIDEO) {
            Icon(
                Icons.Rounded.PlayCircle,
                contentDescription = stringResource(R.string.downloads_video),
                tint = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp),
            )
        }
    }
}

@Composable
private fun QueueRow(
    item: DownloadItem,
    onCancel: (Long) -> Unit,
    onRetry: (Long) -> Unit,
    onRemove: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    ProfinsCard(modifier.fillMaxWidth().testTag("queue_${item.id}"), contentPadding = PaddingValues(Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val status = when {
                    item.status == DownloadStatus.FAILED -> stringResource(item.error.messageRes())
                    item.status == DownloadStatus.QUEUED && item.error != null -> stringResource(R.string.downloads_status_queued_retry)
                    item.status == DownloadStatus.QUEUED -> stringResource(R.string.downloads_status_queued)
                    item.totalBytes != null -> stringResource(
                        R.string.downloads_status_running,
                        Formatter.formatShortFileSize(context, item.bytesDownloaded),
                        Formatter.formatShortFileSize(context, item.totalBytes!!),
                    )
                    else -> stringResource(R.string.downloads_status_running_unknown, Formatter.formatShortFileSize(context, item.bytesDownloaded))
                }
                Text(
                    status,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (item.status == DownloadStatus.FAILED) {
                TextButton(onClick = { onRemove(item.id) }) { Text(stringResource(R.string.downloads_remove)) }
                TextButton(onClick = { onRetry(item.id) }, modifier = Modifier.testTag("retry_${item.id}")) {
                    Text(stringResource(R.string.downloads_retry))
                }
            } else {
                TextButton(onClick = { onCancel(item.id) }, modifier = Modifier.testTag("cancel_${item.id}")) {
                    Text(stringResource(R.string.downloads_cancel))
                }
            }
        }
        if (item.status.isActive) {
            val progress = item.progress
            if (progress != null && item.status == DownloadStatus.RUNNING) {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).clip(MaterialTheme.shapes.small))
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).clip(MaterialTheme.shapes.small))
            }
        }
    }
}

@StringRes
internal fun DownloadError?.messageRes(): Int = when (this) {
    DownloadError.NETWORK -> R.string.downloads_error_network
    DownloadError.SOURCE_UNAVAILABLE -> R.string.downloads_error_source
    DownloadError.STORAGE -> R.string.downloads_error_storage
    DownloadError.PERMISSION -> R.string.downloads_error_permission
    DownloadError.UNKNOWN, null -> R.string.downloads_error_unknown
}
