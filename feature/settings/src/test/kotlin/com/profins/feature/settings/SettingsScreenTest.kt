package com.profins.feature.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.profins.core.designsystem.theme.ProfinsTheme
import com.profins.core.domain.model.ConnectedAccount
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `theme selection, sign out and confirmed delete`() {
        var theme: ThemeMode? = null
        var signedOut = false
        var deleted = false
        compose.setContent {
            ProfinsTheme(dynamicColor = false) {
                SettingsScreen(
                    state = SettingsUiState(session = SessionState.SignedIn(ConnectedAccount("1", "profins", null, null, "Sayfa"))),
                    appVersion = "1.0",
                    contentPadding = PaddingValues(),
                    onThemeChange = { theme = it },
                    onDynamicColorChange = {},
                    onConnectClick = {},
                    onSignOut = { signedOut = true },
                    onDeleteAll = { deleted = true },
                    onOpenLegal = {},
                )
            }
        }
        compose.onNodeWithText("@profins").performScrollTo()
        compose.onNodeWithTag("theme_DARK").performScrollTo().performClick()
        assertEquals(ThemeMode.DARK, theme)
        compose.onNodeWithTag("signOut").performScrollTo().performClick()
        assertTrue(signedOut)
        compose.onNodeWithTag("clearAll").performScrollTo().performClick()
        compose.onNodeWithTag("confirmDelete").performClick()
        assertTrue(deleted)
    }
}
