package com.sanzenkai.mangatracker.ui.details

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sanzenkai.mangatracker.R
import com.sanzenkai.mangatracker.core.domain.model.Manga
import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.core.domain.model.MonitoringSettings
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class MangaDetailScreenVisualTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun statusIsAlignedRightAndRatingIsCentered() {
        composeRule.setContent {
            MaterialTheme {
                MangaDetailScreen(
                    state = detailState(chapters = emptyList(), rating = 4),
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

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val rootCenter = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.center.x
        val statusCenter = composeRule.onNodeWithText(
            context.getString(R.string.manga_status_title),
        ).fetchSemanticsNode().boundsInRoot.center.x
        val ratingCenter = composeRule.onNodeWithText(
            context.getString(R.string.manga_rating_title),
        ).fetchSemanticsNode().boundsInRoot.center.x

        assertTrue(statusCenter > rootCenter)
        assertTrue(abs(ratingCenter - rootCenter) < 2f)
    }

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
                    onOpenChapter = { url -> openedUrls.add(url) },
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
    fun choosingPausedStatusDoesNotAskToStopAutomaticChecks() {
        var changedStatus: MangaStatus? = null
        composeRule.setContent {
            MaterialTheme {
                MangaDetailScreen(
                    state = detailState(chapters = emptyList()),
                    onBack = {},
                    onRefresh = {},
                    onMonitoringChanged = {},
                    onChapterReadChanged = { _, _ -> },
                    onMarkReadThrough = {},
                    onUndoReadThrough = {},
                    onDismissReadThroughUndo = {},
                    onOpenChapter = {},
                    onChangeCover = {},
                    onTrackingStateChanged = { status, _ -> changedStatus = status },
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithText(context.getString(R.string.manga_status_reading))
            .performClick()
        composeRule.onNodeWithText(context.getString(R.string.manga_status_paused))
            .performClick()

        assertEquals(MangaStatus.PAUSED, changedStatus)
    }

    @Test
    fun refreshIsInToolbarAndReadThroughRemainsInRowActions() {
        var refreshCount = 0
        var readThroughChapterId: String? = null
        var externallyOpenedUrl: String? = null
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
                    onOpenChapterExternally = { url ->
                        externallyOpenedUrl = url
                        true
                    },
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
        composeRule.onNodeWithContentDescription(
            context.getString(
                R.string.chapter_more_actions_accessibility,
                localizeChapterLabel(chapter.label),
            ),
        ).performClick()
        composeRule.onNodeWithText(context.getString(R.string.chapter_open_external)).performClick()
        assertEquals(chapter.url, externallyOpenedUrl)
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

    @Test
    fun returningFromChapterOffersReadActionWithoutMarkingItAutomatically() {
        val chapter = trackedChapter("chapter-11", "Chapter 11")
        val owner = TestLifecycleOwner()
        val readChanges = mutableListOf<Pair<String, Boolean>>()
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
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
                        onOpenChapter = {},
                        onOpenChapterSucceeded = { true },
                        onChangeCover = {},
                    )
                }
            }
        }
        composeRule.runOnIdle {
            owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START)
            owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        composeRule.onNodeWithText(localizeChapterLabel(chapter.label)).performClick()
        assertEquals(emptyList<Pair<String, Boolean>>(), readChanges)
        composeRule.runOnIdle {
            owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START)
            owner.lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithText(context.getString(R.string.chapter_mark_read_after_open_title))
            .assertIsDisplayed()
        assertEquals(emptyList<Pair<String, Boolean>>(), readChanges)
        composeRule.onNodeWithText(context.getString(R.string.novelties_mark_read)).performClick()
        assertEquals(listOf(chapter.id to true), readChanges)
    }

    private fun detailState(
        chapters: List<TrackedChapter>,
        outcome: String? = null,
        lastSuccessAtEpochMillis: Long = System.currentTimeMillis() - 10 * 60_000L,
        rating: Int? = null,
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
            status = MangaStatus.READING,
            rating = rating,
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

    private class TestLifecycleOwner : LifecycleOwner {
        override val lifecycle: LifecycleRegistry = LifecycleRegistry(this)
    }
}
