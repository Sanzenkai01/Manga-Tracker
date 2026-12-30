package com.sanzenkai.mangatracker.ui.novelties

import com.sanzenkai.mangatracker.core.domain.model.RecentlyFoundChapter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class NoveltiesUiStateTest {
    @Test
    fun groupsChaptersByLocalCalendarDayInNewestFirstOrder() {
        val chapters = listOf(
            recentChapter("newest", "2025-04-01T04:30:00Z"),
            recentChapter("next", "2025-04-01T03:30:00Z"),
            recentChapter("previous-day", "2025-04-01T02:30:00Z"),
        )

        val groups = groupRecentlyFoundChapters(
            chapters = chapters,
            zoneId = ZoneId.of("America/Sao_Paulo"),
        )

        assertEquals(
            listOf(LocalDate.parse("2025-04-01"), LocalDate.parse("2025-03-31")),
            groups.map { it.day },
        )
        assertEquals(listOf("newest", "next"), groups.first().chapters.map { it.chapterId })
        assertEquals(listOf("previous-day"), groups.last().chapters.map { it.chapterId })
    }

    private fun recentChapter(id: String, detectedAt: String) =
        RecentlyFoundChapter(
            chapterId = id,
            mangaId = "manga",
            mangaTitle = "Manga",
            chapterLabel = id,
            chapterUrl = "https://example.test/$id",
            firstDetectedAtEpochMillis = Instant.parse(detectedAt).toEpochMilli(),
            isRead = false,
        )
}
