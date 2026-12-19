package com.profins.feature.favorites

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.profins.core.designsystem.theme.ProfinsTheme
import com.profins.core.domain.model.FavoriteAccount
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FavoritesScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `rows expose toggles, ordering and open profile`() {
        val events = mutableListOf<String>()
        compose.setContent {
            ProfinsTheme(dynamicColor = false) {
                FavoritesScreen(
                    favorites = listOf(
                        FavoriteAccount("nasa", null, null, true, false, 0, lastCheckedAtEpochMillis = 1_000),
                        FavoriteAccount("esa", null, null, false, false, 1),
                    ),
                    actions = FavoriteActions(
                        onOpenProfile = { events += "open:$it" },
                        onNotificationsChange = { u, e -> events += "notify:$u:$e" },
                        onAutoSaveChange = { u, e -> events += "save:$u:$e" },
                        onMove = { u, o -> events += "move:$u:$o" },
                    ),
                    magnetOff = true,
                    nowEpochMillis = 3_600_000,
                )
            }
        }
        compose.onNodeWithTag("magnetOffNote").assertExists()
        compose.onNodeWithTag("up_nasa").assertIsNotEnabled()
        compose.onNodeWithTag("open_nasa").performClick()
        compose.onNodeWithTag("autosave_nasa").performClick()
        compose.onNodeWithTag("favoritesList").performScrollToNode(hasTestTag("notify_esa"))
        compose.onNodeWithTag("notify_esa").performClick()
        compose.onNodeWithTag("favoritesList").performScrollToNode(hasTestTag("up_esa"))
        compose.onNodeWithTag("down_esa").assertIsNotEnabled()
        compose.onNodeWithTag("up_esa").performClick()
        assertEquals(listOf("open:nasa", "save:nasa:true", "notify:esa:true", "move:esa:-1"), events)
    }
}
