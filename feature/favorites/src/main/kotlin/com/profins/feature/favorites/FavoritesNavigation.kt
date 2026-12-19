package com.profins.feature.favorites

import androidx.compose.foundation.layout.PaddingValues
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data object FavoritesRoute

fun NavGraphBuilder.favoritesScreen(contentPadding: PaddingValues, onOpenProfile: (String) -> Unit) {
    composable<FavoritesRoute> { FavoritesEntry(contentPadding, onOpenProfile) }
}
