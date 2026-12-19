package com.profins.feature.profile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import com.profins.core.designsystem.theme.ProfinsTheme
import com.profins.core.domain.model.InstagramError
import com.profins.core.domain.model.InstagramMedia
import com.profins.core.domain.model.InstagramProfile
import com.profins.core.domain.model.MediaKind
import com.profins.core.domain.model.MediaProductType
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "tr")
class ProfileScreenTest {
    @get:Rule val compose = createComposeRule()

    private val profile = InstagramProfile("9", "nasa", "NASA", "Uzay", null, null, 1000, 5, 2, false)
    private val media = listOf(
        InstagramMedia("a", MediaKind.IMAGE, MediaProductType.FEED, "https://cdn/a.jpg", null, null, null, null, "nasa"),
        InstagramMedia("b", MediaKind.VIDEO, MediaProductType.FEED, null, null, null, null, null, "nasa"),
    )

    @Test
    fun `not found error explains professional-only limit without retry`() {
        compose.setContent {
            ProfinsTheme(dynamicColor = false) {
                ProfileScreen(ProfileUiState("ghost", loading = false, error = InstagramError.NotFoundOrNotProfessional), false, ProfileActions())
            }
        }
        compose.onNodeWithTag("profileError").assertIsDisplayed()
        compose.onNodeWithText("profesyonel hesap bulunamadı", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("retry").assertDoesNotExist()
    }

    @Test
    fun `grid supports favorite, long press selection and download all`() {
        var favorite = 0
        var selected: String? = null
        var downloadAll = 0
        var loadMore = 0
        compose.setContent {
            ProfinsTheme(dynamicColor = false) {
                ProfileScreen(
                    ProfileUiState("nasa", loading = false, profile = profile, media = media, nextCursor = "C"),
                    isFavorite = false,
                    actions = ProfileActions(
                        onToggleFavorite = { favorite++ },
                        onToggleSelection = { selected = it },
                        onDownloadAll = { downloadAll++ },
                        onLoadMore = { loadMore++ },
                    ),
                )
            }
        }
        compose.onNodeWithTag("favoriteButton").performClick()
        compose.onNodeWithTag("media_a").performTouchInput { longClick() }
        compose.onNodeWithTag("downloadAll").performClick()
        compose.onNodeWithTag("profileGrid").performScrollToNode(hasTestTag("loadMore"))
        compose.onNodeWithTag("loadMore").performClick()
        assertEquals(1, favorite)
        assertEquals("a", selected)
        assertEquals(1, downloadAll)
        assertEquals(1, loadMore)
    }

    @Test
    fun `stories tab explains limit for other accounts`() {
        compose.setContent {
            ProfinsTheme(dynamicColor = false) {
                ProfileScreen(
                    ProfileUiState("nasa", loading = false, profile = profile, media = media, tab = ProfileTab.STORIES),
                    false,
                    ProfileActions(),
                )
            }
        }
        val note = "başka hesapların hikâyelerini paylaşmıyor"
        compose.onNodeWithTag("profileGrid").performScrollToNode(hasText(note, substring = true))
        compose.onNodeWithText(note, substring = true).assertIsDisplayed()
        compose.onNodeWithTag("media_a").assertDoesNotExist()
    }

    @Test
    fun `selection mode shows count and downloads`() {
        var downloaded = false
        compose.setContent {
            ProfinsTheme(dynamicColor = false) {
                ProfileScreen(
                    ProfileUiState("nasa", loading = false, profile = profile, media = media, selection = setOf("a")),
                    false,
                    ProfileActions(onDownloadSelected = { downloaded = true }),
                )
            }
        }
        compose.onNodeWithText("1 seçili").assertIsDisplayed()
        compose.onNodeWithTag("downloadSelected").performClick()
        assertTrue(downloaded)
    }

    @Test
    fun `offline error offers retry and session expiry offers reconnect`() {
        var retried = false
        var state by androidx.compose.runtime.mutableStateOf(ProfileUiState("nasa", loading = false, error = InstagramError.Network))
        compose.setContent {
            ProfinsTheme(dynamicColor = false) { ProfileScreen(state, false, ProfileActions(onRetry = { retried = true })) }
        }
        compose.onNodeWithText("İnternet bağlantısı yok.").assertIsDisplayed()
        compose.onNodeWithTag("retry").performClick()
        assertTrue(retried)

        state = ProfileUiState("nasa", loading = false, error = InstagramError.SessionExpired)
        compose.onNodeWithText("Facebook ile bağlan").assertIsDisplayed()
        compose.onNodeWithTag("retry").assertDoesNotExist()
    }
}
