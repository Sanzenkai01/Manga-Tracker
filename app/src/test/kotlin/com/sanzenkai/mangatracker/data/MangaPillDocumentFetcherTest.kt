package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaPillDocumentFetcherTest {
    @Test
    fun chapterLinkFetchesItsSeriesPageAndPreservesTheOriginalRequest() = runBlocking {
        var fetchedUrl: String? = null
        val fetcher = MangaPillDocumentFetcher(
            htmlFetcher = HtmlDocumentFetcher { url ->
                fetchedUrl = url
                HtmlFetchResult.Success(
                    ParserDocument(
                        pageUrl = url,
                        contentType = "text/html",
                        html = "<html><body>Series page</body></html>",
                    ),
                )
            },
        )
        val chapterUrl =
            "https://mangapill.com/chapters/2-11199000/one-piece-chapter-1199"

        val result = fetcher.fetch(chapterUrl)

        assertTrue(result is HtmlFetchResult.Success)
        assertEquals("https://mangapill.com/manga/2/one-piece", fetchedUrl)
        val document = (result as HtmlFetchResult.Success).document
        assertEquals(fetchedUrl, document.pageUrl)
        assertEquals(chapterUrl, document.requestedUrl)
    }

    @Test
    fun doesNotRewriteLookalikeHostsOrSeriesPages() = runBlocking {
        val fetchedUrls = mutableListOf<String>()
        val fetcher = MangaPillDocumentFetcher(
            htmlFetcher = HtmlDocumentFetcher { url ->
                fetchedUrls += url
                HtmlFetchResult.Success(
                    ParserDocument(url, "text/html", "<html><body>Page</body></html>"),
                )
            },
        )
        val lookalikeUrl =
            "https://mangapill.com.example.test/chapters/2-11199000/one-piece-chapter-1199"
        val seriesUrl = "https://mangapill.com/manga/2/one-piece"

        fetcher.fetch(lookalikeUrl)
        fetcher.fetch(seriesUrl)

        assertEquals(listOf(lookalikeUrl, seriesUrl), fetchedUrls)
    }
}
