package com.sanzenkai.mangatracker.ui.library

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.LibrarySortOrder
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class LibraryScreenVisualTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun searchOpensAndCloseActionClearsTextBeforeClosing() {
        composeRule.setContent {
            var searchText by remember { mutableStateOf("") }
            MaterialTheme {
                LibraryScreen(
                    state = LibraryUiState(
                        isLoading = false,
                        mangas = listOf(monitoredManga()),
                        searchQuery = searchText,
                    ),
                    notificationsAvailable = true,
                    onDiscoverSites = {},
                    onOpenSettings = {},
                    onOpenSiteHealth = {},
                    onOpenNotificationSettings = {},
                    onLayoutChanged = {},
                    onReadFilterChanged = {},
                    onSearchQueryChanged = {
                        searchText = it
                    },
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
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.library_search_action),
        ).performClick()
        composeRule.onNodeWithText(context.getString(R.string.library_search_label))
            .assertIsFocused()
            .performTextInput("Manga")
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.library_search_close),
        ).performClick()
        composeRule.onAllNodesWithText("Manga").assertCountEquals(0)
        composeRule.onNodeWithText(context.getString(R.string.library_search_label))
            .assertIsFocused()
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.library_search_close),
        ).performClick()
        composeRule.onAllNodesWithText(context.getString(R.string.library_search_label))
            .assertCountEquals(0)
    }

    @Test
    fun overflowMenuShowsIconsForNoveltiesAndNotificationSettings() {
        var noveltiesOpened = false
        var notificationSettingsOpened = false
        composeRule.setContent {
            MaterialTheme {
                LibraryScreen(
                    state = LibraryUiState(isLoading = false, mangas = listOf(monitoredManga())),
                    notificationsAvailable = true,
                    onDiscoverSites = {},
                    onOpenSettings = {},
                    onOpenSiteHealth = {},
                    onOpenNotificationSettings = { notificationSettingsOpened = true },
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
                    onOpenNovelties = { noveltiesOpened = true },
                )
            }
        }
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        composeRule.onNodeWithContentDescription(
            context.getString(R.string.library_more_actions),
        ).performClick()
        composeRule.onNodeWithText(context.getString(R.string.novelties_title)).assertIsDisplayed()
        composeRule.onNodeWithTag(
            "library_novelties_menu_icon",
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.novelties_title)).performClick()
        assertTrue(noveltiesOpened)

        composeRule.onNodeWithContentDescription(
            context.getString(R.string.library_more_actions),
        ).performClick()
        composeRule.onNodeWithText(
            context.getString(R.string.settings_open_notification_settings),
        ).assertIsDisplayed()
        composeRule.onNodeWithTag(
            "library_notification_settings_menu_icon",
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.settings_open_notification_settings),
        ).performClick()
        assertTrue(notificationSettingsOpened)
    }

    @Test
    fun filtersAreSelectableAndLayoutActionOffersTheOtherView() {
        var selectedFilter: LibraryReadFilter? = null
        var selectedStatusFilter: LibraryStatusFilter? = null
        var favoriteFilter: Boolean? = null
        var selectedLayout: LibraryLayout? = null
        var selectedSortOrder: LibrarySortOrder? = null
        var filtersCleared = false
        var calendarOpened = false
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
                    onStatusFilterChanged = { selectedStatusFilter = it },
                    onFavoriteFilterChanged = { favoriteFilter = it },
                    onClearFilters = { filtersCleared = true },
                    onSearchQueryChanged = {},
                    onSortOrderChanged = { selectedSortOrder = it },
                    onRefreshSummaryDismissed = {},
                    onRefreshAll = {},
                    onMangaClick = {},
                    onMangaLongPress = {},
                    onMangaSelectionToggle = {},
                    onClearSelection = {},
                    onMarkSelectedAsRead = {},
                    onMarkSelectedAsUnread = {},
                    onRemoveSelected = {},
                    onOpenCalendar = { calendarOpened = true },
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onAllNodesWithText(
            context.getString(R.string.library_search_label),
        ).assertCountEquals(0)
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.library_search_action),
        ).performClick()
        composeRule.onNodeWithText(context.getString(R.string.library_search_label))
            .assertIsFocused()
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.library_more_actions),
        ).performClick()
        composeRule.onNodeWithText(context.getString(R.string.release_calendar_title))
            .assertIsDisplayed()
            .performClick()
        assertTrue(calendarOpened)
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.library_more_actions),
        ).performClick()
        composeRule.onNodeWithText(
            context.getString(R.string.library_layout_switch_to_grid),
        ).performClick()
        assertEquals(LibraryLayout.GRID, selectedLayout)

        val summary = listOf(
            context.getString(R.string.library_filter_all),
            context.getString(R.string.library_status_filter_all),
            context.getString(R.string.library_sort_title),
        ).joinToString(" · ")
        composeRule.onNodeWithText(summary).performClick()
        composeRule.onNodeWithText(context.getString(R.string.library_filter_all))
            .assertIsSelected()
        composeRule.onNodeWithText(context.getString(R.string.library_filter_unread))
            .performClick()
        assertEquals(LibraryReadFilter.UNREAD, selectedFilter)

        composeRule.onNodeWithText(context.getString(R.string.manga_status_paused))
            .performClick()
        assertEquals(LibraryStatusFilter.PAUSED, selectedStatusFilter)
        composeRule.onNodeWithText(
            context.getString(R.string.library_filter_favorites_option),
        )
            .performClick()
        assertEquals(true, favoriteFilter)
        composeRule.onNodeWithText(context.getString(R.string.library_sort_unread))
            .performClick()
        assertEquals(LibrarySortOrder.UNREAD_COUNT, selectedSortOrder)
        composeRule.onNodeWithText(context.getString(R.string.library_filter_clear))
            .performClick()
        assertTrue(filtersCleared)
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

    @Test
    fun selectionToolbarOffersStatusAndFavoriteActions() {
        var selectedStatus: MangaStatus? = null
        var favoriteActionInvoked = false
        composeRule.setContent {
            MaterialTheme {
                LibraryScreen(
                    state = LibraryUiState(
                        isLoading = false,
                        mangas = listOf(monitoredManga()),
                        selectedMangaIds = setOf("manga-1"),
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
                    onUpdateSelectedStatus = { selectedStatus = it },
                    onFavoriteSelected = { favoriteActionInvoked = true },
                    onRemoveSelected = {},
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithText(context.getString(R.string.library_status_selected))
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.manga_status_paused))
            .performClick()
        assertEquals(MangaStatus.PAUSED, selectedStatus)
        composeRule.onNodeWithText(context.getString(R.string.library_favorite_selected))
            .performClick()
        assertTrue(favoriteActionInvoked)
    }

    @Test
    fun gridUsesThreeColumnsAndLabelsUnreadAndLatestChapterAccessibly() {
        val mangas = listOf(
            MangaSummary(
                id = "manga-1",
                title = "A very long manga title that should be ellipsized after two lines",
                originalCoverUrl = null,
                latestChapterLabel = "Chapter 79",
                unreadChapterCount = 13,
                newUnreadChapterCount = 2,
                isMonitoringProblem = true,
            ),
            MangaSummary(
                id = "manga-2",
                title = "Read manga",
                originalCoverUrl = null,
                latestChapterLabel = "Chapter 10",
            ),
            MangaSummary(
                id = "manga-3",
                title = "Third manga",
                originalCoverUrl = null,
                latestChapterLabel = "Chapter 3",
            ),
            MangaSummary(
                id = "manga-4",
                title = "Fourth manga",
                originalCoverUrl = null,
                latestChapterLabel = "Chapter 1",
            ),
        )
        composeRule.setContent {
            MaterialTheme {
                LibraryScreen(
                    state = LibraryUiState(
                        isLoading = false,
                        mangas = mangas,
                        layout = LibraryLayout.GRID,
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
        val tiles = composeRule.onAllNodesWithTag(LIBRARY_MANGA_TILE_TAG)
            .fetchSemanticsNodes()
        assertTrue("Expected at least three visible grid cards", tiles.size >= 3)
        val firstRowY = tiles.take(3).map { node -> node.boundsInRoot.center.y }
        assertTrue(
            "The first three cards should share a row",
            maxOf(firstRowY[0], firstRowY[1], firstRowY[2]) -
                minOf(firstRowY[0], firstRowY[1], firstRowY[2]) < 1f,
        )

        val unreadDescription = context.resources.getQuantityString(
            R.plurals.library_tile_unread_count,
            13,
            13,
        )
        composeRule.onNodeWithContentDescription(unreadDescription).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.library_tile_unread_badge, "13"),
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.library_tile_chapter, "79"),
        ).assertIsDisplayed()
        composeRule.onAllNodesWithText(
            context.getString(R.string.chapter_status_read),
        ).assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription(
            context.getString(R.string.monitoring_problem_badge),
        ).assertCountEquals(1)
    }

    @Test
    fun unreadBadgeCapsVisibleCountButKeepsFullAccessibleCount() {
        composeRule.setContent {
            MaterialTheme {
                LibraryScreen(
                    state = LibraryUiState(
                        isLoading = false,
                        mangas = listOf(
                            monitoredManga().copy(
                                unreadChapterCount = 100,
                                newUnreadChapterCount = 0,
                            ),
                        ),
                        layout = LibraryLayout.GRID,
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
        composeRule.onNodeWithText(
            context.getString(R.string.library_tile_unread_badge, "99+"),
        ).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(
            context.resources.getQuantityString(
                R.plurals.library_tile_unread_count,
                100,
                100,
            ),
        ).assertIsDisplayed()
    }

    @Test
    fun privateAreaIsAvailableFromTheLibraryActions() {
        var privateAreaOpened = false
        composeRule.setContent {
            MaterialTheme {
                LibraryScreen(
                    state = LibraryUiState(isLoading = false, mangas = listOf(monitoredManga())),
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
                    onOpenSecretArea = { privateAreaOpened = true },
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.library_more_actions),
        ).performClick()
        composeRule.onNodeWithText(context.getString(R.string.secret_area_title))
            .assertIsDisplayed()
            .performClick()
        assertTrue(privateAreaOpened)
    }

    private fun monitoredManga() = MangaSummary(
        id = "manga-1",
        title = "Test manga",
        originalCoverUrl = null,
        monitoringEnabled = true,
    )
}
