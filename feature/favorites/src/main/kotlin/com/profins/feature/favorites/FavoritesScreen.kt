package com.profins.feature.favorites

import android.text.format.DateUtils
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
    val magnetOff by viewModel.magnetOff.collectAsStateWithLifecycle()
    FavoritesScreen(
        favorites = favorites,
        actions = FavoriteActions(
            onRemove = viewModel::remove,
            onOpenProfile = onOpenProfile,
            onNotificationsChange = viewModel::setNotifications,
            onAutoSaveChange = viewModel::setAutoSave,
            onMove = viewModel::move,
        ),
        magnetOff = magnetOff,
        contentPadding = contentPadding,
    )
}

data class FavoriteActions(
    val onRemove: (String) -> Unit = {},
    val onOpenProfile: (String) -> Unit = {},
    val onNotificationsChange: (String, Boolean) -> Unit = { _, _ -> },
    val onAutoSaveChange: (String, Boolean) -> Unit = { _, _ -> },
    val onMove: (String, Int) -> Unit = { _, _ -> },
)

@Composable
fun FavoritesScreen(
    favorites: List<FavoriteAccount>?,
    actions: FavoriteActions,
    magnetOff: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(),
    nowEpochMillis: Long = System.currentTimeMillis(),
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
                modifier = Modifier.testTag("favoritesList"),
                contentPadding = PaddingValues(horizontal = Spacing.screenHorizontal, vertical = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                if (magnetOff) {
                    item(key = "magnetOff") {
                        Text(
                            stringResource(R.string.favorites_magnet_off),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("magnetOffNote"),
                        )
                    }
                }
                itemsIndexed(favorites, key = { _, it -> it.username }) { index, favorite ->
                    FavoriteRow(favorite, isFirst = index == 0, isLast = index == favorites.lastIndex, actions, nowEpochMillis)
                }
            }
        }
    }
}

@Composable
private fun FavoriteRow(favorite: FavoriteAccount, isFirst: Boolean, isLast: Boolean, actions: FavoriteActions, now: Long) {
    val name = favorite.username
    ProfinsCard(Modifier.fillMaxWidth().testTag("favorite_$name"), contentPadding = PaddingValues(Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).clip(MaterialTheme.shapes.medium).clickable { actions.onOpenProfile(name) }.testTag("open_$name"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AccountAvatar(favorite.profilePictureUrl, name)
                Spacer(Modifier.width(Spacing.md))
                Column {
                    Text("@$name", style = MaterialTheme.typography.titleMedium)
                    val checked = favorite.lastCheckedAtEpochMillis
                    Text(
                        if (checked == null) stringResource(R.string.favorites_never_checked)
                        else stringResource(
                            R.string.favorites_last_checked,
                            DateUtils.getRelativeTimeSpanString(checked, now, DateUtils.MINUTE_IN_MILLIS).toString(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = { actions.onMove(name, -1) }, enabled = !isFirst, modifier = Modifier.testTag("up_$name")) {
                Icon(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.favorites_move_up, name))
            }
            IconButton(onClick = { actions.onMove(name, 1) }, enabled = !isLast, modifier = Modifier.testTag("down_$name")) {
                Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.favorites_move_down, name))
            }
            IconButton(onClick = { actions.onRemove(name) }, modifier = Modifier.testTag("remove_$name")) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.favorites_remove, name))
            }
        }
        HorizontalDivider(Modifier.padding(vertical = Spacing.sm))
        ToggleRow(stringResource(R.string.favorites_notify), null, favorite.notificationsEnabled, "notify_$name") {
            actions.onNotificationsChange(name, it)
        }
        ToggleRow(
            stringResource(R.string.favorites_auto_save),
            stringResource(R.string.favorites_auto_save_desc),
            favorite.autoSaveEnabled,
            "autosave_$name",
        ) { actions.onAutoSaveChange(name, it) }
    }
}

@Composable
private fun ToggleRow(title: String, description: String?, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            description?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.testTag(tag))
    }
}
