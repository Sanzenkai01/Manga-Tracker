package com.sanzenkai.mangatracker.ui.calendar

import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.domain.model.ReleaseScheduleEstimator
import com.sanzenkai.mangatracker.core.domain.model.TrackedChapter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.text.Collator
import java.util.Locale

data class ReleaseCalendarMangaItem(
    val mangaId: String,
    val title: String,
    val coverImageUri: String?,
    val isReleased: Boolean,
)

data class ReleaseCalendarDay(
    val date: LocalDate,
    val isToday: Boolean,
    val mangas: List<ReleaseCalendarMangaItem>,
)

data class ReleaseCalendarUiState(
    val isLoading: Boolean = true,
    val days: List<ReleaseCalendarDay> = emptyList(),
    val mangasWithoutForecast: List<ReleaseCalendarMangaItem> = emptyList(),
    val error: String? = null,
) {
    val hasMangas: Boolean
        get() = days.any { it.mangas.isNotEmpty() } || mangasWithoutForecast.isNotEmpty()
}

internal data class ReleaseCalendarSource(
    val manga: MangaSummary,
    val chapters: List<TrackedChapter>,
)

internal fun buildReleaseCalendarUiState(
    sources: List<ReleaseCalendarSource>,
    today: LocalDate,
    firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    zoneId: ZoneId = ZoneId.systemDefault(),
): ReleaseCalendarUiState {
    val daysFromWeekStart = (today.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
    val weekStart = today.minusDays(daysFromWeekStart.toLong())
    val dates = (0..6).map { weekStart.plusDays(it.toLong()) }
    val mangasByDate = dates.associateWith { mutableListOf<ReleaseCalendarMangaItem>() }
    val mangasWithoutForecast = mutableListOf<ReleaseCalendarMangaItem>()

    sources.filter { it.manga.status != MangaStatus.COMPLETED }.forEach { source ->
        val forecast = ReleaseScheduleEstimator.estimate(source.chapters, zoneId)
        if (forecast == null) {
            mangasWithoutForecast += source.toCalendarItem(isReleased = false)
        } else {
            val forecastDate = dates.first { it.dayOfWeek == forecast.dayOfWeek }
            val isReleased = source.chapters.any { chapter ->
                ReleaseScheduleEstimator.releaseDate(chapter, zoneId) == forecastDate
            }
            mangasByDate.getValue(forecastDate) += source.toCalendarItem(isReleased)
        }
    }

    val collator = Collator.getInstance(Locale.getDefault())
    val titleComparator = Comparator<ReleaseCalendarMangaItem> { left, right ->
        val titleComparison = collator.compare(left.title, right.title)
        if (titleComparison != 0) titleComparison else left.mangaId.compareTo(right.mangaId)
    }
    return ReleaseCalendarUiState(
        isLoading = false,
        days = dates.map { date ->
            ReleaseCalendarDay(
                date = date,
                isToday = date == today,
                mangas = mangasByDate.getValue(date).sortedWith(titleComparator),
            )
        },
        mangasWithoutForecast = mangasWithoutForecast.sortedWith(titleComparator),
    )
}

private fun ReleaseCalendarSource.toCalendarItem(
    isReleased: Boolean,
) = ReleaseCalendarMangaItem(
    mangaId = manga.id,
    title = manga.title,
    coverImageUri = manga.coverImageUri,
    isReleased = isReleased,
)
