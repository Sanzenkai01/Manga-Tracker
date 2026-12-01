package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebtoonDocumentFetcherTest {
    @Test
    fun fetchesTheOfficialRssRouteAndKeepsTheOriginalChapterUrl() = runBlocking {
        val fetchedUrls = mutableListOf<String>()
        val fetcher = WebtoonDocumentFetcher(
            htmlFetcher = HtmlDocumentFetcher { url ->
                fetchedUrls += url
                HtmlFetchResult.Success(
                    ParserDocument(
                        pageUrl = url,
                        contentType = "application/rss+xml",
                        html = "<rss><channel><title>Example</title></channel></rss>",
                    ),
                )
            },
        )
        val chapterUrl =
            "https://www.webtoons.com/en/fantasy/example-tower/season-3-ep-235/viewer?title_no=95&episode_no=653"

        val result = fetcher.fetch(chapterUrl)

        assertTrue(result is HtmlFetchResult.Success)
        assertEquals(
            listOf("https://www.webtoons.com/en/fantasy/example-tower/rss?title_no=95"),
            fetchedUrls,
        )
        assertEquals(chapterUrl, (result as HtmlFetchResult.Success).document.requestedUrl)
    }

    @Test
    fun doesNotUseTheRssRouteForLookalikeHosts() = runBlocking {
        val fetchedUrls = mutableListOf<String>()
        val fetcher = WebtoonDocumentFetcher(
            htmlFetcher = HtmlDocumentFetcher { url ->
                fetchedUrls += url
                HtmlFetchResult.Success(ParserDocument(url, "text/html", "<html></html>"))
            },
        )

        fetcher.fetch("https://www.webtoons.com.example.test/en/fantasy/example/list?title_no=95")

        assertEquals(
            listOf("https://www.webtoons.com.example.test/en/fantasy/example/list?title_no=95"),
            fetchedUrls,
        )
    }
}
