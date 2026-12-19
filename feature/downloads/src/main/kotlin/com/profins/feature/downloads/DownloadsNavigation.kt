package com.profins.feature.downloads

import androidx.compose.foundation.layout.PaddingValues
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data object DownloadsRoute

@Serializable
data class MediaViewerRoute(val downloadId: Long)

fun NavGraphBuilder.downloadsScreens(contentPadding: PaddingValues, onOpenMedia: (Long) -> Unit, onBack: () -> Unit) {
    composable<DownloadsRoute> { DownloadsEntry(contentPadding, onOpenMedia) }
    composable<MediaViewerRoute> { MediaViewerEntry(onBack) }
}
