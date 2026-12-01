package com.sanzenkai.mangatracker.data

import com.sanzenkai.mangatracker.core.data.network.HtmlDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.HtmlFetchResult
import com.sanzenkai.mangatracker.core.data.network.JsonDocumentFetcher
import com.sanzenkai.mangatracker.core.data.network.JsonFetchResult
import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import com.sanzenkai.mangatracker.parsers.site.MangaDexParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaDexDocumentFetcherTest {
    @Test
    fun usesThePublicApiForSeriesLinksAndRequestsTheDeviceLanguageFirst() = runBlocking {
        val requests = mutableListOf<String>()
        val fetcher = MangaDexDocumentFetcher(
            htmlFetcher = HtmlDocumentFetcher {
                error("MangaDex links should be resolved through its API.")
            },
            jsonFetcher = JsonDocumentFetcher { url ->
                requests += url
                JsonFetchResult.Success(if (url.contains("/feed?")) FEED_RESPONSE else MANGA_RESPONSE)
            },
            deviceLanguage = "pt",
        )

        val result = fetcher.fetch(SERIES_URL)

        assertTrue(result is HtmlFetchResult.Success)
        assertEquals(2, requests.size)
        assertTrue(requests[0].contains("/manga/$MANGA_ID?includes%5B%5D=cover_art"))
        assertTrue(requests[1].contains("translatedLanguage%5B%5D=pt-br"))
        assertTrue(requests[1].contains("translatedLanguage%5B%5D=en"))
        val document = (result as HtmlFetchResult.Success).document
        assertEquals(SERIES_URL, document.requestedUrl)
        assertEquals("pt-br", document.supplementalData[MangaDexParser.PREFERRED_LANGUAGE_KEY])
        assertEquals(MANGA_ID, document.supplementalData[MangaDexParser.MANGA_ID_KEY])
    }

    @Test
    fun resolvesChapterLinksToTheirMangaWithoutReplacingTheOriginalLink() = runBlocking {
        val requests = mutableListOf<String>()
        val fetcher = MangaDexDocumentFetcher(
            htmlFetcher = HtmlDocumentFetcher {
                error("MangaDex chapter links should be resolved through its API.")
            },
            jsonFetcher = JsonDocumentFetcher { url ->
                requests += url
                when {
                    url.contains("/chapter/$CHAPTER_ID") -> JsonFetchResult.Success(CHAPTER_RESPONSE)
                    url.contains("/feed?") -> JsonFetchResult.Success(FEED_RESPONSE)
                    else -> JsonFetchResult.Success(MANGA_RESPONSE)
                }
            },
            deviceLanguage = "en",
        )

        val result = fetcher.fetch(CHAPTER_URL)

        assertTrue(result is HtmlFetchResult.Success)
        assertEquals(3, requests.size)
        assertTrue(requests.first().endsWith("/chapter/$CHAPTER_ID?includes%5B%5D=manga"))
        assertTrue(requests[1].contains("/manga/$MANGA_ID?"))
        val document = (result as HtmlFetchResult.Success).document
        assertEquals(CHAPTER_URL, document.requestedUrl)
        assertEquals("https://mangadex.org/title/$MANGA_ID", document.pageUrl)
        assertEquals(
            CHAPTER_RESPONSE,
            document.supplementalData[MangaDexParser.CHAPTER_RESPONSE_KEY],
        )
    }

    @Test
    fun passesLookalikeHostsAndUnrecognizedPathsToTheExistingHtmlFetcher() = runBlocking {
        val fallbackUrls = mutableListOf<String>()
        var apiRequested = false
        val fetcher = MangaDexDocumentFetcher(
            htmlFetcher = HtmlDocumentFetcher { url ->
                fallbackUrls += url
                HtmlFetchResult.Success(ParserDocument(url, "text/html", "<html></html>"))
            },
            jsonFetcher = JsonDocumentFetcher {
                apiRequested = true
                JsonFetchResult.Success("{}")
            },
            deviceLanguage = "en",
        )

        fetcher.fetch("https://mangadex.org.example.test/title/$MANGA_ID")
        fetcher.fetch("https://mangadex.org/about")

        assertEquals(
            listOf(
                "https://mangadex.org.example.test/title/$MANGA_ID",
                "https://mangadex.org/about",
            ),
            fallbackUrls,
        )
        assertTrue(!apiRequested)
    }

    private companion object {
        const val MANGA_ID = "6b958848-c885-4735-9201-12ee77abcb3c"
        const val CHAPTER_ID = "a0a2de9b-93f5-4e69-add7-4ee80abdf5f5"
        const val SERIES_URL = "https://mangadex.org/title/$MANGA_ID"
        const val CHAPTER_URL = "https://mangadex.org/chapter/$CHAPTER_ID"
        const val MANGA_RESPONSE =
            """{"result":"ok","response":"entity","data":{"id":"$MANGA_ID","type":"manga"}}"""
        const val FEED_RESPONSE =
            """{"result":"ok","response":"collection","data":[]}"""
        const val CHAPTER_RESPONSE =
            """{"result":"ok","response":"entity","data":{"id":"$CHAPTER_ID","type":"chapter","relationships":[{"id":"$MANGA_ID","type":"manga"}]}}"""
    }
}
