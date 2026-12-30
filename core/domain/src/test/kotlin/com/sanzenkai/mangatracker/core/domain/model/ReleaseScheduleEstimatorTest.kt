package com.sanzenkai.mangatracker.core.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseScheduleEstimatorTest {
    @Test
    fun estimatesWeekdayFromFourDistinctSuccessfulCheckReleases() {
        val chapters = listOf(
            chapter("monday-1", LocalDate.parse("2025-01-06")),
            chapter("monday-2", LocalDate.parse("2025-01-13")),
            chapter("monday-3", LocalDate.parse("2025-01-13")),
            chapter("monday-4", LocalDate.parse("2025-01-20")),
            chapter("monday-5", LocalDate.parse("2025-01-27")),
        )

        val forecast = ReleaseScheduleEstimator.estimate(chapters, ZoneOffset.UTC)

        assertEquals(DayOfWeek.MONDAY, forecast?.dayOfWeek)
        assertEquals(4, forecast?.distinctReleaseDays)
    }

    @Test
    fun usesDetectionDateWhenPublicationDateIsMissingAndIgnoresImportedChapters() {
        val chapters = listOf(
            chapter("monday-1", LocalDate.parse("2025-01-06")),
            chapter("monday-2", LocalDate.parse("2025-01-13")),
            chapter("monday-3", LocalDate.parse("2025-01-20")),
            chapter(
                id = "imported",
                publishedDate = LocalDate.parse("2025-01-23"),
                detectedDate = LocalDate.parse("2025-01-27"),
                forecastEligible = false,
            ),
            chapter(
                id = "fallback",
                publishedDate = null,
                detectedDate = LocalDate.parse("2025-01-27"),
            ),
        )

        val forecast = ReleaseScheduleEstimator.estimate(chapters, ZoneOffset.UTC)

        assertEquals(DayOfWeek.MONDAY, forecast?.dayOfWeek)
        assertEquals(4, forecast?.distinctReleaseDays)
    }

    @Test
    fun returnsNoForecastWhenHistoryIsTooShortOrHasNoConsistentWeekday() {
        val shortHistory = listOf(
            chapter("monday-1", LocalDate.parse("2025-01-06")),
            chapter("monday-2", LocalDate.parse("2025-01-13")),
            chapter("monday-3", LocalDate.parse("2025-01-20")),
        )
        val inconsistentHistory = listOf(
            chapter("monday-1", LocalDate.parse("2025-01-06")),
            chapter("monday-2", LocalDate.parse("2025-01-13")),
            chapter("wednesday-1", LocalDate.parse("2025-01-15")),
            chapter("friday-1", LocalDate.parse("2025-01-17")),
        )

        assertNull(ReleaseScheduleEstimator.estimate(shortHistory, ZoneOffset.UTC))
        assertNull(ReleaseScheduleEstimator.estimate(inconsistentHistory, ZoneOffset.UTC))
    }

    private fun chapter(
        id: String,
        publishedDate: LocalDate?,
        detectedDate: LocalDate = publishedDate ?: error("Provide a detection date."),
        forecastEligible: Boolean = true,
    ) = TrackedChapter(
        id = id,
        mangaId = "manga-1",
        sourceChapterKey = id,
        label = id,
        chapterKind = "NUMBERED",
        normalizedNumber = id,
        url = "https://example.test/$id",
        publishedAtEpochMillis = publishedDate?.toEpochMillis(),
        firstDetectedAtEpochMillis = detectedDate.toEpochMillis(),
        notificationPostedAtEpochMillis = null,
        isRead = false,
        isForecastEligible = forecastEligible,
    )

    private fun LocalDate.toEpochMillis(): Long =
        atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}
