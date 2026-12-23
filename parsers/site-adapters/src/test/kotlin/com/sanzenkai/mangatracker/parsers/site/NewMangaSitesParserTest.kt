package com.sanzenkai.mangatracker.parsers.site

import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class NewMangaSitesParserTest {
    @Test
    fun vortexParsesRecentWindowAndSubmittedChapterFallback() {
        val parser = VortexScansParser()
        val result = parser.parse(vortexDocument())
        assertTrue(result is SiteParseResult.Success)
        val page = (result as SiteParseResult.Success).page
        assertEquals("Solo Leveling: Ragnarok", page.title)
        assertEquals("https://vortexscans.org/series/solo-leveling-ragnarok", page.seriesUrl)
        assertEquals("Chapter 76", page.currentChapter?.label)
        assertEquals(listOf("Chapter 77", "Chapter 76", "Chapter 75"), page.chapters.map { it.label })
        assertEquals(
            listOf(
                "https://vortexscans.org/series/solo-leveling-ragnarok/chapter-77",
                "https://vortexscans.org/series/solo-leveling-ragnarok/chapter-76",
                "https://vortexscans.org/series/solo-leveling-ragnarok/chapter-75",
            ),
            page.chapters.map { it.url },
        )
        assertTrue(page.isLatestChapterKnown)
    }

    @Test
    fun vortexRetainsSubmittedChapterOutsideRecentWindow() {
        val parser = VortexScansParser()
        val document = vortexDocument(requestedUrl = "https://vortexscans.org/series/solo-leveling-ragnarok/chapter-47")
        val page = (parser.parse(document) as SiteParseResult.Success).page
        assertEquals("Chapter 47", page.currentChapter?.label)
        assertEquals(
            listOf("Chapter 77", "Chapter 76", "Chapter 75", "Chapter 47"),
            page.chapters.map { it.label },
        )
        assertEquals(document.requestedUrl, page.chapters.last().url)
        assertTrue(page.isLatestChapterKnown)
    }

    @Test
    fun vortexUsesVerifiedAdjacentLinksToFillTheGapBeforeTheRecentWindow() {
        val parser = VortexScansParser()
        val chapter47Url = "https://vortexscans.org/series/solo-leveling-ragnarok/chapter-47"
        val chapterPage = ParserDocument(
            pageUrl = chapter47Url,
            requestedUrl = chapter47Url,
            contentType = "text/html",
            html = """
                <a href="/series/solo-leveling-ragnarok/chapter-46">Prev</a>
                <a href="/series/solo-leveling-ragnarok/chapter-48">Next→</a>
                <a href="https://other.example/series/solo-leveling-ragnarok/chapter-99">Next</a>
            """.trimIndent(),
        )
        val recentSeriesPage = ParserDocument(
            pageUrl = "https://vortexscans.org/series/solo-leveling-ragnarok",
            requestedUrl = chapter47Url,
            contentType = "text/html",
            html = buildString {
                append("<h1>Solo Leveling: Ragnarok</h1>")
                for (number in 58 downTo 53) {
                    append(
                        """<a href="/series/solo-leveling-ragnarok/chapter-$number">Chapter $number</a>""",
                    )
                }
            },
            supplementalData = mapOf(
                VortexScansParser.SUPPLEMENTAL_CHAPTER_URLS to
                    (48..52).joinToString("\n") {
                        "https://vortexscans.org/series/solo-leveling-ragnarok/chapter-$it"
                    },
            ),
        )

        assertEquals(
            "https://vortexscans.org/series/solo-leveling-ragnarok/chapter-48",
            parser.nextChapterUrl(chapterPage),
        )
        val page = (parser.parse(recentSeriesPage) as SiteParseResult.Success).page
        assertEquals(
            (58 downTo 47).map { "Chapter $it" },
            page.chapters.map { it.label },
        )
    }

    @Test
    fun darkMagicianParsesDecimalChapter() {
        val parser = WordPressChapterParser()
        val document = ParserDocument(
            pageUrl = "https://darkmagiciantransmigrate.com/",
            requestedUrl = "https://darkmagiciantransmigrate.com/manga/the-dark-magician-transmigrates-after-66666-years-chapter-153-5/",
            contentType = "text/html",
            html = fixture("dark-magician-chapters.html"),
        )
        val page = (parser.parse(document) as SiteParseResult.Success).page
        assertEquals("The Dark Magician Transmigrates After 66666 Years", page.title)
        assertEquals("Chapter 153.5", page.currentChapter?.label)
        assertEquals(
            "https://darkmagiciantransmigrate.com/wp-content/uploads/2025/03/The-Dark-Magician-Transmigrates-After-66666-Years.jpg",
            page.originalCoverUrl,
        )
    }

    @Test
    fun darkMagicianIgnoresNavigationCardsAndParsesSubmittedChapterAndCover() {
        val parser = WordPressChapterParser()
        val document = ParserDocument(
            pageUrl = "https://darkmagiciantransmigrate.com/",
            requestedUrl = "https://darkmagiciantransmigrate.com/manga/the-dark-magician-transmigrates-after-66666-years-chapter-154/",
            contentType = "text/html",
            html = fixture("dark-magician-chapters.html"),
        )
        val page = (parser.parse(document) as SiteParseResult.Success).page
        assertEquals("The Dark Magician Transmigrates After 66666 Years", page.title)
        assertEquals("Chapter 154", page.currentChapter?.label)
        assertEquals(
            listOf("Chapter 205", "Chapter 204", "Chapter 154", "Chapter 153.5"),
            page.chapters.map { it.label },
        )
        assertEquals(
            "https://darkmagiciantransmigrate.com/wp-content/uploads/2025/03/The-Dark-Magician-Transmigrates-After-66666-Years.jpg",
            page.originalCoverUrl,
        )
    }

    @Test
    fun demonicEvolutionParsesSubmittedChapter() {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.US)
            val parser = WordPressChapterParser()
            val document = ParserDocument(
                pageUrl = "https://demonicrevolution.com/",
                requestedUrl = "https://demonicrevolution.com/manga/demonic-evolution-chapter-82/",
                contentType = "text/html",
                html = fixture("demonic-evolution-chapters.html"),
            )
            val page = (parser.parse(document) as SiteParseResult.Success).page
            assertEquals("Demonic Evolution", page.title)
            assertEquals("Chapter 82", page.currentChapter?.label)
            assertEquals("https://demonicrevolution.com/", page.seriesUrl)
            assertEquals(
                listOf("Chapter 152", "Chapter 151", "Chapter 146", "Chapter 82"),
                page.chapters.map { it.label },
            )
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun lookalikeHostsDoNotMatch() {
        val parser = WordPressChapterParser()
        assertNull(parser.match(ParserDocument(
            pageUrl = "https://darkmagiciantransmigrate.com.example.test/",
            contentType = "text/html",
            html = fixture("dark-magician-chapters.html"),
        )))
    }

    private fun vortexDocument(
        requestedUrl: String = "https://vortexscans.org/series/solo-leveling-ragnarok/chapter-76",
    ) = ParserDocument(
        pageUrl = "https://vortexscans.org/series/solo-leveling-ragnarok",
        requestedUrl = requestedUrl,
        contentType = "text/html",
        html = fixture("vortex-solo-leveling-ragnarok.html"),
    )

    private fun fixture(name: String): String =
        requireNotNull(javaClass.getResource("/fixtures/$name")) {
            "Missing fixture $name"
        }.readText()
}
