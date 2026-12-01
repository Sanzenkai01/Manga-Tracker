package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.data.network.JsonDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.JsonFetchResult
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ManhuaTopDocumentFetcherTest {
    @Test
    fun chapterLinkFetchesSeriesAndPreservesOriginalRequest() = runBlocking {
        var fetchedUrl: String? = null
        var apiUrl: String? = null
        val fetcher = ManhuaTopDocumentFetcher(
            htmlFetcher = HtmlDocumentFetcher { url ->
                fetchedUrl = url
                HtmlFetchResult.Success(
                    ParserDocument(
                        pageUrl = url,
                        contentType = "text/html",
                        html = "<html><head><title>Overgeared</title></head><body></body></html>",
                    ),
                )
            },
            jsonFetcher = JsonDocumentFetcher { url ->
                apiUrl = url
                JsonFetchResult.Success("""{"items":[],"page":1,"hasMore":false}""")
            },
        )
        val chapterUrl =
            "https://manhuatop.org/manhua/overgeared-org/chapter-173/"

        val result = fetcher.fetch(chapterUrl)

        assertTrue(result is HtmlFetchResult.Success)
        assertEquals("https://manhuatop.org/manhua/overgeared-org/", fetchedUrl)
        assertTrue(apiUrl?.contains("/api/reader?resource=chapters") == true)
        val document = (result as HtmlFetchResult.Success).document
        assertEquals(chapterUrl, document.requestedUrl)
        assertEquals("https://manhuatop.org/manhua/overgeared-org/", document.pageUrl)
    }
}
