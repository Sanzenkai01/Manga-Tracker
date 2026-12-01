package com.sanzenkai.mangatracker.parsers.site

import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaPillParserTest {
    private val parser = MangaPillParser()

    @Test
    fun parsesRecentWindowAndUsesSubmittedChapterWhenPresent() {
        val result = parser.parse(document())

        assertTrue(result is SiteParseResult.Success)
        val page = (result as SiteParseResult.Success).page
        assertEquals("One Piece", page.title)
        assertEquals("https://mangapill.com/manga/2/one-piece", page.seriesUrl)
        assertEquals(
            "https://cdn.readdetectiveconan.com/file/mangapill/i/2.webp",
            page.originalCoverUrl,
        )
        assertEquals(
            listOf("Chapter 1200", "Chapter 1199", "Chapter 1198", "Chapter 1197"),
            page.chapters.map { it.label },
        )
        assertEquals("Chapter 1199", page.currentChapter?.label)
        assertTrue(page.isLatestChapterKnown)
        assertFalse(page.isChapterListComplete)
    }

    @Test
    fun rejectsOutOfOrderOrIncompleteChapterWindows() {
        val outOfOrder = fixture().replace(
            "one-piece-chapter-1199",
            "one-piece-chapter-1201",
        ).replace("Chapter 1199", "Chapter 1201")
        val missingList = fixture().replace(Regex("""<a href="/chapters/[^"]+"[^>]*>[^<]+</a>"""), "")

        assertTrue(parser.parse(document(html = outOfOrder)) is SiteParseResult.RequiresConfiguration)
        assertTrue(parser.parse(document(html = missingList)) is SiteParseResult.RequiresConfiguration)
    }

    @Test
    fun preservesDecimalChapterNumbersFromPathsAndLabels() {
        val html = fixture()
            .replace("one-piece-chapter-1199", "one-piece-chapter-1199-5")
            .replace("Chapter 1199", "Chapter 1199.5")
        val result = parser.parse(
            document(
                html = html,
                requestedUrl =
                    "https://mangapill.com/chapters/2-11199000/one-piece-chapter-1199-5",
            ),
        )

        assertTrue(result is SiteParseResult.Success)
        assertEquals("Chapter 1199.5", (result as SiteParseResult.Success).page.currentChapter?.label)
    }

    @Test
    fun matchesOnlyMangaPillHostsAndRoutes() {
        assertTrue(parser.match(document()) != null)
        assertNull(
            parser.match(
                ParserDocument(
                    pageUrl = "https://mangapill.com.example.test/manga/2/one-piece",
                    contentType = "text/html",
                    html = fixture(),
                ),
            ),
        )
    }

    private fun document(
        html: String = fixture(),
        requestedUrl: String =
            "https://mangapill.com/chapters/2-11199000/one-piece-chapter-1199",
    ) = ParserDocument(
        pageUrl = "https://mangapill.com/manga/2/one-piece",
        contentType = "text/html",
        html = html,
        requestedUrl = requestedUrl,
    )

    private fun fixture(): String =
        requireNotNull(javaClass.getResource("/fixtures/mangapill-one-piece.html")) {
            "Missing MangaPill parser fixture."
        }.readText()
}
