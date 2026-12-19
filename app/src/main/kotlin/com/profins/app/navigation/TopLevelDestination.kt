package com.profins.app.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.profins.app.R
import com.profins.feature.downloads.DownloadsRoute
import com.profins.feature.favorites.FavoritesRoute
import com.profins.feature.home.HomeRoute
import com.profins.feature.search.SearchRoute
import com.profins.feature.settings.SettingsRoute
import kotlin.reflect.KClass

enum class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    HOME(HomeRoute, HomeRoute::class, R.string.nav_home, Icons.Outlined.Home, Icons.Rounded.Home),
    SEARCH(SearchRoute, SearchRoute::class, R.string.nav_search, Icons.Outlined.Search, Icons.Rounded.Search),
    FAVORITES(FavoritesRoute, FavoritesRoute::class, R.string.nav_favorites, Icons.Outlined.FavoriteBorder, Icons.Rounded.Favorite),
    DOWNLOADS(DownloadsRoute, DownloadsRoute::class, R.string.nav_downloads, Icons.Outlined.Download, Icons.Rounded.Download),
    SETTINGS(SettingsRoute, SettingsRoute::class, R.string.nav_settings, Icons.Outlined.Settings, Icons.Rounded.Settings),
}
