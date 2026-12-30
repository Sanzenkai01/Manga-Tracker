package com.sanzenkai.mangatracker.ui.library

import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.domain.model.LibraryLayout
import com.sanzenkai.mangatracker.core.domain.model.LibrarySortOrder
import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.ui.ReadingStatus
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

enum class LibraryReadFilter {
    ALL,
    READ,
    UNREAD,
}

enum class LibraryStatusFilter {
    ALL,
    READING,
    PLAN_TO_READ,
    PAUSED,
    COMPLETED,
}

enum class LibraryRatingFilter {
    ALL,
    UNRATED,
}

internal fun MangaSummary.readingStatus(): ReadingStatus? =
    when {
        newUnreadChapterCount > 0 -> ReadingStatus.NEW
        unreadChapterCount > 0 -> ReadingStatus.UNREAD
        latestChapterLabel != null -> ReadingStatus.READ
        else -> null
    }

data class LibraryUiState(
    val isLoading: Boolean = true,
    val mangas: List<MangaSummary> = emptyList(),
    val layout: LibraryLayout = LibraryLayout.LIST,
    val readFilter: LibraryReadFilter = LibraryReadFilter.ALL,
    val statusFilter: LibraryStatusFilter = LibraryStatusFilter.ALL,
    val favoriteOnly: Boolean = false,
    val ratingFilter: LibraryRatingFilter = LibraryRatingFilter.ALL,
    val searchQuery: String = "",
    val sortOrder: LibrarySortOrder = LibrarySortOrder.TITLE,
    val isRefreshing: Boolean = false,
    val refreshSummary: LibraryRefreshSummary? = null,
    val monitoringReactivatedCount: Int? = null,
    val refreshError: String? = null,
    val selectedMangaIds: Set<String> = emptySet(),
    val isActionInProgress: Boolean = false,
    val actionError: String? = null,
    val error: String? = null,
) {
    val isSelectionMode: Boolean
        get() = selectedMangaIds.isNotEmpty()

    val hasMonitoredManga: Boolean
        get() = mangas.any(MangaSummary::monitoringEnabled)

    val visibleMangas: List<MangaSummary>
        get() {
            val normalizedQuery = normalizeMangaSearchText(searchQuery)
            val filteredMangas = mangas.filter { manga ->
                val matchesReadFilter = when (readFilter) {
                    LibraryReadFilter.ALL -> true
                    LibraryReadFilter.READ ->
                        manga.latestChapterLabel != null && manga.unreadChapterCount == 0
                    LibraryReadFilter.UNREAD -> manga.unreadChapterCount > 0
                }
                val matchesStatusFilter = when (statusFilter) {
                    LibraryStatusFilter.ALL -> true
                    LibraryStatusFilter.READING -> manga.status == MangaStatus.READING
                    LibraryStatusFilter.PLAN_TO_READ -> manga.status == MangaStatus.PLAN_TO_READ
                    LibraryStatusFilter.PAUSED -> manga.status == MangaStatus.PAUSED
                    LibraryStatusFilter.COMPLETED -> manga.status == MangaStatus.COMPLETED
                }
                val matchesRatingFilter = when (ratingFilter) {
                    LibraryRatingFilter.ALL -> true
                    LibraryRatingFilter.UNRATED -> manga.rating == null
                }
                matchesReadFilter && matchesStatusFilter && matchesRatingFilter &&
                    (!favoriteOnly || manga.isFavorite) &&
                    (normalizedQuery.isEmpty() ||
                        normalizeMangaSearchText(manga.title).contains(normalizedQuery))
            }
            val collator = Collator.getInstance()
            val titleComparator = Comparator<MangaSummary> { left, right ->
                val titleComparison = collator.compare(left.title, right.title)
                if (titleComparison != 0) titleComparison else left.id.compareTo(right.id)
            }
            val comparator = when (sortOrder) {
                LibrarySortOrder.RECENT_UPDATE ->
                    compareByDescending<MangaSummary> {
                        it.latestChapterAtEpochMillis ?: Long.MIN_VALUE
                    }.then(titleComparator)
                LibrarySortOrder.UNREAD_COUNT ->
                    compareByDescending<MangaSummary> { it.unreadChapterCount }
                        .then(titleComparator)
                LibrarySortOrder.RATING ->
                    compareByDescending<MangaSummary> { it.rating ?: Int.MIN_VALUE }
                        .then(titleComparator)
                LibrarySortOrder.TITLE -> titleComparator
            }
            return filteredMangas.sortedWith(comparator)
        }
}

internal fun normalizeMangaSearchText(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(DIACRITIC_MARKS, "")
        .lowercase(Locale.ROOT)

private val DIACRITIC_MARKS = Regex("\\p{M}+")

data class LibraryRefreshSummary(
    val updatedCount: Int,
    val failedCount: Int,
)
