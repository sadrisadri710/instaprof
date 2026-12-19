package com.profins.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.profins.core.designsystem.component.AccountAvatar
import com.profins.core.designsystem.component.BrandMark
import com.profins.core.designsystem.component.EmptyState
import com.profins.core.designsystem.component.ProfinsCard
import com.profins.core.designsystem.component.SearchBarEntry
import com.profins.core.designsystem.component.SectionHeader
import com.profins.core.designsystem.theme.Spacing
import coil3.compose.AsyncImage
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.DownloadItem
import com.profins.core.domain.model.MediaType
import com.profins.core.domain.model.FavoriteAccount

@Composable
fun HomeEntry(
    onSearchClick: () -> Unit,
    onConnectClick: () -> Unit,
    onFavoritesClick: () -> Unit,
    onDownloadsClick: () -> Unit,
    onOpenMedia: (Long) -> Unit,
    contentPadding: PaddingValues,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(state, onSearchClick, onConnectClick, onFavoritesClick, onDownloadsClick, onOpenMedia, contentPadding)
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onSearchClick: () -> Unit,
    onConnectClick: () -> Unit,
    onFavoritesClick: () -> Unit,
    onDownloadsClick: () -> Unit = {},
    onOpenMedia: (Long) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(),
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.screenHorizontal,
            end = Spacing.screenHorizontal,
            top = contentPadding.calculateTopPadding() + Spacing.lg,
            bottom = contentPadding.calculateBottomPadding() + Spacing.xl,
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandMark(size = 44.dp)
                Spacer(Modifier.width(Spacing.md))
                Column {
                    Text(stringResource(R.string.home_greeting), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.home_title), style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
        item { SearchBarEntry(stringResource(R.string.home_search_placeholder), onSearchClick) }
        if (!state.loading) {
            item {
                if (state.account != null) ConnectedAccountCard(state.account) else ConnectCard(onConnectClick)
            }
        }
        item {
            SectionHeader(stringResource(R.string.home_favorites)) {
                if (state.favorites.isNotEmpty()) {
                    TextButton(onClick = onFavoritesClick) { Text(stringResource(R.string.home_see_all)) }
                }
            }
            if (state.favorites.isEmpty()) {
                Text(
                    stringResource(R.string.home_favorites_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                FavoritesStrip(state.favorites)
            }
        }
        item {
            SectionHeader(stringResource(R.string.home_recent_downloads)) {
                if (state.recentDownloads.isNotEmpty()) {
                    TextButton(onClick = onDownloadsClick) { Text(stringResource(R.string.home_see_all)) }
                }
            }
            if (state.recentDownloads.isEmpty()) {
                ProfinsCard(Modifier.fillMaxWidth()) {
                    EmptyState(
                        icon = Icons.Rounded.Download,
                        title = stringResource(R.string.home_downloads_empty_title),
                        message = stringResource(R.string.home_downloads_empty_body),
                    )
                }
            } else {
                RecentDownloadsStrip(state.recentDownloads, onOpenMedia)
            }
        }
    }
}

@Composable
private fun ConnectedAccountCard(account: ConnectedAccount) {
    ProfinsCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccountAvatar(account.profilePictureUrl, account.username, size = 52.dp)
            Spacer(Modifier.width(Spacing.md))
            Column {
                Text(account.name ?: account.username, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.home_connected_as, account.username),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                account.facebookPageName?.let {
                    Text(
                        stringResource(R.string.home_connected_page, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectCard(onConnectClick: () -> Unit) {
    ProfinsCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.home_connect_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(Spacing.xs))
        Text(
            stringResource(R.string.home_connect_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(Spacing.md))
        FilledTonalButton(onClick = onConnectClick) { Text(stringResource(R.string.home_connect_action)) }
    }
}

@Composable
private fun RecentDownloadsStrip(items: List<DownloadItem>, onOpenMedia: (Long) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        items(items, key = { it.id }) { item ->
            Box(
                Modifier
                    .size(width = 104.dp, height = 136.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onOpenMedia(item.id) }
                    .testTag("recent_${item.id}"),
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
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoritesStrip(favorites: List<FavoriteAccount>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        items(favorites, key = { it.username }) { favorite ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 72.dp)) {
                AccountAvatar(favorite.profilePictureUrl, favorite.username, size = 60.dp)
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    favorite.username,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
        }
    }
}
