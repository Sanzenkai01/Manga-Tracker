package com.sanzenkai.mangatracker.ui.details

import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterReadThroughTest {
    @Test
    fun includesSelectedAndEarlierVisibleChaptersIncludingExtrasByListOrder() {
        val chapters = listOf(
            chapter("chapter-12", "Chapter 12", number = "12"),
            chapter("special", "Extra story"),
            chapter("chapter-11", "Chapter 11", number = "11"),
            chapter("chapter-10", "Chapter 10", number = "10"),
        )

        assertEquals(
            listOf("special", "chapter-11", "chapter-10"),
            chaptersReadThrough(chapters, "special"),
        )
    }

    @Test
    fun unknownSelectionDoesNotSelectAnyChapter() {
        assertEquals(emptyList<String>(), chaptersReadThrough(emptyList(), "missing"))
    }

    private fun chapter(
        id: String,
        label: String,
        number: String? = null,
    ) = TrackedChapter(
        id = id,
        mangaId = "manga",
        sourceChapterKey = id,
        label = label,
        chapterKind = if (number == null) "EXTRA" else "NUMBERED",
        normalizedNumber = number,
        url = "https://example.test/$id",
        publishedAtEpochMillis = null,
        firstDetectedAtEpochMillis = 1L,
        notificationPostedAtEpochMillis = null,
        isRead = false,
    )
}
