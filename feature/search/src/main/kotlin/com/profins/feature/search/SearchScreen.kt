package com.profins.feature.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.profins.core.designsystem.component.AccountAvatar
import com.profins.core.designsystem.component.SectionHeader
import com.profins.core.domain.model.RecentProfile
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.profins.core.designsystem.component.EmptyState
import com.profins.core.designsystem.component.ProfinsCard
import com.profins.core.designsystem.theme.Spacing
import com.profins.core.domain.link.InstagramInput
import com.profins.core.domain.link.PostKind

@Composable
fun SearchEntry(contentPadding: PaddingValues, onOpenProfile: (String) -> Unit, viewModel: SearchViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SearchScreen(state, viewModel::onQueryChange, onOpenProfile, viewModel::clearRecent, contentPadding)
}

@Composable
fun SearchScreen(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onOpenProfile: (String) -> Unit = {},
    onClearRecent: () -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(),
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(horizontal = Spacing.screenHorizontal, vertical = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item { Text(stringResource(R.string.search_title), style = MaterialTheme.typography.headlineMedium) }
        item {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().testTag("searchField"),
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.search_clear))
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { state.targetUsername?.let(onOpenProfile) }),
            )
        }
        when (val parsed = state.parsed) {
            null -> {
                if (state.recent.isEmpty()) {
                    item { EmptyState(Icons.Rounded.Search, stringResource(R.string.search_title), stringResource(R.string.search_intro)) }
                } else {
                    item {
                        SectionHeader(stringResource(R.string.search_recent)) {
                            TextButton(onClick = onClearRecent) { Text(stringResource(R.string.search_recent_clear)) }
                        }
                    }
                    items(state.recent, key = { it.username }) { profile ->
                        RecentRow(profile, onClick = { onOpenProfile(profile.username) })
                    }
                }
            }
            InstagramInput.Invalid -> item { EmptyState(Icons.Rounded.ErrorOutline, stringResource(R.string.search_invalid), "") }
            else -> item { ParsedResultCard(parsed, state.targetUsername, onOpenProfile) }
        }
    }
}

@Composable
private fun RecentRow(profile: RecentProfile, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(vertical = Spacing.xs)
            .testTag("recent_${profile.username}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccountAvatar(profile.profilePictureUrl, profile.username, size = 44.dp)
        Spacer(Modifier.width(Spacing.md))
        Column {
            Text("@${profile.username}", style = MaterialTheme.typography.titleSmall)
            profile.name?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun ParsedResultCard(input: InstagramInput, target: String?, onOpenProfile: (String) -> Unit) {
    ProfinsCard(Modifier.fillMaxWidth().testTag("parsedResult")) {
        val (title, note) = when (input) {
            is InstagramInput.Username -> stringResource(R.string.search_result_username, input.username) to
                stringResource(R.string.search_professional_note)
            is InstagramInput.Post -> {
                val res = if (input.kind == PostKind.REEL) R.string.search_result_reel else R.string.search_result_post
                stringResource(res, input.shortcode) to
                    stringResource(if (input.ownerUsername != null) R.string.search_post_note else R.string.search_post_no_owner)
            }
            is InstagramInput.Story -> stringResource(R.string.search_result_story, input.username) to stringResource(R.string.search_story_note)
            InstagramInput.Invalid -> "" to null
        }
        Text(title, style = MaterialTheme.typography.titleMedium)
        note?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.xs))
        }
        if (target != null) {
            Spacer(Modifier.height(Spacing.md))
            FilledTonalButton(onClick = { onOpenProfile(target) }, modifier = Modifier.testTag("openProfile")) {
                Text(
                    if (input is InstagramInput.Username) stringResource(R.string.search_open_profile)
                    else stringResource(R.string.search_open_owner, target),
                )
            }
        }
    }
}
