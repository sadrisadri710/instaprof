package com.profins.feature.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

fun NavGraphBuilder.homeScreen(
    contentPadding: PaddingValues,
    onSearchClick: () -> Unit,
    onConnectClick: () -> Unit,
    onFavoritesClick: () -> Unit,
    onDownloadsClick: () -> Unit,
    onOpenMedia: (Long) -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    composable<HomeRoute> {
        HomeEntry(onSearchClick, onConnectClick, onFavoritesClick, onDownloadsClick, onOpenMedia, onOpenProfile, contentPadding)
    }
}
