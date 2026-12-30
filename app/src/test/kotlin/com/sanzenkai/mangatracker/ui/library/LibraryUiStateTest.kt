package com.sanzenkai.mangatracker.ui.library

import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import com.sanzenkai.mangatracker.core.domain.model.LibrarySortOrder
import com.sanzenkai.mangatracker.core.domain.model.MangaStatus
import com.sanzenkai.mangatracker.ui.ReadingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryUiStateTest {
    @Test
    fun readFilterShowsOnlyMangaWithSavedChaptersAndNoUnreadChapters() {
        val read = manga("read", unread = 0)
        val unread = manga("unread", unread = 2)
        val noChapters = manga("empty", unread = 0, latestChapter = null)

        val state = LibraryUiState(
            isLoading = false,
            mangas = listOf(read, unread, noChapters),
            readFilter = LibraryReadFilter.READ,
        )

        assertEquals(listOf("read"), state.visibleMangas.map(MangaSummary::id))
    }

    @Test
    fun unreadFilterIncludesNewAndPreviouslyUnreadChapters() {
        val newlyFound = manga("new", unread = 1, newUnread = 1)
        val previouslyUnread = manga("unread", unread = 2)
        val read = manga("read", unread = 0)

        val state = LibraryUiState(
            isLoading = false,
            mangas = listOf(newlyFound, previouslyUnread, read),
            readFilter = LibraryReadFilter.UNREAD,
        )

        assertEquals(
            listOf("new", "unread"),
            state.visibleMangas.map(MangaSummary::id),
        )
    }

    @Test
    fun allFilterKeepsEveryMangaVisible() {
        val mangas = listOf(
            manga("read", unread = 0),
            manga("unread", unread = 1),
            manga("empty", unread = 0, latestChapter = null),
        )

        assertEquals(
            listOf("empty", "read", "unread"),
            LibraryUiState(
                isLoading = false,
                mangas = mangas,
                readFilter = LibraryReadFilter.ALL,
            ).visibleMangas.map(MangaSummary::id),
        )
    }

    @Test
    fun titleSearchIgnoresAccentsAndCaseAndCombinesWithReadFilter() {
        val state = LibraryUiState(
            mangas = listOf(
                manga("unread-a", unread = 1, title = "Árvore Azul"),
                manga("read", unread = 0, title = "Árvore Verde"),
                manga("unread-b", unread = 2, title = "arvore antiga"),
                manga("other", unread = 1, title = "Mangá"),
            ),
            searchQuery = "ARVORE",
            readFilter = LibraryReadFilter.UNREAD,
            sortOrder = LibrarySortOrder.TITLE,
        )

        assertEquals(
            setOf("unread-a", "unread-b"),
            state.visibleMangas.map(MangaSummary::id).toSet(),
        )
    }

    @Test
    fun statusAndFavoriteFiltersCombineWithExistingReadFilter() {
        val state = LibraryUiState(
            mangas = listOf(
                manga("paused-unread", unread = 1, status = MangaStatus.PAUSED),
                manga(
                    "paused-favorite",
                    unread = 1,
                    status = MangaStatus.PAUSED,
                    isFavorite = true,
                ),
                manga("paused-read", unread = 0, status = MangaStatus.PAUSED),
                manga("reading-unread", unread = 1, status = MangaStatus.READING),
                manga("favorite", unread = 1, isFavorite = true),
            ),
            readFilter = LibraryReadFilter.UNREAD,
            statusFilter = LibraryStatusFilter.PAUSED,
        )

        assertEquals(
            listOf("paused-favorite", "paused-unread"),
            state.visibleMangas.map(MangaSummary::id),
        )
        assertEquals(
            listOf("favorite", "paused-favorite"),
            state.copy(
                readFilter = LibraryReadFilter.ALL,
                statusFilter = LibraryStatusFilter.ALL,
                favoriteOnly = true,
            ).visibleMangas.map(MangaSummary::id),
        )
        assertEquals(
            listOf("paused-favorite"),
            state.copy(favoriteOnly = true).visibleMangas.map(MangaSummary::id),
        )
    }

    @Test
    fun sortingSupportsRecentUpdatesUnreadCountsAndName() {
        val mangas = listOf(
            manga("zeta", unread = 3, title = "Zeta", latestAt = 10L),
            manga("alfa", unread = 1, title = "Alfa", latestAt = 30L),
            manga("beta", unread = 5, title = "Beta", latestAt = 20L),
        )

        assertEquals(
            listOf("alfa", "beta", "zeta"),
            LibraryUiState(
                mangas = mangas,
                sortOrder = LibrarySortOrder.RECENT_UPDATE,
            ).visibleMangas.map(MangaSummary::id),
        )
        assertEquals(
            listOf("beta", "zeta", "alfa"),
            LibraryUiState(
                mangas = mangas,
                sortOrder = LibrarySortOrder.UNREAD_COUNT,
            ).visibleMangas.map(MangaSummary::id),
        )
        assertEquals(
            listOf("alfa", "beta", "zeta"),
            LibraryUiState(
                mangas = mangas,
                sortOrder = LibrarySortOrder.TITLE,
            ).visibleMangas.map(MangaSummary::id),
        )
    }

    @Test
    fun ratingFilterAndSortUseOptionalRatings() {
        val mangas = listOf(
            manga("five", unread = 0, rating = 5),
            manga("none", unread = 0, rating = null),
            manga("three", unread = 0, rating = 3),
        )

        assertEquals(
            listOf("none"),
            LibraryUiState(
                mangas = mangas,
                ratingFilter = LibraryRatingFilter.UNRATED,
            ).visibleMangas.map(MangaSummary::id),
        )
        assertEquals(
            listOf("five", "three", "none"),
            LibraryUiState(
                mangas = mangas,
                sortOrder = LibrarySortOrder.RATING,
            ).visibleMangas.map(MangaSummary::id),
        )
    }

    @Test
    fun badgeStatusUsesNewUnreadThenUnreadThenReadPriority() {
        assertEquals(
            ReadingStatus.NEW,
            manga("new", unread = 2, newUnread = 1).readingStatus(),
        )
        assertEquals(ReadingStatus.UNREAD, manga("unread", unread = 1).readingStatus())
        assertEquals(ReadingStatus.READ, manga("read", unread = 0).readingStatus())
    }

    @Test
    fun mangaWithoutAnySavedChapterHasNoReadingBadge() {
        assertNull(manga("empty", unread = 0, latestChapter = null).readingStatus())
    }

    private fun manga(
        id: String,
        unread: Int,
        newUnread: Int = 0,
        latestChapter: String? = "Chapter 1",
        title: String = id,
        latestAt: Long? = null,
        status: MangaStatus = MangaStatus.READING,
        isFavorite: Boolean = false,
        rating: Int? = null,
    ) = MangaSummary(
        id = id,
        title = title,
        originalCoverUrl = null,
        latestChapterLabel = latestChapter,
        latestChapterAtEpochMillis = latestAt,
        unreadChapterCount = unread,
        newUnreadChapterCount = newUnread,
        status = status,
        isFavorite = isFavorite,
        rating = rating,
    )
}
