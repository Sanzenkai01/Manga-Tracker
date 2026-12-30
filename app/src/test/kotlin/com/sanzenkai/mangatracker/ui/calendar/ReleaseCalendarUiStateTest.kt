package com.sanzenkai.mangatracker.ui.calendar

import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseCalendarUiStateTest {
    @Test
    fun createsSevenDaysHighlightsTodayAndMarksThePredictedDayWhenReleased() {
        val today = LocalDate.parse("2025-01-23")
        val chapters = listOf(
            chapter("monday-1", "2025-01-06"),
            chapter("monday-2", "2025-01-13"),
            chapter("monday-3", "2025-01-20"),
            chapter("monday-4", "2025-01-27"),
        )

        val state = buildReleaseCalendarUiState(
            sources = listOf(source("Weekly manga", chapters)),
            today = today,
            firstDayOfWeek = DayOfWeek.MONDAY,
            zoneId = ZoneOffset.UTC,
        )

        assertEquals(7, state.days.size)
        assertEquals(LocalDate.parse("2025-01-20"), state.days.first().date)
        assertEquals(today, state.days.single { it.isToday }.date)
        assertEquals("Weekly manga", state.days.first().mangas.single().title)
        assertTrue(state.days.first().mangas.single().isReleased)
        assertFalse(state.days.last().mangas.isNotEmpty())
        assertTrue(state.mangasWithoutForecast.isEmpty())
    }

    @Test
    fun putsMangaWithoutConsistentForecastInSeparateSectionAndOmitsCompletedManga() {
        val today = LocalDate.parse("2025-01-23")
        val unfinished = source(
            "Unscheduled",
            listOf(chapter("only", "2025-01-06")),
        )
        val completed = source(
            "Completed",
            listOf(
                chapter("mon-1", "2025-01-06"),
                chapter("mon-2", "2025-01-13"),
                chapter("mon-3", "2025-01-20"),
                chapter("mon-4", "2025-01-27"),
            ),
            status = MangaStatus.COMPLETED,
        )

        val state = buildReleaseCalendarUiState(
            sources = listOf(unfinished, completed),
            today = today,
            firstDayOfWeek = DayOfWeek.MONDAY,
            zoneId = ZoneOffset.UTC,
        )

        assertEquals(listOf("Unscheduled"), state.mangasWithoutForecast.map { it.title })
        assertTrue(state.days.all { day -> day.mangas.none { it.title == "Completed" } })
    }

    private fun source(
        title: String,
        chapters: List<TrackedChapter>,
        status: MangaStatus = MangaStatus.READING,
    ) = ReleaseCalendarSource(
        manga = MangaSummary(
            id = title,
            title = title,
            originalCoverUrl = null,
            status = status,
        ),
        chapters = chapters,
    )

    private fun chapter(
        id: String,
        publishedDate: String,
    ) = TrackedChapter(
        id = id,
        mangaId = "manga-1",
        sourceChapterKey = id,
        label = id,
        chapterKind = "NUMBERED",
        normalizedNumber = id,
        url = "https://example.test/$id",
        publishedAtEpochMillis = LocalDate.parse(publishedDate)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli(),
        firstDetectedAtEpochMillis = 0L,
        notificationPostedAtEpochMillis = null,
        isRead = false,
        isForecastEligible = true,
    )
}
