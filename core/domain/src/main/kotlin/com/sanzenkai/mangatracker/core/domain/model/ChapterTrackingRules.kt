package com.sanzenkai.mangatracker.core.domain.model

import java.math.BigDecimal

private val chapterMarkerNumberPattern = Regex(
    """(?iu)\b(chapters?|cap[ií]tulos?|cap\.|episodes?|epis[oó]dios?|ep\.)\s*[:#-]?\s*([0-9]+(?:[.,][0-9]+)?)""",
)
private val isolatedNumberPattern = Regex(
    """(?<![\p{L}\p{N}])([0-9]+(?:[.,][0-9]+)?)(?![\p{L}\p{N}])""",
)

fun normalizeChapterNumber(label: String): String? {
    val markedNumber = chapterMarkerNumberPattern.findAll(label).lastOrNull()
        ?.groupValues
        ?.getOrNull(2)
    val number = markedNumber ?: isolatedNumberPattern.findAll(label)
        .lastOrNull()
        ?.groupValues
        ?.getOrNull(1)
        ?: return null
    return number.replace(',', '.')
}

fun normalizeChapterLabel(label: String, normalizedNumber: String? = null): String {
    val marker = chapterMarkerNumberPattern.findAll(label).lastOrNull()
    if (marker != null) {
        val number = normalizedNumber
            ?.toBigDecimalOrNull()
            ?.stripTrailingZeros()
            ?.toPlainString()
            ?: marker.groupValues[2].replace(',', '.')
        return "${marker.groupValues[1]} $number"
    }

    return buildString {
        var index = 0
        while (index < label.length) {
            val codePoint = label.codePointAt(index)
            if (!codePoint.isDecorativeEmojiCodePoint()) {
                appendCodePoint(codePoint)
            }
            index += Character.charCount(codePoint)
        }
    }
        .replace(Regex("""\s+"""), " ")
        .trim()
        .trimEnd('-', '|', ':', '·', '—', '•')
        .trim()
}

private fun Int.isDecorativeEmojiCodePoint(): Boolean =
    this in 0x1F000..0x1FAFF ||
        this in 0x2600..0x27BF ||
        this in 0xFE00..0xFE0F ||
        this in 0xE0100..0xE01EF ||
        this == 0x200D ||
        this == 0x20E3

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
