package com.profins.feature.search

import androidx.compose.foundation.layout.Arrangement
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
fun SearchEntry(contentPadding: PaddingValues, viewModel: SearchViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SearchScreen(state, viewModel::onQueryChange, contentPadding)
}

@Composable
fun SearchScreen(state: SearchUiState, onQueryChange: (String) -> Unit, contentPadding: PaddingValues = PaddingValues()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        Text(stringResource(R.string.search_title), style = MaterialTheme.typography.headlineMedium)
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
        )

        when (val parsed = state.parsed) {
            null -> EmptyState(Icons.Rounded.Search, stringResource(R.string.search_title), stringResource(R.string.search_intro))
            InstagramInput.Invalid -> EmptyState(Icons.Rounded.ErrorOutline, stringResource(R.string.search_invalid), "")
            else -> ParsedResultCard(parsed)
        }
    }
}

@Composable
private fun ParsedResultCard(input: InstagramInput) {
    ProfinsCard(Modifier.fillMaxWidth().testTag("parsedResult")) {
        val (title, note) = when (input) {
            is InstagramInput.Username -> stringResource(R.string.search_result_username, input.username) to null
            is InstagramInput.Post -> {
                val res = if (input.kind == PostKind.REEL) R.string.search_result_reel else R.string.search_result_post
                stringResource(res, input.shortcode) to input.ownerUsername?.let { stringResource(R.string.search_result_owner, it) }
            }
            is InstagramInput.Story -> stringResource(R.string.search_result_story, input.username) to stringResource(R.string.search_story_note)
            InstagramInput.Invalid -> "" to null
        }
        Text(title, style = MaterialTheme.typography.titleMedium)
        note?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Spacing.xs))
        }
        Text(
            stringResource(R.string.search_pending_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.md),
        )
    }
}
