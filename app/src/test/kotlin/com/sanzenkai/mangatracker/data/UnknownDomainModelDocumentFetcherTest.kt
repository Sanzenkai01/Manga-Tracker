package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.core.parser.engine.SyndicationFeedParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnknownDomainModelDocumentFetcherTest {
    @Test
    fun fetchesWordPressSeriesPageForAChapterOnlyWhenThePageSignalsWordPress() = runTest {
        val requests = mutableListOf<String>()
        val fetcher = UnknownDomainModelDocumentFetcher(
            HtmlDocumentFetcher { url ->
                requests += url
                val isSeriesPage = url == "https://reader.example/"
                HtmlFetchResult.Success(
                    ParserDocument(
                        pageUrl = url,
                        contentType = "text/html",
                        html = if (isSeriesPage) {
                            """<meta name="generator" content="WordPress"><h1>Sample</h1>"""
                        } else {
                            """<meta name="generator" content="WordPress"><h1>Chapter 2</h1>"""
                        },
                    ),
                )
            },
        )

        val result = fetcher.fetch(
            "https://reader.example/manga/sample-chapter-2/",
        ) as HtmlFetchResult.Success

        assertEquals(
            listOf(
                "https://reader.example/manga/sample-chapter-2/",
                "https://reader.example/",
                "https://reader.example/feed/",
            ),
            requests,
        )
        assertEquals("https://reader.example/", result.document.pageUrl)
        assertEquals(
            "https://reader.example/manga/sample-chapter-2/",
            result.document.requestedUrl,
        )
    }

    @Test
    fun doesNotFetchSeriesPageForAChapterWithoutAWordPressSignal() = runTest {
        val requests = mutableListOf<String>()
        val fetcher = UnknownDomainModelDocumentFetcher(
            HtmlDocumentFetcher { url ->
                requests += url
                HtmlFetchResult.Success(
                    ParserDocument(
                        pageUrl = url,
                        contentType = "text/html",
                        html = "<h1>Chapter 2</h1>",
                    ),
                )
            },
        )

        fetcher.fetch("https://reader.example/manga/sample-chapter-2/")

        assertEquals(
            listOf("https://reader.example/manga/sample-chapter-2/"),
            requests,
        )
    }

    @Test
    fun fetchesAnAdvertisedFeedOnlyOnThePageDomain() = runTest {
        val requests = mutableListOf<String>()
        val baseHtml = """
            <html><head><title>Sample Series</title>
              <link rel="alternate" type="application/rss+xml" href="/series/feed.xml">
            </head><body></body></html>
        """.trimIndent()
        val feed = "<rss><channel><title>Sample</title></channel></rss>"
        val fetcher = UnknownDomainModelDocumentFetcher(
            HtmlDocumentFetcher { url ->
                requests += url
                HtmlFetchResult.Success(
                    ParserDocument(
                        pageUrl = url,
                        contentType = if (url.endsWith("feed.xml")) "application/rss+xml" else "text/html",
                        html = if (url.endsWith("feed.xml")) feed else baseHtml,
                    ),
                )
            },
        )

        val result = fetcher.fetch("https://reader.example/series")
            as HtmlFetchResult.Success

        assertEquals(
            listOf(
                "https://reader.example/series",
                "https://reader.example/series/feed.xml",
            ),
            requests,
        )
        assertEquals(
            feed,
            result.document.supplementalData[
                SyndicationFeedParser.supplementalDataKey("https://reader.example/series/feed.xml")
            ],
        )
    }

    @Test
    fun ignoresFeedContentRedirectedToAnotherDomain() = runTest {
        val requests = mutableListOf<String>()
        val baseHtml = """
            <html><head><title>Sample Series</title>
              <link rel="alternate" type="application/rss+xml" href="/feed.xml">
            </head><body></body></html>
        """.trimIndent()
        val fetcher = UnknownDomainModelDocumentFetcher(
            HtmlDocumentFetcher { url ->
                requests += url
                HtmlFetchResult.Success(
                    ParserDocument(
                        pageUrl = if (url.endsWith("feed.xml")) {
                            "https://foreign.example/feed.xml"
                        } else {
                            url
                        },
                        contentType = "text/html",
                        html = if (url.endsWith("feed.xml")) "<rss>foreign</rss>" else baseHtml,
                    ),
                )
            },
        )

        val result = fetcher.fetch("https://reader.example/series") as HtmlFetchResult.Success

        assertTrue(requests.all { it.startsWith("https://reader.example/") })
        assertFalse(
            result.document.supplementalData.values.any { it.contains("foreign") },
        )
    }
}
