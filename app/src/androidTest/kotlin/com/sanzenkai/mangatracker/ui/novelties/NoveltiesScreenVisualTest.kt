package com.sanzenkai.mangatracker.ui.novelties

import androidx.compose.material3.MaterialTheme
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
import com.sanzenkai.mangatracker.core.domain.model.RecentlyFoundChapter
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoveltiesScreenVisualTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun mangaCardExpandsToSortedChaptersAndOffersBulkRead() {
        val chapters = listOf(
            chapter("chapter-10", "Chapter 10", "10"),
            chapter("chapter-9", "Chapter 9", "9"),
        )
        var openedUrl: String? = null
        var markedChapterIds: List<String>? = null
        var markedIndividualId: String? = null
        composeRule.setContent {
            MaterialTheme {
                NoveltiesScreen(
                    state = NoveltiesUiState(
                        isLoading = false,
                        dayGroups = listOf(
                            NoveltiesDayGroup(
                                day = LocalDate.now(),
                                mangaGroups = listOf(
                                    NoveltiesMangaGroup(
                                        mangaId = "manga",
                                        mangaTitle = "Manga",
                                        coverImageUri = null,
                                        chapters = chapters,
                                    ),
                                ),
                            ),
                        ),
                    ),
                    onBack = {},
                    onOpenChapter = { openedUrl = it },
                    onMarkAsRead = { markedIndividualId = it },
                    onMarkMangaAsRead = { markedChapterIds = it },
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithText("Manga").assertIsDisplayed()
        composeRule.onNodeWithText(
            context.resources.getQuantityString(R.plurals.novelties_manga_chapter_count, 2, 2),
        ).assertIsDisplayed()
        composeRule.onAllNodesWithText("Chapter 10").assertCountEquals(0)
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.novelties_expand_manga, "Manga"),
        ).performClick()

        composeRule.onNodeWithText("Chapter 10").assertIsDisplayed()
        composeRule.onNodeWithText("Chapter 9").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.novelties_mark_all_read))
            .performClick()
        assertEquals(listOf("chapter-10", "chapter-9"), markedChapterIds)

        composeRule.onNodeWithText("Chapter 10").performClick()
        assertEquals("https://example.test/chapter-10", openedUrl)
        composeRule.onNodeWithContentDescription(
            context.getString(R.string.novelties_mark_read_chapter, "Chapter 9"),
        ).performClick()
        assertEquals("chapter-9", markedIndividualId)
    }

    @Test
    fun emptyStateShowsHelpfulMessage() {
        composeRule.setContent {
            MaterialTheme {
                NoveltiesScreen(
                    state = NoveltiesUiState(isLoading = false),
                    onBack = {},
                    onOpenChapter = {},
                    onMarkAsRead = {},
                )
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        composeRule.onNodeWithText(context.getString(R.string.novelties_empty))
            .assertIsDisplayed()
    }

    private fun chapter(id: String, label: String, number: String) =
        RecentlyFoundChapter(
            chapterId = id,
            mangaId = "manga",
            mangaTitle = "Manga",
            chapterLabel = label,
            chapterUrl = "https://example.test/$id",
            normalizedNumber = number,
            firstDetectedAtEpochMillis = 1L,
            isRead = false,
        )
}
