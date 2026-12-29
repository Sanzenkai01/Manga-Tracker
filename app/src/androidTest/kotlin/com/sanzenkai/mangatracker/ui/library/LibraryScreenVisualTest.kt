package com.sanzenkai.mangatracker.ui.library

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryScreenVisualTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun filtersAreSelectableAndLayoutActionOffersTheOtherView() {
        var selectedFilter: LibraryReadFilter? = null
        var selectedLayout: LibraryLayout? = null
        composeRule.setContent {
            MaterialTheme {
                LibraryScreen(
                    state = LibraryUiState(isLoading = false, mangas = listOf(monitoredManga())),
                    notificationsAvailable = true,
                    onDiscoverSites = {},
                    onOpenSettings = {},
                    onOpenSiteHealth = {},
                    onOpenNotificationSettings = {},
                    onLayoutChanged = { selectedLayout = it },
                    onReadFilterChanged = { selectedFilter = it },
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

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithText(context.getString(R.string.library_filter_all))
            .assertIsSelected()
        composeRule.onNodeWithText(context.getString(R.string.library_filter_unread))
            .performClick()
        assertEquals(LibraryReadFilter.UNREAD, selectedFilter)

        composeRule.onNodeWithContentDescription(
            context.getString(R.string.library_layout_switch_to_grid),
        ).performClick()
        assertEquals(LibraryLayout.GRID, selectedLayout)
    }

    @Test
    fun refreshSummaryAppearsInSnackbarAndDismissesAutomatically() {
        composeRule.setContent {
            MaterialTheme {
                LibraryScreen(
                    state = LibraryUiState(
                        isLoading = false,
                        mangas = listOf(monitoredManga()),
                        refreshSummary = LibraryRefreshSummary(16, 0),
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

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val summary = context.getString(R.string.library_refresh_summary, 16, 0)
        composeRule.onNodeWithText(summary).assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(6_000L)
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText(summary).assertCountEquals(0)
    }

    private fun monitoredManga() = MangaSummary(
        id = "manga-1",
        title = "Test manga",
        originalCoverUrl = null,
        monitoringEnabled = true,
    )
}
