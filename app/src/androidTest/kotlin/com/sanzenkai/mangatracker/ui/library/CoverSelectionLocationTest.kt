package com.sanzenkai.mangatracker.ui.library

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.ui.details.MangaDetailScreen
import com.sanzenkai.mangatracker.ui.details.MangaDetailUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CoverSelectionLocationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun libraryDoesNotOfferCoverChangeAction() {
        composeRule.setContent {
            MaterialTheme {
                LibraryScreen(
                    state = LibraryUiState(
                        isLoading = false,
                        mangas = listOf(
                            MangaSummary(
                                id = "manga-1",
                                title = "Test manga",
                                originalCoverUrl = null,
                            ),
                        ),
                    ),
                    notificationsAvailable = true,
                    onDiscoverSites = {},
                    onOpenSettings = {},
                    onOpenSiteHealth = {},
                    onOpenNotificationSettings = {},
                    onLayoutChanged = {},
                    onReadFilterChanged = {},
                    onSearchQueryChanged = {},
                    onSortOrderChanged = {},
                    onRefreshSummaryDismissed = {},
                    onRefreshAll = {},
                    onMangaClick = {},
                    onMangaLongPress = {},
                    onMangaSelectionToggle = {},
                    onClearSelection = {},
                    onMarkSelectedAsRead = {},
                    onMarkSelectedAsUnread = {},
                    onRemoveSelected = {},
                )
            }
        }

        composeRule.onAllNodesWithContentDescription(changeCoverDescription())
            .assertCountEquals(0)
    }

    @Test
    fun mangaDetailsOfferCoverChangeActionInToolbarMenu() {
        var selectionRequested = false
        composeRule.setContent {
            MaterialTheme {
                MangaDetailScreen(
                    state = MangaDetailUiState(
                        isLoading = false,
                        manga = Manga(
                            id = "manga-1",
                            title = "Test manga",
                            originalCoverUrl = null,
                            seriesUrl = null,
                            entryChapterUrl = "https://example.test/chapter/1",
                            normalizedDomain = "example.test",
                            createdAtEpochMillis = 0L,
                            updatedAtEpochMillis = 0L,
                        ),
                    ),
                    onBack = {},
                    onRefresh = {},
                    onMonitoringChanged = {},
                    onChapterReadChanged = { _, _ -> },
                    onMarkReadThrough = {},
                    onUndoReadThrough = {},
                    onDismissReadThroughUndo = {},
                    onOpenChapter = {},
                    onChangeCover = { selectionRequested = true },
                )
            }
        }

        composeRule.onAllNodesWithContentDescription(changeCoverDescription())
            .assertCountEquals(0)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.manga_details_more_actions),
        ).performClick()
        composeRule.onNodeWithText(changeCoverDescription()).assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertTrue(selectionRequested) }
    }

    private fun changeCoverDescription(): String =
        InstrumentationRegistry.getInstrumentation()
            .targetContext
            .getString(R.string.manga_change_cover)
}
