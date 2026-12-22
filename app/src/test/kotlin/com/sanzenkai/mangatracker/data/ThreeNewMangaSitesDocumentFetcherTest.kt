package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.api.SiteParseResult
import com.sanzenkai.mangatracker.parsers.site.VortexScansParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreeNewMangaSitesDocumentFetcherTest {
    @Test
    fun routesChapterLinksToSeriesPagesAndPreservesRequests() = runBlocking {
        val fetchedUrls = mutableListOf<String>()
        val fetcher = ThreeNewMangaSitesDocumentFetcher(
            htmlFetcher = HtmlDocumentFetcher { url ->
                fetchedUrls += url
                HtmlFetchResult.Success(
                    ParserDocument(
                        pageUrl = url,
                        contentType = "text/html",
                        html = "<html><body>Series</body></html>",
                    ),
                )
            },
        )

        val vortex = "https://vortexscans.org/series/solo-leveling-ragnarok/chapter-47"
        val dark = "https://darkmagiciantransmigrate.com/manga/the-dark-magician-transmigrates-after-66666-years-chapter-154/"
        val demonic = "https://demonicrevolution.com/manga/demonic-evolution-chapter-82/"

        val vortexResult = fetcher.fetch(vortex)
        val darkResult = fetcher.fetch(dark)
        val demonicResult = fetcher.fetch(demonic)

        assertTrue(vortexResult is HtmlFetchResult.Success)
        assertTrue(darkResult is HtmlFetchResult.Success)
        assertTrue(demonicResult is HtmlFetchResult.Success)
        assertEquals(
            listOf(
                "https://vortexscans.org/series/solo-leveling-ragnarok",
                "https://darkmagiciantransmigrate.com/",
                "https://demonicrevolution.com/",
            ),
            fetchedUrls,
        )
        assertEquals(vortex, (vortexResult as HtmlFetchResult.Success).document.requestedUrl)
        assertEquals(dark, (darkResult as HtmlFetchResult.Success).document.requestedUrl)
        assertEquals(demonic, (demonicResult as HtmlFetchResult.Success).document.requestedUrl)
    }

    @Test
    fun doesNotRewriteLookalikeHosts() = runBlocking {
        val fetchedUrls = mutableListOf<String>()
        val fetcher = ThreeNewMangaSitesDocumentFetcher(
            htmlFetcher = HtmlDocumentFetcher { url ->
                fetchedUrls += url
                HtmlFetchResult.Success(ParserDocument(url, "text/html", "<html></html>"))
            },
        )

        val lookalike = "https://demonicrevolution.com.example.test/manga/demonic-evolution-chapter-82/"
        fetcher.fetch(lookalike)

        assertEquals(listOf(lookalike), fetchedUrls)
    }

    @Test
    fun followsVortexNextLinksUntilTheyReachTheRecentChapterWindow() = runBlocking {
        val seriesUrl = "https://vortexscans.org/series/solo-leveling-ragnarok"
        val chapterUrl = { number: Int ->
            "$seriesUrl/chapter-$number"
        }
        val seriesHtml = buildString {
            append("<h1>Solo Leveling: Ragnarok</h1>")
            for (number in 58 downTo 53) {
                append("""<a href="/series/solo-leveling-ragnarok/chapter-$number">Chapter $number</a>""")
            }
        }
        val fetchedUrls = mutableListOf<String>()
        val fetcher = ThreeNewMangaSitesDocumentFetcher(
            htmlFetcher = HtmlDocumentFetcher { url ->
                fetchedUrls += url
                val html = when {
                    url == seriesUrl -> seriesHtml
                    url == chapterUrl(47) -> nextChapterHtml(48)
                    url in (48..51).map(chapterUrl) -> {
                        val number = url.substringAfterLast('-').toInt()
                        nextChapterHtml(number + 1)
                    }
                    url == chapterUrl(52) -> nextChapterHtml(53)
                    else -> error("Unexpected URL: $url")
                }
                HtmlFetchResult.Success(
                    ParserDocument(
                        pageUrl = url,
                        contentType = "text/html",
                        html = html,
                    ),
                )
            },
        )

        val result = fetcher.fetch(chapterUrl(47))
        assertTrue(result is HtmlFetchResult.Success)
        val document = (result as HtmlFetchResult.Success).document
        assertEquals(chapterUrl(47), document.requestedUrl)
        assertEquals(
            (48..52).map(chapterUrl),
            document.supplementalData[VortexScansParser.SUPPLEMENTAL_CHAPTER_URLS]
                ?.lines(),
        )
        assertEquals(
            listOf(seriesUrl) + (47..52).map(chapterUrl),
            fetchedUrls,
        )
        val parsed = VortexScansParser().parse(document) as SiteParseResult.Success
        assertEquals(
            (58 downTo 47).map { "Chapter $it" },
            parsed.page.chapters.map { it.label },
        )
    }

    private fun nextChapterHtml(number: Int): String =
        """<button>Chapter ${number - 1}</button><a href="/series/solo-leveling-ragnarok/chapter-$number">Next</a>"""
}
