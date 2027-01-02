package com.sanzenkai.mangatracker.ui.sitehealth

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sanzenkai.mangatracker.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SiteHealthScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun blockedVerificationOffersBrowserAndRetryButNotManualConfiguration() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val openedUrls = mutableListOf<String>()
        val retriedMangaIds = mutableListOf<String>()
        composeRule.setContent {
            MaterialTheme {
                SiteHealthScreen(
                    state = SiteHealthUiState(
                        isLoading = false,
                        mangas = listOf(
                            SiteHealthManga(
                                id = "manga-1",
                                title = "Blocked manga",
                                lastSuccessfulCheckAtEpochMillis = null,
                                reason = SiteHealthReason.AUTOMATIC_VERIFICATION_BLOCKED,
                                siteUrl = "https://example.test/series/manga-1",
                                configurationUrl = "https://example.test/series/manga-1",
                            ),
                        ),
                    ),
                    onBack = {},
                    onRetry = { retriedMangaIds += it },
                    onConfigureSite = {},
                    onOpenBrowser = { openedUrls += it },
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.automatic_verification_blocked_message))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.open_site_in_browser))
            .assertIsDisplayed()
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.site_health_retry))
            .assertIsDisplayed()
            .performClick()
        composeRule.onAllNodesWithText(context.getString(R.string.site_health_configure))
            .assertCountEquals(0)

        assertEquals(listOf("https://example.test/series/manga-1"), openedUrls)
        assertEquals(listOf("manga-1"), retriedMangaIds)
    }
}
