package com.profins.feature.profile

import androidx.compose.foundation.layout.PaddingValues
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

@Serializable
data class ProfileRoute(val username: String)

fun NavGraphBuilder.profileScreen(contentPadding: PaddingValues, onBack: () -> Unit, onConnect: () -> Unit) {
    composable<ProfileRoute> { ProfileEntry(contentPadding = contentPadding, onBack = onBack, onConnect = onConnect) }
}
