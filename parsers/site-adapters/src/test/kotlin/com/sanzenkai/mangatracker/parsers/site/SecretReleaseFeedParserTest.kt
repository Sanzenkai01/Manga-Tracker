package com.sanzenkai.mangatracker.parsers.site

import com.sanzenkai.mangatracker.core.parser.api.ParserDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretReleaseFeedParserTest {
    private val parser = SecretReleaseFeedParser()
    private val fixture = javaClass.classLoader!!
        .getResource("fixtures/secret-release-feed.xml")!!
        .readText()

    @Test
    fun parsesSameSiteItemsAndDeduplicatesCanonicalLinks() {
        val result = parser.parse(
            ParserDocument(
                pageUrl = "https://bakai.org/rss/1-bakai.xml/",
                contentType = "application/rss+xml; charset=UTF-8",
                html = fixture,
            ),
            expectedHost = "bakai.org",
            allowedImageHosts = setOf("bakai.org", "img.bakai.org"),
        )

        assertTrue(result is SecretReleaseFeedResult.Success)
        val success = result as SecretReleaseFeedResult.Success
        val chapters = success.chapters
        assertEquals(2, chapters.size)
        assertEquals(
            "https://bakai.org/hentai/release-example-one/",
            chapters.first().sourceKey,
        )
        assertEquals("Release Example One", chapters.first().label)
        assertTrue(chapters.first().publishedAtEpochMillis != null)
        assertFalse(chapters.any { it.label.contains("description", ignoreCase = true) })
        assertEquals(
            "https://img.bakai.org/release-one.jpg",
            success.itemImageUrls[chapters.first().url],
        )
        assertEquals("https://img.bakai.org/site-cover.jpg", success.channelImageUrl)
        assertFalse(success.itemImageUrls.values.any { "outside.example" in it })
    }

    @Test
    fun rejectsFeedFromAnotherHost() {
        val result = parser.parse(
            ParserDocument(
                pageUrl = "https://bakai.org/rss/1-bakai.xml/",
                contentType = "application/rss+xml",
                html = fixture.replace(
                    "https://bakai.org/hentai/release-example-two/",
                    "https://outside.example/release/",
                ),
            ),
            expectedHost = "bakai.org",
        )

        assertTrue(result is SecretReleaseFeedResult.Failure)
    }

    @Test
    fun rejectsInsecureOrCredentialedReleaseLinks() {
        val result = parser.parse(
            ParserDocument(
                pageUrl = "https://bakai.org/rss/1-bakai.xml/",
                contentType = "application/rss+xml",
                html = fixture.replace(
                    "https://bakai.org/hentai/release-example-two/",
                    "http://user@bakai.org:8443/hentai/release-example-two/",
                ),
            ),
            expectedHost = "bakai.org",
        )

        assertTrue(result is SecretReleaseFeedResult.Failure)
    }

    @Test
    fun parsesTheSecondConfiguredSiteWithTheSameHostBoundary() {
        val mundoFeed = fixture.replace("bakai.org", "mundohentaioficial.com")
        val result = parser.parse(
            ParserDocument(
                pageUrl = "https://mundohentaioficial.com/feed/",
                contentType = "application/rss+xml",
                html = mundoFeed,
            ),
            expectedHost = "mundohentaioficial.com",
        )

        assertTrue(result is SecretReleaseFeedResult.Success)
        assertEquals(
            2,
            (result as SecretReleaseFeedResult.Success).chapters.size,
        )
    }

    @Test
    fun rejectsHtmlResponsesInsteadOfTreatingThemAsAnEmptyFeed() {
        val result = parser.parse(
            ParserDocument(
                pageUrl = "https://bakai.org/rss/1-bakai.xml/",
                contentType = "text/html",
                html = "<html><body>Access denied</body></html>",
            ),
            expectedHost = "bakai.org",
        )

        assertTrue(result is SecretReleaseFeedResult.Failure)
    }
}
