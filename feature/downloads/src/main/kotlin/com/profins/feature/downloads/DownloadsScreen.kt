package com.profins.feature.downloads

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.profins.core.designsystem.component.EmptyState
import com.profins.core.designsystem.theme.Spacing
import kotlinx.serialization.Serializable

/** Raporla aynı kategoriler; gerçek liste indirme motoruyla (2. aşama) dolacak. */
enum class DownloadCategory(@StringRes val label: Int, val icon: ImageVector) {
    STORIES(R.string.downloads_tab_stories, Icons.Rounded.HistoryToggleOff),
    REELS(R.string.downloads_tab_reels, Icons.Rounded.SlowMotionVideo),
    PHOTOS(R.string.downloads_tab_photos, Icons.Rounded.Photo),
    VIDEOS(R.string.downloads_tab_videos, Icons.Rounded.Movie),
    HIGHLIGHTS(R.string.downloads_tab_highlights, Icons.Rounded.AutoAwesome),
}

@Composable
fun DownloadsScreen(contentPadding: PaddingValues = PaddingValues()) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val categories = DownloadCategory.entries
    Column(Modifier.fillMaxSize().padding(contentPadding)) {
        Text(
            stringResource(R.string.downloads_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.lg),
        )
        PrimaryScrollableTabRow(selectedTabIndex = selected, edgePadding = Spacing.screenHorizontal) {
            categories.forEachIndexed { index, category ->
                Tab(
                    selected = index == selected,
                    onClick = { selected = index },
                    text = { Text(stringResource(category.label)) },
                    icon = { Icon(category.icon, contentDescription = null) },
                )
            }
        }
        val category = categories[selected]
        EmptyState(
            icon = category.icon,
            title = stringResource(R.string.downloads_empty_title, stringResource(category.label)),
            message = stringResource(R.string.downloads_empty_body),
            modifier = Modifier.padding(top = Spacing.xl),
        )
    }
}

@Serializable
data object DownloadsRoute

fun NavGraphBuilder.downloadsScreen(contentPadding: PaddingValues) {
    composable<DownloadsRoute> { DownloadsScreen(contentPadding) }
}
