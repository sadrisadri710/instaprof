package com.profins.feature.favorites

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.profins.core.designsystem.component.AccountAvatar
import com.profins.core.designsystem.component.EmptyState
import com.profins.core.designsystem.component.ProfinsCard
import com.profins.core.designsystem.theme.Spacing
import com.profins.core.domain.model.FavoriteAccount

@Composable
fun FavoritesEntry(contentPadding: PaddingValues, onOpenProfile: (String) -> Unit, viewModel: FavoritesViewModel = hiltViewModel()) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    FavoritesScreen(favorites, viewModel::remove, contentPadding, onOpenProfile)
}

@Composable
fun FavoritesScreen(
    favorites: List<FavoriteAccount>?,
    onRemove: (String) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    onOpenProfile: (String) -> Unit = {},
) {
    Column(Modifier.fillMaxSize().padding(contentPadding)) {
        Text(
            stringResource(R.string.favorites_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.lg),
        )
        when {
            favorites == null -> Unit
            favorites.isEmpty() -> EmptyState(
                Icons.Rounded.FavoriteBorder,
                stringResource(R.string.favorites_empty_title),
                stringResource(R.string.favorites_empty_body),
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = Spacing.screenHorizontal, vertical = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                items(favorites, key = { it.username }) { FavoriteRow(it, onRemove, onOpenProfile) }
            }
        }
    }
}

@Composable
private fun FavoriteRow(favorite: FavoriteAccount, onRemove: (String) -> Unit, onOpenProfile: (String) -> Unit) {
    ProfinsCard(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable { onOpenProfile(favorite.username) }
            .testTag("favorite_${favorite.username}"),
        contentPadding = PaddingValues(Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccountAvatar(favorite.profilePictureUrl, favorite.username)
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f)) {
                Text("@${favorite.username}", style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(if (favorite.notificationsEnabled) R.string.favorites_notifications_on else R.string.favorites_notifications_off),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { onRemove(favorite.username) }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.favorites_remove, favorite.username))
            }
        }
    }
}
