package com.sanzenkai.mangatracker.ui.details

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MonitoringSettings
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MangaDetailScreenVisualTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tappingChapterOpensWithoutReadingAndIconMarksItRead() {
        val chapter = trackedChapter("chapter-8", "Chapter 8")
        val openedUrls = mutableListOf<String>()
        val readChanges = mutableListOf<Pair<String, Boolean>>()
        composeRule.setContent {
            MaterialTheme {
                MangaDetailScreen(
                    state = detailState(chapters = listOf(chapter)),
                    onBack = {},
                    onRefresh = {},
                    onMonitoringChanged = {},
                    onChapterReadChanged = { id, isRead -> readChanges += id to isRead },
                    onMarkReadThrough = {},
                    onUndoReadThrough = {},
                    onDismissReadThroughUndo = {},
                    onOpenChapter = openedUrls::add,
                    onChangeCover = {},
                )
            }
        }

        val chapterDisplayLabel = localizeChapterLabel(chapter.label)
        composeRule.onNodeWithText(chapterDisplayLabel).performClick()
        assertEquals(listOf(chapter.url), openedUrls)
        assertEquals(emptyList<Pair<String, Boolean>>(), readChanges)

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.chapter_mark_read_accessibility, chapterDisplayLabel),
        ).performClick()
        assertEquals(listOf(chapter.id to true), readChanges)
    }

    @Test
    fun readStatesHaveDistinctActionsAndRecentUnreadChapterIsLabeled() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val lastSuccessAt = System.currentTimeMillis() - 10 * 60_000L
        val newChapter = trackedChapter(
            "chapter-new",
            "Chapter 10",
            firstDetectedAtEpochMillis = lastSuccessAt,
        )
        val readChapter = trackedChapter("chapter-read", "Chapter 9", isRead = true)
        composeRule.setContent {
            MaterialTheme {
                MangaDetailScreen(
                    state = detailState(
                        chapters = listOf(newChapter, readChapter),
                        lastSuccessAtEpochMillis = lastSuccessAt,
                    ),
                    onBack = {},
                    onRefresh = {},
                    onMonitoringChanged = {},
                    onChapterReadChanged = { _, _ -> },
                    onMarkReadThrough = {},
                    onUndoReadThrough = {},
                    onDismissReadThroughUndo = {},
                    onOpenChapter = {},
                    onChangeCover = {},
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.chapter_status_new_badge))
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription(
            context.getString(
                R.string.chapter_mark_read_accessibility,
                localizeChapterLabel(newChapter.label),
            ),
        ).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(
            context.getString(
                R.string.chapter_mark_unread_accessibility,
                localizeChapterLabel(readChapter.label),
            ),
        ).assertIsDisplayed()
    }

    @Test
    fun refreshIsInToolbarAndReadThroughRemainsInRowActions() {
        var refreshCount = 0
        var readThroughChapterId: String? = null
        val chapter = trackedChapter("chapter-9", "Chapter 9")
        composeRule.setContent {
            MaterialTheme {
                MangaDetailScreen(
                    state = detailState(chapters = listOf(chapter)),
                    onBack = {},
                    onRefresh = { refreshCount++ },
                    onMonitoringChanged = {},
                    onChapterReadChanged = { _, _ -> },
                    onMarkReadThrough = { readThroughChapterId = chapter.id },
                    onUndoReadThrough = {},
                    onDismissReadThroughUndo = {},
                    onOpenChapter = {},
                    onChangeCover = {},
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithContentDescription(context.getString(R.string.refresh_now))
            .performClick()
        assertEquals(1, refreshCount)
        composeRule.onNodeWithContentDescription(
            context.getString(
                R.string.chapter_more_actions_accessibility,
                localizeChapterLabel(chapter.label),
            ),
        ).performClick()
        composeRule.onNodeWithText(context.getString(R.string.chapter_read_through_action))
            .performClick()
        assertEquals(chapter.id, readThroughChapterId)
    }

    @Test
    fun successfulHeaderStaysCompactAndFailuresShowAdditionalDetail() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val outcome = mutableStateOf("SUCCESS")
        composeRule.setContent {
            MaterialTheme {
                MangaDetailScreen(
                    state = detailState(
                        chapters = listOf(trackedChapter("chapter-10", "Chapter 10")),
                        outcome = outcome.value,
                    ),
                    onBack = {},
                    onRefresh = {},
                    onMonitoringChanged = {},
                    onChapterReadChanged = { _, _ -> },
                    onMarkReadThrough = {},
                    onUndoReadThrough = {},
                    onDismissReadThroughUndo = {},
                    onOpenChapter = {},
                    onChangeCover = {},
                )
            }
        }

        composeRule.onAllNodesWithText(context.getString(R.string.last_check_succeeded))
            .assertCountEquals(0)
        composeRule.onAllNodesWithText(context.getString(R.string.monitoring_enabled))
            .assertCountEquals(0)
        composeRule.runOnIdle { outcome.value = "FAILURE" }
        composeRule.onNodeWithText(context.getString(R.string.last_check_failed))
            .assertIsDisplayed()
    }

    @Test
    fun recentCheckUsesJustNowTextInsteadOfZeroMinutes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.setContent {
            MaterialTheme {
                MangaDetailScreen(
                    state = detailState(
                        chapters = emptyList(),
                        lastSuccessAtEpochMillis = System.currentTimeMillis() - 20_000L,
                    ),
                    onBack = {},
                    onRefresh = {},
                    onMonitoringChanged = {},
                    onChapterReadChanged = { _, _ -> },
                    onMarkReadThrough = {},
                    onUndoReadThrough = {},
                    onDismissReadThroughUndo = {},
                    onOpenChapter = {},
                    onChangeCover = {},
                )
            }
        }

        composeRule.onNodeWithText(
            context.getString(
                R.string.detail_last_checked_relative,
                context.getString(R.string.detail_checked_just_now),
            ),
        ).assertIsDisplayed()
    }

    private fun detailState(
        chapters: List<TrackedChapter>,
        outcome: String? = null,
        lastSuccessAtEpochMillis: Long = System.currentTimeMillis() - 10 * 60_000L,
    ) = MangaDetailUiState(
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
        chapters = chapters,
        monitoringSettings = MonitoringSettings(
            mangaId = "manga-1",
            isEnabled = true,
            lastAttemptAtEpochMillis = lastSuccessAtEpochMillis,
            lastSuccessAtEpochMillis = lastSuccessAtEpochMillis,
            lastOutcome = outcome,
        ),
    )

    private fun trackedChapter(
        id: String,
        label: String,
        isRead: Boolean = false,
        firstDetectedAtEpochMillis: Long = 0L,
    ) = TrackedChapter(
        id = id,
        mangaId = "manga-1",
        sourceChapterKey = id,
        label = label,
        chapterKind = "NUMBERED",
        normalizedNumber = label.substringAfterLast(' '),
        url = "https://example.test/$id",
        publishedAtEpochMillis = null,
        firstDetectedAtEpochMillis = firstDetectedAtEpochMillis,
        notificationPostedAtEpochMillis = null,
        isRead = isRead,
    )
}
