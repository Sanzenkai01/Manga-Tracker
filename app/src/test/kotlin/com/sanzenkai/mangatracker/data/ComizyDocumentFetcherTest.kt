package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComizyDocumentFetcherTest {
    @Test
    fun chapterLinkFetchesItsSeriesPageAndPreservesTheOriginalRequest() = runBlocking {
        var fetchedUrl: String? = null
        val fetcher = ComizyDocumentFetcher(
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
        val chapterUrl = "https://comizy.io/one-piece/chapter-1200"

        val result = fetcher.fetch(chapterUrl)

        assertTrue(result is HtmlFetchResult.Success)
        assertEquals("https://comizy.io/one-piece", fetchedUrl)
        val document = (result as HtmlFetchResult.Success).document
        assertEquals(fetchedUrl, document.pageUrl)
        assertEquals(chapterUrl, document.requestedUrl)
    }

    @Test
    fun doesNotRewriteLookalikeHostsOrSeriesPages() = runBlocking {
        val fetchedUrls = mutableListOf<String>()
        val fetcher = ComizyDocumentFetcher(
            htmlFetcher = HtmlDocumentFetcher { url ->
                fetchedUrls += url
                HtmlFetchResult.Success(
                    ParserDocument(url, "text/html", "<html><body>Page</body></html>"),
                )
            },
        )
        val lookalikeUrl = "https://comizy.io.example.test/one-piece/chapter-1200"
        val seriesUrl = "https://comizy.io/one-piece"

        fetcher.fetch(lookalikeUrl)
        fetcher.fetch(seriesUrl)

        assertEquals(listOf(lookalikeUrl, seriesUrl), fetchedUrls)
    }
}
