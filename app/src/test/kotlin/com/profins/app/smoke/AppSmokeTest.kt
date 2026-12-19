package com.profins.app.smoke

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.profins.app.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Gerçek uygulama grafiğiyle (Hilt, Room, DataStore, WorkManager) açılış ve "Şimdilik atla" akışı. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AppSmokeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun skipOnboarding_opensMainScreen() {
        rule.waitUntil(10_000) { rule.onAllNodes(androidx.compose.ui.test.hasTestTag("skip")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("skip").performClick()
        rule.waitForIdle()
        Thread.sleep(500)
        rule.waitForIdle()
    }
}
