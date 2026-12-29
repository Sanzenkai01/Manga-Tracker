package com.sanzenkai.mangatracker.ui.details

import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContinueReadingTest {
    @Test
    fun selectsOldestUnreadChapterInVisibleOrder() {
        val chapters = listOf(
            chapter("newest", isRead = false),
            chapter("read", isRead = true),
            chapter("oldest-unread", isRead = false),
            chapter("oldest-read", isRead = true),
        )

        assertEquals("oldest-unread", oldestUnreadChapter(chapters)?.id)
    }

    @Test
    fun returnsNullWhenThereAreNoUnreadChapters() {
        assertNull(oldestUnreadChapter(listOf(chapter("read", isRead = true))))
        assertNull(oldestUnreadChapter(emptyList()))
    }

    private fun chapter(id: String, isRead: Boolean) = TrackedChapter(
        id = id,
        mangaId = "manga",
        sourceChapterKey = id,
        label = id,
        chapterKind = "EXTRA",
        normalizedNumber = null,
        url = "https://example.test/$id",
        publishedAtEpochMillis = null,
        firstDetectedAtEpochMillis = 1L,
        notificationPostedAtEpochMillis = null,
        isRead = isRead,
    )
}
