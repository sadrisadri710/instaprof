package com.profins.feature.profile

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.text.format.DateUtils
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.profins.core.designsystem.component.AccountAvatar
import com.profins.core.designsystem.component.EmptyState
import com.profins.core.designsystem.component.ProfinsCard
import com.profins.core.designsystem.theme.Spacing
import com.profins.core.domain.model.EnqueueResult
import com.profins.core.domain.model.InstagramError
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.model.InstagramProfile
import com.profins.core.domain.model.MediaKind
import com.profins.core.domain.usecase.DownloadSummary
import java.text.NumberFormat

@Composable
fun ProfileEntry(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onConnect: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            val text = when (event) {
                is ProfileEvent.Downloaded -> event.summary.describe(resources)
                is ProfileEvent.ProfilePicture -> resources.getString(
                    if (event.result is EnqueueResult.Enqueued) R.string.profile_picture_queued else R.string.profile_picture_exists,
                )
            }
            snackbar.showSnackbar(text)
        }
    }
    Box(Modifier.fillMaxSize()) {
        ProfileScreen(
            state = state,
            isFavorite = favorite,
            contentPadding = contentPadding,
            actions = ProfileActions(
                onBack = onBack,
                onConnect = onConnect,
                onRetry = viewModel::load,
                onLoadMore = viewModel::loadMore,
                onSelectTab = viewModel::selectTab,
                onRetryStories = viewModel::loadStories,
                onToggleSelection = viewModel::toggleSelection,
                onSelectAll = viewModel::selectAllVisible,
                onClearSelection = viewModel::clearSelection,
                onDownloadSelected = viewModel::downloadSelected,
                onDownloadAll = viewModel::downloadAllVisible,
                onDownload = viewModel::download,
                onToggleFavorite = viewModel::toggleFavorite,
                onSaveProfilePicture = viewModel::saveProfilePicture,
                onOpenUrl = { openUrl(context, it) },
            ),
        )
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).padding(bottom = contentPadding.calculateBottomPadding()),
        )
    }
}

data class ProfileActions(
    val onBack: () -> Unit = {},
    val onConnect: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onSelectTab: (ProfileTab) -> Unit = {},
    val onRetryStories: () -> Unit = {},
    val onToggleSelection: (String) -> Unit = {},
    val onSelectAll: () -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onDownloadSelected: () -> Unit = {},
    val onDownloadAll: () -> Unit = {},
    val onDownload: (InstagramMedia) -> Unit = {},
    val onToggleFavorite: () -> Unit = {},
    val onSaveProfilePicture: () -> Unit = {},
    val onOpenUrl: (String) -> Unit = {},
)

@Composable
fun ProfileScreen(
    state: ProfileUiState,
    isFavorite: Boolean,
    actions: ProfileActions,
    contentPadding: PaddingValues = PaddingValues(),
) {
    var preview by remember { mutableStateOf<InstagramMedia?>(null) }
    var avatarDialog by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
        TopBar(state, isFavorite, actions)
        when {
            state.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.testTag("profileLoading"))
            }
            state.error != null -> ErrorContent(state.error, state.username, actions)
            state.profile != null -> LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize().testTag("profileGrid"),
                contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + Spacing.xl),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                state.cachedAtEpochMillis?.let { cachedAt -> fullWidth("cachedNotice") { CachedNotice(cachedAt, state) } }
                fullWidth { ProfileHeader(state.profile, isFavorite, actions, onAvatarClick = { avatarDialog = true }) }
                fullWidth { Tabs(state, actions.onSelectTab) }
                tabContent(state, actions, onPreview = { preview = it })
            }
        }
    }
    preview?.let { media ->
        MediaPreviewDialog(
            media = media,
            onDismiss = { preview = null },
            onDownload = {
                actions.onDownload(media)
                preview = null
            },
            onOpenUrl = actions.onOpenUrl,
        )
    }
    if (avatarDialog && state.profile?.profilePictureUrl != null) {
        AlertDialog(
            onDismissRequest = { avatarDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    actions.onSaveProfilePicture()
                    avatarDialog = false
                }) { Text(stringResource(R.string.profile_save_picture)) }
            },
            dismissButton = { TextButton(onClick = { avatarDialog = false }) { Text(stringResource(R.string.profile_close)) } },
            title = { Text("@${state.profile.username}") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(
                        model = state.profile.profilePictureUrl,
                        contentDescription = state.profile.username,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(200.dp).clip(MaterialTheme.shapes.extraLarge),
                    )
                    Spacer(Modifier.height(Spacing.md))
                    Text(stringResource(R.string.profile_save_picture_note), style = MaterialTheme.typography.bodySmall)
                }
            },
        )
    }
}

