package com.sanzenkai.mangatracker.ui.novelties

import com.sanzenkai.mangatracker.core.domain.model.RecentlyFoundChapter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class NoveltiesUiState(
    val isLoading: Boolean = true,
    val dayGroups: List<NoveltiesDayGroup> = emptyList(),
    val error: String? = null,
)

data class NoveltiesDayGroup(
    val day: LocalDate,
    val chapters: List<RecentlyFoundChapter>,
)

internal fun groupRecentlyFoundChapters(
    chapters: List<RecentlyFoundChapter>,
    zoneId: ZoneId,
): List<NoveltiesDayGroup> =
    chapters
        .groupBy { chapter ->
            Instant.ofEpochMilli(chapter.firstDetectedAtEpochMillis)
                .atZone(zoneId)
                .toLocalDate()
        }
        .map { (day, dayChapters) -> NoveltiesDayGroup(day, dayChapters) }
        .sortedByDescending(NoveltiesDayGroup::day)
