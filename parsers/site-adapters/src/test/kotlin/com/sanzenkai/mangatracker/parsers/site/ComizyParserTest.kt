package com.sanzenkai.mangatracker.parsers.site

import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComizyParserTest {
    private val parser = ComizyParser()

    @Test
    fun parsesRecentWindowAndUsesSubmittedChapterWhenPresent() {
        val result = parser.parse(document())

        assertTrue(result is SiteParseResult.Success)
        val page = (result as SiteParseResult.Success).page
        assertEquals("One Piece", page.title)
        assertEquals("https://comizy.io/one-piece", page.seriesUrl)
        assertEquals("https://rx.comizy.io/covers/one-piece.webp", page.originalCoverUrl)
        assertEquals(
            listOf("Chapter 1200", "Chapter 1199", "Chapter 1198", "Chapter 1197"),
            page.chapters.map { it.label },
        )
        assertEquals("Chapter 1199", page.currentChapter?.label)
        assertTrue(page.isLatestChapterKnown)
        assertFalse(page.isChapterListComplete)
    }

    @Test
    fun fallsBackToLatestWhenSubmittedChapterIsOutsideTheRecentWindow() {
        val result = parser.parse(
            document(requestedUrl = "https://comizy.io/one-piece/chapter-1"),
        )

        assertTrue(result is SiteParseResult.Success)
        assertEquals("Chapter 1200", (result as SiteParseResult.Success).page.currentChapter?.label)
    }

    @Test
    fun preservesDecimalChapterNumbersFromPathsAndLabels() {
        val html = fixture()
            .replace("chapter-1199\">Chapter 1199", "chapter-1199-5\">Chapter 1199.5")
        val result = parser.parse(
            document(
                html = html,
                requestedUrl = "https://comizy.io/one-piece/chapter-1199-5",
            ),
        )

        assertTrue(result is SiteParseResult.Success)
        assertEquals("Chapter 1199.5", (result as SiteParseResult.Success).page.currentChapter?.label)
    }

    @Test
    fun doesNotAcceptOutOfOrderOrMissingChapterWindows() {
        val outOfOrder = fixture().replace("chapter-1199\">Chapter 1199", "chapter-1201\">Chapter 1201")
        val malformedLabel = fixture().replace("Chapter 1200", "Latest release")
        val empty = fixture().replace(Regex("""<a href="/one-piece/chapter-[^"]+">Chapter [^<]+</a>"""), "")

        assertTrue(parser.parse(document(html = outOfOrder)) is SiteParseResult.RequiresConfiguration)
        assertTrue(parser.parse(document(html = malformedLabel)) is SiteParseResult.RequiresConfiguration)
        assertTrue(parser.parse(document(html = empty)) is SiteParseResult.RequiresConfiguration)
    }

    @Test
    fun matchesOnlyComizyHosts() {
        assertTrue(parser.match(document()) != null)
        assertNull(
            parser.match(
                ParserDocument(
                    pageUrl = "https://comizy.io.example.test/one-piece",
                    contentType = "text/html",
                    html = fixture(),
                ),
            ),
        )
    }

    private fun document(
        html: String = fixture(),
        requestedUrl: String = "https://comizy.io/one-piece/chapter-1199",
    ) = ParserDocument(
        pageUrl = "https://comizy.io/one-piece",
        contentType = "text/html",
        html = html,
        requestedUrl = requestedUrl,
    )

    private fun fixture(): String =
        requireNotNull(javaClass.getResource("/fixtures/comizy-one-piece.html")) {
            "Missing Comizy parser fixture."
        }.readText()
}
