package com.sanzenkai.mangatracker.ui.novelties

import com.sanzenkai.mangatracker.core.domain.model.RecentlyFoundChapter
import com.sanzenkai.mangatracker.core.domain.model.MangaSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class NoveltiesUiStateTest {
    @Test
    fun groupsChaptersByLocalCalendarDayInNewestFirstOrder() {
        val chapters = listOf(
            recentChapter("newest", "2025-04-01T04:30:00Z"),
            recentChapter("next", "2025-04-01T03:30:00Z"),
            recentChapter("previous-day", "2025-04-01T02:30:00Z"),
        )

        val groups = groupRecentlyFoundChapters(
            chapters = chapters,
            mangas = listOf(manga("manga", "Manga")),
            zoneId = ZoneId.of("America/Sao_Paulo"),
        )

        assertEquals(
            listOf(LocalDate.parse("2025-04-01"), LocalDate.parse("2025-03-31")),
            groups.map { it.day },
        )
        assertEquals(
            listOf("newest", "next"),
            groups.first().mangaGroups.single().chapters.map { it.chapterId },
        )
        assertEquals(
            listOf("previous-day"),
            groups.last().mangaGroups.single().chapters.map { it.chapterId },
        )
    }

    @Test
    fun groupsByMangaAndSortsNumberedChaptersNumericallyBeforeExtras() {
        val chapters = listOf(
            recentChapter("ch-9", "manga", "Chapter 9", "9", "2025-04-01T04:30:00Z"),
            recentChapter("ch-10", "manga", "Chapter 10", "10", "2025-04-01T03:30:00Z"),
            recentChapter("extra", "manga", "Special", null, "2025-04-01T05:30:00Z", "EXTRA"),
            recentChapter("other", "another", "Chapter 2", "2", "2025-04-01T05:00:00Z"),
        )

        val groups = groupRecentlyFoundChapters(
            chapters = chapters,
            mangas = listOf(
                manga("manga", "Zulu", "content://covers/zulu"),
                manga("another", "Alpha"),
            ),
            zoneId = ZoneId.of("UTC"),
        )

        assertEquals(listOf("another", "manga"), groups.single().mangaGroups.map { it.mangaId })
        val zuluGroup = groups.single().mangaGroups.last()
        assertEquals("content://covers/zulu", zuluGroup.coverImageUri)
        assertEquals(
            listOf("ch-10", "ch-9", "extra"),
            zuluGroup.chapters.map { it.chapterId },
        )
    }

    private fun recentChapter(
        id: String,
        detectedAt: String,
    ) = recentChapter(id, "manga", id, null, detectedAt, "EXTRA")

    private fun recentChapter(
        id: String,
        mangaId: String,
        label: String,
        number: String?,
        detectedAt: String,
        chapterKind: String = "NUMBERED",
    ) =
        RecentlyFoundChapter(
            chapterId = id,
            mangaId = mangaId,
            mangaTitle = mangaId,
            chapterLabel = label,
            chapterUrl = "https://example.test/$id",
            chapterKind = chapterKind,
            normalizedNumber = number,
            firstDetectedAtEpochMillis = Instant.parse(detectedAt).toEpochMilli(),
            isRead = false,
        )

    private fun manga(id: String, title: String, coverUri: String? = null) =
        MangaSummary(
            id = id,
            title = title,
            originalCoverUrl = coverUri,
        )
}