@Composable
private fun CachedNotice(cachedAt: Long, state: ProfileUiState) {
    val age = DateUtils.getRelativeTimeSpanString(cachedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
    val text = state.refreshError?.let { stringResource(R.string.profile_cached_notice, age, errorText(it, state.username)) }
        ?: stringResource(R.string.profile_cached_refreshing, age)
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.xs).testTag("cachedNotice"),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(Spacing.md),
        )
    }
}

@Composable
private fun TopBar(state: ProfileUiState, isFavorite: Boolean, actions: ProfileActions) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.selecting) {
            IconButton(onClick = actions.onClearSelection) {
                Icon(Icons.Rounded.Close, stringResource(R.string.profile_cancel_selection))
            }
            Text(
                stringResource(R.string.profile_selected, state.selection.size),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).testTag("selectionCount"),
            )
            IconButton(onClick = actions.onSelectAll) { Icon(Icons.Rounded.SelectAll, stringResource(R.string.profile_select_all)) }
            IconButton(onClick = actions.onDownloadSelected, enabled = !state.busy, modifier = Modifier.testTag("downloadSelected")) {
                Icon(Icons.Rounded.Download, stringResource(R.string.profile_download))
            }
        } else {
            IconButton(onClick = actions.onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.profile_back)) }
            Text(
                "@${state.username}",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            val profile = state.profile
            if (profile != null && !profile.isOwnAccount) {
                IconButton(onClick = actions.onToggleFavorite, modifier = Modifier.testTag("favoriteToggle")) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        stringResource(if (isFavorite) R.string.profile_favorite_remove else R.string.profile_favorite_add),
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (profile != null) {
                IconButton(onClick = { actions.onOpenUrl(instagramProfileUrl(profile.username)) }) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(R.string.profile_open_instagram))
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(profile: InstagramProfile, isFavorite: Boolean, actions: ProfileActions, onAvatarClick: () -> Unit) {
    Column(Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .clip(MaterialTheme.shapes.extraLarge)
                    .clickable(onClick = onAvatarClick)
                    .testTag("profileAvatar"),
            ) {
                AccountAvatar(profile.profilePictureUrl, profile.username, size = 84.dp)
            }
            Spacer(Modifier.width(Spacing.lg))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat(profile.mediaCount, stringResource(R.string.profile_media_count))
                Stat(profile.followersCount, stringResource(R.string.profile_followers))
                Stat(profile.followsCount, stringResource(R.string.profile_following))
            }
        }
        Spacer(Modifier.height(Spacing.md))
        profile.name?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        if (profile.isOwnAccount) {
            Text(
                stringResource(R.string.profile_own_badge),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        profile.biography?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Spacing.xs))
        }
        profile.website?.takeIf { it.isNotBlank() }?.let { site ->
            Text(
                site,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = Spacing.xs).clickable { actions.onOpenUrl(site) },
            )
        }
        if (!profile.isOwnAccount) {
            Spacer(Modifier.height(Spacing.md))
            if (isFavorite) {
                OutlinedButton(onClick = actions.onToggleFavorite, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.profile_favorite_remove))
                }
            } else {
                FilledTonalButton(onClick = actions.onToggleFavorite, modifier = Modifier.fillMaxWidth().testTag("favoriteButton")) {
                    Text(stringResource(R.string.profile_favorite_add))
                }
            }
        }
    }
}

@Composable
private fun Stat(value: Long?, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value?.let { NumberFormat.getIntegerInstance().format(it) } ?: "–", style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Tabs(state: ProfileUiState, onSelect: (ProfileTab) -> Unit) {
    val tabs = ProfileTab.entries
    PrimaryTabRow(selectedTabIndex = tabs.indexOf(state.tab)) {
        tabs.forEach { tab ->
            Tab(
                selected = state.tab == tab,
                onClick = { onSelect(tab) },
                text = {
                    Text(
                        stringResource(
                            when (tab) {
                                ProfileTab.POSTS -> R.string.profile_posts
                                ProfileTab.REELS -> R.string.profile_reels
                                ProfileTab.STORIES -> R.string.profile_stories
                            },
                        ),
                    )
                },
                modifier = Modifier.testTag("tab_${tab.name}"),
            )
        }
    }
}

private fun LazyGridScope.fullWidth(key: String? = null, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = "fullWidth") { content() }
}

