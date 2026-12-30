package com.sanzenkai.mangatracker.ui.novelties

import com.sanzenkai.mangatracker.core.domain.model.RecentlyFoundChapter
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import java.text.Collator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

data class NoveltiesUiState(
    val isLoading: Boolean = true,
    val dayGroups: List<NoveltiesDayGroup> = emptyList(),
    val undoReadChapterIds: List<String> = emptyList(),
    val error: String? = null,
)

data class NoveltiesDayGroup(
    val day: LocalDate,
    val mangaGroups: List<NoveltiesMangaGroup>,
)

data class NoveltiesMangaGroup(
    val mangaId: String,
    val mangaTitle: String,
    val coverImageUri: String?,
    val chapters: List<RecentlyFoundChapter>,
)

internal fun groupRecentlyFoundChapters(
    chapters: List<RecentlyFoundChapter>,
    mangas: List<MangaSummary>,
    zoneId: ZoneId,
): List<NoveltiesDayGroup> {
    val mangaById = mangas.associateBy(MangaSummary::id)
    val collator = Collator.getInstance(Locale.getDefault())
    return chapters
        .groupBy { chapter ->
            Instant.ofEpochMilli(chapter.firstDetectedAtEpochMillis)
                .atZone(zoneId)
                .toLocalDate()
        }
        .map { (day, dayChapters) ->
            val mangaGroups = dayChapters
                .groupBy(RecentlyFoundChapter::mangaId)
                .map { (mangaId, mangaChapters) ->
                    val summary = mangaById[mangaId]
                    NoveltiesMangaGroup(
                        mangaId = mangaId,
                        mangaTitle = summary?.title ?: mangaChapters.first().mangaTitle,
                        coverImageUri = summary?.coverImageUri,
                        chapters = mangaChapters.sortedWith(::compareRecentChapters),
                    )
                }
                .sortedWith { left, right ->
                    collator.compare(left.mangaTitle, right.mangaTitle)
                }
            NoveltiesDayGroup(day, mangaGroups)
        }
        .sortedByDescending(NoveltiesDayGroup::day)
}

private fun compareRecentChapters(
    left: RecentlyFoundChapter,
    right: RecentlyFoundChapter,
): Int {
    val leftNumber = left.normalizedNumber?.toBigDecimalOrNull()
        ?.takeIf { left.chapterKind == "NUMBERED" }
    val rightNumber = right.normalizedNumber?.toBigDecimalOrNull()
        ?.takeIf { right.chapterKind == "NUMBERED" }
    if (leftNumber != null && rightNumber != null) {
        val numberComparison = rightNumber.compareTo(leftNumber)
        if (numberComparison != 0) return numberComparison
    } else if (leftNumber != null) {
        return -1
    } else if (rightNumber != null) {
        return 1
    }
    val detectionComparison =
        right.firstDetectedAtEpochMillis.compareTo(left.firstDetectedAtEpochMillis)
    return if (detectionComparison != 0) {
        detectionComparison
    } else {
        left.chapterId.compareTo(right.chapterId)
    }
}
