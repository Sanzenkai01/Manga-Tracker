package com.sanzenkai.mangatracker.widget

import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnreadMangaWidgetProviderTest {
    @Test
    fun widgetShowsOnlyUnreadMangaInNewestFirstOrderAndLimitsRows() {
        val library = listOf(
            manga("old", unread = 2, latestAt = 10),
            manga("read", unread = 0, latestAt = 100),
            manga("newest", unread = 1, latestAt = 50),
            manga("second", unread = 3, latestAt = 40),
            manga("third", unread = 1, latestAt = 30),
            manga("fourth", unread = 1, latestAt = 20),
        )

        assertEquals(
            listOf("newest", "second", "third", "fourth"),
            selectUnreadWidgetMangas(library).map(MangaSummary::id),
        )
    }

    @Test
    fun widgetIsEmptyWhenNoMangaHasUnreadChapters() {
        assertTrue(
            selectUnreadWidgetMangas(
                listOf(
                    manga("read", unread = 0, latestAt = 100),
                    manga("no-date", unread = 0, latestAt = null),
                ),
            ).isEmpty(),
        )
    }

    private fun manga(
        id: String,
        unread: Int,
        latestAt: Long?,
    ) = MangaSummary(
        id = id,
        title = id,
        originalCoverUrl = null,
        unreadChapterCount = unread,
        latestChapterAtEpochMillis = latestAt,
    )
}
