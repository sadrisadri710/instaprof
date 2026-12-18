package com.profins.feature.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable

@Serializable
data object SettingsRoute

@Serializable
data class LegalRoute(val document: LegalDocument)

fun NavGraphBuilder.settingsScreens(
    appVersion: String,
    contentPadding: PaddingValues,
    onConnectClick: () -> Unit,
    onOpenLegal: (LegalDocument) -> Unit,
    onBack: () -> Unit,
) {
    composable<SettingsRoute> { SettingsEntry(appVersion, contentPadding, onConnectClick, onOpenLegal) }
    composable<LegalRoute> { entry -> LegalScreen(entry.toRoute<LegalRoute>().document, onBack) }
}