private fun LazyGridScope.tabContent(state: ProfileUiState, actions: ProfileActions, onPreview: (InstagramMedia) -> Unit) {
    val own = state.profile?.isOwnAccount == true
    if (state.tab == ProfileTab.STORIES) {
        when {
            !own -> fullWidth("storiesNote") {
                EmptyState(Icons.Rounded.LockClock, stringResource(R.string.profile_stories), stringResource(R.string.profile_stories_others))
            }
            state.stories is StoriesState.Loading || state.stories is StoriesState.Idle -> fullWidth("storiesLoading") {
                Box(Modifier.fillMaxWidth().padding(Spacing.xl), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            state.stories is StoriesState.Failed -> fullWidth("storiesError") {
                ErrorContent(state.stories.error, state.username, actions.copy(onRetry = actions.onRetryStories))
            }
        }
        if (!own || state.stories !is StoriesState.Loaded) return
    }
    val items = state.visibleMedia
    if (items.isEmpty()) {
        fullWidth("empty") {
            val message = when (state.tab) {
                ProfileTab.POSTS -> R.string.profile_empty_posts
                ProfileTab.REELS -> R.string.profile_empty_reels
                ProfileTab.STORIES -> R.string.profile_empty_stories
            }
            Text(
                stringResource(message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(Spacing.xl),
            )
        }
    } else {
        if (!state.selecting) {
            fullWidth("downloadAll") {
                TextButton(
                    onClick = actions.onDownloadAll,
                    enabled = !state.busy,
                    modifier = Modifier.padding(horizontal = Spacing.sm).testTag("downloadAll"),
                ) {
                    Icon(Icons.Rounded.Download, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(R.string.profile_download_all_loaded))
                }
            }
        }
        items(items, key = { it.id }, contentType = { "media" }) { media ->
            MediaTile(
                media = media,
                selected = media.id in state.selection,
                onClick = { if (state.selecting) actions.onToggleSelection(media.id) else onPreview(media) },
                onLongClick = { actions.onToggleSelection(media.id) },
            )
        }
    }
    if (state.tab != ProfileTab.STORIES) {
        fullWidth("footer") { Footer(state, actions) }
    }
}

@Composable
private fun Footer(state: ProfileUiState, actions: ProfileActions) {
    Box(Modifier.fillMaxWidth().padding(Spacing.lg), contentAlignment = Alignment.Center) {
        when {
            state.loadingMore -> CircularProgressIndicator(Modifier.size(28.dp))
            state.nextCursor != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                state.loadMoreError?.let {
                    Text(errorText(it, state.username), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(Spacing.sm))
                }
                OutlinedButton(onClick = actions.onLoadMore, modifier = Modifier.testTag("loadMore")) {
                    Text(stringResource(R.string.profile_load_more))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaTile(media: InstagramMedia, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    Box(
        Modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary) else Modifier)
            .testTag("media_${media.id}"),
    ) {
        media.previewUrl?.let {
            AsyncImage(model = it, contentDescription = media.caption, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } ?: Icon(Icons.Rounded.Block, null, Modifier.align(Alignment.Center), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        val badge = when (media.kind) {
            MediaKind.VIDEO -> Icons.Rounded.PlayCircle
            MediaKind.CAROUSEL -> Icons.Rounded.Collections
            MediaKind.IMAGE -> null
        }
        badge?.let { Icon(it, null, tint = Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp)) }
        if (!media.isDownloadable()) {
            Icon(Icons.Rounded.Block, stringResource(R.string.profile_unavailable), tint = Color.White, modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).size(16.dp))
        }
        if (selected) {
            Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.TopStart).padding(6.dp).background(Color.White, MaterialTheme.shapes.extraLarge))
        }
    }
}

/** API dosyayı vermediyse (telifli ses vb.) indirilemez. Albümde en az bir öğe yeterli. */
internal fun InstagramMedia.isDownloadable(): Boolean =
    // İndirme planıyla aynı kural: albüm öğeleri yoksa albümün kendi adresi kullanılır.
    if (kind == MediaKind.CAROUSEL && children.isNotEmpty()) children.any { it.mediaUrl != null } else mediaUrl != null

@Composable
private fun MediaPreviewDialog(media: InstagramMedia, onDismiss: () -> Unit, onDownload: () -> Unit, onOpenUrl: (String) -> Unit) {
    val downloadable = media.isDownloadable()
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDownload, enabled = downloadable, modifier = Modifier.testTag("previewDownload")) {
                Text(stringResource(if (downloadable) R.string.profile_download else R.string.profile_unavailable))
            }
        },
        dismissButton = {
            Row {
                media.permalink?.let { link ->
                    TextButton(onClick = { onOpenUrl(link) }) { Text(stringResource(R.string.profile_open_instagram)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.profile_close)) }
            }
        },
        text = {
            Column {
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceVariant) {
                    AsyncImage(
                        model = media.previewUrl,
                        contentDescription = media.caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    )
                }
                val kindLabel = when (media.kind) {
                    MediaKind.VIDEO -> stringResource(R.string.profile_media_video)
                    MediaKind.CAROUSEL -> stringResource(R.string.profile_media_carousel) + " · " + media.children.size
                    MediaKind.IMAGE -> null
                }
                kindLabel?.let { Text(it, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = Spacing.sm)) }
                media.caption?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Spacing.sm))
                }
                if (!downloadable) {
                    Text(stringResource(R.string.profile_unavailable_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.sm))
                }
            }
        },
    )
}

