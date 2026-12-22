package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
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
}
