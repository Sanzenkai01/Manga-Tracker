package com.sanzenkai.mangatracker.ui.secret

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.domain.model.MonitoringSettings
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SecretAreaScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun privateMangaSwitchesBetweenListAndGridAndShowsExistingCover() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manga = listOf(
            privateManga("private-1", "Secret one", coverUrl(context.packageName)),
            privateManga("private-2", "Secret two", coverUrl(context.packageName)),
        )
        composeRule.setContent {
            var state by remember {
                mutableStateOf(SecretAreaUiState(secretManga = manga))
            }
            MaterialTheme {
                Column(Modifier.fillMaxSize()) {
                    SecretAreaLayoutAction(
                        isGridLayout = state.privateAreaLayout == LibraryLayout.GRID,
                        onLayoutChanged = { isGrid ->
                            state = state.copy(
                                privateAreaLayout = if (isGrid) {
                                    LibraryLayout.GRID
                                } else {
                                    LibraryLayout.LIST
                                },
                            )
                        },
                    )
                    Box(Modifier.weight(1f)) {
                        SecretContent(
                            state = state,
                            selectedSiteKey = null,
                            onOpenSite = {},
                            onCloseSite = {},
                            contentPadding = PaddingValues(0.dp),
                            showMutedReleases = false,
                            onToggleMutedReleases = {},
                            onCheckSite = {},
                            onSetMonitoringEnabled = { _, _ -> },
                            onRemoveSite = {},
                            onMuteChapter = { _, _, _ -> },
                            onMuteManga = { _, _ -> },
                            onMoveMangaToLibrary = {},
                            onDeleteAll = {},
                            onOpenRelease = {},
                            backupPassword = "",
                            onBackupPasswordChanged = {},
                            onExportBackup = {},
                            onImportBackup = {},
                        )
                    }
                }
            }
        }

        val cards = composeRule.onAllNodesWithTag(SECRET_MANGA_CARD_TAG)
        val listPositions = cards.fetchSemanticsNodes().take(2).map { it.boundsInRoot.center.y }
        assertTrue("Both private manga should be displayed in list mode", listPositions.size == 2)
        assertTrue("List items should occupy separate rows", listPositions[0] != listPositions[1])

        composeRule.onNodeWithContentDescription(
            context.getString(R.string.library_layout_switch_to_grid),
        ).performClick()
        composeRule.onNodeWithContentDescription("Secret one").assertIsDisplayed()

        val gridPositions = cards.fetchSemanticsNodes().take(2).map { it.boundsInRoot.center }
        assertTrue("Both private manga should be displayed in grid mode", gridPositions.size == 2)
        assertTrue(
            "Grid items should share a row",
            kotlin.math.abs(gridPositions[0].y - gridPositions[1].y) < 1f,
        )
        assertTrue(
            "Grid items should occupy separate columns",
            gridPositions[0].x != gridPositions[1].x,
        )
    }

    @Test
    fun privateSiteReleaseUsesAnAlreadyAvailableCover() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val coverUrl = coverUrl(context.packageName)
        val source = Manga(
            id = "private-source",
            title = "Private source",
            originalCoverUrl = coverUrl,
            seriesUrl = null,
            entryChapterUrl = "https://example.org/",
            normalizedDomain = "example.org",
            createdAtEpochMillis = 0L,
            updatedAtEpochMillis = 0L,
            isSecret = true,
            secretSiteKey = "private-source",
        )
        val chapter = TrackedChapter(
            id = "private-chapter",
            mangaId = source.id,
            sourceChapterKey = "chapter-1",
            label = "[Doujinshi] Permitindo Que Mãe e Filha",
            chapterKind = "numbered",
            normalizedNumber = "1",
            url = "https://example.org/chapter-1",
            publishedAtEpochMillis = null,
            firstDetectedAtEpochMillis = 0L,
            notificationPostedAtEpochMillis = null,
            isRead = false,
            previewImageUrl = previewUrl(context.packageName),
        )
        composeRule.setContent {
            MaterialTheme {
                SecretContent(
                    state = SecretAreaUiState(
                        privateAreaLayout = LibraryLayout.GRID,
                        sites = listOf(
                            SecretSiteUiState(
                                manga = source,
                                settings = null,
                                chapters = listOf(chapter),
                                latestAttempt = null,
                                isSupported = false,
                            ),
                        ),
                        secretManga = listOf(
                            MangaSummary(
                                id = "private-manga",
                                title = "Permitindo Que Mãe e Filha",
                                originalCoverUrl = null,
                                normalizedDomain = "example.org",
                            ),
                        ),
                    ),
                    selectedSiteKey = source.secretSiteKey,
                    onOpenSite = {},
                    onCloseSite = {},
                    contentPadding = PaddingValues(0.dp),
                    showMutedReleases = false,
                    onToggleMutedReleases = {},
                    onCheckSite = {},
                    onSetMonitoringEnabled = { _, _ -> },
                    onRemoveSite = {},
                    onMuteChapter = { _, _, _ -> },
                    onMuteManga = { _, _ -> },
                    onMoveMangaToLibrary = {},
                    onDeleteAll = {},
                    onOpenRelease = {},
                    backupPassword = "",
                    onBackupPasswordChanged = {},
                    onExportBackup = {},
                    onImportBackup = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription(
            "[Doujinshi] Permitindo Que Mãe e Filha",
        ).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(
            "Permitindo Que Mãe e Filha",
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.secret_area_read_manga),
        ).assertIsDisplayed()
    }

    @Test
    fun privateSiteActionsDoNotOverlapInDetails() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val site = SecretSiteUiState(
            manga = Manga(
                id = "private-source",
                title = "Private source",
                originalCoverUrl = coverUrl(context.packageName),
                seriesUrl = null,
                entryChapterUrl = "https://example.org/",
                normalizedDomain = "example.org",
                createdAtEpochMillis = 0L,
                updatedAtEpochMillis = 0L,
                isSecret = true,
                secretSiteKey = "private-source",
            ),
            settings = MonitoringSettings(
                mangaId = "private-source",
                isEnabled = true,
                lastAttemptAtEpochMillis = null,
                lastSuccessAtEpochMillis = null,
                lastOutcome = null,
            ),
            chapters = emptyList(),
            latestAttempt = null,
            isSupported = true,
        )
        composeRule.setContent {
            MaterialTheme {
                SecretContent(
                    state = SecretAreaUiState(sites = listOf(site)),
                    selectedSiteKey = site.manga.secretSiteKey,
                    onOpenSite = {},
                    onCloseSite = {},
                    contentPadding = PaddingValues(0.dp),
                    showMutedReleases = false,
                    onToggleMutedReleases = {},
                    onCheckSite = {},
                    onSetMonitoringEnabled = { _, _ -> },
                    onRemoveSite = {},
                    onMuteChapter = { _, _, _ -> },
                    onMuteManga = { _, _ -> },
                    onMoveMangaToLibrary = {},
                    onDeleteAll = {},
                    onOpenRelease = {},
                    backupPassword = "",
                    onBackupPasswordChanged = {},
                    onExportBackup = {},
                    onImportBackup = {},
                )
            }
        }

        val search = composeRule.onNodeWithText(
            context.getString(R.string.secret_area_refresh),
        ).fetchSemanticsNode().boundsInRoot
        val pause = composeRule.onNodeWithText(
            context.getString(R.string.secret_area_pause),
        ).fetchSemanticsNode().boundsInRoot
        val mute = composeRule.onNodeWithText(
            context.getString(R.string.secret_area_mute_work),
        ).fetchSemanticsNode().boundsInRoot
        val remove = composeRule.onNodeWithText(
            context.getString(R.string.secret_area_remove_site),
        ).fetchSemanticsNode().boundsInRoot

        assertTrue("Search and pause controls must not overlap", search.right <= pause.left)
        assertTrue("Mute and remove controls must not overlap", mute.right <= remove.left)
        assertTrue("Action rows must be vertically separated", search.bottom <= mute.top)
        composeRule.onNodeWithTag(
            "secret_site_monitoring_action_icon",
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeRule.onNodeWithTag(
            "secret_site_mute_action_icon",
            useUnmergedTree = true,
        ).assertIsDisplayed()
        composeRule.onNodeWithTag(
            "secret_site_remove_action_icon",
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun privateSitesDisplayAsCoverTilesInGridMode() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val cover = coverUrl(context.packageName)
        val sites = listOf(
            secretSite("site-1", "Private site one", cover),
            secretSite("site-2", "Private site two", cover),
        )
        composeRule.setContent {
            MaterialTheme {
                SecretContent(
                    state = SecretAreaUiState(
                        sites = sites,
                        privateAreaLayout = LibraryLayout.GRID,
                    ),
                    selectedSiteKey = null,
                    onOpenSite = {},
                    onCloseSite = {},
                    contentPadding = PaddingValues(0.dp),
                    showMutedReleases = false,
                    onToggleMutedReleases = {},
                    onCheckSite = {},
                    onSetMonitoringEnabled = { _, _ -> },
                    onRemoveSite = {},
                    onMuteChapter = { _, _, _ -> },
                    onMuteManga = { _, _ -> },
                    onMoveMangaToLibrary = {},
                    onDeleteAll = {},
                    onOpenRelease = {},
                    backupPassword = "",
                    onBackupPasswordChanged = {},
                    onExportBackup = {},
                    onImportBackup = {},
                )
            }
        }

        val sitesInGrid = composeRule.onAllNodesWithTag(SECRET_SITE_CARD_TAG)
            .fetchSemanticsNodes()
            .take(2)
        assertTrue("Both private sites should be displayed", sitesInGrid.size == 2)
        assertTrue(
            "Private sites should occupy separate grid columns",
            sitesInGrid[0].boundsInRoot.center.x != sitesInGrid[1].boundsInRoot.center.x,
        )
        composeRule.onNodeWithContentDescription("Private site one").assertIsDisplayed()
    }

    private fun privateManga(id: String, title: String, coverUrl: String) = MangaSummary(
        id = id,
        title = title,
        originalCoverUrl = coverUrl,
        latestChapterNumber = "1",
    )

    private fun secretSite(id: String, title: String, coverUrl: String) = SecretSiteUiState(
        manga = Manga(
            id = id,
            title = title,
            originalCoverUrl = coverUrl,
            seriesUrl = null,
            entryChapterUrl = "https://example.org/",
            normalizedDomain = "example.org",
            createdAtEpochMillis = 0L,
            updatedAtEpochMillis = 0L,
            isSecret = true,
            secretSiteKey = id,
        ),
        settings = null,
        chapters = emptyList(),
        latestAttempt = null,
        isSupported = false,
    )

    private fun coverUrl(packageName: String) =
        "android.resource://$packageName/${R.drawable.ic_launcher}"

    private fun previewUrl(packageName: String) =
        "android.resource://$packageName/${R.drawable.ic_launcher_foreground}"
}
