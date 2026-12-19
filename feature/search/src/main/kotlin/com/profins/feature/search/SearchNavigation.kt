package com.profins.feature.search

import androidx.compose.foundation.layout.PaddingValues
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data object SearchRoute

fun NavGraphBuilder.searchScreen(contentPadding: PaddingValues, onOpenProfile: (String) -> Unit) {
    composable<SearchRoute> { SearchEntry(contentPadding, onOpenProfile) }
}
