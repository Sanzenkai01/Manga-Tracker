package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DomainDocumentFetcherTest {
    @Test
    fun routesByExactNormalizedHostAndUsesFallbackForOtherHosts() = runTest {
        val selectedRequests = mutableListOf<String>()
        val fallbackRequests = mutableListOf<String>()
        val selectedFetcher = recordingFetcher(selectedRequests)
        val fallbackFetcher = recordingFetcher(fallbackRequests)
        val fetcher = DomainDocumentFetcher(
            fallbackFetcher = fallbackFetcher,
            fetchersByDomain = mapOf("www.example.test" to selectedFetcher),
        )

        fetcher.fetch("https://www.example.test/manga")
        fetcher.fetch("https://example.test/manga")
        fetcher.fetch("not a URL")

        assertEquals(listOf("https://www.example.test/manga"), selectedRequests)
        assertEquals(listOf("https://example.test/manga", "not a URL"), fallbackRequests)
    }

    private fun recordingFetcher(requests: MutableList<String>) =
        HtmlDocumentFetcher { rawUrl ->
            requests += rawUrl
            HtmlFetchResult.Success(
                ParserDocument(
                    pageUrl = rawUrl,
                    contentType = "text/html",
                    html = "<html></html>",
                ),
            )
        }
}
