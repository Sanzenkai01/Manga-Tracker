package com.sanzenkai.mangatracker.core.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class ReleaseForecast(
    val dayOfWeek: DayOfWeek,
    val distinctReleaseDays: Int,
)

object ReleaseScheduleEstimator {
    const val MINIMUM_RELEASE_DAYS = 4
    private const val REQUIRED_WEEKDAY_SHARE = 0.75

    fun estimate(
        chapters: List<TrackedChapter>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ReleaseForecast? {
        val releaseDates = chapters.asSequence()
            .mapNotNull { chapter -> releaseDate(chapter, zoneId) }
            .toSet()
        if (releaseDates.size < MINIMUM_RELEASE_DAYS) return null

        val weekdayCounts = releaseDates.groupingBy(LocalDate::getDayOfWeek).eachCount()
        val mostFrequent = weekdayCounts.maxByOrNull { it.value } ?: return null
        val requiredWeekdayCount = maxOf(
            3,
            kotlin.math.ceil(releaseDates.size * REQUIRED_WEEKDAY_SHARE).toInt(),
        )
        if (mostFrequent.value < requiredWeekdayCount) return null

        return ReleaseForecast(
            dayOfWeek = mostFrequent.key,
            distinctReleaseDays = releaseDates.size,
        )
    }

    fun releaseDate(
        chapter: TrackedChapter,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): LocalDate? {
        if (!chapter.isForecastEligible) return null
        val releaseEpochMillis = chapter.publishedAtEpochMillis
            ?: chapter.firstDetectedAtEpochMillis
        return Instant.ofEpochMilli(releaseEpochMillis).atZone(zoneId).toLocalDate()
    }
}