@Composable
private fun ErrorContent(error: InstagramError, username: String, actions: ProfileActions) {
    val icon = when (error) {
        InstagramError.Network -> Icons.Rounded.CloudOff
        InstagramError.RateLimited -> Icons.Rounded.HourglassEmpty
        InstagramError.NotFoundOrNotProfessional -> Icons.Rounded.PersonSearch
        else -> Icons.Rounded.ErrorOutline
    }
    Column(
        Modifier.fillMaxWidth().padding(Spacing.screenHorizontal).testTag("profileError"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ProfinsCard(Modifier.fillMaxWidth()) {
            EmptyState(icon, "@$username", errorText(error, username))
            Spacer(Modifier.height(Spacing.md))
            val needsConnect = error == InstagramError.NotSignedIn || error == InstagramError.SessionExpired ||
                error == InstagramError.RequiresFacebookLogin
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (needsConnect) {
                    FilledTonalButton(onClick = actions.onConnect) { Text(stringResource(R.string.profile_connect)) }
                } else if (error != InstagramError.NotFoundOrNotProfessional) {
                    FilledTonalButton(onClick = actions.onRetry, modifier = Modifier.testTag("retry")) { Text(stringResource(R.string.profile_retry)) }
                }
            }
        }
    }
}

@Composable
private fun errorText(error: InstagramError, username: String): String = when (error) {
    InstagramError.NotSignedIn -> stringResource(R.string.profile_error_not_signed_in)
    InstagramError.NotFoundOrNotProfessional -> stringResource(R.string.profile_error_not_found, username)
    InstagramError.RequiresFacebookLogin -> stringResource(R.string.profile_error_requires_facebook)
    InstagramError.RateLimited -> stringResource(R.string.profile_error_rate_limited)
    InstagramError.SessionExpired -> stringResource(R.string.profile_error_session)
    InstagramError.PermissionMissing -> stringResource(R.string.profile_error_permission)
    InstagramError.Network -> stringResource(R.string.profile_error_network)
    is InstagramError.Unknown -> stringResource(R.string.profile_error_unknown, error.message.orEmpty())
}

internal fun DownloadSummary.describe(resources: Resources): String = buildList {
    if (started > 0) add(resources.getString(R.string.profile_summary_started, started))
    if (alreadySaved > 0) add(resources.getString(R.string.profile_summary_already, alreadySaved))
    if (inProgress > 0) add(resources.getString(R.string.profile_summary_in_progress, inProgress))
    if (unavailable > 0) add(resources.getString(R.string.profile_summary_unavailable, unavailable))
}.joinToString(" ")

internal fun instagramProfileUrl(username: String) = "https://www.instagram.com/$username/"

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        // Tarayıcı yoksa sessizce yok sayılır.
    }
}
