package com.sanzenkai.mangatracker.core.domain.model

import java.math.BigDecimal

private val chapterMarkerNumberPattern = Regex(
    """(?iu)\b(?:chapters?\b|cap[ií]tulos?\b|cap\.|episodes?\b|epis[oó]dios?\b|ep\.)\s*[:#-]?\s*([0-9]+(?:[.,][0-9]+)?)""",
)
private val isolatedNumberPattern = Regex(
    """(?<![\p{L}\p{N}])([0-9]+(?:[.,][0-9]+)?)(?![\p{L}\p{N}])""",
)

fun normalizeChapterNumber(label: String): String? {
    val markedNumber = chapterMarkerNumberPattern.findAll(label).lastOrNull()
        ?.groupValues
        ?.getOrNull(1)
    val number = markedNumber ?: isolatedNumberPattern.findAll(label)
        .lastOrNull()
        ?.groupValues
        ?.getOrNull(1)
        ?: return null
    return number.replace(',', '.')
}

fun orderDiscoveredChaptersNewestFirst(
    chapters: List<DiscoveredChapter>,
): List<DiscoveredChapter> {
    val distinctChapters = chapters.distinctBy { it.sourceChapterKey }
    val numberedChapters = distinctChapters.mapNotNull { chapter ->
        chapter.normalizedNumber?.toBigDecimalOrNull()?.let { chapter to it }
    }.sortedWith(compareByDescending<Pair<DiscoveredChapter, BigDecimal>> { it.second })
    var nextNumberedChapter = 0
    return distinctChapters.map { chapter ->
        if (chapter.normalizedNumber?.toBigDecimalOrNull() != null) {
            numberedChapters[nextNumberedChapter++].first
        } else {
            chapter
        }
    }
}

fun calculateLatestChapterDelta(
    observedChapters: List<DiscoveredChapter>,
    savedChapters: List<TrackedChapter>,
): List<DiscoveredChapter>? {
    val distinctObservedChapters = orderDiscoveredChaptersNewestFirst(observedChapters)
    if (distinctObservedChapters.isEmpty()) return null

    val savedKeys = savedChapters.mapTo(mutableSetOf()) { it.sourceChapterKey }
    val newestSavedIndex = distinctObservedChapters.indexOfFirst { it.sourceChapterKey in savedKeys }
    val latestSavedNumber = savedChapters.asSequence()
        .mapNotNull { it.normalizedNumber?.toBigDecimalOrNull() }
        .maxOrNull()
    if (newestSavedIndex >= 0) {
        val chaptersBeforeSavedKey = distinctObservedChapters
            .take(newestSavedIndex)
            .mapTo(mutableSetOf()) { it.sourceChapterKey }
        return distinctObservedChapters.filter { chapter ->
            val number = chapter.normalizedNumber?.toBigDecimalOrNull()
            when {
                number != null && latestSavedNumber != null -> number > latestSavedNumber
                else -> chapter.sourceChapterKey in chaptersBeforeSavedKey
            }
        }
    }

    latestSavedNumber ?: return null

    return distinctObservedChapters.filter { chapter ->
        chapter.normalizedNumber
            ?.toBigDecimalOrNull()
            ?.let { it > latestSavedNumber }
            ?: false
    }
}
