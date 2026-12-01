package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.data.network.JsonDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.JsonFetchResult
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.parsers.site.ManhuaTopParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ManhuaTopDocumentFetcherTest {
    @Test
    fun fetchesEveryChapterPageUntilHasMoreIsFalse() = runBlocking {
        val fetchedApiUrls = mutableListOf<String>()
        val fetcher = ManhuaTopDocumentFetcher(
            htmlFetcher = HtmlDocumentFetcher { url ->
                HtmlFetchResult.Success(
                    ParserDocument(
                        pageUrl = url,
                        contentType = "text/html",
                        html = "<html><head><title>Overgeared</title></head><body></body></html>",
                    ),
                )
            },
            jsonFetcher = JsonDocumentFetcher { url ->
                fetchedApiUrls += url
                when {
                    url.contains("chapter_page%3D2") -> JsonFetchResult.Success(
                        """{"items":[{"id":"900173","mangaId":"72425","slug":"chapter-173","title":"Chapter 173","date":"2025-01-01T00:00:00Z","path":"/manhua/overgeared-org/chapter-173/"}],"page":2,"hasMore":false,"total":51,"order":"desc"}""",
                    )
                    else -> JsonFetchResult.Success(
                        """{"items":[{"id":"995005","mangaId":"72425","slug":"chapter-350","title":"Chapter 350","date":"2026-11-27T14:01:29Z","path":"/manhua/overgeared-org/chapter-350/"}],"page":1,"hasMore":true,"total":51,"order":"desc"}""",
                    )
                }
            },
        )

        val result = fetcher.fetch(
            "https://manhuatop.org/manhua/overgeared-org/chapter-173/",
        )

        assertTrue(result is HtmlFetchResult.Success)
        assertEquals(2, fetchedApiUrls.size)
        assertTrue(fetchedApiUrls.all { it.contains("/api/reader?resource=chapters") })
        val supplemental = (result as HtmlFetchResult.Success).document
            .supplementalData
            .getValue(ManhuaTopParser.CHAPTERS_RESPONSE_KEY)
        assertTrue(supplemental.contains("Chapter 173"))
        assertTrue(supplemental.contains("Chapter 350"))
    }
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
